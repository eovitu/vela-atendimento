package dev.vitu.vela.channel.web;

import dev.vitu.vela.channel.OutboundChannel;
import org.springframework.stereotype.Component;

/** The browser chat. */
@Component
class WebChannel implements OutboundChannel {

    static final String NAME = "web";

    @Override
    public String name() {
        return NAME;
    }

    /** Nothing to push: the page is told that the conversation changed and reads it from {@link ChatController}. */
    @Override
    public void deliver(String address, String text) {
    }
}
