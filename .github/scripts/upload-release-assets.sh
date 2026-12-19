#!/usr/bin/env bash
set -euo pipefail
shopt -s nullglob
: "${OUT_DIR:?}" "${OS_KEY:?}" "${ARCH:?}" "${VERSION:?}" "${TAG:?}" "${GITHUB_REPOSITORY:?}"
mkdir -p fragments
# Unsigned installers are distributed manually; do not advertise them as
# authenticated auto-update payloads. Signed updater metadata can be restored
# when the signing keys and services are configured.
upload=()
case "$OS_KEY" in
  linux)
    for format in AppImage deb rpm; do
      matches=("$OUT_DIR"/*."$format")
      [ "${#matches[@]}" -gt 0 ] || { echo "::error::Missing Linux $format in $OUT_DIR"; exit 1; }
      dest="$OUT_DIR/AeroBlock_${VERSION}_linux_${ARCH}.$format"
      [ "${matches[0]}" = "$dest" ] || cp "${matches[0]}" "$dest"
      upload+=("$dest")
    done
    ;;
  windows)
    matches=("$OUT_DIR"/*-setup.exe)
    [ "${#matches[@]}" -gt 0 ] || { echo "::error::Missing Windows setup.exe in $OUT_DIR"; exit 1; }
    dest="$OUT_DIR/AeroBlock_${VERSION}_windows_${ARCH}.exe"
    cp "${matches[0]}" "$dest"
    upload+=("$dest")
    ;;
  darwin)
    matches=("$OUT_DIR"/*.dmg)
    [ "${#matches[@]}" -gt 0 ] || { echo "::error::Missing macOS DMG in $OUT_DIR"; exit 1; }
    dest="$OUT_DIR/AeroBlock_${VERSION}_darwin_${ARCH}.dmg"
    cp "${matches[0]}" "$dest"
    upload+=("$dest")
    ;;
  *) echo "::error::Unsupported platform $OS_KEY"; exit 1 ;;
esac
gh release upload "$TAG" "${upload[@]}" --clobber --repo "$GITHUB_REPOSITORY"
# No signed updater payload is available for unsigned releases.
printf '{}\n' > "fragments/${OS_KEY}-${ARCH}.json"
