package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.UserResponse;
import site.viosmash.infra.entity.User;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, String> {

    @Query("""
        SELECT u
        FROM User u
        WHERE u.email = :email
            AND (:status IS NULL OR u.status = :status)
    """)
    Optional<User> findByEmailAndStatus(String email, Integer status);

    @Query("""
         SELECT new site.viosmash.infra.dto.response.UserResponse(
            u.id, u.email, u.fullName, u.avatar, u.roleType, u.status
         )
         FROM User u
         WHERE (LOWER(u.fullName) LIKE :keyword
                  OR LOWER(u.email) LIKE :keyword)
            AND (:roleType IS NULL OR u.roleType = :roleType)
            AND (:status IS NULL OR u.status = :status)
    """)
    Page<UserResponse> findAllByKeyword(Pageable pageable, String keyword, Integer roleType, Integer status);

    @Query("""
        SELECT COUNT(u.id)
        FROM User u
        WHERE u.status = :status
            AND (:userId IS NULL OR u.id = :userId)
    """)
    Integer countByStatus(Integer status, String userId);
}