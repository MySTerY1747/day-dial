#!/usr/bin/env bash
set -euo pipefail

# Run from the repository root after :composeApp:createDistributable on Linux x86-64.
build_dir=composeApp/build/compose/binaries/main/app
shopt -s nullglob
launchers=("$build_dir"/*/bin/*)
if [[ ${#launchers[@]} -ne 1 || ! -x "${launchers[0]}" ]]; then
    echo "Expected one executable launcher in $build_dir. Run :composeApp:createDistributable first." >&2
    exit 1
fi

work_dir=$(mktemp -d)
trap 'rm -rf "$work_dir"' EXIT
app_dir="$work_dir/DayDial.AppDir"
mkdir "$app_dir"
cp -R "$(dirname "$(dirname "${launchers[0]}")")" "$app_dir/app"
ln -s "app/bin/${launchers[0]##*/}" "$app_dir/AppRun"
cp composeApp/icons/quiet.png "$app_dir/day-dial.png"
cat > "$app_dir/day-dial.desktop" <<'DESKTOP'
[Desktop Entry]
Type=Application
Name=Day Dial
Comment=A focus timer and private journal
Exec=AppRun
Icon=day-dial
Categories=Utility;
Terminal=false
DESKTOP

tool="$work_dir/appimagetool.AppImage"
curl --fail --location --silent --show-error --retry 3 \
    https://github.com/AppImage/appimagetool/releases/download/1.9.1/appimagetool-x86_64.AppImage \
    --output "$tool"
printf '%s  %s\n' ed4ce84f0d9caff66f50bcca6ff6f35aae54ce8135408b3fa33abfc3cb384eb0 "$tool" | sha256sum --check
chmod +x "$tool"
ARCH=x86_64 APPIMAGE_EXTRACT_AND_RUN=1 "$tool" "$app_dir" Day-Dial-x86_64.AppImage
