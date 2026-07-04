package site.viosmash.infra.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Service
public class SseService {

    private final Map<String, List<SseEmitter>> channelEmitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(String channel) {
        SseEmitter emitter = new SseEmitter(Long.MAX_VALUE);

        channelEmitters.computeIfAbsent(channel, k -> new CopyOnWriteArrayList<>()).add(emitter);

        Runnable cleanup = () -> {
            List<SseEmitter> list = channelEmitters.get(channel);
            if (list != null) {
                list.remove(emitter);
                if (list.isEmpty()) {
                    channelEmitters.remove(channel);
                }
            }
        };

        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError((e) -> cleanup.run());

        log.debug("New SSE subscriber for channel [{}]. Total for channel: {}", channel, channelEmitters.getOrDefault(channel, List.of()).size());
        return emitter;
    }

    public void sendEvent(String channel, Object data) {
        List<SseEmitter> channelList = channelEmitters.get(channel);
        if (channelList == null || channelList.isEmpty()) {
            return;
        }

        List<SseEmitter> deadEmitters = new ArrayList<>();
        for (SseEmitter emitter : channelList) {
            try {
                emitter.send(SseEmitter.event().name(channel).data(data));
            } catch (Exception e) {
                deadEmitters.add(emitter);
            }
        }
        channelList.removeAll(deadEmitters);
    }

    @Scheduled(fixedRate = 30_000)
    public void heartbeat() {
        for (List<SseEmitter> list : channelEmitters.values()) {
            List<SseEmitter> dead = new ArrayList<>();
            for (SseEmitter emitter : list) {
                try {
                    emitter.send(SseEmitter.event().name("ping").data("alive"));
                } catch (Exception ex) {
                    dead.add(emitter);
                    try {
                        emitter.complete();
                    } catch (Exception ignored) {
                    }
                }
            }
            list.removeAll(dead);
        }
    }
}


