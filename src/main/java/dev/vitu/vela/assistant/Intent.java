package dev.vitu.vela.assistant;

public enum Intent {
    /** One registered question matches. */
    FAQ,
    GREETING,
    HUMAN_REQUEST,
    /** Asks for immigration advice, chances or a promise. */
    ADVICE,
    /** Tries to change the rules of the assistant, or asks for passwords, internal data or data of other people. */
    MANIPULATION,
    /** Nothing to do with the company: maths, trivia, poems. */
    OFF_TOPIC,
    /** About the company or its subject, but not on the list. */
    UNKNOWN,
    /** The model was offline, slow or answered something invalid. Never produced by the model itself. */
    FAILED
}
