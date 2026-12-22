package dev.vitu.vela.conversation;

import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.vitu.vela.assistant.Assistant;
import dev.vitu.vela.assistant.Guard;
import dev.vitu.vela.conversation.Conversations.Pending;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Runs the assistant outside the request. One thread is enough: a local model answers one question at a time, and this
 * keeps the messages of a conversation in order.
 */
@Component
public class Worker {

    private static final Logger log = LoggerFactory.getLogger(Worker.class);

    private final ExecutorService executor = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("assistant").factory());
    private final Conversations conversations;
    private final ConversationRepository repository;
    private final Assistant assistant;
    private final Guard guard;

    public Worker(Conversations conversations, ConversationRepository repository, Assistant assistant, Guard guard) {
        this.conversations = conversations;
        this.repository = repository;
        this.assistant = assistant;
        this.guard = guard;
    }

    public void wake(Long conversationId) {
        executor.execute(() -> {
            try {
                process(conversationId);
            } catch (RuntimeException e) {
                log.error("Conversation {} stopped", conversationId, e);
            }
        });
    }

    @EventListener(ApplicationReadyEvent.class)
    void resume() {
        repository.findUnfinished().forEach(this::wake);
    }

    private void process(Long id) {
        Optional<Pending> next;
        while ((next = conversations.nextPending(id)).isPresent()) {
            Pending pending = next.get();
            if (isAnswerToCollection(pending)) {
                conversations.collect(id, pending);
            } else {
                conversations.answer(id, pending, assistant.decide(pending.text()));
            }
        }
        conversations.awaitingSummary(id).ifPresent(c ->
                conversations.saveSummary(id, assistant.summarize(c.getCaseText(), c.getLang())));
    }

    /** While collecting, a question still deserves an answer. The case itself is never read as a question. */
    private boolean isAnswerToCollection(Pending pending) {
        return switch (pending.state()) {
            case ASK_CASE -> true;
            case ASK_NAME, ASK_CONTACT -> Intake.contact(pending.text()).isPresent()
                    || !Intake.asksSomething(pending.text()) && guard.check(pending.text()).isEmpty();
            default -> false;
        };
    }

    @PreDestroy
    void stop() {
        executor.shutdownNow();
    }
}
