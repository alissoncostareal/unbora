package com.unbora.api.domain.email;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "unbora.rabbit.enabled", havingValue = "true")
public class EmailListener {

    private final EmailService emailService;

    public EmailListener(EmailService emailService) {
        this.emailService = emailService;
    }

    @RabbitListener(queues = EmailQueueConfig.QUEUE)
    public void deliver(EmailMessage message) {
        emailService.deliver(message);
    }
}
