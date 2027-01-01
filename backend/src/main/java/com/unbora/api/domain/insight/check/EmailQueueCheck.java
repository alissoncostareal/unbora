package com.unbora.api.domain.insight.check;

import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import static com.unbora.api.domain.email.EmailQueueConfig.DEAD_QUEUE;
import static com.unbora.api.domain.email.EmailQueueConfig.QUEUE;

@Component
@Order(3)
class EmailQueueCheck implements SystemCheck {

    private final ObjectProvider<ConnectionFactory> rabbit;
    private final boolean enabled;

    EmailQueueCheck(ObjectProvider<ConnectionFactory> rabbit, @Value("${unbora.rabbit.enabled:false}") boolean enabled) {
        this.rabbit = rabbit;
        this.enabled = enabled;
    }

    @Override
    public String name() {
        return "Fila de e-mails";
    }

    @Override
    public Result check() throws Exception {
        if (!enabled) return Result.off("não configurada");
        try (var connection = rabbit.getObject().createConnection(); var channel = connection.createChannel(false)) {
            return Result.ok(channel.messageCount(QUEUE) + " esperando, " + channel.messageCount(DEAD_QUEUE) + " com erro");
        }
    }
}
