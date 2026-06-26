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

virsh detach-disk \
    "$VM" \
    "$RBD_DEVICE" \
    --persistent

echo "Successfully detach ${RBD_IMAGE} as ${TARGET} (${RBD_DEVICE})"