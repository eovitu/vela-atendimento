package dev.vitu.vela.channel.web;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import dev.vitu.vela.assistant.FaqCatalog;
import dev.vitu.vela.assistant.Lang;
import dev.vitu.vela.channel.InboundGateway;
import dev.vitu.vela.channel.InboundMessage;
import dev.vitu.vela.conversation.Author;
import dev.vitu.vela.conversation.Conversation;
import dev.vitu.vela.conversation.ConversationRepository;
import dev.vitu.vela.conversation.Message;
import dev.vitu.vela.conversation.MessageRepository;
import dev.vitu.vela.conversation.State;
import dev.vitu.vela.live.LiveUpdates;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** HTTP side of the browser chat. The session id is random and works as the customer's key to the conversation. */
@RestController
@RequestMapping("/api/chat")
class ChatController {

    record NewMessage(@NotNull UUID id, @NotBlank @Size(max = 1000) String text) {
    }

    record ChatMessage(Long id, Author author, String text, String topic, Instant at) {
    }

    record Chat(State state, String agent, boolean typing, List<ChatMessage> messages) {
    }

    record Suggestion(String topic, String question) {
    }

    private final InboundGateway gateway;
    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final FaqCatalog catalog;
    private final LiveUpdates live;

    ChatController(InboundGateway gateway, ConversationRepository conversations, MessageRepository messages,
            FaqCatalog catalog, LiveUpdates live) {
        this.gateway = gateway;
        this.conversations = conversations;
        this.messages = messages;
        this.catalog = catalog;
        this.live = live;
    }

    @GetMapping("/suggestions")
    List<Suggestion> suggestions(@RequestParam(defaultValue = "PT") Lang lang) {
        return catalog.all().stream().map(f -> new Suggestion(f.topic().in(lang), f.question().in(lang))).toList();
    }

    @GetMapping("/{session}")
    Chat read(@PathVariable UUID session) {
        return conversations.findFirstByChannelAndAddressOrderByIdDesc(WebChannel.NAME, session.toString())
                .map(this::view).orElseGet(() -> new Chat(State.BOT, null, false, List.of()));
    }

    @PostMapping("/{session}/messages")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void send(@PathVariable UUID session, @Valid @RequestBody NewMessage message) {
        gateway.receive(new InboundMessage(WebChannel.NAME, session.toString(), message.id().toString(), message.text().strip()));
    }

    @GetMapping("/{session}/events")
    SseEmitter events(@PathVariable UUID session) {
        return live.openChat(WebChannel.NAME, session.toString());
    }

    private Chat view(Conversation c) {
        List<Message> all = messages.findByConversationIdOrderByIdAsc(c.getId());
        boolean typing = all.stream().anyMatch(m -> !m.isHandled());
        return new Chat(c.getState(), c.getAgent(), typing, all.stream()
                .map(m -> new ChatMessage(m.getId(), m.getAuthor(), m.getText(), topic(m), m.getCreatedAt()))
                .toList());
    }

    private String topic(Message message) {
        return message.getFaqId() == null ? null
                : catalog.find(message.getFaqId()).map(f -> f.topic().in(message.getLang())).orElse(null);
    }
}
