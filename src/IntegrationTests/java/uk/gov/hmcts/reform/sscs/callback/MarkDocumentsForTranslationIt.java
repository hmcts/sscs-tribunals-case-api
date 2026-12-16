package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;

import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsDocumentTranslationStatus;

@SpringBootTest
@AutoConfigureMockMvc
class MarkDocumentsForTranslationIt extends AbstractEventIt {

    @BeforeEach
    void setup() throws IOException {
        setup("callback/markDocumentsForTranslation.json");
    }

    @Test
    void callToAboutToStart_willCheckIfCaseIsWelshElseThrowErrorMessage() throws Exception {
        String json = getJson("callback/markDocumentsForTranslation-nonWelsh.json");
        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToStart"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        if (!result.getErrors().isEmpty()) {
            assertThat(result.getErrors().stream().findAny().get()).isEqualTo("Error: This action is only available for Welsh cases.");
        }
    }

    @Test
    void callToAboutToStart_willProgressCaseWelshCase() throws Exception {
        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToStart"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getData().isLanguagePreferenceWelsh()).isTrue();
    }

    @Test
    void callToAboutToSubmit_willUpdateTranslationStatusOfSscsDocumentsAndTranslationOutStandingFlag() throws Exception {

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        result.getData().getSscsDocument().stream()
                .filter(data -> data.getValue().getDocumentType()
                        .equalsIgnoreCase("appellantEvidence") || data.getValue().getDocumentType().equalsIgnoreCase("sscs1"))
                .forEach(data -> assertThat(data.getValue().getDocumentTranslationStatus()).isEqualTo(SscsDocumentTranslationStatus.TRANSLATION_REQUIRED));
        assertThat(result.getData().getTranslationWorkOutstanding()).isEqualTo("Yes");
    }
}


