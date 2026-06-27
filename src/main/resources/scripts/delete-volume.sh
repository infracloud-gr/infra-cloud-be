#!/bin/bash
set -euo pipefail

RBD_IMAGE="$1"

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

# Unmap if mapped
if [[ -n "$RBD_DEVICE" ]]; then
    echo "Unmapping $RBD_DEVICE"
    rbd unmap "$RBD_DEVICE"
fi

rbd rm $RBD_IMAGE

echo "Delete volume image successfully: $RBD_IMAGE"