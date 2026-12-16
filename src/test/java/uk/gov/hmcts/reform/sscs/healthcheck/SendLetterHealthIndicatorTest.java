package uk.gov.hmcts.reform.sscs.healthcheck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.health.contributor.Status;
import uk.gov.hmcts.reform.sscs.client.SendLetterHealthClient;

@ExtendWith(MockitoExtension.class)
class SendLetterHealthIndicatorTest {

    @Mock
    private SendLetterHealthClient sendLetterHealthClient;

    private SendLetterHealthIndicator sendLetterHealthIndicator;

    @BeforeEach
    void setUp() {
        sendLetterHealthIndicator = new SendLetterHealthIndicator(sendLetterHealthClient);
    }

    @Test
    void shouldReportStatusReturnedBySendLetterService() {
        when(sendLetterHealthClient.health()).thenReturn(Map.of("status", "UP"));

        assertThat(sendLetterHealthIndicator.health().getStatus()).isEqualTo(Status.UP);
    }

    @Test
    void shouldReportDownWhenSendLetterServiceIsDown() {
        when(sendLetterHealthClient.health()).thenReturn(Map.of("status", "DOWN"));

        assertThat(sendLetterHealthIndicator.health().getStatus()).isEqualTo(Status.DOWN);
    }

    @Test
    void shouldReportDownWhenResponseHasNoStatus() {
        when(sendLetterHealthClient.health()).thenReturn(Map.of());

        assertThat(sendLetterHealthIndicator.health().getStatus()).isEqualTo(Status.DOWN);
    }

    @Test
    void shouldReportDownWhenCallFails() {
        when(sendLetterHealthClient.health()).thenThrow(new IllegalStateException("connection refused"));

        assertThat(sendLetterHealthIndicator.health().getStatus()).isEqualTo(Status.DOWN);
    }
}
