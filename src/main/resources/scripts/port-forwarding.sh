#!/bin/bash

HOST_PORT=$1
VM_PORT=$2
ROUTER_NAME=$3
ROUTER_IP=$4
VM_IP=$5
COMPUTE_NODE_ID=$6
NAT_INTERFACE=$7
HOST_NAT_IP_CIDR=$8

echo "--- Cấu hình Port Forwarding ---"
echo "Host Port: $HOST_PORT -> Router: $ROUTER_IP -> VM: $VM_IP:$VM_PORT"

ip link set "$NAT_INTERFACE" up
ip addr add "$HOST_NAT_IP_CIDR" dev "$NAT_INTERFACE" 2>/dev/null || true


# 1. Bật IP Forwarding trên Host (quan trọng)
sudo sysctl -w net.ipv4.ip_forward=1 > /dev/null

iptables -t nat -D PREROUTING -p tcp -d "$COMPUTE_NODE_ID" --dport "$HOST_PORT" -j DNAT --to-destination "$ROUTER_IP:$HOST_PORT" 2>/dev/null
iptables -t nat -A PREROUTING -p tcp -d "$COMPUTE_NODE_ID" --dport "$HOST_PORT" -j DNAT --to-destination "$ROUTER_IP:$HOST_PORT"
iptables -t nat -C POSTROUTING -j MASQUERADE 2>/dev/null || iptables -t nat -A POSTROUTING -j MASQUERADE

# 2. Config trên Host
# Xóa rule cũ nếu trùng (để tránh lặp khi chạy lại script sửa lỗi)
sudo iptables -t nat -D PREROUTING -p tcp --dport "$HOST_PORT" -j DNAT --to-destination "$ROUTER_IP:$HOST_PORT" 2>/dev/null
sudo iptables -D FORWARD -p tcp -d "$ROUTER_IP" --dport "$HOST_PORT" -j ACCEPT 2>/dev/null

# Thêm rule mới
sudo iptables -t nat -A PREROUTING -p tcp --dport "$HOST_PORT" -j DNAT --to-destination "$ROUTER_IP:$HOST_PORT"
sudo iptables -A FORWARD -p tcp -d "$ROUTER_IP" --dport "$HOST_PORT" -j ACCEPT
sudo iptables -C FORWARD -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT 2>/dev/null || iptables -A FORWARD -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT

# 3. Config trong Namespace Router
# Bật IP Forwarding bên trong namespace (quan trọng)
sudo ip netns exec "$ROUTER_NAME" sysctl -w net.ipv4.ip_forward=1 > /dev/null

# Xóa rule cũ trong namespace nếu trùng
sudo ip netns exec "$ROUTER_NAME" iptables -t nat -D PREROUTING -p tcp -d "$ROUTER_IP" --dport "$HOST_PORT" -j DNAT --to-destination "$VM_IP:$VM_PORT" 2>/dev/null

# Thêm rule mới
sudo ip netns exec "$ROUTER_NAME" iptables -t nat -A PREROUTING -p tcp -d "$ROUTER_IP" --dport "$HOST_PORT" -j DNAT --to-destination "$VM_IP:$VM_PORT"

# 4. Xử lý Masquerade thông minh (Chỉ thêm nếu chưa có)
# Kiểm tra xem rule MASQUERADE đã tồn tại chưa (-C), nếu chưa (! ... -C) thì mới thêm (-A)
sudo ip netns exec "$ROUTER_NAME" bash -c "iptables -t nat -C POSTROUTING -j MASQUERADE 2>/dev/null || iptables -t nat -A POSTROUTING -j MASQUERADE"