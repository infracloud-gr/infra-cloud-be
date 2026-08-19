package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.TicketCommentCreateRequest;
import site.viosmash.infra.dto.response.TicketCommentResponse;
import site.viosmash.infra.entity.Ticket;
import site.viosmash.infra.entity.TicketComment;
import site.viosmash.infra.repository.TicketCommentRepository;
import site.viosmash.infra.repository.TicketRepository;
import site.viosmash.infra.util.enums.TicketStatus;
import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.util.enums.Module;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TicketCommentService {

    private final TicketCommentRepository ticketCommentRepository;

    private final TicketRepository ticketRepository;

    @LogActivity(action = Action.CREATE, module = Module.TICKET, description = "Thêm bình luận vào vé hỗ trợ #{#ticketId}")
    public TicketComment create(String ticketId, TicketCommentCreateRequest req) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ticket với id: " + ticketId));

        if (ticket.getTicketStatus() == TicketStatus.CLOSED.getValue()) {
            throw new IllegalArgumentException("Không thể thêm bình luận vào ticket đã đóng");
        }

        TicketComment comment = new TicketComment();
        comment.setTicketId(ticketId);
        comment.setContent(req.getContent());
        if (req.getImages() != null) {
            comment.setImages(req.getImages());
        }
        ticketCommentRepository.save(comment);
        return comment;
    }

    public List<TicketCommentResponse> getByTicketId(String ticketId) {
        return ticketCommentRepository.findAllByTicketId(ticketId);
    }
}
