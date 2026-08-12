package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.TicketResponse;
import site.viosmash.infra.entity.Ticket;

public interface TicketRepository extends JpaRepository<Ticket, String> {

    @Query(value = """
         SELECT
            t.id AS id,
            t.title AS title,
            t.content AS content,
            t.ticket_status AS ticketStatus,
            t.priority AS priority,
            t.category AS category,
            t.created_at AS createdAt,
            t.modified_at AS modifiedAt,
            t.created_user AS createdUser,
            u.full_name AS createdUserName,
            t.modified_by AS modifiedBy,
            CAST(t.images AS CHAR) AS images
         FROM ticket t
             LEFT JOIN user u ON t.created_user = u.id
         WHERE (LOWER(t.title) LIKE :keyword
                OR LOWER(t.content) LIKE :keyword)
             AND (:userId IS NULL OR t.created_user = :userId)
             AND (:ticketStatus IS NULL OR t.ticket_status = :ticketStatus)
             AND (:category IS NULL OR t.category = :category)
         ORDER BY t.created_at DESC
    """, countQuery = """
         SELECT count(t.id)
         FROM ticket t
         WHERE (LOWER(t.title) LIKE :keyword
                OR LOWER(t.content) LIKE :keyword)
             AND (:userId IS NULL OR t.created_user = :userId)
             AND (:ticketStatus IS NULL OR t.ticket_status = :ticketStatus)
             AND (:category IS NULL OR t.category = :category)
    """, nativeQuery = true)
    Page<TicketResponse> findAllByKeyword(Pageable pageable, String keyword, String userId,
                                          Integer ticketStatus, Integer category);

    @Query(value = """
         SELECT
            t.id AS id,
            t.title AS title,
            t.content AS content,
            t.ticket_status AS ticketStatus,
            t.priority AS priority,
            t.category AS category,
            t.created_at AS createdAt,
            t.modified_at AS modifiedAt,
            t.created_user AS createdUser,
            u.full_name AS createdUserName,
            t.modified_by AS modifiedBy,
            CAST(t.images AS CHAR) AS images
         FROM ticket t
             LEFT JOIN user u ON t.created_user = u.id
         WHERE t.id = :ticketId
    """, nativeQuery = true)
    TicketResponse findOneById(String ticketId);

    @Query("SELECT t.ticketStatus, COUNT(t.id) FROM Ticket t WHERE t.status >= 0 GROUP BY t.ticketStatus")
    java.util.List<Object[]> countTicketsByStatus();

    @Query(value = """
        SELECT AVG(TIMESTAMPDIFF(SECOND, created_at, modified_at)) 
        FROM ticket 
        WHERE ticket_status = 3 AND status >= 0
    """, nativeQuery = true)
    Double getAverageClosedResolutionTime();
}
