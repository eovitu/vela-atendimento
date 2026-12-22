package dev.vitu.vela.conversation;

public enum State {
    BOT, ASK_NAME, ASK_CONTACT, ASK_CASE, WAITING, HUMAN, CLOSED;

    /** The assistant still talks to the customer. */
    public boolean automated() {
        return this == BOT || collecting();
    }

    public boolean collecting() {
        return this == ASK_NAME || this == ASK_CONTACT || this == ASK_CASE;
    }
}
