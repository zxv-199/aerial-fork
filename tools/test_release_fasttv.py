"""Offline checks for preparation and idempotent publication of FastTV releases."""
import os
from io import BytesIO
from zipfile import ZipFile
import unittest
from unittest.mock import patch

import release_fasttv as release


class ReleaseTest(unittest.TestCase):
    def test_numeric_version(self):
        self.assertGreater(release.number("1.0.10"), release.number("1.0.9"))
        for version in ("1.0.1-guard", "1.0.1-diag", "v1.0.1", "1.00.1"):
            with self.assertRaises(SystemExit):
                release.number(version)

    def test_runner_fetches_only_latest_metadata_with_its_token(self):
        from tempfile import TemporaryDirectory
        from pathlib import Path
        with TemporaryDirectory() as tmp, patch.dict(os.environ, {}, clear=True), \
                patch.object(release, "api", return_value={"tag_name": "v1.0.28"}) as api:
            dest = Path(tmp) / "latest"
            self.assertFalse(release.fetch_latest(dest))
            api.assert_not_called()
            os.environ["GH_TOKEN"] = "test"
            self.assertTrue(release.fetch_latest(dest))
            api.assert_called_once_with("releases/latest")
            self.assertEqual(release.json.loads(dest.read_bytes()), {"tag_name": "v1.0.28"})

    def test_cdn_file_limit(self):
        self.assertEqual(release.cdn_target(14_345_165), release.MIRROR)
        self.assertEqual(release.cdn_target(22_569_224), release.VERSION)

    def test_repeated_preparation_preserves_history(self):
        notes = "## 中文\n- 修复切换\n\n## English\n- Fix switching"
        history = [{"v": "1.0.9"}]
        once = release.entry_for("1.0.10", notes, history)
        self.assertEqual(once[1:], history)
        self.assertEqual(once, release.entry_for("1.0.10", notes, once))
        # The TV feed and the GitHub body must describe the same changes.
        self.assertEqual(once, release.entry_for("1.0.10", release.body(once[0], "abc"), once))
        with self.assertRaises(SystemExit):
            release.entry_for("1.0.10", "## English\n- Fix switching", history)

    def test_phone_and_qr_pages_are_packaged(self):
        manager = (release.ROOT / "app/src/main/assets/web/index.html").read_bytes()
        guide = (release.ROOT / "site/update/index.html").read_text("utf-8")
        for page in (None, "outdated", guide.replace("\n", "\r\n")):
            with self.subTest(guide=page is not None):
                artifact = BytesIO()
                with ZipFile(artifact, "w") as apk:
                    apk.writestr("assets/web/index.html", manager)
                    if page is not None:
                        apk.writestr("assets/index.html", page)
                if page in (None, "outdated"):
                    with self.assertRaises(SystemExit):
                        release.check_web_assets(artifact)
                else:
                    release.check_web_assets(artifact)

    def test_fasttv_public_links(self):
        site = release.ROOT / "site"
        pages = [*site.rglob("*.html"), release.ROOT / "app/src/main/assets/web/index.html"]
        for page in pages:
            with self.subTest(page=page):
                html = page.read_text("utf-8")
                self.assertRegex(html, r"<title>[^<]*FastTV[^<]*</title>")
                self.assertIn(f"https://github.com/{release.REPO}", html)
        for file in [*pages, *site.rglob("*.md"), site / "app.js", site / "_redirects",
                     *(release.ROOT / ".github/ISSUE_TEMPLATE").glob("*.yml")]:
            with self.subTest(file=file):
                text = file.read_text("utf-8")
                self.assertNotIn("pengchujin/aerial-tv", text)
                self.assertNotIn("aerial.qust.me", text)
                self.assertNotIn("download/aerial-", text)
                # The Java namespace is valid only after the package name in a component.
                self.assertNotRegex(text, r"(?<!/)app\.orchard\.tv\b")

    def test_apk_identity(self):
        name = "package: name='app.fasttv.launcher' versionCode='297' versionName='1.0.14'"
        cert = "-----BEGIN CERTIFICATE-----\nZmFrZQ==\n-----END CERTIFICATE-----"
        with patch.object(release, "build_tools", return_value=release.ROOT):
            for manifest, signer in ((name.replace("297", "296"), cert),
                                     (name.replace("launcher", "other"), cert),
                                     (name.replace("14", "14-guard"), cert),
                                     (name, cert), (name, "")):
                with patch.object(release, "output", side_effect=[manifest, signer]):
                    with self.assertRaises(SystemExit):
                        release.check_apk(release.MIRROR, "1.0.14", 297)

    def simulate(self, existing, corrupt=False, latest="v1.0.13", manual=False, changed=""):
        asset = dict(name=release.ASSET, state="uploaded", size=release.MIRROR.stat().st_size,
                     digest="sha256:" + ("bad" if corrupt else "good"))
        item = dict(id=123, name="FastTV 1.0.14", tag_name="v1.0.14", body="notes",
                    draft=existing != "public", prerelease=False,
                    assets=[asset] if existing in ("uploaded", "public") else [])
        records = {
            "git/ref/tags/v1.0.14": {"object": {"sha": "commit"}},
            "git/ref/heads/main": {"object": {"sha": "commit"}},
            "releases/latest": {"tag_name": latest},
            "releases?per_page=100": [item] if existing else [],
            "releases": item, "upload/123": asset, "releases/123": {},
        }
        self.writes = []

        def fake_api(path, method="GET", **fields):
            if method != "GET":
                self.writes.append((method, path))
            return records[path]

        old = 'versionName = "1.0.13"\nversionCode = 296'
        ref = "refs/heads/main" if manual else "refs/tags/v1.0.14"
        results = ["commit", "commit", "", changed, old] if manual else ["commit", old]
        with patch.dict(os.environ, GITHUB_REF=ref, GITHUB_EVENT_NAME="workflow_dispatch"), \
                patch.object(release, "git", side_effect=results), \
                patch.object(release, "api", fake_api), patch("builtins.print"):
            release.publish("1.0.14", "good", "notes")

    def test_draft_then_upload_then_publish(self):
        self.simulate(None)
        self.assertEqual(self.writes, [("POST", "releases"), ("POST", "upload/123"), ("PATCH", "releases/123")])

    def test_resume_without_duplicate_upload_or_release(self):
        self.simulate("draft")
        self.assertEqual(self.writes, [("POST", "upload/123"), ("PATCH", "releases/123")])
        self.simulate("uploaded")
        self.assertEqual(self.writes, [("PATCH", "releases/123")])
        self.simulate("public", latest="v1.0.14")
        self.assertEqual(self.writes, [])

    def test_wrong_digest_and_stale_tag_are_never_published(self):
        with self.assertRaises(SystemExit):
            self.simulate("uploaded", corrupt=True)
        self.assertFalse(self.writes)
        with self.assertRaises(SystemExit):
            self.simulate(None, latest="v1.0.15")
        self.assertFalse(self.writes)

    def test_manual_retry_rejects_changed_sources(self):
        with self.assertRaises(SystemExit):
            self.simulate("draft", manual=True, changed="download/aerial-standard.apk")
        self.assertFalse(self.writes)
        self.simulate("uploaded", manual=True)
        self.assertEqual(self.writes, [("PATCH", "releases/123")])
