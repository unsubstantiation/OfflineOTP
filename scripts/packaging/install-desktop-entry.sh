#!/bin/sh
# Register the portable OfflineOTP app image for the current user's desktop.
# No root access is required; all installed files stay below XDG_DATA_HOME.
set -eu

app_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd -P)
launcher="$app_dir/bin/OfflineOTP"
icon="$app_dir/offlineotp.png"
desktop_name="OfflineOTP.desktop"
data_home=${XDG_DATA_HOME:-"$HOME/.local/share"}
applications_dir="$data_home/applications"
icon_dir="$data_home/icons/hicolor/256x256/apps"

if [ ! -x "$launcher" ]; then
    printf 'OfflineOTP launcher is missing or not executable: %s\n' "$launcher" >&2
    exit 1
fi
if [ ! -f "$icon" ]; then
    printf 'OfflineOTP icon is missing: %s\n' "$icon" >&2
    exit 1
fi
# A newline cannot be represented safely in these single-line desktop entries.
case "$app_dir$data_home" in
    *'
'*)
        printf 'OfflineOTP installation paths must not contain newlines.\n' >&2
        exit 1
        ;;
esac

# Exec values use desktop-entry quoting, not shell expansion. Quote the complete
# executable path and escape the characters that have special meaning there.
escape_exec() {
    # First apply the desktop string escapes and protect literal percent signs
    # from field-code expansion. Then apply Exec quoting; the second backslash
    # pass is intentional, so a literal backslash needs four in the final file.
    printf '%s' "$1" | sed \
        -e 's/%/%%/g' \
        -e 's/\\/\\\\/g' \
    | sed \
        -e 's/\\/\\\\/g' \
        -e 's/"/\\"/g' \
        -e 's/`/\\`/g' \
        -e 's/\$/\\$/g'
}
escaped_launcher=$(escape_exec "$launcher")
exec_value="\"$escaped_launcher\""
# Icon values are desktop-entry strings rather than command lines; escape their
# backslashes while leaving spaces and other ordinary path characters intact.
escaped_icon=$(printf '%s' "$icon" | sed -e 's/\\/\\\\/g')

write_entry() {
    destination=$1
    icon_value=$2
    {
        printf '%s\n' '[Desktop Entry]'
        printf '%s\n' 'Version=1.0'
        printf '%s\n' 'Type=Application'
        printf '%s\n' 'Name=OfflineOTP'
        printf '%s\n' 'Comment=Offline one-time password vault'
        printf 'Exec=%s\n' "$exec_value"
        printf 'Icon=%s\n' "$icon_value"
        printf '%s\n' 'Terminal=false'
        printf '%s\n' 'Categories=Utility;'
        printf '%s\n' 'Keywords=OTP;password;vault;'
        printf '%s\n' 'StartupNotify=true'
    } > "$destination"
    chmod 0644 "$destination"
}

mkdir -p "$applications_dir" "$icon_dir"
cp "$icon" "$icon_dir/offlineotp.png"
chmod 0644 "$icon_dir/offlineotp.png"

# Use an absolute icon path in both entries so file managers and menus do not
# depend on an icon-cache refresh. The hicolor copy above also serves consumers
# that look up offlineotp through the standard icon theme.
write_entry "$app_dir/$desktop_name" "$escaped_icon"
write_entry "$applications_dir/$desktop_name" "$escaped_icon"

printf 'OfflineOTP desktop entry installed for the current user.\n'
printf 'Folder launcher: %s\n' "$app_dir/$desktop_name"
printf 'Applications entry: %s\n' "$applications_dir/$desktop_name"
printf 'Icon theme entry: %s\n' "$icon_dir/offlineotp.png"
printf 'Re-run this installer after moving the OfflineOTP folder.\n'
