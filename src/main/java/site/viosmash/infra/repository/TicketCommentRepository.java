package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.TicketCommentResponse;
import site.viosmash.infra.entity.TicketComment;

import java.util.List;

public interface TicketCommentRepository extends JpaRepository<TicketComment, String> {

    @Query(value = """
         SELECT
            c.id AS id,
            c.ticket_id AS ticketId,
            c.content AS content,
            c.created_at AS createdAt,
            c.created_user AS createdUser,
            u.full_name AS createdUserName,
            CAST(c.images AS CHAR) AS images
         FROM ticket_comment c
             LEFT JOIN user u ON c.created_user = u.id
         WHERE c.ticket_id = :ticketId
         ORDER BY c.created_at ASC
    """, nativeQuery = true)
    List<TicketCommentResponse> findAllByTicketId(String ticketId);

    void deleteAllByTicketId(String ticketId);
}
