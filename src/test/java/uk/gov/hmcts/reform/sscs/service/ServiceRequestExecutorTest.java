package uk.gov.hmcts.reform.sscs.service;

import static org.apache.commons.lang3.RandomStringUtils.secure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import uk.gov.hmcts.reform.authorisation.generators.AuthTokenGenerator;
import uk.gov.hmcts.reform.sscs.ccd.callback.Callback;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.CaseDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.EventType;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.State;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;
import uk.gov.hmcts.reform.sscs.service.exceptions.DocumentServiceResponseException;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ServiceRequestExecutorTest {

    private static final String SERVICE_AUTHORIZATION = "ServiceAuthorization";
    private static final String ENDPOINT = "http://endpoint/api/new-bundle";
    private static final String SERVICE_TOKEN = secure().nextAlphabetic(32);
    private static final String ACCESS_TOKEN = secure().nextAlphabetic(32);
    private static final String USER_ID = "123";
    private static final long CASE_ID = 1234L;

    @Mock
    private AuthTokenGenerator serviceAuthTokenGenerator;

    @Mock
    private IdamService idamService;

    private MockRestServiceServer server;
    private ServiceRequestExecutor serviceRequestExecutor;
    private Callback<SscsCaseData> callback;

    @BeforeEach
    void setUp() {
        final RestClient.Builder restClientBuilder = RestClient.builder();
        server = MockRestServiceServer.bindTo(restClientBuilder).build();
        serviceRequestExecutor = new ServiceRequestExecutor(restClientBuilder, serviceAuthTokenGenerator, idamService);

        when(serviceAuthTokenGenerator.generate()).thenReturn(SERVICE_TOKEN);
        when(idamService.getIdamOauth2Token()).thenReturn(ACCESS_TOKEN);
        when(idamService.getIdamTokens()).thenReturn(IdamTokens.builder().userId(USER_ID).build());

        final SscsCaseData caseData = SscsCaseData.builder().ccdCaseId(String.valueOf(CASE_ID)).build();
        final CaseDetails<SscsCaseData> caseDetails =
            new CaseDetails<>(CASE_ID, "Benefit", State.READY_TO_LIST, caseData, LocalDateTime.now(), "Benefit");
        callback = new Callback<>(caseDetails, Optional.empty(), EventType.CREATE_BUNDLE, false);
    }

    @Test
    void should_invoke_endpoint_with_given_payload_and_return_response() {
        server.expect(requestTo(ENDPOINT))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
            .andExpect(header(HttpHeaders.AUTHORIZATION, ACCESS_TOKEN))
            .andExpect(header(SERVICE_AUTHORIZATION, SERVICE_TOKEN))
            .andExpect(header("user-id", USER_ID))
            .andExpect(jsonPath("$.caseDetails.id").value(CASE_ID))
            .andRespond(withSuccess("{\"data\":{\"ccdCaseId\":\"5678\"},\"errors\":[\"an error\"],\"warnings\":[]}",
                MediaType.APPLICATION_JSON));

        final PreSubmitCallbackResponse<SscsCaseData> response = serviceRequestExecutor.post(callback, ENDPOINT);

        server.verify();
        assertThat(response).isNotNull();
        assertThat(response.getData().getCcdCaseId()).isEqualTo("5678");
        assertThat(response.getErrors()).containsExactly("an error");
    }

    @Test
    void should_not_allow_null_arguments() {
        assertThatThrownBy(() -> serviceRequestExecutor.post(null, ENDPOINT))
            .isExactlyInstanceOf(NullPointerException.class)
            .hasMessage("payload must not be null");

        assertThatThrownBy(() -> serviceRequestExecutor.post(callback, null))
            .isExactlyInstanceOf(NullPointerException.class)
            .hasMessage("endpoint must not be null");
    }

    @Test
    void should_handle_http_server_exception_when_calling_api() {
        server.expect(requestTo(ENDPOINT)).andRespond(withServerError());

        assertThatThrownBy(() -> serviceRequestExecutor.post(callback, ENDPOINT))
            .isExactlyInstanceOf(DocumentServiceResponseException.class)
            .hasMessageContaining("Couldn't call service using API")
            .hasCauseInstanceOf(HttpServerErrorException.class);
    }

    @Test
    void should_handle_http_client_exception_when_calling_api() {
        server.expect(requestTo(ENDPOINT)).andRespond(withBadRequest());

        assertThatThrownBy(() -> serviceRequestExecutor.post(callback, ENDPOINT))
            .isExactlyInstanceOf(DocumentServiceResponseException.class)
            .hasMessageContaining("Couldn't call service using API")
            .hasCauseInstanceOf(HttpClientErrorException.class);
    }
}
