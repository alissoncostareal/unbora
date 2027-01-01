package com.unbora.api.domain.insight.log;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.AppenderBase;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Copia para o registro tudo o que a API escreve no log, de INFO para cima. */
@Component
class LogCapture extends AppenderBase<ILoggingEvent> {

    private static final String OWN_PACKAGE = LogCapture.class.getPackageName();

    private final LogStore logs;

    LogCapture(LogStore logs) {
        this.logs = logs;
    }

    @PostConstruct
    void attach() {
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        setContext(context);
        setName("registro");
        start();
        context.getLogger(Logger.ROOT_LOGGER_NAME).addAppender(this);
    }

    @PreDestroy
    void detach() {
        ((LoggerContext) LoggerFactory.getILoggerFactory()).getLogger(Logger.ROOT_LOGGER_NAME).detachAppender(this);
        stop();
    }

    @Override
    protected void append(ILoggingEvent event) {
        // o proprio registro fica de fora: uma falha ao gravar geraria outra linha, sem fim
        if (!event.getLevel().isGreaterOrEqual(Level.INFO) || event.getLoggerName().startsWith(OWN_PACKAGE)) return;
        LogEntry.Level level = event.getLevel().isGreaterOrEqual(Level.ERROR) ? LogEntry.Level.ERROR
                : event.getLevel().isGreaterOrEqual(Level.WARN) ? LogEntry.Level.WARN : LogEntry.Level.INFO;
        String name = event.getLoggerName();
        logs.add(new LogEntry(LogEntry.Kind.SYSTEM, level, name.substring(name.lastIndexOf('.') + 1), event.getFormattedMessage(),
                event.getThrowableProxy() == null ? null : ThrowableProxyUtil.asString(event.getThrowableProxy()), null, null, null,
                event.getMDCPropertyMap().get(LogEntry.REQUEST_ID)));
    }
}
