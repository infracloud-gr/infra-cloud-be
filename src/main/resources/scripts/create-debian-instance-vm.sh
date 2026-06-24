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
}

success() {
    echo "STATUS:SUCCESS:$1"
}

cleanup() {
    if [[ -n "$WORK_DIR" && -d "$WORK_DIR" ]]; then
        rm -rf "$WORK_DIR"
    fi
}

cidr_to_netmask() {
    local cidr=$1
    local mask=""
    local full_octets=$((cidr / 8))
    local partial_octet=$((cidr % 8))

    for i in {1..4}; do
        if (( i <= full_octets )); then
            mask+="255"
        elif (( partial_octet > 0 )); then
            mask+=$((256 - 2**(8 - partial_octet)))
            partial_octet=0
        else
            mask+="0"
        fi

        [[ $i -lt 4 ]] && mask+="."
    done

    echo "$mask"
}

trap cleanup EXIT
trap 'fail "Unexpected error during VM creation"' ERR

# =====================================================
# Configurable Variables
# =====================================================

VM_ID=$1
VM_NAME=$2
ROOT_PASS=$3
VM_RAM=$4
VM_VCPUS=$5
BASE_IMAGE=$6
VM_MAC=$7
VM_IP=$8
VM_GATEWAY=${9}
VM_DNS=${10}
VM_VLAN=${11}
VM_LIBVIRT_NETWORK=${12}
VM_DISK_SIZE=${13}
OS_VARIANT=${14}
CIDR=${15}

SEED_ISO="/var/lib/libvirt/images/${VM_ID}-seed.iso"

progress 5 "Initializing VM creation"

# =====================================================
# Create disk image
# =====================================================

# Create RBD image
rbd create vm-pool/${VM_ID} --size ${VM_DISK_SIZE}G

# Map RBD image and capture device path
RBD_DEVICE=$(rbd map vm-pool/${VM_ID})

echo "Mapped RBD device: ${RBD_DEVICE}"

# Copy cloud image into RBD
qemu-img convert \
    -f qcow2 \
    -O raw \
    "${BASE_IMAGE}" \
    "${RBD_DEVICE}"

progress 80 "Disk image ready"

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
    name: ens2  # cloud-init will rename the matched interface to this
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

# =====================================================
# Create VM
# =====================================================

sudo virt-install \
    --name "$VM_ID" \
    --memory "$VM_RAM" \
    --vcpus "$VM_VCPUS" \
    --disk path="${RBD_DEVICE}",format=raw,bus=virtio \
    --disk path="$SEED_ISO",device=cdrom \
    --os-variant "$OS_VARIANT" \
    --network network="$VM_LIBVIRT_NETWORK",model=virtio,mac=${VM_MAC} \
    --graphics vnc,listen=127.0.0.1,port=-1 \
    --video virtio \
    --import \
    --noautoconsole

# =====================================================
# Configure VLAN
# =====================================================

OVS_PORT_NAME=$(sudo virsh domiflist "$VM_ID" | awk -v mac="$VM_MAC" '$5==mac {print $1}')
sudo ovs-vsctl set port "$OVS_PORT_NAME" tag="$VM_VLAN"

# =====================================================
# Wait for SSH
# =====================================================

sleep 60

progress 100 "VM fully initialized"

success "VM created successfully"