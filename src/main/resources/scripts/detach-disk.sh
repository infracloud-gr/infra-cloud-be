#!/bin/bash
# detach-disk.sh
# Detaches a Ceph RBD volume from a running VM (native RBD — no rbd unmap needed).
#
# Usage: detach-disk.sh <vm-id> <pool/image>
# Example: detach-disk.sh my-vm volume-pool/my-volume

set -euo pipefail

if [[ $# -ne 2 ]]; then
    echo "Usage: $0 <vm> <pool/image>"
    exit 1
fi

VM="$1"
RBD_IMAGE="$2"    # e.g. volume-pool/my-volume

POOL="${RBD_IMAGE%%/*}"
IMAGE="${RBD_IMAGE##*/}"

# Libvirt Ceph secret UUID
CEPH_SECRET_UUID="022a5761-0954-4cef-b283-7bc194865dad"
CEPH_AUTH_USER="libvirt"

# ── Find the target device name for this RBD image ────────────────────────────
# virsh domblklist --details prints:
#   Type     Device  Target  Source
#   network  disk    vdb     rbd:volume-pool/982afb51-...
#   file     cdrom   sda     /var/lib/libvirt/images/seed.iso
#
# For network disks, Source = "rbd:<pool>/<image>" or just "<pool>/<image>"
# We search for the IMAGE name in the Source column.

echo "Looking for disk '${RBD_IMAGE}' in VM '${VM}'..."

TARGET=$(virsh domblklist "$VM" --details | awk -v img="$IMAGE" -v pool="$POOL" '
    NR > 2 {
        # $1=Type $2=Device $3=Target $4=Source
        src = $4
        # strip leading "rbd:" prefix if present
        sub(/^rbd:/, "", src)
        # match pool/image exactly
        if (src == pool "/" img) {
            print $3
            exit
        }
    }
')

if [[ -z "$TARGET" ]]; then
    echo "ERROR: Disk '${RBD_IMAGE}' not found in VM '${VM}'." >&2
    echo "" >&2
    echo "Current disks in VM ${VM}:" >&2
    virsh domblklist "$VM" --details >&2
    exit 1
fi

echo "Found disk '${RBD_IMAGE}' at target device: ${TARGET}"

# ── Read Ceph monitors from /etc/ceph/ceph.conf ───────────────────────────────
CEPH_MONITORS=$(python3 - <<'PYEOF' 2>/dev/null
import configparser, re
cfg = configparser.ConfigParser()
cfg.read('/etc/ceph/ceph.conf')
mon = cfg.get('global', 'mon_host', fallback='').strip()
hosts = re.findall(r'(\d{1,3}(?:\.\d{1,3}){3})(?::(\d+))?', mon)
print(','.join(h + ':' + (p if p else '6789') for h, p in hosts))
PYEOF
) || true

if [[ -z "$CEPH_MONITORS" ]]; then
    CEPH_MONITORS=$(grep -i 'mon_host' /etc/ceph/ceph.conf \
        | grep -oE '[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+(:[0-9]+)?' \
        | paste -sd ',' -)
fi

# ── Build <host> XML entries ───────────────────────────────────────────────────
HOSTS_XML=""
IFS=',' read -ra MON_LIST <<< "$CEPH_MONITORS"
for mon in "${MON_LIST[@]}"; do
    host="${mon%%:*}"
    port="${mon##*:}"
    HOSTS_XML+="    <host name='${host}' port='${port}'/>"$'\n'
done

# ── Build device XML for detach (must match the attached device exactly) ───────
DEVICE_XML=$(mktemp /tmp/detach-disk-XXXXXX.xml)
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
echo "Detaching with XML:"
cat "$DEVICE_XML"
echo ""

# ── Detach from running VM (--current) and remove from persistent config ───────
virsh detach-device "$VM" "$DEVICE_XML" --persistent

rm -f "$DEVICE_XML"

echo ""
echo "Successfully detached ${RBD_IMAGE} (${TARGET}) from VM ${VM}"