#!/usr/bin/env python3
"""Prepare a signed FastTV version locally and publish that exact APK on a tag push."""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import re
import runpy
import shutil
import subprocess
import tempfile
import time
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
GRADLE = Path("app/build.gradle.kts")
MIRROR = Path("download/aerial-standard.apk")
NOTES = Path("download/notes.json")
VERSION = Path("download/version.txt")
REPO = "zxv-199/aerial-fork"
ASSET = "fastTv-standard.apk"
CERT = "a89d074d1c29a70d3691655c7d91a02a3c003a42b71d44ae6d4e7169dff09748"


def require(ok, message):
    if not ok:
        raise SystemExit(message)


def output(*cmd):
    return subprocess.check_output(cmd, encoding="utf-8", errors="replace").strip()


def git(*args):
    return output("git", *args)


def number(version):
    require(re.fullmatch(r"(?:0|[1-9]\d*)(?:\.(?:0|[1-9]\d*)){2}", version), "Expected X.Y.Z")
    return tuple(map(int, version.split(".")))


def app_version(text):
    name, = re.findall(r'^\s*versionName = "([^"]+)"', text, re.M)
    code, = re.findall(r"^\s*versionCode = (\d+)", text, re.M)
    number(name)
    return name, int(code)


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def build_tools():
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    require(sdk, "Set ANDROID_HOME to the Android SDK directory")
    tools = Path(sdk) / "build-tools"
    suffix = ".bat" if os.name == "nt" else ""
    choices = [p for p in tools.iterdir() if re.fullmatch(r"\d+\.\d+\.\d+", p.name)
               and (p / ("apksigner" + suffix)).exists()]
    require(choices, "Install Android SDK Build Tools")
    return max(choices, key=lambda p: number(p.name))


def check_web_assets(path):
    # The QR guide and phone manager use different asset roots. Check the signed artifact,
    # allowing for line ending conversion between a Windows checkout and the release runner.
    pages = {
        "assets/index.html": ROOT / "site/update/index.html",
        "assets/web/index.html": ROOT / "app/src/main/assets/web/index.html",
    }
    with ZipFile(path) as apk:
        for asset, source in pages.items():
            require(asset in apk.namelist(), f"Missing {asset} in {path}")
            content = apk.read(asset).decode("utf-8").replace("\r\n", "\n")
            require(content == source.read_text("utf-8"), f"Stale {asset} in {path}")


def check_apk(path, version, code):
    bt = build_tools()
    suffix = ".bat" if os.name == "nt" else ""
    badging = output(bt / ("aapt.exe" if suffix else "aapt"), "dump", "badging", path)
    expected = f"package: name='app.fasttv.launcher' versionCode='{code}' versionName='{version}'"
    require(badging.startswith(expected), f"Wrong package or version. Expected {expected}")
    # Build Tools versions label signers differently. Hash the actual DER certificates.
    certs = output(bt / ("apksigner" + suffix), "verify", "--print-certs-pem", path)
    blocks = re.findall(r"-----BEGIN CERTIFICATE-----(.*?)-----END CERTIFICATE-----", certs, re.S)
    signers = {hashlib.sha256(base64.b64decode(b)).hexdigest() for b in blocks}
    require(signers == {CERT}, f"Unexpected FastTV signing fingerprints ({bt.name}): {signers}")
    check_web_assets(path)
    return sha(path)


def entry_for(version, markdown, history):
    parse = runpy.run_path(str(ROOT / "tools/release-notes.py"))["notes"]
    entry = {"v": version, **parse(markdown)}
    require(entry["zh"] and entry["en"], "Provide Chinese and English bullet lists")
    return [entry] + [r for r in history if r["v"] != version]


def body(entry, digest):
    def section(title, key):
        lines = entry.get(key)
        require(isinstance(lines, list) and lines and all(s.strip() for s in lines), f"Missing {key} notes")
        return "## " + title + "\n\n" + "\n".join("- " + s for s in lines)
    return f"{section('中文', 'zh')}\n\n{section('English', 'en')}\n\n{ASSET}\n\nSHA-256  {digest}"


def check():
    version, code = app_version(GRADLE.read_text("utf-8"))
    require(VERSION.read_text("utf-8").strip() == version, "Stale version.txt")
    entries = json.loads(NOTES.read_text("utf-8"))["releases"]
    versions = [r["v"] for r in entries]
    require(versions and versions[0] == version and versions.count(version) == 1, "Stale or duplicate notes")
    digest = check_apk(MIRROR, version, code)
    print(f"FastTV {version} ({code}) SHA-256 {digest}", flush=True)
    return version, digest, body(entries[0], digest)


