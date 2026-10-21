package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.dto.request.TicketCreateRequest;
import site.viosmash.infra.dto.request.TicketUpdateRequest;
import site.viosmash.infra.dto.response.TicketResponse;
import site.viosmash.infra.entity.Ticket;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.repository.TicketCommentRepository;
import site.viosmash.infra.repository.TicketRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.RoleType;
import site.viosmash.infra.util.enums.TicketStatus;
import java.util.UUID;
import java.util.List;
import java.util.ArrayList;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketRepository ticketRepository;

    private final TicketCommentRepository ticketCommentRepository;

    private final Util util;

    public Ticket create(TicketCreateRequest req) {
        log.info("data: {}", req);
        Ticket ticket = util.copy(req, Ticket.class);
        ticket.setTicketStatus(TicketStatus.OPEN.getValue());
        ticketRepository.save(ticket);
        return ticket;
    }

    public Ticket update(String id, TicketUpdateRequest req) {
        Ticket ticket = this.ticketRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ticket với id: " + id));

        if (req.getTitle() != null && !req.getTitle().isEmpty()) {
            ticket.setTitle(req.getTitle());
        }

        if (req.getContent() != null && !req.getContent().isEmpty()) {
            ticket.setContent(req.getContent());
        }

        if (req.getTicketStatus() != null) {
            ticket.setTicketStatus(req.getTicketStatus());
        }

        if (req.getPriority() != null) {
            ticket.setPriority(req.getPriority());
        }

        if (req.getCategory() != null) {
            ticket.setCategory(req.getCategory());
        }

        if (req.getImages() != null) {
            ticket.setImages(req.getImages());
        }

        this.ticketRepository.save(ticket);
        return ticket;
    }

    @Transactional
    public void deleteById(String ticketId) {
        this.ticketCommentRepository.deleteAllByTicketId(ticketId);
        this.ticketRepository.deleteById(ticketId);
    }

    public Page<TicketResponse> getList(Pageable pageable, String keyword, Integer ticketStatus, Integer category) {
        if (keyword != null && !keyword.isEmpty()) {
            keyword = "%" + keyword.toLowerCase() + "%";
        } else {
            keyword = "%%";
        }

        String userId = null;
        User user = util.getUser();
        if (user.getRoleType().equals(RoleType.USER.getValue())) {
            userId = user.getId();
        }

        return ticketRepository.findAllByKeyword(pageable, keyword, userId, ticketStatus, category);
    }

    public TicketResponse getById(String ticketId) {
        return this.ticketRepository.findOneById(ticketId);
    }
}
