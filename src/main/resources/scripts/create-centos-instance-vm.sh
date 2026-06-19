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

SEED_ISO="/mnt/${VM_ID}-seed.iso"

progress 5 "Initializing VM creation"

# =====================================================
# Create disk image
# =====================================================

progress 10 "Creating disk image"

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

progress 35 "Disk image ready"

# =====================================================
# Create cloud-init config
# =====================================================

WORK_DIR=$(mktemp -d)
cd "$WORK_DIR"

progress 40 "Generating cloud-init configuration"

cat > user-data <<EOF
#cloud-config

users:
  - name: root
    lock_passwd: false
    plain_text_passwd: '${ROOT_PASS}'

chpasswd:
  list: |
    root:${ROOT_PASS}
  expire: false

ssh_pwauth: true

disable_root: false

bootcmd:
  - echo "ttyS0" >> /etc/securetty

runcmd:
  - sed -i 's/^#\?PermitRootLogin.*/PermitRootLogin yes/' /etc/ssh/sshd_config
  - sed -i 's/^#\?PasswordAuthentication.*/PasswordAuthentication yes/' /etc/ssh/sshd_config
  - systemctl restart sshd
EOF

cat > meta-data <<EOF
instance-id: $VM_NAME
local-hostname: $VM_NAME
EOF

cat > network-config <<EOF
version: 2
ethernets:
  nic0:
    match:
      macaddress: ${VM_MAC}
    addresses:
      - ${VM_IP}/24
    routes:
      - to: default
        via: ${VM_GATEWAY}
    nameservers:
      addresses:
        - ${VM_DNS}
EOF

progress 50 "Generating seed ISO"

cloud-localds \
    --network-config=network-config \
    seed.iso \
    user-data \
    meta-data

sudo mv seed.iso "$SEED_ISO"

# =====================================================
# Create VM
# =====================================================

progress 60 "Creating virtual machine"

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
# Wait for VM running state
# =====================================================

progress 75 "Waiting for VM to start"

for i in {1..30}; do

    STATE=$(sudo virsh domstate "$VM_ID" | tr -d '\r')

    if [[ "$STATE" == "running" ]]; then
        break
    fi

    sleep 2
done

# =====================================================
# Configure VLAN
# =====================================================

progress 85 "Configuring VLAN"

OVS_PORT_NAME=$(sudo virsh domiflist "$VM_ID" | awk -v mac="$VM_MAC" '$5==mac {print $1}')

sudo ovs-vsctl set port "$OVS_PORT_NAME" tag="$VM_VLAN"

# =====================================================
# Wait for SSH
# =====================================================

progress 90 "Waiting for SSH availability"

sleep 120

progress 100 "VM fully initialized"

success "VM created successfully"