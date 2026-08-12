package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.dto.request.ChatMessageSendRequest;
import site.viosmash.infra.dto.request.ChatSessionCreateRequest;
import site.viosmash.infra.dto.response.ChatMessageResponse;
import site.viosmash.infra.dto.response.ChatSessionResponse;
import site.viosmash.infra.entity.ChatMessage;
import site.viosmash.infra.entity.ChatSession;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.repository.ChatMessageRepository;
import site.viosmash.infra.repository.ChatSessionRepository;
import site.viosmash.infra.util.Util;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final Util util;

    @Transactional
    public ChatSessionResponse createSession(ChatSessionCreateRequest req) {
        User user = util.getUser();
        ChatSession session = new ChatSession();
        session.setUserId(user.getId());
        if (req != null && req.getTitle() != null && !req.getTitle().isBlank()) {
            session.setTitle(req.getTitle());
        }
        session.setStatus(1); // active
        ChatSession saved = chatSessionRepository.save(session);
        return util.copy(saved, ChatSessionResponse.class);
    }

    public List<ChatSessionResponse> getUserSessions() {
        User user = util.getUser();
        List<ChatSession> sessions = chatSessionRepository
                .findAllByUserIdAndStatusGreaterThanEqualOrderByCreatedAtDesc(user.getId(), 0);
        return sessions.stream()
                .map(session -> util.copy(session, ChatSessionResponse.class))
                .toList();
    }

    public List<ChatMessageResponse> getMessages(String sessionId) {
        User user = util.getUser();
        ChatSession session = chatSessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiên chat với id: " + sessionId));

        if (!session.getUserId().equals(user.getId())) {
            throw new IllegalArgumentException("Bạn không có quyền truy cập phiên chat này");
        }

        List<ChatMessage> messages = chatMessageRepository
                .findAllBySessionIdAndStatusGreaterThanEqualOrderByCreatedAtAsc(sessionId, 0);
        return messages.stream()
                .map(msg -> util.copy(msg, ChatMessageResponse.class))
                .toList();
    }

    @Transactional
    public ChatMessageResponse sendMessage(String sessionId, ChatMessageSendRequest req) {
        User user = util.getUser();
        ChatSession session = chatSessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiên chat với id: " + sessionId));

        if (!session.getUserId().equals(user.getId())) {
            throw new IllegalArgumentException("Bạn không có quyền truy cập phiên chat này");
        }

        ChatMessage message = util.copy(req, ChatMessage.class);
        if (message == null) {
            throw new IllegalArgumentException("Dữ liệu tin nhắn không hợp lệ");
        }
        message.setSessionId(sessionId);
        message.setStatus(1); // active

        // Nếu là tin nhắn đầu tiên của user và tiêu đề vẫn đang là mặc định, tự động cập nhật tiêu đề theo nội dung chat
        if ("Cuộc hội thoại mới".equals(session.getTitle()) && "user".equals(req.getSenderRole())) {
            String newTitle = req.getContent().trim();
            if (newTitle.length() > 50) {
                newTitle = newTitle.substring(0, 47) + "...";
            }
            session.setTitle(newTitle);
            chatSessionRepository.save(session);
        }

        ChatMessage saved = chatMessageRepository.save(message);
        return util.copy(saved, ChatMessageResponse.class);
    }

    @Transactional
    public void deleteSession(String sessionId) {
        User user = util.getUser();
        ChatSession session = chatSessionRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiên chat với id: " + sessionId));

        if (!session.getUserId().equals(user.getId())) {
            throw new IllegalArgumentException("Bạn không có quyền xóa phiên chat này");
        }

        session.setStatus(-1); // soft delete
        chatSessionRepository.save(session);
    }
}
