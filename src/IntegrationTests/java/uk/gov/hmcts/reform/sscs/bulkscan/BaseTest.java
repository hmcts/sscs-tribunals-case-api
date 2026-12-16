package uk.gov.hmcts.reform.sscs.bulkscan;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static org.assertj.core.util.Strings.concat;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static uk.gov.hmcts.reform.sscs.bulkscan.helper.TestConstants.SERVICE_AUTHORIZATION_HEADER_KEY;
import static uk.gov.hmcts.reform.sscs.bulkscan.helper.TestConstants.SERVICE_AUTH_TOKEN;
import static uk.gov.hmcts.reform.sscs.bulkscan.helper.TestConstants.USER_AUTH_TOKEN;
import static uk.gov.hmcts.reform.sscs.bulkscan.helper.TestConstants.USER_ID;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.TestSocketUtils;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import uk.gov.hmcts.reform.authorisation.ServiceAuthorisationApi;
import uk.gov.hmcts.reform.sscs.ccd.service.SscsQueryBuilder;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;
import uk.gov.hmcts.reform.sscs.service.RefDataService;
import uk.gov.hmcts.reform.sscs.service.VenueService;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("integration")
@TestPropertySource(locations = "classpath:config/application_it.properties")
public abstract class BaseTest {

    private final RestTestClient restTestClient;

    @LocalServerPort
    protected int randomServerPort;

    @MockitoBean
    protected ServiceAuthorisationApi serviceAuthorisationApi;

    @MockitoBean
    protected IdamService idamService;

    @MockitoBean
    protected RefDataService refDataService;

    @MockitoBean
    protected VenueService venueService;

    protected WireMockServer ccdServer;

    private static final int WIREMOCK_PORT = TestSocketUtils.findAvailableTcpPort();

    protected String baseUrl;

    private IdamTokens idamTokens;

    @DynamicPropertySource
    static void ccdProperties(final DynamicPropertyRegistry registry) {
        registry.add("core_case_data.api.url", () -> "http://localhost:" + WIREMOCK_PORT);
    }

    protected BaseTest(final RestTestClient restTestClient) {
        this.restTestClient = restTestClient;
    }

    @BeforeEach
    void setUp() {
        ccdServer = new WireMockServer(WIREMOCK_PORT);
        ccdServer.start();
        idamTokens = IdamTokens.builder().idamOauth2Token(USER_AUTH_TOKEN).serviceAuthorization(SERVICE_AUTH_TOKEN).userId(USER_ID).build();
        when(idamService.getIdamTokens()).thenReturn(idamTokens);
    }

    @AfterEach
    void tearDown() {
        ccdServer.stop();
    }

    protected <T> ResponseEntity<T> postForEntity(final String url, final HttpEntity<?> request, final Class<T> responseType) {
        assert request.getBody() != null;
        final EntityExchangeResult<T> result = restTestClient.post()
            .uri(url)
            .headers(headers -> headers.addAll(request.getHeaders()))
            .body(request.getBody())
            .exchange()
            .returnResult(responseType);
        return ResponseEntity.status(result.getStatus())
            .headers(result.getResponseHeaders())
            .body(result.getResponseBody());
    }

    protected void findCaseByForCaseworker(String mrnDate, String benefitType, String nino) {
        SearchSourceBuilder query = SscsQueryBuilder.findCcdCaseByNinoAndBenefitTypeAndMrnDateQuery(nino, benefitType, mrnDate);

        ccdServer.stubFor(post(concat(uk.gov.hmcts.reform.sscs.bulkscan.helper.TestConstants.FIND_CASE_EVENT_URL)).atPriority(1)
            .withHeader(AUTHORIZATION, equalTo(USER_AUTH_TOKEN))
            .withHeader(SERVICE_AUTHORIZATION_HEADER_KEY, equalTo(SERVICE_AUTH_TOKEN))
            .withHeader(CONTENT_TYPE, equalTo(APPLICATION_JSON_VALUE))
            .withRequestBody(containing(query.toString()))
            .willReturn(aResponse()
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withStatus(200)
                .withBody("{\"total\":0,\"cases\":[]}")));
    }

    protected void checkForLinkedCases(String nino) {
        SearchSourceBuilder query = SscsQueryBuilder.findCaseBySingleField("data.appeal.appellant.identity.nino", nino);

        ccdServer.stubFor(post(concat(uk.gov.hmcts.reform.sscs.bulkscan.helper.TestConstants.FIND_CASE_EVENT_URL)).atPriority(1)
            .withHeader(AUTHORIZATION, equalTo(idamTokens.getIdamOauth2Token()))
            .withHeader(SERVICE_AUTHORIZATION_HEADER_KEY, equalTo(idamTokens.getServiceAuthorization()))
            .withHeader(CONTENT_TYPE, equalTo(APPLICATION_JSON_VALUE))
            .withRequestBody(containing(query.toString()))
            .willReturn(aResponse()
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withStatus(200)
                .withBody("{\"total\":0,\"cases\":[]}")));
    }

}
