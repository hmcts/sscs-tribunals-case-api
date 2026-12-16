package uk.gov.hmcts.reform.sscs.healthcheck;

import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;
import uk.gov.hmcts.reform.sscs.client.SendLetterHealthClient;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "send-letter", name = "url")
public class SendLetterHealthIndicator implements HealthIndicator {

    private final SendLetterHealthClient sendLetterHealthClient;

    public SendLetterHealthIndicator(final SendLetterHealthClient sendLetterHealthClient) {
        this.sendLetterHealthClient = sendLetterHealthClient;
    }

    @Override
    public Health health() {
        try {
            final Map<String, Object> response = sendLetterHealthClient.health();
            final Object status = response == null ? null : response.get("status");
            if (status == null) {
                return Health.down().build();
            }
            return Health.status(status.toString()).build();
        } catch (final Exception e) {
            log.error("Error on send letter healthcheck", e);
            return Health.down(e).build();
        }
    }
}
