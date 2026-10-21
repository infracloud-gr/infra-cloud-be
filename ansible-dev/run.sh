#!/bin/bash
# =============================================================================
# Master run script
# To update host IPs: edit ./inventory/hosts.ini only.
# Usage: bash run.sh
# =============================================================================

set -e
rm ~/.ssh/known_hosts
# Disable host key checking to prevent sshpass from failing on unknown hosts
export ANSIBLE_HOST_KEY_CHECKING=False
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
INVENTORY="$SCRIPT_DIR/inventory/hosts.ini"

run_playbook() {
  local folder="$1"
  local playbook="$2"
  echo ""
  echo "▶  $folder/playbooks/$playbook"
  echo "─────────────────────────────────────────────────────"
  ansible-playbook -i "$INVENTORY" "$SCRIPT_DIR/$folder/playbooks/$playbook"
}

# ── 1. Setup SSH Mesh ────────────────────────────────────────────────────────
echo ""
echo "▶  setup_ssh_mesh.yml"
echo "─────────────────────────────────────────────────────"
ansible-playbook -i "$INVENTORY" "$SCRIPT_DIR/setup_ssh_mesh.yml"
# ── 2. Setup DNS (/etc/hosts) on compute nodes ───────────────────────────────
run_playbook dns setup_hosts.yml

# ── 3. Libvirt / OVS / noVNC infrastructure ──────────────────────────────────
run_playbook libvirt setup_infrastructure.yml
##
### ── 3. Cloud images ───────────────────────────────────────────────────────────
run_playbook os-cloud-image cloud_image.yml
#
## ── 1. Ceph cluster bootstrap ─────────────────────────────────────────────────
run_playbook ceph setup_disk.yml
run_playbook ceph setup_ceph.yml

# ── 4. Ceph pool, config distribution, libvirt secret ────────────────────────
run_playbook ceph-pool distribute_ceph_config.yml
run_playbook ceph-pool setup-ceph-pool.yml
run_playbook ceph-pool setup_ceph_secret.yml
run_playbook nginx-certbot setup.yml