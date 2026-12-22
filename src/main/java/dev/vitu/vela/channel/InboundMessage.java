package dev.vitu.vela.channel;

/**
 * A customer message, whatever the channel.
 *
 * @param channel    name of the channel, the same as {@link OutboundChannel#name()}
 * @param address    who wrote it: a session id on the web, a phone number on WhatsApp
 * @param externalId id given by the channel, used to ignore redeliveries
 */
public record InboundMessage(String channel, String address, String externalId, String text) {
}
