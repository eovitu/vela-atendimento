package dev.vitu.vela;

import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import dev.vitu.vela.channel.InboundGateway;
import dev.vitu.vela.channel.InboundMessage;
import dev.vitu.vela.conversation.Author;
import dev.vitu.vela.conversation.Conversation;
import dev.vitu.vela.conversation.ConversationRepository;
import dev.vitu.vela.conversation.Conversations;
import dev.vitu.vela.conversation.Message;
import dev.vitu.vela.conversation.MessageRepository;
import dev.vitu.vela.conversation.State;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

/** Whole application with a real database. Only the model is simulated. */
@SpringBootTest
@ActiveProfiles("test")
@Import(IntegrationTest.Simulated.class)
public abstract class IntegrationTest {

    @TestConfiguration
    static class Simulated {
        @Bean
        @Primary
        FakeBrain fakeBrain() {
            return new FakeBrain();
        }
    }

    @Autowired
    protected FakeBrain brain;
    @Autowired
    protected InboundGateway gateway;
    @Autowired
    protected Conversations conversations;
    @Autowired
    protected ConversationRepository repository;
    @Autowired
    protected MessageRepository messages;

    /** A new customer for each test, so tests do not share conversations. */
    protected final String customer = UUID.randomUUID().toString();

    @BeforeEach
    void resetModel() {
        brain.reset();
    }

    protected void send(String text) {
        send(UUID.randomUUID().toString(), text);
    }

    protected void send(String externalId, String text) {
        gateway.receive(new InboundMessage("web", customer, externalId, text));
    }

    /** Sends and waits for the assistant to finish. */
    protected void say(String text) {
        send(text);
        settle();
    }

    protected void settle() {
        await().atMost(Duration.ofSeconds(5)).pollInterval(Duration.ofMillis(10)).until(() ->
                messages.findByConversationIdAndHandledFalse(current().getId()).isEmpty() && !current().isSummaryPending());
    }

    protected Conversation current() {
        return repository.findFirstByChannelAndAddressOrderByIdDesc("web", customer).orElseThrow();
    }

    protected State state() {
        return current().getState();
    }

    protected List<Message> thread() {
        return messages.findByConversationIdOrderByIdAsc(current().getId());
    }

    protected List<String> written(Author author) {
        return thread().stream().filter(m -> m.getAuthor() == author).map(Message::getText).toList();
    }

    protected String lastReply() {
        return written(Author.BOT).getLast();
    }
}
