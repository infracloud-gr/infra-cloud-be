#!/bin/bash
set -e

# =====================================================
# Helper functions
# =====================================================

progress() {
    echo "PROGRESS:$1:$2"
}

fail() {
    echo "STATUS:FAILED:$1"
    exit 1
}

success() {
    echo "STATUS:SUCCESS:$1"
}

cleanup() {
    if [[ -n "$WORK_DIR" && -d "$WORK_DIR" ]]; then
        rm -rf "$WORK_DIR"
    fi
    # Remove temporary domain XML if it exists
    if [[ -n "$DOMAIN_XML" && -f "$DOMAIN_XML" ]]; then
        rm -f "$DOMAIN_XML"
    fi
}

# Generate <host> XML entries from a comma-separated "host:port,host:port" string
generate_rbd_hosts_xml() {
    local monitors="$1"
    IFS=',' read -ra MON_LIST <<< "$monitors"
    for mon in "${MON_LIST[@]}"; do
        local host="${mon%%:*}"
        local port="${mon##*:}"
        printf "        <host name='%s' port='%s'/>\n" "$host" "$port"
    done
}

trap cleanup EXIT
trap 'fail "Unexpected error during VM creation"' ERR

# ── Argument guard ────────────────────────────────────────────────────────────
if [[ $# -lt 18 ]]; then
    echo "ERROR: Expected 18 arguments, got $#" >&2
    echo "Usage: $0 VM_ID VM_NAME ROOT_PASS RAM VCPUS BASE_IMAGE MAC IP GATEWAY DNS VLAN LIBVIRT_NET DISK OS_VARIANT CIDR TEMPLATE SSH_KEY CEPH_MONITORS" >&2
    exit 1
fi

# =====================================================
# Configurable Variables
# =====================================================

VM_ID=$1
VM_NAME=$2
ROOT_PASS=$3
VM_RAM=$4          # MB
VM_VCPUS=$5
BASE_IMAGE=$6      # kept for arg-order compatibility, not used directly
VM_MAC=$7
VM_IP=$8
VM_GATEWAY=${9}
VM_DNS=${10}
VM_LIBVIRT_NETWORK=${11}
VM_DISK_SIZE=${12}
OS_VARIANT=${13}
CIDR=${14}
VM_TEMPLATE=${15}
SSH_PUBLIC_KEY=${16}   # accepted but cloud-init section below uses it optionally
CEPH_MONITORS=${17}    # e.g. "103.82.20.29:6789" or "host1:6789,host2:6789"

# Libvirt Ceph secret UUID — must match the secret registered on this host
# (see setup-libvirt-ceph-secret.yml Ansible playbook)
CEPH_SECRET_UUID="022a5761-0954-4cef-b283-7bc194865dad"
CEPH_POOL="vm-pool"
CEPH_AUTH_USER="libvirt"

SEED_ISO="/var/lib/libvirt/images/${VM_ID}-seed.iso"
DOMAIN_XML="/tmp/vm-${VM_ID}.xml"

progress 5 "Initializing VM creation"
## reset
if virsh dominfo "${VM_ID}" > /dev/null 2>&1; then
    virsh destroy "${VM_ID}" > /dev/null 2>&1 || true
    virsh undefine "${VM_ID}" > /dev/null 2>&1
fi


# =====================================================
# Create RBD disk image (clone template, no rbd map)
# =====================================================

progress 10 "Creating RBD disk image from template"

# If template has no '@snapshot' part, default to @golden
# (rbd clone requires pool/image@snapshot — bare image names are rejected)
if [[ "$VM_TEMPLATE" != *@* ]]; then
    VM_TEMPLATE="${VM_TEMPLATE}@golden"
fi

VM="${CEPH_POOL}/${VM_ID}"
TEMPLATE="${CEPH_POOL}/${VM_TEMPLATE}"

if ! rbd info "$VM" >/dev/null 2>&1; then
    echo "Cloning template: ${TEMPLATE} → ${VM}"
    rbd clone "$TEMPLATE" "$VM"
    rbd resize "$VM" --size "${VM_DISK_SIZE}G"
else
    echo "Disk $VM already exists, skipping clone (Evacuation/Rebuild mode)"
fi

echo "RBD image created: ${VM} (${VM_DISK_SIZE}G) — no kernel mapping needed"


progress 30 "Disk image ready"

# =====================================================
# Create cloud-init config
# =====================================================

WORK_DIR=$(mktemp -d)
cd "$WORK_DIR"

cat > user-data <<EOF
#cloud-config

hostname: ${VM_NAME}

# 1. Tell cloud-init NOT to lock the root account
disable_root: false

users:
  - name: root
    shell: /bin/bash
    lock_passwd: false

chpasswd:
  list: |
    root:${ROOT_PASS}
  expire: false

# 2. Allow password authentication globally
ssh_pwauth: true

package_update: true

packages:
  - qemu-guest-agent

runcmd:
  # Force generation of missing SSH host keys
  - ssh-keygen -A

  # 3. Modify SSH config to explicitly allow root login with a password
  - sed -i 's/^#\?PermitRootLogin.*/PermitRootLogin yes/' /etc/ssh/sshd_config
  - sed -i 's/^#\?PasswordAuthentication.*/PasswordAuthentication yes/' /etc/ssh/sshd_config
  - sed -i 's/^#\?KbdInteractiveAuthentication.*/KbdInteractiveAuthentication no/' /etc/ssh/sshd_config
  - sed -i 's/^#\?UsePAM.*/UsePAM yes/' /etc/ssh/sshd_config

  # Start your QEMU guest agent
  - systemctl enable qemu-guest-agent
  - systemctl start qemu-guest-agent

  # Restart the SSH service so it picks up the new keys and root login rules
  - systemctl restart ssh
EOF

cat > meta-data <<EOF
instance-id: ${VM_ID}
local-hostname: ${VM_NAME}
EOF

cat > network-config <<EOF
version: 1
config:
  - type: physical
    name: ens2
    mac_address: '${VM_MAC}'
    subnets:
      - type: static
        address: ${VM_IP}/${CIDR#*/}
        gateway: ${VM_GATEWAY}
        dns_nameservers:
          - ${VM_DNS}
EOF

cloud-localds \
    --network-config=network-config \
    seed.iso \
    user-data \
    meta-data

sudo mv seed.iso "$SEED_ISO"

progress 60 "Cloud-init ISO ready"

# =====================================================
# Generate domain XML and define VM via virsh
# =====================================================

progress 70 "Generating libvirt domain XML"

# Build RBD host XML entries from CEPH_MONITORS
RBD_HOSTS_XML=$(generate_rbd_hosts_xml "$CEPH_MONITORS")

# Detect QEMU emulator path
QEMU_EMULATOR=$(command -v qemu-system-x86_64 2>/dev/null || echo /usr/bin/qemu-system-x86_64)

# Generate a unique domain UUID
DOMAIN_UUID=$(uuidgen)

cat > "$DOMAIN_XML" <<EOF
<domain type='kvm'>
  <name>${VM_ID}</name>
  <uuid>${DOMAIN_UUID}</uuid>
  <memory unit='MiB'>${VM_RAM}</memory>
  <currentMemory unit='MiB'>${VM_RAM}</currentMemory>
  <vcpu placement='static'>${VM_VCPUS}</vcpu>
  <os>
    <type arch='x86_64' machine='q35'>hvm</type>
    <!-- Boot order is controlled per-device via <boot order='N'/> inside each disk -->
  </os>
  <features>
    <acpi/>
    <apic/>
  </features>
  <cpu mode='host-passthrough' check='none' migratable='on'/>
  <clock offset='utc'>
    <timer name='rtc' tickpolicy='catchup'/>
    <timer name='pit' tickpolicy='delay'/>
    <timer name='hpet' present='no'/>
  </clock>
  <on_poweroff>destroy</on_poweroff>
  <on_reboot>restart</on_reboot>
  <on_crash>destroy</on_crash>
  <devices>
    <emulator>${QEMU_EMULATOR}</emulator>

    <!-- Primary disk: native Ceph RBD — survives host reboots, no rbd map needed -->
    <disk type='network' device='disk'>
      <driver name='qemu' type='raw' cache='writeback' discard='unmap'/>
      <source protocol='rbd' name='${CEPH_POOL}/${VM_ID}'>
${RBD_HOSTS_XML}      </source>
      <auth username='${CEPH_AUTH_USER}'>
        <secret type='ceph' uuid='${CEPH_SECRET_UUID}'/>
      </auth>
      <target dev='vda' bus='virtio'/>
      <boot order='1'/>
    </disk>

    <!-- Cloud-init seed ISO -->
    <disk type='file' device='cdrom'>
      <driver name='qemu' type='raw'/>
      <source file='${SEED_ISO}'/>
      <target dev='sda' bus='sata'/>
      <readonly/>
      <boot order='2'/>
    </disk>

    <!-- Network interface via OVS-backed libvirt network -->
    <interface type='network'>
      <mac address='${VM_MAC}'/>
      <source network='${VM_LIBVIRT_NETWORK}'/>
      <model type='virtio'/>
    </interface>

    <!-- Serial / console -->
    <serial type='pty'>
      <target port='0'/>
    </serial>
    <console type='pty'>
      <target type='serial' port='0'/>
    </console>

    <!-- QEMU guest agent channel -->
    <channel type='unix'>
      <target type='virtio' name='org.qemu.guest_agent.0'/>
    </channel>

    <!-- VNC graphics (auto-assigned port, localhost only) -->
    <graphics type='vnc' port='-1' autoport='yes' listen='127.0.0.1'>
      <listen type='address' address='127.0.0.1'/>
    </graphics>
    <video>
      <model type='virtio'/>
    </video>

    <memballoon model='virtio'/>
  </devices>
</domain>
EOF

echo "Domain XML written to: ${DOMAIN_XML}"

progress 80 "Defining VM in libvirt"

sudo virsh define "$DOMAIN_XML"
sudo virsh start "$VM_ID"

# =====================================================
# Configure VLAN tag on OVS port
# =====================================================

# Wait briefly for the interface to appear in OVS after start
sleep 3

OVS_PORT_NAME=$(sudo virsh domiflist "$VM_ID" | awk -v mac="$VM_MAC" '$5==mac {print $1}')


# =====================================================
# Wait for guest to initialize
# =====================================================



progress 100 "VM fully initialized"

success "VM created successfully"