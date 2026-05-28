#!/bin/bash

# Kiểm tra đủ tham số chưa
if [ "$#" -ne 5 ]; then
    echo "Usage: $0 <HOST_PORT> <VM_PORT> <ROUTER_NAME> <ROUTER_IP> <VM_IP>"
    echo "Example: $0 2222 22 router2_ns 10.0.0.20 192.168.10.20"
    exit 1
fi

HOST_PORT=$1
VM_PORT=$2
ROUTER_NAME=$3
ROUTER_IP=$4
VM_IP=$5

echo "--- Delete Port Forwarding ---"
echo "Host Port: $HOST_PORT -> Router: $ROUTER_IP -> VM: $VM_IP:$VM_PORT"

sudo iptables -t nat -D PREROUTING -p tcp --dport "$HOST_PORT" -j DNAT --to-destination "$ROUTER_IP:$HOST_PORT" 2>/dev/null
sudo iptables -D FORWARD -p tcp -d "$ROUTER_IP" --dport "$HOST_PORT" -j ACCEPT 2>/dev/null


sudo ip netns exec "$ROUTER_NAME" iptables -t nat -D PREROUTING -p tcp -d "$ROUTER_IP" --dport "$HOST_PORT" -j DNAT --to-destination "$VM_IP:$VM_PORT" 2>/dev/null