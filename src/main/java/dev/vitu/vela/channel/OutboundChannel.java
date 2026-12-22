package dev.vitu.vela.channel;

/** Delivers messages to the customer. A WhatsApp integration is one more implementation of this interface. */
public interface OutboundChannel {

    String name();

    void deliver(String address, String text);
}
