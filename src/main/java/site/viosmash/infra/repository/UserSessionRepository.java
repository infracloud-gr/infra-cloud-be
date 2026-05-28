package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import site.viosmash.infra.dto.response.UserSessionResponse;
import site.viosmash.infra.entity.UserSession;

import java.util.Optional;

public interface UserSessionRepository extends JpaRepository<UserSession, String> {

    Optional<UserSession> findByRefreshJti(String refreshJti);

    @Query("""
        SELECT new site.viosmash.infra.dto.response.UserSessionResponse(
            us.id, us.userId, u.email, us.loggedInAt, us.remoteIp, us.userAgent
        )
        FROM UserSession us
            JOIN User u ON us.userId = u.id
        WHERE u.status = 1
            AND LOWER(u.email) LIKE :keyword
            AND (:userId IS NULL OR us.userId = :userId)
            AND (:status IS NULL OR us.status = :status)
    """)
    Page<UserSessionResponse> findAllByKeyword(Pageable pageable, String userId, String keyword, Integer status);

    @Query("""
         SELECT new site.viosmash.infra.dto.response.UserSessionResponse(
            us.id, us.userId, u.email, us.loggedInAt, us.remoteIp, us.userAgent
        )
        FROM UserSession us
            JOIN User u ON us.userId = u.id
        WHERE u.status = 1
            AND us.revoked = :revoked
            AND u.id = :userId
            AND us.accessJti = :accessJti
    """)
    UserSessionResponse findByUserAndAccessJtiAndRevoked(@Param("userId") String userId, @Param("accessJti") String accessJti, @Param("revoked") Boolean revoked);
}