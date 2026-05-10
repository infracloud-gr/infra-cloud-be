package site.viosmash.infra.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.viosmash.infra.dto.response.SSHKeyResponse;
import site.viosmash.infra.entity.SSHKey;


public interface SSHKeyRepository extends JpaRepository<SSHKey, String> {

    @Query("""
        SELECT new site.viosmash.infra.dto.response.SSHKeyResponse(
            k.id, k.name, k.privateKey, k.publicKey, k.createdAt
        )
        FROM SSHKey k
        WHERE LOWER(k.name) LIKE :keyword
            AND (:userId IS NULL OR k.createdUser = :userId)
    """)
    Page<SSHKeyResponse> findAllByKeyword(Pageable pageable, String keyword, String userId);


    @Query("""
        SELECT new site.viosmash.infra.dto.response.SSHKeyResponse(
            k.id, k.name, k.privateKey, k.publicKey, k.createdAt
        )
        FROM SSHKey k
        WHERE k.id = :id
    """)
    SSHKeyResponse findOneById(String id);
}