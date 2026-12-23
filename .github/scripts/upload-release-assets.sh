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
release_id="$(gh api --paginate "repos/$GITHUB_REPOSITORY/releases?per_page=100" --jq ".[] | select(.tag_name == \"$TAG\") | .id" | head -n1)"
[ -n "$release_id" ] || { echo "::error::Release $TAG not found"; exit 1; }
for file in "${upload[@]}"; do
  name="$(basename "$file")"
  asset_id="$(gh api "repos/$GITHUB_REPOSITORY/releases/$release_id/assets" --jq ".[] | select(.name == \"$name\") | .id")"
  if [ -n "$asset_id" ]; then gh api --method DELETE "repos/$GITHUB_REPOSITORY/releases/assets/$asset_id"; fi
  gh api --method POST "https://uploads.github.com/repos/$GITHUB_REPOSITORY/releases/$release_id/assets?name=$name" -H "Content-Type: application/octet-stream" --input "$file" >/dev/null
done
# No signed updater payload is available for unsigned releases.
printf '{}\n' > "fragments/${OS_KEY}-${ARCH}.json"
