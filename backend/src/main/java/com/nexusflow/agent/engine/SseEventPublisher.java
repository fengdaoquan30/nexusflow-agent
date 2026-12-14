package com.nexusflow.agent.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexusflow.agent.domain.dto.AgentEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
public class SseEventPublisher {

    private final SseEmitter emitter;
    private final ObjectMapper objectMapper;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public SseEventPublisher(SseEmitter emitter, ObjectMapper objectMapper) {
        this.emitter = emitter;
        this.objectMapper = objectMapper;
        this.emitter.onCompletion(() -> closed.set(true));
        this.emitter.onTimeout(() -> closed.set(true));
        this.emitter.onError(ex -> closed.set(true));
    }

    public synchronized void publish(AgentEvent event) {
        if (closed.get()) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(event);
            emitter.send(SseEmitter.event()
                    .name(event.getType())
                    .data(json, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException ex) {
            closed.set(true);
            log.debug("SSE client disconnected during publish: {}", ex.getMessage());
        }
    }

    public synchronized void complete() {
        if (closed.compareAndSet(false, true)) {
            try {
                emitter.complete();
            } catch (Exception ignored) {
            }
        }
    }

    public synchronized void completeWithError(Throwable ex) {
        if (closed.compareAndSet(false, true)) {
            try {
                emitter.completeWithError(ex);
            } catch (Exception ignored) {
            }
        }
    }
}
