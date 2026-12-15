#!/usr/bin/env bash
# Publish only FastTV website assets. Releases and the backup APK are managed by release_fasttv.py.
set -euo pipefail
cd "$(dirname "$0")/.."
REPO=zxv-199/aerial-fork

# Never publish stale installer scripts or APKs left by an older deployment.
for path in site/tools site/install.sh site/download/*.apk; do
  if [[ -e "$path" ]]; then
    echo "Unexpected deployment artifact: $path. Use a clean checkout." >&2
    exit 1
  fi
done

mkdir -p site/download
gh api "repos/$REPO" --jq '{stars: .stargazers_count}' > site/download/stars.json
npx wrangler@4 deploy
