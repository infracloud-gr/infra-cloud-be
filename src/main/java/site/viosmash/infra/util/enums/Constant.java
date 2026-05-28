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

    // SERVER_STORAGE STORAGE
    String CLOUD_IMAGE_DEFAULT = "~/server/cloud-images";

    String CLOUD_INIT_DEFAULT = "~/server/cloud-init";

    String VM_LIVE_BACKUP_DEFAULT = "~/server/backup/live";

    String VM_COLD_BACKUP_DEFAULT = "~/server/backup/cold";

    String SERVER_STORAGE_PATH_ROOT = "/var/storage-service";

    String SERVER_STORAGE_PATH_CLOUD_IMAGE ="/cloud-images";

    String SERVER_STORAGE_PATH_VOLUME =  "/volumes";

    String SERVER_STORAGE_PATH_SNAPSHOT =  "/snapshots";

    String STORAGE_SERVER_CLOUD_IMAGE_PATH = "/mnt/cloud-image";

    String STORAGE_SERVER_VM_STORAGE_PATH = "/mnt/vm-storage";

    /**
     * %s: id of storage server
     */
    String SERVER_STORAGE_PATH_ROOT_MOUNT = "/mnt/%s/storage-service";

    //NETWORK
    String ROUTER_PREFIX = "qrouter-%s";

    String FW_NAT = "NAT";

    String FW_PORT_FORWARDING = "PORT_FORWARDING";

    String NAT_BR = "nat-br";

    String FIX_SUBNET = "11.0.0.0/8";

    String FIX_SUBNET_GATEWAY = "11.0.0.1/8";

    String FIX_IP_START = "11.0.0.2";

    String FIX_IP_END = "11.255.255.254";

    //Script
    String PORT_FORWARDING_SCRIPT = "scripts/port-forwarding.sh";
    String PORT_FORWARDING_DELETE_SCRIPT = "scripts/port-forwarding-delete.sh";
    String VM_CREATE_SCRIPT = "scripts/create-instance-vm.sh";

    Integer NODE_EXPORTER_PORT = 9100;
}
