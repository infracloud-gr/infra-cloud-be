#!/bin/bash
# attach-disk.sh
# Attaches a Ceph RBD image to a running VM using native QEMU RBD protocol.
# No rbd map / kernel block device is used — the attachment survives host reboots.
#
# Usage: attach-disk.sh <vm-id> <pool/image>
# Example: attach-disk.sh my-vm volume-pool/my-volume

set -euo pipefail

if [[ $# -ne 2 ]]; then
    echo "Usage: $0 <vm> <pool/image>"
    exit 1
fi

VM="$1"
RBD_IMAGE="$2"          # e.g. volume-pool/my-volume

POOL="${RBD_IMAGE%%/*}"
IMAGE="${RBD_IMAGE##*/}"

# Libvirt Ceph secret UUID — must match the registered secret on this host
CEPH_SECRET_UUID="022a5761-0954-4cef-b283-7bc194865dad"
CEPH_AUTH_USER="libvirt"

# ── Read Ceph monitors from /etc/ceph/ceph.conf ───────────────────────────────
# Supports plain "host:port" and new bracket notation "[v2:h:3300,v1:h:6789]"
CEPH_MONITORS=$(python3 - <<'PYEOF' 2>/dev/null
import configparser, re

cfg = configparser.ConfigParser()
cfg.read('/etc/ceph/ceph.conf')
mon = cfg.get('global', 'mon_host', fallback='').strip()

# Extract bare IPv4 addresses with optional port
hosts = re.findall(r'(\d{1,3}(?:\.\d{1,3}){3})(?::(\d+))?', mon)
result = ','.join(h + ':' + (p if p else '6789') for h, p in hosts)
print(result)
PYEOF
) || true

if [[ -z "$CEPH_MONITORS" ]]; then
    # Fallback: extract first IP:port from mon_host line using grep/sed
    CEPH_MONITORS=$(grep -i 'mon_host' /etc/ceph/ceph.conf \
        | grep -oE '[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+(:[0-9]+)?' \
        | paste -sd ',' -)
fi

if [[ -z "$CEPH_MONITORS" ]]; then
    echo "ERROR: Could not determine Ceph monitors from /etc/ceph/ceph.conf" >&2
    exit 1
fi

echo "Using Ceph monitors: $CEPH_MONITORS"

# ── Find next available VirtIO disk target (vdb, vdc, …) ─────────────────────
# virsh domblklist shows "Target  Source" — the Target column (e.g. vda, vdb)
# is what we need to exclude. Works for both file and network disk types.
USED_TARGETS=$(virsh domblklist "$VM" --details | awk 'NR>2 && $3 != "" { print $3 }' | sort)

echo "Currently used disk targets in VM ${VM}:"
echo "${USED_TARGETS:-  (none)}"

TARGET=$(
    comm -23 \
        <(printf "vd%s\n" {a..z} | sort) \
        <(echo "$USED_TARGETS") |
        head -n1
)

if [[ -z "$TARGET" ]]; then
    echo "ERROR: No available VirtIO disk name found (vda-vdz all in use)." >&2
    exit 1
fi

echo "Selected target device: ${TARGET}"

# ── Build <host> XML entries from CEPH_MONITORS ───────────────────────────────
HOSTS_XML=""
IFS=',' read -ra MON_LIST <<< "$CEPH_MONITORS"
for mon in "${MON_LIST[@]}"; do
    host="${mon%%:*}"
    port="${mon##*:}"
    HOSTS_XML+="    <host name='${host}' port='${port}'/>"$'\n'
done

# ── Build device XML fragment ─────────────────────────────────────────────────
DEVICE_XML=$(mktemp /tmp/attach-disk-XXXXXX.xml)

cat > "$DEVICE_XML" <<EOF
<disk type='network' device='disk'>
  <driver name='qemu' type='raw' cache='writeback' discard='unmap'/>
  <source protocol='rbd' name='${POOL}/${IMAGE}'>
${HOSTS_XML}  </source>
  <auth username='${CEPH_AUTH_USER}'>
    <secret type='ceph' uuid='${CEPH_SECRET_UUID}'/>
  </auth>
  <target dev='${TARGET}' bus='virtio'/>
</disk>
EOF

echo ""
echo "Device XML to attach:"
cat "$DEVICE_XML"
echo ""

# ── Attach to VM (hotplug now + persist across reboots) ───────────────────────
echo "Attaching ${RBD_IMAGE} as /dev/${TARGET} to VM ${VM}..."
virsh attach-device "$VM" "$DEVICE_XML" --persistent

rm -f "$DEVICE_XML"

echo ""
echo "Successfully attached ${RBD_IMAGE} as /dev/${TARGET} to VM ${VM}"
echo ""
echo "If /dev/${TARGET} is not immediately visible inside the VM, run:"
echo "  echo 1 > /sys/bus/pci/rescan   (inside the VM)"
echo "  OR use: lsblk  (to verify)"