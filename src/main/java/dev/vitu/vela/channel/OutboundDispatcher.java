package dev.vitu.vela.channel;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import dev.vitu.vela.conversation.CustomerNotified;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Sends what was already saved. Runs after the commit, so a rolled back message never reaches the customer. */
@Component
class OutboundDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboundDispatcher.class);

    private final Map<String, OutboundChannel> channels;

    OutboundDispatcher(List<OutboundChannel> channels) {
        this.channels = channels.stream().collect(Collectors.toMap(OutboundChannel::name, Function.identity()));
    }

    @TransactionalEventListener
    void on(CustomerNotified event) {
        OutboundChannel channel = channels.get(event.channel());
        if (channel == null) {
            log.error("No outbound channel named {}", event.channel());
            return;
        }
        channel.deliver(event.address(), event.text());
    }
}
