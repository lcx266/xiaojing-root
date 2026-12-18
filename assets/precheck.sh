#!/system/bin/sh
# Read-only precheck.  Prints KEY=VALUE lines and does not modify the device.
# The host caller is responsible for cleaning stale files only when safe.
set -u

D=${D:-/data/local/tmp/iq15/99490}
PROFILE=${PROFILE:-$D/work/p99490.txt}
CHAIN_ENV=${CHAIN_ENV:-$D/work/chain.env}
BOOT_MARKER=${BOOT_MARKER:-/data/local/tmp/p99490.boot}
POISON_MARKER=${POISON_MARKER:-/data/local/tmp/p99490.poison}

[ -f "$CHAIN_ENV" ] && . "$CHAIN_ENV"
MANAGER=${MANAGER_PACKAGE:-me.weishu.kernelsu}

uid=$(id -u 2>/dev/null)
ctx=$(cat /proc/self/attr/current 2>/dev/null)
rel=$(uname -r 2>/dev/null)
enf=$(getenforce 2>/dev/null)
md=$(cat /proc/sys/kernel/modules_disabled 2>/dev/null)
pov=$(cat /proc/sys/kernel/panic_on_warn 2>/dev/null)
bid=$(cat /proc/sys/kernel/random/boot_id 2>/dev/null)
mk=$(cat "$BOOT_MARKER" 2>/dev/null)
psn=$(cat "$POISON_MARKER" 2>/dev/null)
pr=$(sed -n 's/^release=//p' "$PROFILE" 2>/dev/null | head -1)
uhid=no
[ -e /dev/uhid ] && uhid=yes
[ -w /dev/uhid ] 2>/dev/null && uhid=writable
mods=$(grep -c '^kernelsu ' /proc/modules 2>/dev/null)
[ -n "$mods" ] || mods=0
mp=$(pm path "$MANAGER" 2>/dev/null | head -1)
manager=no
[ -n "$mp" ] && manager=yes

state=eligible
if [ "$mods" -gt 0 ]; then
    state=loaded
else
    if [ "$mk" = "$bid" ] && [ -n "$bid" ]; then
        state=blocked_marker
    fi
    if [ "$psn" = "$bid" ] && [ -n "$bid" ]; then
        state=blocked_poison
    fi
fi
mkdisp=${mk:-none}; [ -n "$mk" ] && [ "$mk" != "$bid" ] && mkdisp="stale($mk)"
psndisp=${psn:-none}; [ -n "$psn" ] && [ "$psn" != "$bid" ] && psndisp="stale($psn)"

echo "uid=$uid"
echo "context=$ctx"
echo "release=$rel"
echo "profile_release=$pr"
echo "selinux=${enf:-unknown}"
echo "modules_disabled=${md:-unknown}"
echo "panic_on_warn=${pov:-unknown}"
echo "uhid=$uhid"
echo "kernelsu_mods=$mods"
echo "boot_id=$bid"
echo "boot_marker=$mkdisp"
echo "poison=$psndisp"
echo "manager=$MANAGER"
echo "manager_installed=$manager"
echo "state=$state"
