package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.ChatMessageSendRequest;
import site.viosmash.infra.dto.request.ChatSessionCreateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.ChatService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/v1/sessions")
    public ResponseEntity<CommonResult<?>> createSession(@RequestBody(required = false) ChatSessionCreateRequest req) {
        return ResponseEntity.ok(CommonResult.success(chatService.createSession(req)));
    }

    @GetMapping("/v1/sessions")
    public ResponseEntity<CommonResult<?>> getSessions() {
        return ResponseEntity.ok(CommonResult.success(chatService.getUserSessions()));
    }

    @GetMapping("/v1/sessions/{sessionId}/messages")
    public ResponseEntity<CommonResult<?>> getMessages(@PathVariable("sessionId") String sessionId) {
        return ResponseEntity.ok(CommonResult.success(chatService.getMessages(sessionId)));
    }

    @PostMapping("/v1/sessions/{sessionId}/messages")
    public ResponseEntity<CommonResult<?>> sendMessage(@PathVariable("sessionId") String sessionId,
                                                       @Valid @RequestBody ChatMessageSendRequest req) {
        return ResponseEntity.ok(CommonResult.success(chatService.sendMessage(sessionId, req)));
    }

    @DeleteMapping("/v1/sessions/{sessionId}")
    public ResponseEntity<CommonResult<?>> deleteSession(@PathVariable("sessionId") String sessionId) {
        chatService.deleteSession(sessionId);
        return ResponseEntity.ok(CommonResult.success(sessionId));
    }
}
