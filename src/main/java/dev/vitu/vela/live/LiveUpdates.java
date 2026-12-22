package dev.vitu.vela.live;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import dev.vitu.vela.conversation.ConversationChanged;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Tells open screens that something changed, without sending the content. The screen then reads the current state, so a
 * lost or repeated event never leaves it wrong.
 */
@Component
public class LiveUpdates {

    private static final String DESK = "desk";
    private static final long FIVE_MINUTES = 300_000;

    /** One open page. Changes that arrive while a notice is on its way are covered by that same notice. */
    private record Screen(SseEmitter emitter, AtomicBoolean queued) {
    }

    // A browser that stops reading only blocks its own thread, never the conversation.
    private final ExecutorService senders = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<String, Set<Screen>> screens = new ConcurrentHashMap<>();

    public SseEmitter openDesk() {
        return open(DESK);
    }

    public SseEmitter openChat(String channel, String address) {
        return open(channel + ":" + address);
    }

    @TransactionalEventListener
    void on(ConversationChanged event) {
        ping(DESK);
        ping(event.channel() + ":" + event.address());
    }

    private SseEmitter open(String topic) {
        SseEmitter emitter = new SseEmitter(FIVE_MINUTES); // the browser reconnects by itself
        Screen screen = new Screen(emitter, new AtomicBoolean());
        screens.compute(topic, (t, open) -> {
            Set<Screen> set = open == null ? ConcurrentHashMap.newKeySet() : open;
            set.add(screen);
            return set;
        });
        Runnable forget = () -> screens.computeIfPresent(topic, (t, open) -> {
            open.remove(screen);
            return open.isEmpty() ? null : open;
        });
        emitter.onCompletion(forget);
        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> forget.run());
        notify(screen); // flushes the headers, so the browser knows it is connected
        return emitter;
    }

    private void ping(String topic) {
        screens.getOrDefault(topic, Set.of()).forEach(this::notify);
    }

    private void notify(Screen screen) {
        if (screen.queued().compareAndSet(false, true)) {
            senders.execute(() -> {
                screen.queued().set(false);
                try {
                    screen.emitter().send(SseEmitter.event().name("changed").data(""));
                } catch (IOException | IllegalStateException e) {
                    screen.emitter().completeWithError(e);
                }
            });
        }
    }

    @PreDestroy
    void stop() {
        senders.shutdownNow();
    }
}
