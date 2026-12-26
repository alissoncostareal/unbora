package com.unbora.api.domain.email;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class EmailServiceTest {

    private final RabbitTemplate template = mock(RabbitTemplate.class);

    @SuppressWarnings("unchecked")
    private EmailService service() {
        ObjectProvider<RabbitTemplate> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(template);
        EmailService service = spy(new EmailService());
        ReflectionTestUtils.setField(service, "rabbit", provider);
        ReflectionTestUtils.setField(service, "rabbitEnabled", true);
        ReflectionTestUtils.setField(service, "appUrl", "http://localhost");
        return service;
    }

    @Test
    void poeOEmailNaFila() {
        EmailService service = service();
        service.sendPasswordResetEmail("a@unbora.test", "Ana", "t");
        verify(template).convertAndSend(eq(EmailQueueConfig.QUEUE), any(EmailMessage.class));
        verify(service, never()).deliver(any());
    }

    @Test
    void enviaDiretoQuandoAFilaCai() {
        doThrow(new AmqpException("sem broker")).when(template).convertAndSend(anyString(), any(Object.class));
        EmailService service = service();
        service.sendPasswordResetEmail("a@unbora.test", "Ana", "t");
        verify(service).deliver(any());
    }
}
