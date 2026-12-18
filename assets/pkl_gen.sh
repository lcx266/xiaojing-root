#!/system/bin/sh
# Build the KernelSU packages.list table (64-byte fixed records) and install it
# at the short path compiled into ko_bound.ko.
#
# Usage (six args, matching docs/zh/08-implementation.md):
#   pkl_gen.sh <pkl_true> <pkl_short> <your_app|-> <app_uid|-> <manager> <ko_bound>
#
# Optional environment:
#   PKL_PACKAGES_FILE=<file>   read "pm list packages -U" output from a file
#                              instead of invoking pm (used by offline tests)
#   PKL_ALLOW_ENFORCING=1      do not require SELinux Permissive (standalone use)
#
# Exit codes: 2 usage, 3 missing input, 4 SELinux/permission, 5 parse/render,
#             6 assertion failure.
set -u

if [ "$#" -ne 6 ]; then
    echo "usage: $0 <pkl_true> <pkl_short> <your_app|-> <app_uid|-> <manager> <ko_bound>" >&2
    exit 2
fi

pkl_true=$1
pkl_short=$2
app_pkg=$3
app_uid=$4
manager=$5
ko=$6

if [ -z "$pkl_true" ] || [ -z "$pkl_short" ] || [ -z "$manager" ] || [ -z "$ko" ]; then
    echo "pkl: empty required argument" >&2
    exit 2
fi
outdir=$(dirname "$pkl_true")
shortdir=$(dirname "$pkl_short")
[ -d "$outdir" ] || { echo "pkl: directory missing: $outdir" >&2; exit 3; }
[ -d "$shortdir" ] || { echo "pkl: directory missing: $shortdir" >&2; exit 3; }
[ -f "$ko" ] || { echo "pkl: ko_bound missing: $ko" >&2; exit 3; }

ko_size=$(wc -c < "$ko" 2>/dev/null | tr -d ' ')
[ -n "$ko_size" ] || { echo "pkl: cannot stat ko_bound" >&2; exit 3; }
[ "$ko_size" -gt 100000 ] || {
    echo "pkl: ko_bound suspiciously small: $ko_size" >&2
    exit 6
}

if [ "${PKL_ALLOW_ENFORCING:-0}" != "1" ]; then
    enf=$(getenforce 2>/dev/null)
    case "$enf" in
        Permissive) : ;;
        *)
            echo "pkl: SELinux is '${enf:-unknown}', expected Permissive after race A" >&2
            echo "pkl: set PKL_ALLOW_ENFORCING=1 only for standalone table generation" >&2
            exit 4
            ;;
    esac
fi

tmp_list="${pkl_true}.list.$$"
tmp_out="${pkl_true}.tmp.$$"
trap 'rm -f "$tmp_list" "$tmp_out"' EXIT HUP INT TERM

if [ -n "${PKL_PACKAGES_FILE:-}" ]; then
    [ -f "$PKL_PACKAGES_FILE" ] || { echo "pkl: PKL_PACKAGES_FILE missing" >&2; exit 3; }
    tr -d '\r' < "$PKL_PACKAGES_FILE" \
      | sed -n 's/^package:\([^ ]*\) uid:\([0-9][0-9]*\).*/\1 \2/p' > "$tmp_list"
else
    pm list packages -U 2>/dev/null | tr -d '\r' \
      | sed -n 's/^package:\([^ ]*\) uid:\([0-9][0-9]*\).*/\1 \2/p' > "$tmp_list"
fi

if [ ! -s "$tmp_list" ]; then
    echo "pkl: no 'package:<name> uid:<digits>' entries (does this pm support -U?)" >&2
    exit 5
fi

count_pkg() {
    awk -v want="$1" '$1 == want { n++ } END { print n + 0 }' "$tmp_list"
}

mcount=$(count_pkg "$manager")
[ "$mcount" -eq 1 ] || {
    echo "pkl: manager '$manager' appears $mcount times (want 1)" >&2
    exit 5
}
manager_uid=$(awk -v want="$manager" '$1 == want { print $2; exit }' "$tmp_list")
case "$manager_uid" in
    ''|*[!0-9]*) echo "pkl: invalid manager uid '$manager_uid'" >&2; exit 5 ;;
