#!/bin/bash
# delete-volume.sh
# Removes a Ceph RBD image.
# No rbd unmap step is needed — native RBD images are never kernel-mapped.
#
# Usage: delete-volume.sh <pool/image>
# Example: delete-volume.sh volume-pool/my-volume

set -euo pipefail

RBD_IMAGE="$1"

echo "Deleting RBD image: ${RBD_IMAGE}"

rbd rm "$RBD_IMAGE"

echo "Successfully deleted volume image: $RBD_IMAGE"