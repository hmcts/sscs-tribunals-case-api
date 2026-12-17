package uk.gov.hmcts.reform.sscs.util;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.core.read.ListAppender;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.slf4j.LoggerFactory;

public class LogCaptureExtension implements BeforeEachCallback, AfterEachCallback {

    private final Class<?> loggerClass;
    private ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender;

    public LogCaptureExtension(Class<?> loggerClass) {
        this.loggerClass = loggerClass;
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        appender = new ListAppender<>();
        appender.start();

        Logger logger = (Logger) LoggerFactory.getLogger(loggerClass);
        logger.addAppender(appender);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        Logger logger = (Logger) LoggerFactory.getLogger(loggerClass);
        logger.detachAppender(appender);
    }

    public LogCaptureExtension assertLogContains(String message, Level level) {
        return assertLogMatches(message, level, formattedMessage -> formattedMessage.contains(message));
    }

    public LogCaptureExtension assertLogContainsExactly(final String message, final Level level) {
        return assertLogMatches(message, level, formattedMessage -> formattedMessage.equals(message));
    }

    private LogCaptureExtension assertLogMatches(final String message, final Level level,
                                                 final Predicate<String> matcher) {
        final boolean found = appender.list.stream()
            .anyMatch(event -> event.getLevel().equals(level) && matcher.test(event.getFormattedMessage()));

        if (!found) {
            final String actualLogs = appender.list.stream()
                .map(event -> "[" + event.getLevel() + "] " + event.getFormattedMessage())
                .collect(Collectors.joining("\n"));
            throw new AssertionError(
                "Expected log not found: \n[" + level + "] " + message + ". \nActual logs found: \n" + actualLogs);
        }
        return this;
    }

    public LogCaptureExtension assertLogDoesNotContain(String message, Level level) {
        boolean found = appender.list.stream()
            .anyMatch(event -> event.getLevel().equals(level) && event.getFormattedMessage().contains(message));

        if (found) {
            throw new AssertionError("Unexpected log found: [" + level + "] " + message);
        }
        return this;
    }
}
