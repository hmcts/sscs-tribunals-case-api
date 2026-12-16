package uk.gov.hmcts.reform.sscs.callback;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import java.io.IOException;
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
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.service.CcdService;
import uk.gov.hmcts.reform.sscs.controller.CcdCallbackController;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;

@SpringBootTest
@AutoConfigureMockMvc
class EditBundleIt extends AbstractEventIt {

    private static final String STITCH_BUNDLES_PATH = "/api/stitch-ccd-bundles";

    @MockitoBean
    private CcdService ccdService;

    @MockitoBean
    private IdamService idamService;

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
        json = getJson("callback/editBundleCallback.json");

        when(idamService.getIdamTokens()).thenReturn(IdamTokens.builder().build());
    }

    @Test
    void callToAboutToSubmitHandler_willCallExternalEditBundleService() throws Exception {
        final SscsCaseData caseData = SscsCaseData.builder().build();
        BUNDLING_SERVICE.stubFor(post(urlEqualTo(STITCH_BUNDLES_PATH))
            .willReturn(okJson(mapper.writeValueAsString(new PreSubmitCallbackResponse<>(caseData)))));

        final MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        BUNDLING_SERVICE.verify(1, postRequestedFor(urlEqualTo(STITCH_BUNDLES_PATH))
            .withHeader(CONTENT_TYPE, equalTo(APPLICATION_JSON_VALUE)));
    }

    @Test
    void callToAboutToSubmitHandlerWithNoBundleSelectedToAmend_willReturnWarningToCaseworker() throws Exception {
        json = getJson("callback/editBundleCallbackNoBundleToAmend.json");

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertHttpStatus(response, HttpStatus.OK);

        String warning = result.getWarnings().stream()
                .findFirst()
                .orElse("");
        assertThat(warning).isEqualTo("No bundle selected to be amended. The stitched PDF will not be updated. Are you sure you want to continue?");

    }
}
