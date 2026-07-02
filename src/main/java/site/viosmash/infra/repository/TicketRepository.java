package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.TicketResponse;
import site.viosmash.infra.entity.Ticket;

public interface TicketRepository extends JpaRepository<Ticket, String> {

    @Query("""
         SELECT new site.viosmash.infra.dto.response.TicketResponse(
            t.id, t.title, t.content, t.ticketStatus,
            t.priority, t.category,
            t.createdAt, t.modifiedAt, t.createdUser, u.fullName, t.modifiedBy
         )
         FROM Ticket t
             LEFT JOIN User u ON t.createdUser = u.id
         WHERE (LOWER(t.title) LIKE :keyword
                OR LOWER(t.content) LIKE :keyword)
             AND (:userId IS NULL OR t.createdUser = :userId)
             AND (:ticketStatus IS NULL OR t.ticketStatus = :ticketStatus)
             AND (:category IS NULL OR t.category = :category)
         ORDER BY t.createdAt DESC
    """)
    Page<TicketResponse> findAllByKeyword(Pageable pageable, String keyword, String userId,
                                          Integer ticketStatus, Integer category);

    @Query("""
         SELECT new site.viosmash.infra.dto.response.TicketResponse(
            t.id, t.title, t.content, t.ticketStatus,
            t.priority, t.category,
            t.createdAt, t.modifiedAt, t.createdUser, u.fullName, t.modifiedBy
         )
         FROM Ticket t
             LEFT JOIN User u ON t.createdUser = u.id
         WHERE t.id = :ticketId
    """)
    TicketResponse findOneById(String ticketId);
}
