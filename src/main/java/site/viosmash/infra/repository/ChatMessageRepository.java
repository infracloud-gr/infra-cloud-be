package site.viosmash.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import site.viosmash.infra.entity.ChatMessage;

import java.util.List;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, String> {

    List<ChatMessage> findAllBySessionIdAndStatusGreaterThanEqualOrderByCreatedAtAsc(String sessionId, int status);

    void deleteAllBySessionId(String sessionId);
}
