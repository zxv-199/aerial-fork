#!/usr/bin/env bash
# Fetch FastTV's installer from the same branch as the selected tools.
# Use TV=<tv-ip> bash tools/get.sh for the standard release.
# For a local build, run tools/install.sh directly in a checkout.
set -euo pipefail
: "${TV:?set TV to the TV IP address, e.g. curl ... | TV=192.168.1.20 bash}"
REPO=zxv-199/aerial-fork
REF="${FASTTV_REF:-main}"
RAW="https://raw.githubusercontent.com/$REPO/$REF"

if ! command -v adb >/dev/null; then
  case "$(uname -s)" in
    Darwin) os=darwin ;;
    Linux) os=linux ;;
    *) echo "No adb found. Install Android platform-tools, then run again." >&2; exit 1 ;;
  esac
  cache="${XDG_CACHE_HOME:-$HOME/.cache}/fasttv"
  if [ ! -x "$cache/platform-tools/adb" ]; then
    echo "adb not found; downloading Android platform-tools into $cache"
    mkdir -p "$cache"
    curl -fL --progress-bar -o "$cache/platform-tools.zip" "https://dl.google.com/android/repository/platform-tools-latest-$os.zip"
    unzip -q -o "$cache/platform-tools.zip" -d "$cache"
    rm -f "$cache/platform-tools.zip"
  fi
  export PATH="$cache/platform-tools:$PATH"
fi

dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
mkdir -p "$dir/tools"
for f in install.sh restore.sh tcast-push.py; do
  curl -fsSL --connect-timeout 10 "$RAW/tools/$f" -o "$dir/tools/$f"
done
chmod +x "$dir/tools/"*.sh "$dir/tools/tcast-push.py"

if [ "${1:-}" = restore ]; then
  shift
  "$dir/tools/restore.sh" "$@"
else
  "$dir/tools/install.sh" "$@"
fi
