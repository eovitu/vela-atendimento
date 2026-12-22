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
public class Conversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String channel;
    private String address;
    private String openKey;
    @Enumerated(EnumType.STRING)
    private State state = State.BOT;
    @Enumerated(EnumType.STRING)
    private Lang lang;
    @Enumerated(EnumType.STRING)
    private Reason reason;
    private String customerName;
    private String contact;
    private String caseText;
    private String summary;
    private boolean summaryPending;
    /** Invalid answers to the current collection question. */
    private int attempts;
    private String agent;
    private Instant createdAt = Instant.now();
    private Instant waitingSince;

    protected Conversation() {
    }

    Conversation(String channel, String address, Lang lang) {
        this.channel = channel;
        this.address = address;
        this.openKey = openKey(channel, address);
        this.lang = lang;
    }

    static String openKey(String channel, String address) {
        return channel + ":" + address;
    }

    void speak(Lang lang) {
        this.lang = lang;
    }

    void startCollection(Reason reason) {
        this.reason = reason;
        moveTo(State.ASK_NAME);
    }

    void saveName(String name) {
        this.customerName = name;
        moveTo(State.ASK_CONTACT);
    }

    void saveContact(String contact) {
        this.contact = contact;
        moveTo(State.ASK_CASE);
    }

    void saveCase(String caseText) {
        this.caseText = caseText;
        this.summaryPending = true;
        this.waitingSince = Instant.now();
        moveTo(State.WAITING);
    }

    int countAttempt() {
        return ++attempts;
    }

    void saveSummary(String summary) {
        this.summary = summary;
        this.summaryPending = false;
    }

    void claim(String agent) {
        this.agent = agent;
        moveTo(State.HUMAN);
    }

    void close() {
        this.openKey = null;
        moveTo(State.CLOSED);
    }

    private void moveTo(State next) {
        this.state = next;
        this.attempts = 0;
    }

    public Long getId() {
        return id;
    }

    public String getChannel() {
        return channel;
    }

    public String getAddress() {
        return address;
    }

    public State getState() {
        return state;
    }

    public Lang getLang() {
        return lang;
    }

    public Reason getReason() {
        return reason;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getContact() {
        return contact;
    }

    public String getCaseText() {
        return caseText;
    }

    public String getSummary() {
        return summary;
    }

    public boolean isSummaryPending() {
        return summaryPending;
    }

    public String getAgent() {
        return agent;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getWaitingSince() {
        return waitingSince;
    }
}
