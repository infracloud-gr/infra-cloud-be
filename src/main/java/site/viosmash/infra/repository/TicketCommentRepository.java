package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.TicketCommentResponse;
import site.viosmash.infra.entity.TicketComment;

import java.util.List;

public interface TicketCommentRepository extends JpaRepository<TicketComment, String> {

    @Query("""
         SELECT new site.viosmash.infra.dto.response.TicketCommentResponse(
            c.id, c.ticketId, c.content, c.createdAt, c.createdUser, u.fullName
         )
         FROM TicketComment c
             LEFT JOIN User u ON c.createdUser = u.id
         WHERE c.ticketId = :ticketId
         ORDER BY c.createdAt ASC
    """)
    List<TicketCommentResponse> findAllByTicketId(String ticketId);

    void deleteAllByTicketId(String ticketId);
}
