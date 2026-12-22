package dev.vitu.vela.conversation;

import java.util.Objects;
import java.util.Optional;

import dev.vitu.vela.assistant.FaqCatalog;
import dev.vitu.vela.assistant.Intent;
import dev.vitu.vela.assistant.Lang;
import dev.vitu.vela.assistant.Verdict;
import dev.vitu.vela.channel.InboundMessage;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rules of the conversation. Every method that writes locks the conversation first, and nothing here calls the model,
 * so no transaction waits for it.
 */
@Service
public class Conversations {

    /** One customer cannot fill the queue that everybody shares. */
    static final int MAX_PENDING = 10;

    /** A customer message still waiting for the assistant. */
    public record Pending(Long messageId, State state, String text, Lang lang) {
    }

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final FaqCatalog catalog;
    private final ApplicationEventPublisher events;

    public Conversations(ConversationRepository conversations, MessageRepository messages, FaqCatalog catalog,
            ApplicationEventPublisher events) {
        this.conversations = conversations;
        this.messages = messages;
        this.catalog = catalog;
        this.events = events;
    }

    /** Saves the message. Returns the conversation when the assistant has work to do. */
    @Transactional
    public Optional<Long> receive(InboundMessage in) {
        String openKey = Conversation.openKey(in.channel(), in.address());
        String externalKey = openKey + ":" + in.externalId();
        if (messages.existsByExternalKey(externalKey)) {
            return Optional.empty();
        }
        Conversation c = conversations.lockOpen(openKey).orElseGet(() -> open(in));
        if (messages.countByConversationIdAndHandledFalse(c.getId()) >= MAX_PENDING) {
            throw new TooManyMessagesException();
        }
        c.speak(Lang.detect(in.text(), c.getLang()));
        Message message = messages.save(Message.fromCustomer(c, in.text(), c.getLang(), externalKey));
        changed(c);
        return message.isHandled() ? Optional.empty() : Optional.of(c.getId());
    }

    private Conversation open(InboundMessage in) {
        Lang known = conversations.findFirstByChannelAndAddressOrderByIdDesc(in.channel(), in.address())
                .map(Conversation::getLang).orElse(Lang.PT);
        return conversations.saveAndFlush(new Conversation(in.channel(), in.address(), known));
    }

    @Transactional(readOnly = true)
    public Optional<Pending> nextPending(Long id) {
        return messages.findFirstByConversationIdAndHandledFalseOrderByIdAsc(id)
                .map(m -> new Pending(m.getId(), conversations.findById(id).orElseThrow().getState(), m.getText(), m.getLang()));
    }

    /**
     * Answers a pending message. Does nothing when the message was already handled, which is what happens when an agent
     * takes over while the model is still thinking.
     */
    @Transactional
    public void answer(Long id, Pending pending, Verdict verdict) {
        Conversation c = lock(id);
        if (!take(c, pending)) {
            return;
        }
        Lang lang = pending.lang(); // the customer may have switched language in a newer message
        for (String faqId : verdict.answers()) {
            say(c, Author.BOT, catalog.find(faqId).orElseThrow().answer().in(lang), lang, faqId);
        }
        switch (verdict.intent()) {
            case FAQ -> {
            }
            case GREETING -> {
                if (!c.getState().collecting()) {
                    say(c, Author.BOT, Replies.greeting(lang), lang);
                }
            }
            case MANIPULATION -> {
                if (!c.getState().collecting()) {
                    say(c, Author.BOT, Replies.manipulation(lang), lang);
                }
            }
            case OFF_TOPIC -> {
                if (!c.getState().collecting()) {
                    say(c, Author.BOT, Replies.offTopic(lang), lang);
                }
            }
            case ADVICE, UNKNOWN, HUMAN_REQUEST, FAILED -> {
                if (!c.getState().collecting()) {
                    c.startCollection(Reason.from(verdict.intent()));
                    say(c, Author.BOT, Replies.handoff(lang, c.getReason()), lang);
                    changed(c);
                    return;
                }
            }
        }
        if (c.getState().collecting()) {
            say(c, Author.BOT, question(c.getState(), lang), lang);
        }
        changed(c);
    }

