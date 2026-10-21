#!/bin/bash
set -e

# =====================================================
# Helper functions
# =====================================================

progress() { echo "PROGRESS:$1:$2"; }
fail()     { echo "STATUS:FAILED:$1"; exit 1; }
success()  { echo "STATUS:SUCCESS:$1"; }

cleanup() {
    [[ -n "$WORK_DIR" && -d "$WORK_DIR" ]] && rm -rf "$WORK_DIR"
    [[ -n "$DOMAIN_XML" && -f "$DOMAIN_XML" ]] && rm -f "$DOMAIN_XML"
}

cidr_to_netmask() {
    local cidr=$1 mask="" full_octets=$((cidr / 8)) partial_octet=$((cidr % 8))
    for i in {1..4}; do
        if (( i <= full_octets )); then mask+="255"
        elif (( partial_octet > 0 )); then mask+=$((256 - 2**(8-partial_octet))); partial_octet=0
        else mask+="0"; fi
        [[ $i -lt 4 ]] && mask+="."
    done
    echo "$mask"
}

# Generate <host> XML entries from "host:port,host:port"
generate_rbd_hosts_xml() {
    IFS=',' read -ra MON_LIST <<< "$1"
    for mon in "${MON_LIST[@]}"; do
        printf "        <host name='%s' port='%s'/>\n" "${mon%%:*}" "${mon##*:}"
    done
}

trap cleanup EXIT
trap 'fail "Unexpected error during VM creation"' ERR