esac

check_app=0
if [ -n "$app_pkg" ] && [ "$app_pkg" != "-" ]; then
    check_app=1
    acount=$(count_pkg "$app_pkg")
    [ "$acount" -eq 1 ] || {
        echo "pkl: app '$app_pkg' appears $acount times (want 1)" >&2
        exit 5
    }
    found_app_uid=$(awk -v want="$app_pkg" '$1 == want { print $2; exit }' "$tmp_list")
    if [ -n "$app_uid" ] && [ "$app_uid" != "-" ] && [ "$app_uid" != "$found_app_uid" ]; then
        echo "pkl: app uid mismatch: arg=$app_uid pm=$found_app_uid" >&2
        exit 5
    fi
    app_uid=$found_app_uid
else
    app_uid=""
fi

# Render.  A critical (manager/app) line must fit untruncated.  Other overlong
# lines are truncated to 63 characters, as in the reference chain.
render_rc=0
awk -v manager="$manager" -v app="$app_pkg" -v check_app="$check_app" '
{
    pkg = $1
    uid = $2
    if (pkg == "" || uid !~ /^[0-9]+$/) next
    line = pkg " " uid " 0 0 0 0 0"
    critical = (pkg == manager) || (check_app == 1 && pkg == app)
    if (critical && length(line) > 63) {
        print "pkl: critical line too long: " pkg > "/dev/stderr"
        exit 2
    }
    if (length(line) > 63) line = substr(line, 1, 63)
    printf "%-63s\n", line
}' "$tmp_list" > "$tmp_out" || render_rc=$?
[ "$render_rc" -eq 0 ] || exit 6

lines=$(awk 'END { print NR + 0 }' "$tmp_out")
bytes=$(wc -c < "$tmp_out" | tr -d ' ')
[ "$lines" -gt 0 ] || { echo "pkl: rendered zero lines" >&2; exit 6; }
[ "$bytes" -eq $((lines * 64)) ] || {
    echo "pkl: fixed-record assertion failed: lines=$lines bytes=$bytes" >&2
    exit 6
}
badlen=$(awk 'length($0) != 63 { n++ } END { print n + 0 }' "$tmp_out")
[ "$badlen" -eq 0 ] || { echo "pkl: $badlen lines are not 63 chars" >&2; exit 6; }

# Re-check the rendered critical lines, not just the input package list.
rmcount=$(awk -v want="$manager" '$1 == want { n++ } END { print n + 0 }' "$tmp_out")
[ "$rmcount" -eq 1 ] || { echo "pkl: rendered manager rows=$rmcount" >&2; exit 6; }
if [ "$check_app" -eq 1 ]; then
    racount=$(awk -v want="$app_pkg" '$1 == want { n++ } END { print n + 0 }' "$tmp_out")
    [ "$racount" -eq 1 ] || { echo "pkl: rendered app rows=$racount" >&2; exit 6; }
fi

# Install the real file and the short path used by the patched LKM.
chmod 0644 "$tmp_out" || exit 4
mv -f "$tmp_out" "$pkl_true" || { echo "pkl: cannot write $pkl_true" >&2; exit 4; }
cp "$pkl_true" "$pkl_short" || { echo "pkl: cannot write $pkl_short" >&2; exit 4; }
chmod 0644 "$pkl_short" || exit 4

if command -v md5sum >/dev/null 2>&1; then
    md5a=$(md5sum "$pkl_true" | awk '{print $1}')
    md5b=$(md5sum "$pkl_short" | awk '{print $1}')
    [ "$md5a" = "$md5b" ] || { echo "pkl: md5 mismatch $md5a != $md5b" >&2; exit 6; }
else
    cmp -s "$pkl_true" "$pkl_short" || { echo "pkl: short copy differs" >&2; exit 6; }
fi

echo "PKL_OK lines=$lines bytes=$bytes manager=$manager manager_uid=$manager_uid app=${app_pkg:--} app_uid=${app_uid:--}"
exit 0
