# Getting Started

### Setup infrastructure

## Linux version: 22.04

## Ssh Key

```
ssh-keygen -t rsa -b 4096
ssh-copy-id root@103.82.26.14
```

#### Compute Server

Run this commands:

```
sudo apt update
apt install qemu-utils -y
sudo apt install openvswitch-switch -y
sudo apt install libvirt-daemon-system libvirt-clients -y
sudo apt install -y cloud-image-utils
sudo apt install -y qemu-kvm libvirt-daemon-system
sudo apt install -y virtinst
apt install -y novnc websockify 
mkdir -p /root/novnc
sudo nano /etc/systemd/system/novnc.service
```

After completed it will display editor and copy and save this script:

```
[Unit]
Description=noVNC WebSocket Proxy Service
After=network.target


[Service]
Type=simple
User=root
ExecStart=/usr/bin/websockify \
 --web /usr/share/novnc \
 --token-plugin TokenFile \
 --token-source /root/novnc/console \
 6080
Restart=always
RestartSec=3


[Install]
WantedBy=multi-user.target
```

Then run commands: 

```
sudo systemctl daemon-reload
sudo systemctl enable novnc
sudo systemctl start novnc
```

#### Storage server

```
sudo apt update
sudo apt install glusterfs-server -y
systemctl enable glusterd
systemctl start glusterd
apt install qemu-utils -y
mkdir -p /mnt/cloud-image
mkdir -p /mnt/vm-storage
sudo mkdir -p /data/brick1
```

Config hostname for each storage server:

Edit file: ```/etc/hosts```

```
10.0.0.11 storage1
10.0.0.12 storage2
10.0.0.13 storage3
```

Then each server will run this commands:

At storage 1(do the same with another servers):

```
sudo gluster peer probe storage2
sudo gluster peer probe storage3

sudo gluster volume create vm-storage replica {number_of_server} \
storage1:/data/brick1 \
storage2:/data/brick1 \
storage3:/data/brick1 \
force
sudo gluster volume start vm-storage
```

Mount volume:

```
sudo mkdir /mnt/cloud-image
sudo mount -t glusterfs storage1:/cloud-image /mnt/cloud-image
```