# ── Argument guard ────────────────────────────────────────────────────────────
if [[ $# -lt 16 ]]; then
    echo "ERROR: Expected 16 arguments, got $#" >&2
    echo "Usage: $0 VM_ID VM_NAME ROOT_PASS RAM VCPUS MAC IP GATEWAY DNS LIBVIRT_NET DISK OS_VARIANT CIDR TEMPLATE SSH_KEY CEPH_MONITORS" >&2
    exit 1
fi

# =====================================================
# Configurable Variables  ($1–$18)
# =====================================================

VM_ID=$1;
VM_NAME=$2;
ROOT_PASS=$3;
VM_RAM=$4;
VM_VCPUS=$5
VM_MAC=$6;
VM_IP=$7;
VM_GATEWAY=${8};
VM_DNS=${9}
VM_LIBVIRT_NETWORK=${10};
VM_DISK_SIZE=${11}
OS_VARIANT=${12};
CIDR=${13};
VM_TEMPLATE=${14};
SSH_PUBLIC_KEY=${15}
CEPH_MONITORS=${16}   # e.g. "103.82.20.29:6789" or "h1:6789,h2:6789"

CEPH_SECRET_UUID="022a5761-0954-4cef-b283-7bc194865dad"
CEPH_POOL="vm-pool"
CEPH_AUTH_USER="libvirt"

SEED_ISO="/var/lib/libvirt/images/${VM_ID}-seed.iso"
DOMAIN_XML="/tmp/vm-${VM_ID}.xml"

progress 5 "Initializing VM creation"

# =====================================================
# Create RBD disk image (clone + resize, no rbd map)
# =====================================================
## reset
if virsh dominfo "${VM_ID}" > /dev/null 2>&1; then
    virsh destroy "${VM_ID}" > /dev/null 2>&1 || true
    virsh undefine "${VM_ID}" > /dev/null 2>&1
fi

progress 10 "Creating RBD disk image from template"

# If template has no '@snapshot' part, default to @golden
# (rbd clone requires pool/image@snapshot — bare image names are rejected)
if [[ "$VM_TEMPLATE" != *@* ]]; then
    VM_TEMPLATE="${VM_TEMPLATE}@golden"
fi

if ! rbd info "${CEPH_POOL}/${VM_ID}" >/dev/null 2>&1; then
    echo "Cloning template: ${CEPH_POOL}/${VM_TEMPLATE} → ${CEPH_POOL}/${VM_ID}"
    rbd clone "${CEPH_POOL}/${VM_TEMPLATE}" "${CEPH_POOL}/${VM_ID}"
    rbd resize "${CEPH_POOL}/${VM_ID}" --size "${VM_DISK_SIZE}G"
else
    echo "Disk ${CEPH_POOL}/${VM_ID} already exists, skipping clone (Evacuation/Rebuild mode)"
fi

echo "RBD image ready: ${CEPH_POOL}/${VM_ID} — no kernel mapping needed"
progress 30 "Disk image ready"

# =====================================================
# Cloud-init config (Ubuntu — netplan v2)
# =====================================================

WORK_DIR=$(mktemp -d)
cd "$WORK_DIR"

cat > user-data <<EOF
#cloud-config
users:
  - name: root
    shell: /bin/bash
    lock_passwd: false
    plain_text_passwd: '${ROOT_PASS}'
    sudo: ALL=(ALL) NOPASSWD:ALL
    ssh_authorized_keys:
      - ${SSH_PUBLIC_KEY}

chpasswd:
  list: |
    root:${ROOT_PASS}
  expire: false

ssh_pwauth: true
disable_root: false

write_files:
  - path: /etc/ssh/ssh_config.d/99-custom.conf
    owner: root:root
    permissions: '0644'
    content: |
      Host *
          KexAlgorithms diffie-hellman-group14-sha256
          Ciphers aes128-ctr

bootcmd:
  - echo "ttyS0" >> /etc/securetty

runcmd:
  - [ sed, -i, 's/^#\?PasswordAuthentication.*/PasswordAuthentication yes/', /etc/ssh/sshd_config ]
  - [ sed, -i, 's/^#\?PermitRootLogin.*/PermitRootLogin yes/', /etc/ssh/sshd_config ]
  - [ sed, -i, 's/^#\?ChallengeResponseAuthentication.*/ChallengeResponseAuthentication no/', /etc/ssh/sshd_config ]
  - [ sed, -i, 's/^#\?UsePAM.*/UsePAM yes/', /etc/ssh/sshd_config ]
  - [ systemctl, restart, ssh ]
EOF

cat > meta-data <<EOF
instance-id: $VM_NAME
local-hostname: $VM_NAME
EOF

cat > network-config <<EOF
version: 2
ethernets:
  eth0:
    match:
      macaddress: ${VM_MAC}
    set-name: eth0
    mtu: 1360
    addresses:
      - ${VM_IP}/${CIDR#*/}
    routes:
      - to: default
        via: ${VM_GATEWAY}
    nameservers:
      addresses: [${VM_DNS}]
EOF

cloud-localds --network-config=network-config seed.iso user-data meta-data
sudo mv seed.iso "$SEED_ISO"

progress 60 "Cloud-init ISO ready"

# =====================================================
# Generate domain XML and define VM via virsh
# =====================================================

progress 70 "Generating libvirt domain XML"

RBD_HOSTS_XML=$(generate_rbd_hosts_xml "$CEPH_MONITORS")
QEMU_EMULATOR=$(command -v qemu-system-x86_64 2>/dev/null || echo /usr/bin/qemu-system-x86_64)
DOMAIN_UUID=$(uuidgen)
PCIE_ROOT_PORTS=""

for i in $(seq 1 32); do
    PORT=$((0x10 + i - 1))

    PCIE_ROOT_PORTS="${PCIE_ROOT_PORTS}
  <controller type='pci'
              model='pcie-root-port'
              index='${i}'>
    <model name='pcie-root-port'/>
    <target chassis='${i}' port='${PORT}'/>
  </controller>"
done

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
  <features><acpi/><apic/></features>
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

    ${PCIE_ROOT_PORTS}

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
    <!-- Network via OVS-backed libvirt network -->
    <interface type='network'>
      <mac address='${VM_MAC}'/>
      <source network='${VM_LIBVIRT_NETWORK}'/>
      <model type='virtio'/>
    </interface>
    <serial type='pty'><target port='0'/></serial>
    <console type='pty'><target type='serial' port='0'/></console>
    <channel type='unix'>
      <target type='virtio' name='org.qemu.guest_agent.0'/>
    </channel>
    <graphics type='vnc' port='-1' autoport='yes' listen='127.0.0.1'>
      <listen type='address' address='127.0.0.1'/>
    </graphics>
    <video><model type='virtio'/></video>
    <memballoon model='virtio'/>
  </devices>
</domain>
EOF

progress 80 "Defining VM in libvirt"

sudo virsh define "$DOMAIN_XML"
sudo virsh start "$VM_ID"

# =====================================================
# Configure VLAN tag on OVS port
# =====================================================

sleep 3
OVS_PORT_NAME=$(sudo virsh domiflist "$VM_ID" | awk -v mac="$VM_MAC" '$5==mac {print $1}')



progress 100 "VM fully initialized"
success "VM created successfully"