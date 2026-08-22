package site.viosmash.infra.util.enums;

public interface Constant {

    // REGEX
    String IP_REGEX = "^((25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)\\.){3}"
            + "(25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)$";

    String CIDR_REGEX = "^((25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)\\.){3}"
            + "(25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)"
            + "/(3[0-2]|[12]?\\d)$";

    String DHCP_RANGE_REGEX = "^((25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)\\.){3}"
            + "(25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d),"
            + "((25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)\\.){3}"
            + "(25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)$";

    String EMAIL_REGEX = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";

    String URL_REGEX = "https?://(?:www\\.)?[\\w\\-]+(\\.[\\w\\-]+)+[/#?]?.*";

    String DEFAULT_OVS_BRIDGE = "br-int";

    String CLOUD_IMAGE_FOLDER = "/var/lib/libvirt/images/";

    String CEPH_VM_POOL = "vm-pool";

    String CEPH_VOLUME_POOL = "volume-pool";

    //NETWORK
    String ROUTER_PREFIX = "qrouter-%s";

    String NAT_SUBNET_ID = "nat-id-0123456";

    String NAT_OVS_NETWORK = "nat_ovs_net";

    String PORT_FORWARDING_ID = "port-forwarding-id-1212121";

    int NAT_OVS_VXLAN = 1;

    //Script
    String PORT_FORWARDING_SCRIPT = "scripts/port-forwarding.sh";

    String PORT_FORWARDING_ROUTER_SCRIPT = "scripts/port-forwarding-router.sh";

    String PORT_FORWARDING_DELETE_SCRIPT = "scripts/port-forwarding-delete.sh";

    String VM_CREATE_UBUNTU_SCRIPT = "scripts/create-ubuntu-instance-vm.sh";

    String VM_CREATE_CENTOS_SCRIPT = "scripts/create-centos-instance-vm.sh";

    String VM_CREATE_DEBIAN_SCRIPT = "scripts/create-debian-instance-vm.sh";

    String NAT_SCRIPT = "scripts/nat.sh";

    String OVS_LIBVIRT_SCRIPT = "scripts/ovs-libvirt.sh";

    String ATTACH_DISK_SCRIPT = "scripts/attach-disk.sh";

    String DETACH_DISK_SCRIPT = "scripts/detach-disk.sh";

    String DELETE_VOLUME_SCRIPT = "scripts/delete-volume.sh";

    // JWT Properties
    String ID_TOKEN = "id_token";

    String SUB = "sub";

    String PREFERRED_NAME = "preferred_name";

    String FULL_NAME = "full_name";

    String EMAIL = "email";

    String EXPIRED = "expired";

    String REFRESH_TOKEN = "refresh_token";

    String ROLE_TYPE = "role_type";
}