def prepare(args):
    version = args.version
    previous, old_code = app_version(git("show", "HEAD:" + GRADLE.as_posix()))
    require(number(version) > number(previous), "Version must advance from HEAD")
    current = GRADLE.read_text("utf-8")
    if app_version(current) == (previous, old_code):
        require(not args.apk, "For prebuilt APKs, set the tested version in Gradle first")
        current = current.replace(f'versionName = "{previous}"', f'versionName = "{version}"')
        current = current.replace(f"versionCode = {old_code}", f"versionCode = {old_code + 1}")
    name, code = app_version(current)
    require(name == version and code > old_code, "Gradle versionName or versionCode mismatch")
    data = json.loads(NOTES.read_text("utf-8"))
    entries = entry_for(version, args.notes.read_text("utf-8-sig"), data["releases"])
    require(len(entries) > 1 and entries[1]["v"] == previous, "Missing previous version in notes.json")
    if not args.apk:
        GRADLE.write_text(current, encoding="utf-8", newline="\n")
        wrapper = ["gradlew.bat"] if os.name == "nt" else ["sh", "./gradlew"]
        subprocess.run([*wrapper,
                        ":app:testStandardDebugUnitTest", ":app:assembleStandardRelease"], check=True)
    apk = args.apk or Path("app/build/outputs/apk/standard/release/app-standard-release.apk")
    check_apk(apk, version, code)
    if apk.resolve() != MIRROR.resolve():
        shutil.copyfile(apk, MIRROR)
    data["releases"] = entries
    NOTES.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
    VERSION.write_text(version + "\n", encoding="utf-8", newline="\n")
    check()
    if args.push:
        tag = "v" + version
        require(git("branch", "--show-current") == "main", "Release from main only")
        require(not git("tag", "-l", tag) and not git("ls-remote", "origin", "refs/tags/" + tag),
                "Tag already exists")
        git("add", "--", GRADLE, NOTES, MIRROR, VERSION)
        require(not git("ls-files", "--", "local/"), "Never commit local signing files")
        require(not git("diff", "--name-only") and not git("ls-files", "--others", "--exclude-standard"),
                "Review and stage the outstanding source changes before releasing")
        git("diff", "--cached", "--check")
        git("commit", "-m", "Release FastTV " + version)
        git("tag", tag)
        git("push", "--atomic", "origin", "main", "refs/tags/" + tag)
        print(f"Follow https://github.com/{REPO}/actions for {tag}")

def api(endpoint, method="GET", **fields):
    from urllib.error import HTTPError
    from urllib.request import Request, urlopen

    if endpoint.startswith("upload/"):
        url = f"https://uploads.github.com/repos/{REPO}/releases/{endpoint[7:]}/assets?name={ASSET}"
        payload = MIRROR.read_bytes()
        mime = "application/vnd.android.package-archive"
    else:
        url = f"https://api.github.com/repos/{REPO}/{endpoint}"
        payload = json.dumps(fields).encode() if fields else None
        mime = "application/json"
    headers = {"Authorization": "Bearer " + os.environ["GH_TOKEN"], "Content-Type": mime,
               "Accept": "application/vnd.github+json", "User-Agent": "FastTV-release"}
    try:
        with urlopen(Request(url, payload, headers, method=method), timeout=120) as response:
            return json.load(response)
    except HTTPError as error:
        info = json.loads(error.read()).get("message", error.reason)
        raise SystemExit(f"GitHub {method} {endpoint} failed ({error.code}): {info}") from None


def validate_asset(asset, digest):
    require(asset["name"] == ASSET and asset["state"] == "uploaded"
            and asset["size"] == MIRROR.stat().st_size and asset["digest"] == "sha256:" + digest,
            "Release asset mismatch. Refusing to replace or publish it")


