package dev.vitu.vela.conversation;

/** Something visible changed. Screens use it as a cue to read the conversation again. */
public record ConversationChanged(Long id, String channel, String address) {
}
