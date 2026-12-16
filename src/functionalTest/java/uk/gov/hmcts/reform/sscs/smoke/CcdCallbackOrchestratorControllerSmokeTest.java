package uk.gov.hmcts.reform.sscs.smoke;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.apache.commons.io.FileUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import uk.gov.hmcts.reform.ccd.client.CoreCaseDataApi;
import uk.gov.hmcts.reform.idam.client.IdamApi;
import uk.gov.hmcts.reform.sscs.TribunalsCaseApiApplication;
import uk.gov.hmcts.reform.sscs.ccd.config.CcdRequestDetails;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;
import uk.gov.hmcts.reform.sscs.service.servicebus.SendCallbackHandler;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ContextConfiguration(classes = {TribunalsCaseApiApplication.class})
@EnableFeignClients(basePackageClasses = {IdamApi.class})
class CcdCallbackOrchestratorControllerSmokeTest {

    @MockitoBean
    private SendCallbackHandler sendCallbackHandler;

    @MockitoBean
    private CcdRequestDetails ccdRequestDetails;

    @MockitoBean
    private CoreCaseDataApi coreCaseDataApi;

    private final IdamService idamService;

    private final RestTestClient restTestClient;

    private IdamTokens idamTokens;

    @Autowired
    CcdCallbackOrchestratorControllerSmokeTest(final IdamService idamService, final RestTestClient restTestClient) {
        this.idamService = idamService;
        this.restTestClient = restTestClient;
    }

    @BeforeEach
    void setUp() {
        idamTokens = idamService.getIdamTokens();
    }

    @Test
    void canAuthenticateAndPlaceJsonBodyInAMessageQueue() throws Exception {
        final String jsonCallbackForTest = getJsonCallbackForTest();

        final EntityExchangeResult<String> result = restTestClient.post()
            .uri("/send")
            .header("ServiceAuthorization", idamTokens.getServiceAuthorization())
            .body(jsonCallbackForTest)
            .exchange()
            .returnResult(String.class);

        assertThat(result.getStatus()).isEqualTo(HttpStatus.OK);
    }

    private String getJsonCallbackForTest() throws IOException {
        return FileUtils.readFileToString(new ClassPathResource("interlocutoryReviewStateCallback.json").getFile(), StandardCharsets.UTF_8.name());
    }
}
