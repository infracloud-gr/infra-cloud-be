# Getting Started

### Setup infrastructure

## Linux version: 22.04

## Gen key and copy to each server

```
ssh-keygen -t rsa -b 4096
ssh-copy-id root@103.82.26.14
```

## Ansible

Update host and ip inside `inventory/host.ini`

## Run command:

```
chmod +x ./ansible/playbook/run.sh && ./ansible/playbook/run.sh
```