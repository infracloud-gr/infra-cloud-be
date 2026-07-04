I have one bridge which is created by OVS has name: firewall-lab

I want create a lab to test firewall iptables. My topology has two vm(using netns to simulate) are vm01, vm02
and one router name is router

vm01 uses subnet 192.168.10.0/24 and has static ip 192.168.10.10
vm02 used subnet 192.168.100.0/24 and has static ip 192.168.100.10

router includes these subnets with two interfaces: 192.168.10.1, 192.168.100.1

After setup topology test connection among device using ping

---------------------------------------------------------------------------------

Now, this is the time to config firewall:

I want you setup firewall like cloud styles: create a customer chain is CLOUD_FW then insert Forward FILTER for it.

For each virtual machine you should create its firewall and config rules.

Lab1:
- vm01 will run server http which created by python(simplest) with 80 port
- creating a firewall for vm01 so that reject http(80 port)

Lab2:
- vm01 will run server http which created by python(simplest) with 80 port
- Using ipset, create new subnet: 192.168.150.0/24 and vm01 will have additional 192.168.150.10 and router will also have additional 192.168.150.1 ip address
- creating a firewall for vm01 so that reject http(80 port)

Notice: Give me the full script, don't separate

## Lab1

```
#!/bin/bash
set -e

BRIDGE=firewall-lab

########################################
# Cleanup
########################################

for ns in vm01 vm02 router; do
    sudo ip netns del "$ns" 2>/dev/null || true
done

for i in \
    vm01-br vm01-ns \
    vm02-br vm02-ns \
    rt10-br rt10-ns \
    rt100-br rt100-ns
do
    sudo ip link del "$i" 2>/dev/null || true
done

########################################
# Namespaces
########################################

sudo ip netns add vm01
sudo ip netns add vm02
sudo ip netns add router

########################################
# veth pairs
########################################

sudo ip link add vm01-br type veth peer name vm01-ns
sudo ip link add vm02-br type veth peer name vm02-ns

sudo ip link add rt10-br type veth peer name rt10-ns
sudo ip link add rt100-br type veth peer name rt100-ns

########################################
# Move interfaces
########################################

sudo ip link set vm01-ns netns vm01
sudo ip link set vm02-ns netns vm02

sudo ip link set rt10-ns netns router
sudo ip link set rt100-ns netns router

########################################
# OVS
########################################

sudo ovs-vsctl --may-exist add-port "$BRIDGE" vm01-br
sudo ovs-vsctl --may-exist add-port "$BRIDGE" vm02-br
sudo ovs-vsctl --may-exist add-port "$BRIDGE" rt10-br
sudo ovs-vsctl --may-exist add-port "$BRIDGE" rt100-br

sudo ovs-vsctl set port vm01-br tag=10
sudo ovs-vsctl set port rt10-br tag=10

sudo ovs-vsctl set port vm02-br tag=100
sudo ovs-vsctl set port rt100-br tag=100

########################################
# Bring up host interfaces
########################################

sudo ip link set vm01-br up
sudo ip link set vm02-br up
sudo ip link set rt10-br up
sudo ip link set rt100-br up

########################################
# VM01
########################################

sudo ip netns exec vm01 ip link set lo up
sudo ip netns exec vm01 ip link set vm01-ns up

sudo ip netns exec vm01 \
    ip addr add 192.168.10.10/24 dev vm01-ns

sudo ip netns exec vm01 \
    ip route add default via 192.168.10.1

########################################
# VM02
########################################

sudo ip netns exec vm02 ip link set lo up
sudo ip netns exec vm02 ip link set vm02-ns up

sudo ip netns exec vm02 \
    ip addr add 192.168.100.10/24 dev vm02-ns

sudo ip netns exec vm02 \
    ip route add default via 192.168.100.1

########################################
# Router
########################################

sudo ip netns exec router ip link set lo up
sudo ip netns exec router ip link set rt10-ns up
sudo ip netns exec router ip link set rt100-ns up

sudo ip netns exec router \
    ip addr add 192.168.10.1/24 dev rt10-ns

sudo ip netns exec router \
    ip addr add 192.168.100.1/24 dev rt100-ns

sudo ip netns exec router \
    sysctl -w net.ipv4.ip_forward=1

########################################
# Connectivity test
########################################

echo "===== Ping Router ====="

sudo ip netns exec vm01 ping -c2 192.168.10.1
sudo ip netns exec vm02 ping -c2 192.168.100.1

echo
echo "===== Ping VM ====="

sudo ip netns exec vm01 ping -c2 192.168.100.10
sudo ip netns exec vm02 ping -c2 192.168.10.10

########################################
# HTTP Server
########################################

sudo ip netns exec vm01 pkill -f http.server || true

sudo ip netns exec vm01 \
    python3 -m http.server 80 \
    >/tmp/vm01-http.log 2>&1 &

sleep 2

########################################
# Firewall (inside router namespace)
########################################

sudo ip netns exec router iptables -F
sudo ip netns exec router iptables -X CLOUD_FW 2>/dev/null || true
sudo ip netns exec router iptables -X VM01_FW 2>/dev/null || true

sudo ip netns exec router iptables -N CLOUD_FW
sudo ip netns exec router iptables -N VM01_FW

sudo ip netns exec router \
    iptables -I FORWARD 1 -j CLOUD_FW

sudo ip netns exec router \
    iptables -A CLOUD_FW \
    -d 192.168.10.10 \
    -j VM01_FW

sudo ip netns exec router \
    iptables -A VM01_FW \
    -p tcp \
    --dport 80 \
    -j REJECT

sudo ip netns exec router \
    iptables -A VM01_FW \
    -j RETURN

sudo ip netns exec router \
    iptables -A CLOUD_FW \
    -j RETURN

########################################
# Show rules
########################################

echo
echo "========== Router FORWARD =========="

sudo ip netns exec router iptables -nvL FORWARD

echo
echo "========== CLOUD_FW =========="

sudo ip netns exec router iptables -nvL CLOUD_FW

echo
echo "========== VM01_FW =========="

sudo ip netns exec router iptables -nvL VM01_FW

########################################
# Tests
########################################

echo
echo "Ping should work"

sudo ip netns exec vm02 ping -c2 192.168.10.10

echo
echo "HTTP should be rejected"

sudo ip netns exec vm02 curl -v --max-time 3 http://192.168.10.10 || true

echo
echo "Done."
```