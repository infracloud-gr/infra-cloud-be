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

echo "--- Cấu hình Port Forwarding ---"
echo "Host Port: $HOST_PORT -> Router: $ROUTER_IP -> VM: $VM_IP:$VM_PORT"

# 1. Bật IP Forwarding trên Host (quan trọng)
sudo sysctl -w net.ipv4.ip_forward=1 > /dev/null

# 2. Config trên Host
# Xóa rule cũ nếu trùng (để tránh lặp khi chạy lại script sửa lỗi)
sudo iptables -t nat -D PREROUTING -p tcp --dport "$HOST_PORT" -j DNAT --to-destination "$ROUTER_IP:$HOST_PORT" 2>/dev/null
sudo iptables -D FORWARD -p tcp -d "$ROUTER_IP" --dport "$HOST_PORT" -j ACCEPT 2>/dev/null

# Thêm rule mới
sudo iptables -t nat -A PREROUTING -p tcp --dport "$HOST_PORT" -j DNAT --to-destination "$ROUTER_IP:$HOST_PORT"
sudo iptables -A FORWARD -p tcp -d "$ROUTER_IP" --dport "$HOST_PORT" -j ACCEPT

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

echo "✅ Đã cấu hình xong!"