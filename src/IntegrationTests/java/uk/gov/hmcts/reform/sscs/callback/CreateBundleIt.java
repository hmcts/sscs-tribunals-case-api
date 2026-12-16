package uk.gov.hmcts.reform.sscs.callback;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import uk.gov.hmcts.reform.authorisation.generators.AuthTokenGenerator;
import uk.gov.hmcts.reform.document.domain.Document;
import uk.gov.hmcts.reform.document.domain.UploadResponse;
import uk.gov.hmcts.reform.sscs.ccd.callback.Callback;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.service.CcdService;
import uk.gov.hmcts.reform.sscs.controller.CcdCallbackController;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;
import uk.gov.hmcts.reform.sscs.service.EvidenceManagementService;
import uk.gov.hmcts.reform.sscs.thirdparty.pdfservice.DocmosisPdfService;

@SpringBootTest
@AutoConfigureMockMvc
class CreateBundleIt extends AbstractEventIt {

    private static final String NEW_BUNDLE_PATH = "/api/new-bundle";

    @MockitoBean
    private CcdService ccdService;

    @MockitoBean
    private IdamService idamService;

    @MockitoBean
    private EvidenceManagementService evidenceManagementService;

    @MockitoBean
    private DocmosisPdfService docmosisPdfService;

    @MockitoBean
    private AuthTokenGenerator authTokenGenerator;

    @RegisterExtension
    static final WireMockExtension BUNDLING_SERVICE = WireMockExtension.newInstance()
        .options(wireMockConfig().dynamicPort())
        .build();

    @DynamicPropertySource
    static void bundlingServiceProperties(final DynamicPropertyRegistry registry) {
        registry.add("bundle.url", BUNDLING_SERVICE::baseUrl);
    }

    @BeforeEach
    void setup() throws IOException {
        CcdCallbackController controller = new CcdCallbackController(authorisationService, deserializer, dispatcher);
        this.mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        mapper.findAndRegisterModules();
        json = getJson("callback/createBundleCallback.json");

        when(idamService.getIdamTokens()).thenReturn(IdamTokens.builder().build());
    }

    @Test
    void callToAboutToSubmitHandler_willCallExternalCreateBundleService() throws Exception {

        final Callback<SscsCaseData> sentCallback = verifyBundlingServiceIsCalled();

        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration()).hasSize(1);
        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration().getFirst().getValue()).isEqualTo("sscs-bundle-config.yaml");
    }

    @Test
    void callToAboutToSubmitHandlerWithWelshCase_willCallExternalCreateBundleService() throws Exception {
        json = getJson("callback/createWelshBundleCallback.json");

        final Callback<SscsCaseData> sentCallback = verifyBundlingServiceIsCalled();

        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration()).hasSize(1);
        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration().getFirst().getValue()).isEqualTo("sscs-bundle-welsh-config.yaml");
    }

    @Test
    void callToAboutToSubmitHandlerWithEditedDocuments_willCallExternalCreateBundleServiceWithMultiBundleConfig() throws Exception {
        json = getJson("callback/createBundleCallbackWithEditedDocuments.json");

        final Callback<SscsCaseData> sentCallback = verifyBundlingServiceIsCalled();

        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration()).hasSize(2);
        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration().getFirst().getValue()).isEqualTo("sscs-bundle-edited-config.yaml");
        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration().get(1).getValue()).isEqualTo("sscs-bundle-config.yaml");
    }

    @Test
    void callToAboutToSubmitHandlerWithWelshCaseAndEditedDocuments_willCallExternalCreateBundleServiceWithMultiBundleConfig() throws Exception {
        json = getJson("callback/createWelshBundleCallbackWithEditedDocuments.json");

        final Callback<SscsCaseData> sentCallback = verifyBundlingServiceIsCalled();

        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration()).hasSize(2);
        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration().getFirst().getValue()).isEqualTo("sscs-bundle-welsh-edited-config.yaml");
        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration().get(1).getValue()).isEqualTo("sscs-bundle-welsh-config.yaml");
    }

    @Test
    void callToAboutToSubmitHandlerWithAudioVideoEvidence_willCallExternalCreateBundleService() throws Exception {
        byte[] pdfBytes = IOUtils.toByteArray(getClass().getClassLoader().getResourceAsStream("pdf/sample.pdf"));

        UploadResponse uploadResponse = createUploadResponse();
        when(evidenceManagementService.upload(any(), anyString())).thenReturn(uploadResponse);

        when(docmosisPdfService.createPdf(any(),any())).thenReturn(pdfBytes);

        json = getJson("callback/createBundleCallbackWithAudioVideoEvidence.json");

        final Callback<SscsCaseData> sentCallback = verifyBundlingServiceIsCalled();

        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration()).hasSize(2);
        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration().getFirst().getValue()).isEqualTo("sscs-bundle-edited-config.yaml");
        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration().get(1).getValue()).isEqualTo("sscs-bundle-config.yaml");
        assertThat(sentCallback.getCaseDetails().getCaseData().getAudioVideoEvidenceBundleDocument().getDocumentFileName()).isEqualTo("Audio/video evidence document");

    }

    @Test
    void callToAboutToSubmitHandlerWithEnhancedConfidentialityEditedDocuments_willCallExternalCreateBundleServiceWithMultiBundleConfig() throws Exception {
        json = getJson("callback/createBundleCallbackWithEnhancedConfidentialityEditedDocuments.json");

        final Callback<SscsCaseData> sentCallback = verifyBundlingServiceIsCalled();

        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration()).hasSize(2);
        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration().getFirst().getValue()).isEqualTo("sscs-bundle-edited-config.yaml");
        assertThat(sentCallback.getCaseDetails().getCaseData().getMultiBundleConfiguration().get(1).getValue()).isEqualTo("sscs-bundle-config.yaml");
    }

    private Callback<SscsCaseData> verifyBundlingServiceIsCalled() throws Exception {
        final SscsCaseData ignoreReturnedCaseData = SscsCaseData.builder().build();
        BUNDLING_SERVICE.stubFor(post(urlEqualTo(NEW_BUNDLE_PATH))
            .willReturn(okJson(mapper.writeValueAsString(new PreSubmitCallbackResponse<>(ignoreReturnedCaseData)))));

        final MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        final List<LoggedRequest> requests = BUNDLING_SERVICE.findAll(postRequestedFor(urlEqualTo(NEW_BUNDLE_PATH))
            .withHeader(CONTENT_TYPE, equalTo(APPLICATION_JSON_VALUE)));
        assertThat(requests).hasSize(1);
        return deserializer.deserialize(requests.getFirst().getBodyAsString());
    }

    private UploadResponse createUploadResponse() {
        UploadResponse response = mock(UploadResponse.class);
        UploadResponse.Embedded embedded = mock(UploadResponse.Embedded.class);
        when(response.getEmbedded()).thenReturn(embedded);
        uk.gov.hmcts.reform.document.domain.Document document = createDocument();
        when(embedded.getDocuments()).thenReturn(Collections.singletonList(document));
        return response;
    }

    private uk.gov.hmcts.reform.document.domain.Document createDocument() {
        uk.gov.hmcts.reform.document.domain.Document document = new uk.gov.hmcts.reform.document.domain.Document();
        uk.gov.hmcts.reform.document.domain.Document.Links links = new uk.gov.hmcts.reform.document.domain.Document.Links();
        uk.gov.hmcts.reform.document.domain.Document.Link link = new Document.Link();
        link.href = "www.logo.com";
        links.self = link;
        document.links = links;
        return document;
    }
}
