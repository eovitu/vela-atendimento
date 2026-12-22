package dev.vitu.vela.conversation;

import java.time.Instant;

import dev.vitu.vela.assistant.Lang;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long conversationId;
    @Enumerated(EnumType.STRING)
    private Author author;
    private String text;
    @Enumerated(EnumType.STRING)
    private Lang lang;
    /** Registered answer this message came from, when there is one. */
    private String faqId;
    private String externalKey;
    /** False while a customer message still waits for the assistant. */
    private boolean handled = true;
    private Instant createdAt = Instant.now();

    protected Message() {
    }

    static Message fromCustomer(Conversation conversation, String text, Lang lang, String externalKey) {
        Message message = new Message(conversation, Author.CUSTOMER, text, lang, null);
        message.externalKey = externalKey;
        message.handled = !conversation.getState().automated();
        return message;
    }

    Message(Conversation conversation, Author author, String text, Lang lang, String faqId) {
        this.conversationId = conversation.getId();
        this.author = author;
        this.text = text;
        this.lang = lang;
        this.faqId = faqId;
    }

    void markHandled() {
        this.handled = true;
    }

    public Long getId() {
        return id;
    }

    public Long getConversationId() {
        return conversationId;
    }

    public Author getAuthor() {
        return author;
    }

    public String getText() {
        return text;
    }

    public Lang getLang() {
        return lang;
    }

    public String getFaqId() {
        return faqId;
    }

    public boolean isHandled() {
        return handled;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
