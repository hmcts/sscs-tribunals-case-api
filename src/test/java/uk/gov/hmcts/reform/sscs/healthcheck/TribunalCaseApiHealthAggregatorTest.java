package uk.gov.hmcts.reform.sscs.healthcheck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.openMocks;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthContributors;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;

public class TribunalCaseApiHealthAggregatorTest {

    private TribunalCaseApiHealthAggregator tribunalCaseApiHealthAggregator;

    @BeforeEach
    public void setUp() {
        openMocks(this);
        tribunalCaseApiHealthAggregator = new TribunalCaseApiHealthAggregator();
    }

    @Test
    public void shouldReturnOverallHealthUpWithWhenSoftCheckHealthIsDown() {
        //Given
        HealthIndicator mockCoreCaseData = mock(HealthIndicator.class);
        HealthIndicator mockDocumentManagement = mock(HealthIndicator.class);
        when(mockCoreCaseData.health()).thenReturn(Health.up().build());
        when(mockDocumentManagement.health()).thenReturn(Health.down().build());

        List<HealthContributors.Entry> namedContributors = new ArrayList<>();
        namedContributors.add(new HealthContributors.Entry("coreCaseData", mockCoreCaseData));
        namedContributors.add(new HealthContributors.Entry("documentManagement", mockDocumentManagement));

        // when
        Status actual = tribunalCaseApiHealthAggregator.getAggregateStatus();

        // then
        assertThat(actual).isEqualTo(Health.up().build().getStatus());
    }

    @Test
    public void shouldReturnOverallHealthUpWhenHardCheckHealthIsDown() {
        //Given
        HealthIndicator mockCoreCaseData = mock(HealthIndicator.class);
        HealthIndicator mockDocumentManagement = mock(HealthIndicator.class);

        when(mockCoreCaseData.health()).thenReturn(Health.down().build());
        when(mockDocumentManagement.health()).thenReturn(Health.up().build());

        List<HealthContributors.Entry> namedContributors = new ArrayList<>();
        namedContributors.add(new HealthContributors.Entry("coreCaseData", mockCoreCaseData));
        namedContributors.add(new HealthContributors.Entry("documentManagement", mockDocumentManagement));

        // when
        Status actual = tribunalCaseApiHealthAggregator.getAggregateStatus();

        // then
        assertThat(actual).isEqualTo(Health.up().build().getStatus());
    }

}
