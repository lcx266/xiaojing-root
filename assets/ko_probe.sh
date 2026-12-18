#!/system/bin/sh
# Locate the installed manager's ksud, stage it as $D/work/ksud, and extract
# the manager's own KSU LKM.  This is the device-side replacement for the
# missing ko_probe.sh described in docs/zh/03-vivo-adaptation.md §3.7.
#
# Usage: ko_probe.sh [manager_package] [out_dir]
# Outputs KEY=VALUE lines; the host caller consumes the values.
set -u

D=${D:-/data/local/tmp/iq15/99490}
CHAIN_ENV=${CHAIN_ENV:-$D/work/chain.env}
[ -f "$CHAIN_ENV" ] && . "$CHAIN_ENV"
MANAGER=${1:-${MANAGER_PACKAGE:-me.weishu.kernelsu}}
OUT_DIR=${2:-$D/work}
KMI=${KMI:-android15-6.6}

die() { echo "ko_probe: $*" >&2; exit 2; }
command -v pm >/dev/null 2>&1 || die "pm not found"
mkdir -p "$OUT_DIR" || die "cannot create $OUT_DIR"

apk=$(pm path "$MANAGER" 2>/dev/null | sed -n 's/^package://p' | head -1)
[ -n "$apk" ] && [ -f "$apk" ] || die "manager '$MANAGER' APK not found"
echo "APK=$apk"

apkdir=$(dirname "$apk")
candidate=
for dir in "$apkdir/lib/arm64" "$apkdir/lib/arm64-v8a"; do
    [ -d "$dir" ] || continue
    for f in "$dir"/*.so; do
        [ -f "$f" ] || continue
        if grep -a -q 'ksud::' "$f" 2>/dev/null; then
            candidate=$f
            break
        fi
    done
    [ -n "$candidate" ] && break
done

tmp_zip="${OUT_DIR}/.ksud_from_apk.$$"
trap 'rm -f "$tmp_zip"' EXIT HUP INT TERM
if [ -z "$candidate" ]; then
    command -v unzip >/dev/null 2>&1 || die "no extractable libs and no unzip"
    # The manager may ship compressed libs; identify the ksud by content.
    entries=$(unzip -l "$apk" 2>/dev/null | awk '{print $NF}' \
              | grep -E '^lib/arm64(-v8a)?/.*\.so$' | sort -u)
    for e in $entries; do
        if unzip -p "$apk" "$e" 2>/dev/null | grep -a -q 'ksud::'; then
            unzip -p "$apk" "$e" > "$tmp_zip" 2>/dev/null || continue
            [ -s "$tmp_zip" ] && candidate=$tmp_zip && break
        fi
    done
fi
[ -n "$candidate" ] || die "no ksud-like .so found in $apk"

ksud_out="${OUT_DIR}/ksud"
if [ "$candidate" != "$ksud_out" ]; then
    cp "$candidate" "${ksud_out}.tmp" || die "cannot copy ksud"
    chmod 755 "${ksud_out}.tmp" || die "chmod ksud"
    mv -f "${ksud_out}.tmp" "$ksud_out" || die "cannot install ksud"
else
    chmod 755 "$ksud_out" || die "chmod ksud"
fi
grep -a -q 'ksud::' "$ksud_out" 2>/dev/null || die "staged ksud lacks ksud::"

names=$(grep -a -o 'android[0-9]*-[0-9.]*_kernelsu\.ko' "$ksud_out" 2>/dev/null | sort -u)
[ -n "$names" ] || die "manager ksud contains no KSU LKM name"
ko_name=$(printf '%s\n' "$names" | grep -F "$KMI" | head -1)
if [ -z "$ko_name" ]; then
    n=$(printf '%s\n' "$names" | grep -c .)
    [ "$n" -eq 1 ] && ko_name=$(printf '%s\n' "$names" | head -1)
fi
[ -n "$ko_name" ] || {
    echo "ko_probe: LKM names: $names (expected KMI $KMI)" >&2
    exit 2
}

ko_out="${OUT_DIR}/ko_src.ko"
"$ksud_out" debug extract-binary "$ko_name" "$ko_out" \
    > "${OUT_DIR}/ko_probe.log" 2>&1
rc=$?
[ "$rc" -eq 0 ] || { cat "${OUT_DIR}/ko_probe.log" >&2; die "extract-binary rc=$rc"; }
[ -f "$ko_out" ] || die "extracted KO missing"
ks=$(wc -c < "$ko_out" | tr -d ' ')
[ "$ks" -gt 100000 ] || die "extracted KO too small: $ks"

echo "KSUD=$ksud_out"
echo "KO=$ko_out"
echo "KO_NAME=$ko_name"
echo "KO_SIZE=$ks"
exit 0
