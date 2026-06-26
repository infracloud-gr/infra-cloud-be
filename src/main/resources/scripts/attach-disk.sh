#!/bin/bash
set -euo pipefail

if [[ $# -ne 2 ]]; then
    echo "Usage: $0 <vm> <pool/image>"
    exit 1
fi

VM="$1"
RBD_IMAGE="$2"

POOL="${RBD_IMAGE%%/*}"
IMAGE="${RBD_IMAGE##*/}"

# Check whether the RBD image is already mapped.
RBD_DEVICE=$(
    rbd device list |
    awk -v pool="$POOL" -v image="$IMAGE" '
        $0 ~ ("^.*" pool) && $0 ~ image {
            print $NF
            exit
        }
    '
)

# Map the image if it is not already mapped.
if [[ -z "$RBD_DEVICE" ]]; then
    echo "Mapping ${RBD_IMAGE}..."

    RBD_DEVICE=$(rbd map "$RBD_IMAGE")
fi

if [[ -z "$RBD_DEVICE" ]]; then
    echo "Failed to map ${RBD_IMAGE}"
    exit 1
fi

echo "Using RBD device: $RBD_DEVICE"

# Find the first available VirtIO disk name (vda-vdz)
TARGET=$(
    comm -23 \
        <(printf "vd%s\n" {a..z} | sort) \
        <(virsh domblklist "$VM" | awk '$1 ~ /^vd[a-z]$/ { print $1 }' | sort) |
        head -n1
)

if [[ -z "$TARGET" ]]; then
    echo "No available VirtIO disk name found."
    exit 1
fi

echo "Using target: $TARGET"

virsh attach-disk \
    "$VM" \
    "$RBD_DEVICE" \
    "$TARGET" \
    --targetbus virtio \
    --persistent

echo "Successfully attached ${RBD_IMAGE} as ${TARGET} (${RBD_DEVICE})"