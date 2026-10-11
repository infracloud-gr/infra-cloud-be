package site.viosmash.infra.mq.event;

import lombok.AccessLevel;
import lombok.Data;
import lombok.experimental.FieldDefaults;

@Data
@FieldDefaults(level = AccessLevel.PRIVATE)
public class VmUpdateConfigEvent {
    
    String serverId;
    
    String desServerId;
    
    int oldRam;
    
    int oldCpu;

    int oldDisk;
    
    int ram;
    
    int cpu;
    
    int disk;
    
    String vmId;

    String flavorId;
}