def publish(version, digest, notes):
    tag = "v" + version
    commit = git("rev-parse", "HEAD")
    require(api("git/ref/heads/main")["object"]["sha"] == commit, "Release from current main only")
    ref = os.environ.get("GITHUB_REF")
    if ref == "refs/heads/main" and os.environ.get("GITHUB_EVENT_NAME") == "workflow_dispatch":
        # A fix to the release tooling can be retried without moving the published tag.
        tagged = git("rev-parse", "refs/tags/" + tag)
        git("merge-base", "--is-ancestor", tagged, commit)
        require(not git("diff", "--name-only", tagged, commit, "--", "app", "download"),
                "App or download files changed after tagging")
    else:
        require(ref == "refs/tags/" + tag, "Run on the matching version tag")
        tagged = commit
    require(api("git/ref/tags/" + tag)["object"]["sha"] == tagged, "Tag changed")
    previous, code = app_version(git("show", tagged + "^:" + GRADLE.as_posix()))
    require(number(version) > number(previous) and app_version(GRADLE.read_text("utf-8"))[1] > code,
            "Version must advance in the release commit")
    latest = api("releases/latest")["tag_name"]
    require(latest == tag or latest == "v" + previous, "Unexpected latest version")
    matches = [r for r in api("releases?per_page=100") if r["tag_name"] == tag]
    require(len(matches) <= 1, "Duplicate releases")
    title = "FastTV " + version
    release = matches[0] if matches else api("releases", "POST", tag_name=tag, name=title,
                                             body=notes, draft=True)
    require(release["name"] == title and release["body"].replace("\r\n", "\n").strip() == notes
            and not release["prerelease"], "Existing release metadata differs")
    rid = str(release["id"])
    assets = [a for a in release["assets"] if a["name"] == ASSET]
    require(len(assets) == 1 or (not assets and release["draft"]), "Unexpected published assets")
    validate_asset(assets[0] if assets else api("upload/" + rid, "POST"), digest)
    if release["draft"]:
        api("releases/" + rid, "PATCH", draft=False, make_latest="true")
    print(f"https://github.com/{REPO}/releases/tag/{tag}", flush=True)


# The CDN rejects large APKs with HTTP 403. Keep testing the pinned feed on
# those releases. The release asset and raw tagged mirror are always checked.
def cdn_target(size):
    return MIRROR if size <= 20 * 1024 * 1024 else VERSION


def fetch_latest(dest):
    # Hosted runners share anonymous API limits. Only authenticate the metadata
    # request. Both APK downloads and the public update feed stay anonymous.
    if not os.environ.get("GH_TOKEN"):
        return False
    dest.write_text(json.dumps(api("releases/latest")), encoding="utf-8")
    return True


def verify(version, digest, notes):
    tag = "v" + version
    raw = f"https://raw.githubusercontent.com/{REPO}"
    release = f"https://github.com/{REPO}/releases/download/{tag}/{ASSET}"
    with tempfile.TemporaryDirectory() as tmp:
        dest = Path(tmp) / "download"

        def download(url, valid, fallback=None):
            for delay in (0, 4, 12, 25):
                time.sleep(delay)
                if fallback and delay >= 12:
                    url = fallback
                if url == f"https://api.github.com/repos/{REPO}/releases/latest" and fetch_latest(dest):
                    if valid():
                        print("Verified", url, flush=True)
                        return
                    continue
                rc = subprocess.run(["curl", "-q", "--http1.1", "-fsSL", "--proto", "=https", "--connect-timeout",
                                     "15", "--max-time", "150", "-o", dest, url]).returncode
                if rc == 0 and valid():
                    print("Verified", url, flush=True)
                    return
            raise SystemExit("Download did not verify: " + url)

        def latest():
            item = json.loads(dest.read_bytes())
            return (item["tag_name"] == tag and not item["draft"] and not item["prerelease"]
                    and item["body"].replace("\r\n", "\n").strip() == notes
                    and any(a["browser_download_url"] == release and a["digest"] == "sha256:" + digest
                            for a in item["assets"]))

        download(f"https://api.github.com/repos/{REPO}/releases/latest", latest)
        download(f"{raw}/main/{VERSION.as_posix()}", lambda: dest.read_text().strip() == version)
        download(f"{raw}/main/{NOTES.as_posix()}", lambda: json.loads(dest.read_bytes()) == json.loads(NOTES.read_bytes()))
        download(release, lambda: sha(dest) == digest)
        download(f"{raw}/{tag}/{MIRROR.as_posix()}", lambda: sha(dest) == digest)
        target = cdn_target(MIRROR.stat().st_size)
        if target == VERSION:
            print("APK exceeds the 20 MB jsDelivr limit. Checking its version feed instead.", flush=True)
        cdn = f"jsdelivr.net/gh/{REPO}@{tag}/{target.as_posix()}"
        def matches_cdn():
            return sha(dest) == digest if target == MIRROR else dest.read_text().strip() == version

        download("https://fastly." + cdn, matches_cdn, "https://cdn." + cdn)


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    commands = cli.add_subparsers(dest="command", required=True)
    prep = commands.add_parser("prepare")
    prep.add_argument("version")
    prep.add_argument("--notes", type=Path, required=True)
    prep.add_argument("--apk", type=Path, help="Use the already tested signed APK without rebuilding")
    prep.add_argument("--push", action="store_true", help="Commit staged changes, tag and push atomically")
    for name in ("check", "publish", "verify"):
        commands.add_parser(name)
    args = cli.parse_args()
    os.chdir(ROOT)
    if args.command == "prepare":
        prepare(args)
    else:
        info = check()
        if args.command == "publish":
            publish(*info)
        if args.command in ("publish", "verify"):
            verify(*info)


if __name__ == "__main__":
    main()
