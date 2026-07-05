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
VM_TEMPLATE=${16}
SSH_PUBLIC_KEY=${17}

SEED_ISO="/var/lib/libvirt/images/${VM_ID}-seed.iso"

progress 5 "Initializing VM creation"

# =====================================================
# Create disk image
# =====================================================

VM=vm-pool/${VM_ID}
TEMPLATE=vm-pool/${VM_TEMPLATE}
rbd clone "$TEMPLATE" "$VM"
# user-defined size
rbd resize "$VM" --size ${VM_DISK_SIZE}G

# Map RBD image and capture device path
RBD_DEVICE=$(rbd map ${VM})

echo "Mapped RBD device: ${RBD_DEVICE}"

progress 80 "Disk image ready"

# =====================================================
# Create cloud-init config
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
  - [ sed, -i, 's/^#\\?PasswordAuthentication.*/PasswordAuthentication yes/', /etc/ssh/sshd_config ]
  - [ sed, -i, 's/^#\\?PermitRootLogin.*/PermitRootLogin yes/', /etc/ssh/sshd_config ]
  - [ sed, -i, 's/^#\\?ChallengeResponseAuthentication.*/ChallengeResponseAuthentication no/', /etc/ssh/sshd_config ]
  - [ sed, -i, 's/^#\\?UsePAM.*/UsePAM yes/', /etc/ssh/sshd_config ]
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
    addresses:
      - ${VM_IP}/${CIDR#*/}
    routes:
      - to: default
        via: ${VM_GATEWAY}
    nameservers:
      addresses: [${VM_DNS}]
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