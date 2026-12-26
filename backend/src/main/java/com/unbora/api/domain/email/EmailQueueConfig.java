package com.unbora.api.domain.email;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "unbora.rabbit.enabled", havingValue = "true")
public class EmailQueueConfig {

    public static final String QUEUE = "unbora.email";
    public static final String DEAD_QUEUE = "unbora.email.erros";

    @Bean
    Queue emailQueue() {
        return QueueBuilder.durable(QUEUE).deadLetterExchange("").deadLetterRoutingKey(DEAD_QUEUE).build();
    }

    /** As mensagens levam links de redefinicao de senha: nao ficam guardadas mais de um dia. */
    @Bean
    Queue emailDeadQueue() {
        return QueueBuilder.durable(DEAD_QUEUE).ttl(24 * 60 * 60 * 1000).build();
    }

    @Bean
    MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
