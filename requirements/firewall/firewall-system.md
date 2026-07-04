# Firewall Service Requirements

## Overview

Implement a firewall subsystem for the private cloud platform.

Each Virtual Machine (VM) can attach exactly one firewall.

Each firewall contains multiple firewall rules.

The firewall is enforced inside the **Router Network Namespace** using **iptables** and **ipset**.

The implementation must be:

* Scalable
* Idempotent
* Easy to maintain
* Independent per VM

---

# Network Architecture

```text
                 Internet
                     |
                 Host Machine
                     |
           Router (Network Namespace)
             iptables + ipset
                     |
                 Open vSwitch
             ________|________
            |        |        |
          VM1      VM2      VM3
```

All VMs connected to the same virtual network share the same router namespace.

The router namespace is responsible for

* Routing
* NAT
* Firewall

---

# Firewall Architecture

The firewall consists of one global dispatcher chain and one firewall chain per VM.

```text
FORWARD
    |
    +---- CLOUD_FW
              |
              +---- SET_VM1 ----> FW_VM1
              |
              +---- SET_VM2 ----> FW_VM2
              |
              +---- SET_VM3 ----> FW_VM3
```

Only packets belonging to a VM should enter that VM's firewall chain.

No firewall rule belonging to one VM may affect another VM.

---

# Traffic Direction

Firewall rules are defined relative to the Virtual Machine.

## INBOUND

Traffic destined for the VM.

iptables match

```bash
-d <VM_IP>
```

Example

```text
Internet
    |
Router
    |
VM
```

## OUTBOUND

Traffic originating from the VM.

iptables match

```bash
-s <VM_IP>
```

Example

```text
VM
 |
Router
 |
Internet
```

Both INBOUND and OUTBOUND rules are evaluated inside the router namespace using the **FORWARD** chain.

The router **INPUT** and **OUTPUT** chains are **not** used for VM firewalls.

They are reserved for protecting the router itself.

---

# Chain Layout

Create only one dispatcher chain.

```text
FORWARD
    |
    +---- CLOUD_FW
```

Dispatcher chain contains only dispatcher rules.

Example

```bash
iptables -A CLOUD_FW \
    -m set --match-set SET_VM1 src \
    -j FW_VM1

iptables -A CLOUD_FW \
    -m set --match-set SET_VM2 src \
    -j FW_VM2

iptables -A CLOUD_FW \
    -m set --match-set SET_VM3 src \
    -j FW_VM3
```

Dispatcher rules must never contain firewall logic.

---

# VM Firewall Chain

Each VM owns exactly one chain.

Example

```text
FW_VM1
```

Example contents

```text
ALLOW SSH

ALLOW HTTP

ALLOW ICMP

DROP
```

The last rule must always be

```bash
-j DROP
```

---

# IPSet

Each VM owns one ipset.

Naming

```text
SET_<VM_ID>
```

Example

```text
SET_ab12cd34
```

The ipset contains every IP assigned to the VM.

Example

```text
10.0.0.2

10.0.0.10

172.16.10.15
```

A VM may own multiple IP addresses.

Adding or removing an IP should only update the ipset.

No dispatcher rule should be recreated.

---

# Firewall Rule

Each database firewall rule becomes exactly one iptables rule.

Rules must be sorted by

```text
priority ASC
```

before generating iptables commands.

Example

```bash
iptables -A FW_VM1 -p tcp --dport 22 -j ACCEPT

iptables -A FW_VM1 -p tcp --dport 80 -j ACCEPT

iptables -A FW_VM1 -j DROP
```

---

# Firewall Apply

Applying a firewall must execute the following steps.

1. Find VM.

2. Find Router Namespace.

3. Find every IP belonging to the VM.

4. Load firewall rules.

5. Sort rules by priority.

6. Create CLOUD_FW if it does not exist.

7. Attach CLOUD_FW to FORWARD if not attached.

8. Create VM chain if it does not exist.

9. Create ipset if it does not exist.

10. Flush ipset.

11. Insert every VM IP into ipset.

12. Ensure dispatcher rule exists.

13. Flush VM chain.

14. Rebuild every firewall rule.

15. Append the default DROP rule.

---

# Firewall Update

Updating a firewall must never recreate the entire firewall.

Only

* Flush VM chain.
* Rebuild VM rules.
* Update ipset members.

The following objects must remain unchanged.

* CLOUD_FW
* Dispatcher rules
* VM chain
* ipset

---

# Firewall Remove

Removing a firewall must

1. Remove dispatcher rule.

2. Flush VM chain.

3. Delete VM chain.

4. Destroy ipset.

---

# Idempotency

Running Apply multiple times must produce the same firewall state.

Use

```bash
iptables -C
```

before creating dispatcher rules.

Use

```bash
iptables -N <CHAIN> 2>/dev/null || true
```

before creating chains.

Use

```bash
ipset create <SET> hash:ip -exist
```

when creating ipsets.

Use

```bash
ipset add <SET> <IP> -exist
```

when adding IPs.

Duplicate chains, dispatcher rules, and ipset entries are not allowed.

---

# Isolation

Firewall rules belonging to VM1 must never affect VM2.

Packet flow

```text
Packet

↓

FORWARD

↓

CLOUD_FW

↓

Match SET_VM1 ?

↓

YES

↓

FW_VM1

↓

Firewall Rules

↓

DROP or ACCEPT
```

VM2 traffic must never traverse FW_VM1.

---

# Performance

Requirements

* One dispatcher chain.
* One chain per VM.
* One ipset per VM.
* One dispatcher rule per VM.
* O(number of VMs) dispatcher rules.
* O(number of firewall rules) per VM chain.

The implementation should support thousands of VMs.

---

# Components

The implementation should consist of

```text
FirewallService
```

Business logic.

```text
FirewallCommandBuilder
```

Generate shell commands.

```text
FirewallRuleBuilder
```

Convert FirewallRule entities into iptables rules.

```text
IpSetManager
```

Manage ipsets.

```text
ChainManager
```

Manage iptables chains.

---

# Future Enhancements

The design should support future implementation of

* IPv6
* Floating IPs
* Multiple NICs
* Multiple Routers
* Stateful firewall
* Security Groups
* iptables-restore
* nftables migration
* Distributed firewall
