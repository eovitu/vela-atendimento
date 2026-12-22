package dev.vitu.vela.assistant;

import java.util.List;

/**
 * What the customer wants. {@code answers} are ids of the list to send, in order. A message with two questions may have
 * answers and still need a person.
 */
public record Verdict(Intent intent, List<String> answers) {

    public static Verdict of(Intent intent) {
        return new Verdict(intent, List.of());
    }

    public static Verdict faq(String id) {
        return new Verdict(Intent.FAQ, List.of(id));
    }
}
