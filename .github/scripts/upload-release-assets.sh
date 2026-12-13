#!/usr/bin/env bash
set -euo pipefail
shopt -s nullglob

# Select the signed updater artifact for this platform. It is also the
# Windows/Linux installer; macOS additionally publishes its drag-install DMG.
fmt=""
ext=""
matches=()
case "$OS_KEY" in
  windows) matches=("$OUT_DIR"/*-setup.exe); fmt="nsis"; ext="exe" ;;
  darwin)  matches=("$OUT_DIR"/*.app.tar.gz); fmt="app"; ext="app.tar.gz" ;;
  linux)   matches=("$OUT_DIR"/*.AppImage); fmt="appimage"; ext="AppImage" ;;
  *) echo "::error::Unsupported release platform: $OS_KEY"; exit 1 ;;
esac

updater_file="${matches[0]:-}"
if [ -z "$updater_file" ] || [ ! -f "$updater_file.sig" ]; then
  echo "::error::Missing signed updater artifact or signature in $OUT_DIR for $OS_KEY"
  exit 1
fi

# Give all updater downloads a stable AeroBlock filename. The updater signature
# must remain paired with these exact bytes.
unique="AeroBlock_${VERSION}_${OS_KEY}_${ARCH}.${ext}"
cp "$updater_file" "$OUT_DIR/$unique"
cp "$updater_file.sig" "$OUT_DIR/$unique.sig"

release_assets=("$OUT_DIR/$unique" "$OUT_DIR/$unique.sig")

# macOS users install from a DMG; the .app.tar.gz above is only for in-app updates.
if [ "$OS_KEY" = darwin ]; then
  dmg_matches=("$OUT_DIR"/*.dmg)
  dmg_file="${dmg_matches[0]:-}"
  if [ -z "$dmg_file" ]; then
    echo "::error::No macOS DMG found in $OUT_DIR"
    exit 1
  fi
  dmg_unique="AeroBlock_${VERSION}_${OS_KEY}_${ARCH}.dmg"
  cp "$dmg_file" "$OUT_DIR/$dmg_unique"
  release_assets+=("$OUT_DIR/$dmg_unique")
fi

# Publish only end-user installers and the updater files required by the app.
# Do not attach raw CLI binaries, DEB/RPM alternatives, or duplicate packager names.
gh release upload "$TAG" "${release_assets[@]}" --clobber --repo "$GITHUB_REPOSITORY"

mkdir -p fragments
case "$OS_KEY" in
  darwin) KEYS="darwin-${ARCH} macos-${ARCH}" ;;
  *)      KEYS="${OS_KEY}-${ARCH}" ;;
esac

SIG="$(cat "$updater_file.sig")" \
URL="https://github.com/${GITHUB_REPOSITORY}/releases/download/${TAG}/${unique}" \
FMT="$fmt" \
KEYS="$KEYS" \
FRAG_NAME="${OS_KEY}-${ARCH}" \
python3 - <<'PY'
import json, os
entry = {
    "signature": os.environ["SIG"],
    "url": os.environ["URL"],
    "format": os.environ["FMT"],
}
fragment = {key: entry for key in os.environ["KEYS"].split()}
with open(f"fragments/{os.environ['FRAG_NAME']}.json", "w") as f:
    json.dump(fragment, f)
PY
