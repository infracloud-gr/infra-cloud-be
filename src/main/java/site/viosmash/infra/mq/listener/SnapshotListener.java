package site.viosmash.infra.mq.listener;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.agent.SnapshotAgent;
import site.viosmash.infra.dto.response.ServerResponse;
import site.viosmash.infra.mq.event.SnapshotEvent;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Status;

@Component
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class SnapshotListener {

    SnapshotAgent snapshotAgent;

    ServerRepository serverRepository;

    Util util;

    @EventListener
    @Async
    public void listen(SnapshotEvent event) {
        ServerResponse server = serverRepository.findOneByIdAndStatus(event.getServerId(), Status.ACTIVE.getValue())
                .orElse(null);
        if (server == null) return;

        if (event.getAction().equals(SnapshotEvent.SnapshotAction.CREATE)) {
            snapshotAgent.create(util.copy(server, Node.class), event.getFromImage(), event.getSnapshotId());
        }
        else if (event.getAction().equals(SnapshotEvent.SnapshotAction.DELETE)) {
            snapshotAgent.delete(util.copy(server, Node.class), event.getFromImage(), event.getSnapshotId());
        }
        else if (event.getAction().equals(SnapshotEvent.SnapshotAction.REVERT)) {
            snapshotAgent.revert(util.copy(server, Node.class), event.getFromImage(), event.getSnapshotId());
        }
    }
}
