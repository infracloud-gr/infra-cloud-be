#!/bin/bash
set -e

OVS_NAME="$1"
OVS_LIBVIRT_NAME="$2"

if [ -z "$OVS_NAME" ] || [ -z "$OVS_LIBVIRT_NAME" ]; then
    echo "Usage: $0 <OVS_BRIDGE_NAME> <LIBVIRT_NET_NAME>"
    exit 1
fi

WORK_DIR=$(mktemp -d)
XML_FILE="$WORK_DIR/ovs-libvirt.xml"

echo "[INFO] Working directory: $WORK_DIR"

# -------------------------------
# 1. Create OVS bridge if missing
# -------------------------------
if ovs-vsctl br-exists "$OVS_NAME"; then
    echo "[INFO] OVS bridge '$OVS_NAME' already exists."
    exit 0
else
    echo "[INFO] Creating OVS bridge '$OVS_NAME'..."
    ovs-vsctl add-br "$OVS_NAME"
fi


# -----------------------------------------------
# 2. Define and start libvirt network if missing
# -----------------------------------------------
if virsh net-list --all | grep -q "$OVS_LIBVIRT_NAME"; then
    echo "[INFO] Libvirt network '$OVS_LIBVIRT_NAME' already exists."
else
    echo "[INFO] Creating libvirt network '$OVS_LIBVIRT_NAME'..."

    cat > "$XML_FILE" <<EOF
<network>
    <name>${OVS_LIBVIRT_NAME}</name>
    <forward mode='bridge'/>
    <bridge name='${OVS_NAME}'/>
    <virtualport type='openvswitch'/>
</network>
EOF

    echo "[INFO] Defining network..."
    sudo virsh net-define "$XML_FILE"

    echo "[INFO] Starting network..."
    sudo virsh net-start "$OVS_LIBVIRT_NAME"

    echo "[INFO] Enabling autostart..."
    sudo virsh net-autostart "$OVS_LIBVIRT_NAME"
fi

echo ""
echo "✔ Network '${OVS_LIBVIRT_NAME}' is defined and started using OVS bridge '${OVS_NAME}'."
echo "✔ Temp directory removed: $WORK_DIR"

rm -rf "$WORK_DIR"