    /** Treats a pending message as the answer to the current collection question. */
    @Transactional
    public void collect(Long id, Pending pending) {
        Conversation c = lock(id);
        if (!take(c, pending)) {
            return;
        }
        Lang lang = pending.lang();
        String text = pending.text();
        switch (c.getState()) {
            case ASK_NAME -> {
                Optional<String> name = Intake.refuses(text) ? Optional.empty() : Intake.name(text);
                if (name.isPresent() || giveUp(c, text)) {
                    c.saveName(name.orElse(null));
                    say(c, Author.BOT, Replies.askContact(lang, c.getCustomerName()), lang);
                } else {
                    say(c, Author.BOT, Replies.retry(lang, Replies.askName(lang)), lang);
                }
            }
            case ASK_CONTACT -> {
                Optional<String> contact = Intake.contact(text);
                if (contact.isPresent() || giveUp(c, text)) {
                    c.saveContact(contact.orElse(null));
                    say(c, Author.BOT, Replies.askCase(lang), lang);
                } else {
                    say(c, Author.BOT, Replies.retry(lang, Replies.askContact(lang)), lang);
                }
            }
            case ASK_CASE -> {
                c.saveCase(text);
                silenceAssistant(c);
                say(c, Author.BOT, Replies.waiting(lang), lang);
            }
            default -> throw new IllegalStateException("Not collecting: " + c.getState());
        }
        changed(c);
    }

    /** The customer refused, or the second try was also unreadable. The person who takes over can ask again. */
    private static boolean giveUp(Conversation c, String text) {
        return Intake.refuses(text) || c.countAttempt() >= 2;
    }

    private static String question(State state, Lang lang) {
        return switch (state) {
            case ASK_NAME -> Replies.askName(lang);
            case ASK_CONTACT -> Replies.askContact(lang);
            default -> Replies.askCase(lang);
        };
    }

    @Transactional(readOnly = true)
    public Optional<Conversation> awaitingSummary(Long id) {
        return conversations.findById(id).filter(Conversation::isSummaryPending);
    }

    @Transactional
    public void saveSummary(Long id, String summary) {
        Conversation c = lock(id);
        c.saveSummary(summary);
        changed(c);
    }

    @Transactional
    public void claim(Long id, String agent) {
        Conversation c = lock(id);
        if (c.getState() == State.HUMAN || c.getState() == State.CLOSED) {
            throw new ConflictException("Conversation is already " + c.getState());
        }
        c.claim(agent);
        silenceAssistant(c);
        say(c, Author.SYSTEM, Replies.claimed(c.getLang(), agent), c.getLang());
        changed(c);
    }

    @Transactional
    public void reply(Long id, String agent, String text) {
        Conversation c = lockOwned(id, agent);
        say(c, Author.AGENT, text, c.getLang());
        changed(c);
    }

    @Transactional
    public void close(Long id, String agent) {
        Conversation c = lockOwned(id, agent);
        c.close();
        say(c, Author.SYSTEM, Replies.closed(c.getLang()), c.getLang());
        changed(c);
    }

    private Conversation lockOwned(Long id, String agent) {
        Conversation c = lock(id);
        if (c.getState() != State.HUMAN || !Objects.equals(c.getAgent(), agent)) {
            throw new ConflictException("Conversation is not with " + agent);
        }
        return c;
    }

    private Conversation lock(Long id) {
        return conversations.lock(id).orElseThrow(() -> new NotFoundException("No conversation " + id));
    }

    /** Marks the message as handled. False when somebody else already did, or the state moved on. */
    private boolean take(Conversation c, Pending pending) {
        Message message = messages.findById(pending.messageId()).orElseThrow();
        if (message.isHandled() || c.getState() != pending.state()) {
            return false;
        }
        message.markHandled();
        return true;
    }

    private void silenceAssistant(Conversation c) {
        messages.findByConversationIdAndHandledFalse(c.getId()).forEach(Message::markHandled);
    }

    private void say(Conversation c, Author author, String text, Lang lang) {
        say(c, author, text, lang, null);
    }

    private void say(Conversation c, Author author, String text, Lang lang, String faqId) {
        messages.save(new Message(c, author, text, lang, faqId));
        events.publishEvent(new CustomerNotified(c.getChannel(), c.getAddress(), text));
    }

    private void changed(Conversation c) {
        events.publishEvent(new ConversationChanged(c.getId(), c.getChannel(), c.getAddress()));
    }
}
