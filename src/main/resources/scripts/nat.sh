#!/bin/bash
set -euo pipefail

# =====================
# Hide noisy stderr globally
# =====================
exec 2>/dev/null

# =====================
# Configuration
# =====================
DEFAULT_OVS_NAT="br-nat"
DEFAULT_NAT_SUBNET="11.0.0.0/8"
DEFAULT_GATEWAY="11.0.0.1/8"
DEFAULT_GATEWAY2="11.0.0.1"
USED_IPS_FILE="/tmp/allocated_ips.txt"

if [ "$#" -lt 2 ]; then
    echo "Usage: $0 <router_netns_name> <target_host_ip> [router_nat_ip]"
    exit 1
fi

ROUTER_NETNS_NAME="$1"
TARGET_IP="$2"
ROUTER_NAT_IP="${3:-}"

touch "$USED_IPS_FILE"

# =====================
# Create NAT bridge
# =====================
ovs-vsctl br-exists "${DEFAULT_OVS_NAT}" >/dev/null 2>&1 || ovs-vsctl add-br "${DEFAULT_OVS_NAT}" >/dev/null 2>&1
ip link set "${DEFAULT_OVS_NAT}" up >/dev/null 2>&1
ip addr add "${DEFAULT_GATEWAY}" dev "${DEFAULT_OVS_NAT}" >/dev/null 2>&1 || true

# =====================
# Generate unique veth names
# =====================
while true; do
    UUID=$(uuidgen | cut -c1-8)
    VETH_NS="NAT_NS_${UUID}"
    VETH_BR="NAT_BR_${UUID}"
    if ! ip link show | grep -q "$VETH_NS"; then
        break
    fi
done

# =====================
# Generate unique IP in 11.0.0.0/8
# =====================
if [ -n "$ROUTER_NAT_IP" ]; then
    RANDOM_IP="${ROUTER_NAT_IP}/8"
    IP_ONLY="$ROUTER_NAT_IP"
else
    while true; do
        OCT2=$((RANDOM % 256))
        OCT3=$((RANDOM % 256))
        OCT4=$((RANDOM % 254 + 2))
        RANDOM_IP="11.${OCT2}.${OCT3}.${OCT4}/8"
        IP_ONLY="11.${OCT2}.${OCT3}.${OCT4}"

        if ! ip addr show | grep -q "$IP_ONLY" && ! grep -q "$IP_ONLY" "$USED_IPS_FILE"; then
            echo "$IP_ONLY" >> "$USED_IPS_FILE"
            break
        fi
    done
fi

# =====================
# Create veth pair
# =====================
ip link add "$VETH_NS" type veth peer name "$VETH_BR" >/dev/null 2>&1

ip link set "$VETH_NS" netns "$ROUTER_NETNS_NAME" >/dev/null 2>&1

ip netns exec "$ROUTER_NETNS_NAME" ip link set "$VETH_NS" up >/dev/null 2>&1
ip netns exec "$ROUTER_NETNS_NAME" ip addr add "$RANDOM_IP" dev "$VETH_NS" >/dev/null 2>&1

ip link set "$VETH_BR" up >/dev/null 2>&1
ovs-vsctl add-port "$DEFAULT_OVS_NAT" "$VETH_BR" >/dev/null 2>&1

# =====================
# NAT inside namespace
# =====================
ip netns exec "$ROUTER_NETNS_NAME" ip route add default via "$DEFAULT_GATEWAY2" dev "$VETH_NS" >/dev/null 2>&1
ip netns exec "$ROUTER_NETNS_NAME" iptables -t nat -A POSTROUTING -o "$VETH_NS" -j MASQUERADE >/dev/null 2>&1
ip netns exec "$ROUTER_NETNS_NAME" sysctl -w net.ipv4.ip_forward=1 >/dev/null 2>&1

# =====================
# Host-side NAT
# =====================
INTERFACE_NAME=$(ip addr | awk -v ip="$TARGET_IP" '
    /^[0-9]+:/ {iface=$2}
    $0 ~ ip {print iface; exit}
' | sed 's/://')

iptables -t nat -A POSTROUTING -s "$DEFAULT_NAT_SUBNET" -o "$INTERFACE_NAME" -j MASQUERADE >/dev/null 2>&1

# =====================
# Print only the clean IP
# =====================
printf "$IP_ONLY"