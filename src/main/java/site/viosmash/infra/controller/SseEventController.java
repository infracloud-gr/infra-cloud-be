package site.viosmash.infra.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import site.viosmash.infra.service.SseService;

@RestController
@RequestMapping("/api/sse-event")
@RequiredArgsConstructor
public class SseEventController {

    private final SseService service;

    @GetMapping("/v1/subscribe/{channel}")
    public SseEmitter subscribe(@PathVariable String channel) {
        return service.subscribe(channel);
    }
}
