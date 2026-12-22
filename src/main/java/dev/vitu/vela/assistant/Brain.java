package dev.vitu.vela.assistant;

/** The language model, reduced to the two things it is allowed to do. It never writes to the customer. */
public interface Brain {

    Verdict classify(String customerText);

    /** Short summary for the agent, who also sees the original text. */
    String summarize(String caseText, Lang lang);
}
