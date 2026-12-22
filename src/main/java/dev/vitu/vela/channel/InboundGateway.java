package dev.vitu.vela.channel;

import dev.vitu.vela.conversation.Conversations;
import dev.vitu.vela.conversation.Worker;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/** Single entry point for customer messages. Channels translate their own format and call this. */
@Component
public class InboundGateway {

    private final Conversations conversations;
    private final Worker worker;

    public InboundGateway(Conversations conversations, Worker worker) {
        this.conversations = conversations;
        this.worker = worker;
    }

    public void receive(InboundMessage message) {
        try {
            conversations.receive(message).ifPresent(worker::wake);
        } catch (DataIntegrityViolationException e) {
            // Two first messages at once: the other one opened the conversation, so this one finds it now.
            conversations.receive(message).ifPresent(worker::wake);
        }
    }
}
