package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import site.viosmash.infra.entity.ChatSession;

import java.util.List;

@Repository
public interface ChatSessionRepository extends JpaRepository<ChatSession, String> {

    List<ChatSession> findAllByUserIdAndStatusGreaterThanEqualOrderByCreatedAtDesc(String userId, int status);
}
