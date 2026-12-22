package dev.vitu.vela.desk;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import dev.vitu.vela.assistant.Lang;
import dev.vitu.vela.conversation.Author;
import dev.vitu.vela.conversation.Conversation;
import dev.vitu.vela.conversation.ConversationRepository;
import dev.vitu.vela.conversation.Conversations;
import dev.vitu.vela.conversation.Message;
import dev.vitu.vela.conversation.MessageRepository;
import dev.vitu.vela.conversation.NotFoundException;
import dev.vitu.vela.conversation.Reason;
import dev.vitu.vela.conversation.State;
import dev.vitu.vela.live.LiveUpdates;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** What the agents see and do. */
@RestController
@RequestMapping("/api/desk")
class DeskController {

    record Claim(@NotBlank @Size(max = 60) String agent) {
    }

    record Reply(@NotBlank @Size(max = 60) String agent, @NotBlank @Size(max = 1000) String text) {
    }

    record Card(Long id, State state, Lang lang, Reason reason, String name, String contact, String caseText,
            String summary, boolean summaryPending, String agent, Instant since, String lastText) {
    }

    record DeskMessage(Long id, Author author, String text, Instant at) {
    }

    record Details(Card card, List<DeskMessage> messages) {
    }

    private final Conversations actions;
    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final LiveUpdates live;

    DeskController(Conversations actions, ConversationRepository conversations, MessageRepository messages, LiveUpdates live) {
        this.actions = actions;
        this.conversations = conversations;
        this.messages = messages;
        this.live = live;
    }

    @GetMapping("/conversations")
    List<Card> list() {
        List<Conversation> open = conversations.findByStateInOrderByIdAsc(EnumSet.complementOf(EnumSet.of(State.CLOSED)));
        Map<Long, Message> last = messages.findLastOfEach(open.stream().map(Conversation::getId).toList()).stream()
                .collect(Collectors.toMap(Message::getConversationId, Function.identity()));
        return open.stream().map(c -> card(c, last.get(c.getId()))).toList();
    }

    @GetMapping("/conversations/{id}")
    Details read(@PathVariable Long id) {
        Conversation c = conversations.findById(id).orElseThrow(() -> new NotFoundException("No conversation " + id));
        List<Message> all = messages.findByConversationIdOrderByIdAsc(id);
        return new Details(card(c, all.isEmpty() ? null : all.getLast()),
                all.stream().map(m -> new DeskMessage(m.getId(), m.getAuthor(), m.getText(), m.getCreatedAt())).toList());
    }

    @PostMapping("/conversations/{id}/claim")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void claim(@PathVariable Long id, @Valid @RequestBody Claim body) {
        actions.claim(id, body.agent());
    }

    @PostMapping("/conversations/{id}/messages")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reply(@PathVariable Long id, @Valid @RequestBody Reply body) {
        actions.reply(id, body.agent(), body.text().strip());
    }

    @PostMapping("/conversations/{id}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@PathVariable Long id, @Valid @RequestBody Claim body) {
        actions.close(id, body.agent());
    }

    @GetMapping("/events")
    SseEmitter events() {
        return live.openDesk();
    }

    private static Card card(Conversation c, Message last) {
        return new Card(c.getId(), c.getState(), c.getLang(), c.getReason(), c.getCustomerName(), c.getContact(),
                c.getCaseText(), c.getSummary(), c.isSummaryPending(), c.getAgent(),
                c.getWaitingSince() == null ? c.getCreatedAt() : c.getWaitingSince(), last == null ? null : last.getText());
    }
}
