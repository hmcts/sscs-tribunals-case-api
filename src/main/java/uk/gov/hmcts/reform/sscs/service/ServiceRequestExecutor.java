package uk.gov.hmcts.reform.sscs.service;

import static java.util.Objects.requireNonNull;

import java.net.URI;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import uk.gov.hmcts.reform.authorisation.generators.AuthTokenGenerator;
import uk.gov.hmcts.reform.sscs.ccd.callback.Callback;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.service.exceptions.DocumentServiceResponseException;

@Slf4j
@Service
public class ServiceRequestExecutor {

    private static final String SERVICE_AUTHORIZATION = "ServiceAuthorization";

    private final RestClient restClient;
    private final AuthTokenGenerator serviceAuthTokenGenerator;
    private final IdamService idamService;

    public ServiceRequestExecutor(final RestClient.Builder restClientBuilder,
                                  final AuthTokenGenerator serviceAuthTokenGenerator,
                                  final IdamService idamService) {
        this.restClient = restClientBuilder.build();
        this.serviceAuthTokenGenerator = serviceAuthTokenGenerator;
        this.idamService = idamService;
    }

    public PreSubmitCallbackResponse<SscsCaseData> post(
        final Callback<SscsCaseData> payload,
        final String endpoint
    ) {

        requireNonNull(payload, "payload must not be null");
        requireNonNull(endpoint, "endpoint must not be null");

        final String serviceAuthorizationToken = serviceAuthTokenGenerator.generate();

        log.info("About to hit the service with url: " + endpoint + " for case id: " + payload.getCaseDetails().getId());

        try {
            return restClient.post()
                .uri(URI.create(endpoint))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, idamService.getIdamOauth2Token())
                .header("user-id", idamService.getIdamTokens().getUserId())
                .header(SERVICE_AUTHORIZATION, serviceAuthorizationToken)
                .body(payload)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        } catch (RestClientResponseException e) {
            throw new DocumentServiceResponseException("Couldn't call service using API: ", e);
        }
    }

}
