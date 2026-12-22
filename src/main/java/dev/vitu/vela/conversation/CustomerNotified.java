package dev.vitu.vela.conversation;

/** A message for the customer was saved and has to be delivered. */
public record CustomerNotified(String channel, String address, String text) {
}
