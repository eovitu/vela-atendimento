package dev.vitu.vela.conversation;

import dev.vitu.vela.assistant.Intent;

/** Why the assistant called a person. */
public enum Reason {
    ADVICE, NOT_LISTED, REQUESTED, AI_UNAVAILABLE;

    static Reason from(Intent intent) {
        return switch (intent) {
            case ADVICE -> ADVICE;
            case UNKNOWN -> NOT_LISTED;
            case HUMAN_REQUEST -> REQUESTED;
            case FAILED -> AI_UNAVAILABLE;
            default -> throw new IllegalArgumentException(intent + " does not call a person");
        };
    }
}
