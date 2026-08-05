package site.viosmash.infra.service;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.request.PortForwardingRequest;
import site.viosmash.infra.dto.response.PortForwardingResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.Port;
import site.viosmash.infra.entity.PortForwarding;
import site.viosmash.infra.entity.Router;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.mq.event.PortForwardingEvent;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.*;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class PortForwardingService {

    @Getter
    PortForwardingRepository portForwardingRepository;

    @Getter
    VirtualMachineRepository virtualMachineRepository;

    @Getter
    RouterRepository routerRepository;

    ApplicationContext context;

    @Value("${app.cloudflare.domain}")
    @NonFinal
    String appDomain;

    Util util;

    @Transactional
    public PortForwarding create(PortForwardingRequest req) {

        VirtualMachineResponse vm = virtualMachineRepository.findOneById(req.getVmId()).orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + req.getVmId()));

        boolean isExists = portForwardingRepository.findOneByKeyword(vm.getComputeServer().getId(), req.getServerPort(), null, null, null).isPresent();

        if (isExists) {
            throw new IllegalArgumentException("Port: " + req.getServerPort() + " had been used");
        }

        PortForwarding portForwarding = new PortForwarding();
        portForwarding.setServerPort(req.getServerPort());
        portForwarding.setVmPort(req.getVmPort());
        portForwarding.setVmId(req.getVmId());
        portForwarding.setComputeServerId(vm.getComputeServer().getId());
        portForwarding.setIsHttp(req.getIsHttp() != null && req.getIsHttp());
        portForwarding.setStatus(Status.CREATING.getValue());

        if (req.getPrefixDomain() != null && !req.getPrefixDomain().isBlank() && req.getIsHttp()) {
            String formatPrefix = req.getPrefixDomain().trim().toLowerCase();

            if (!formatPrefix.matches("^[a-z0-9]([a-z0-9-]*[a-z0-9])?$")) {
                throw new IllegalArgumentException("Invalid domain prefix.");
            }

            boolean isEmptyDomain = this.portForwardingRepository
                    .findOneByKeyword(null, null, null, null, formatPrefix)
                    .isEmpty();

            if (!isEmptyDomain) {
                throw new IllegalArgumentException("Prefix domain has already existed in system.");
            }
            portForwarding.setPrefixDomain(req.getPrefixDomain());
        }

        refresh(portForwarding.getId(), 0);
        return this.portForwardingRepository.save(portForwarding);
    }

    public Page<PortForwardingResponse> getList(Pageable pageable, String vmId) {
        return this.portForwardingRepository
                .findAllByKeyword(pageable, vmId)
                .map(port -> {
                    PortForwardingResponse response = util.copy(port, PortForwardingResponse.class);
                    response.setDomain(response.getIsHttp() ? port.getPrefixDomain() + "." + appDomain : port.getPrefixDomain());
                    return response;
                });
    }

    public void refresh(String id, int isDelete) {
        PortForwardingEvent event = new PortForwardingEvent();
        event.setPortForwardingId(id);
        event.setIsDelete(isDelete);
        context.publishEvent(event);
    }

    @Transactional
    public void delete(String id) {
        PortForwarding portForwarding = this.portForwardingRepository
                .findById(id)
                .orElseThrow(() -> new IllegalArgumentException("not found port forwarding with id: " + id));
        portForwarding.setStatus(Status.DELETING.getValue());
        this.portForwardingRepository.save(portForwarding);

        refresh(id, 1);
    }
}