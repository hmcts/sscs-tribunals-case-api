package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.ccd.callback.DocumentType.FINAL_DECISION_NOTICE;
import static uk.gov.hmcts.reform.sscs.ccd.domain.DwpState.FINAL_DECISION_ISSUED;
import static uk.gov.hmcts.reform.sscs.ccd.domain.Outcome.DECISION_IN_FAVOUR_OF_APPELLANT;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.createUploadResponse;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import uk.gov.hmcts.reform.authorisation.generators.AuthTokenGenerator;
import uk.gov.hmcts.reform.ccd.client.CoreCaseDataApi;
import uk.gov.hmcts.reform.document.domain.UploadResponse;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.service.EvidenceManagementService;

@SpringBootTest
@AutoConfigureMockMvc
class IssueFinalDecisionIt extends AbstractEventIt {

    @MockitoBean
    private CoreCaseDataApi coreCaseDataApi;

    @MockitoBean
    private AuthTokenGenerator authTokenGenerator;

    @MockitoBean
    private EvidenceManagementService evidenceManagementService;

    @BeforeEach
    void setup() throws IOException {
        json = getJson("callback/issueFinalDecisionDescriptorCallback.json");
        super.setup();
    }

    @Test
    void callToAboutToSubmitHandlerForDescriptorGenerateRoute_willMoveDraftDecisionToDecisionNotice() throws Exception {
        byte[] pdfBytes = IOUtils.toByteArray(getClass().getClassLoader().getResourceAsStream("pdf/sample.pdf"));
        when(evidenceManagementService.download(any(), anyString())).thenReturn(pdfBytes);

        UploadResponse uploadResponse = createUploadResponse();
        when(evidenceManagementService.upload(any(), anyString())).thenReturn(uploadResponse);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();
        assertThat(result.getData().getOutcome()).isEqualTo(DECISION_IN_FAVOUR_OF_APPELLANT.getId());

        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentType()).isEqualTo(FINAL_DECISION_NOTICE.getValue());
        assertThat(result.getData().getDwpState()).isEqualTo(FINAL_DECISION_ISSUED);
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Addition B - Final Decision Notice issued on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-YYYY")) + ".pdf");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getBundleAddition()).isEqualTo("B");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");

    }

    @Test
    void callToAboutToSubmitHandlerForNonDescriptorGenerateRoute_willMoveDraftDecisionToDecisionNotice() throws Exception {
        byte[] pdfBytes = IOUtils.toByteArray(getClass().getClassLoader().getResourceAsStream("pdf/sample.pdf"));
        when(evidenceManagementService.download(any(), anyString())).thenReturn(pdfBytes);

        UploadResponse uploadResponse = createUploadResponse();
        when(evidenceManagementService.upload(any(), anyString())).thenReturn(uploadResponse);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();
        assertThat(result.getData().getOutcome()).isEqualTo(DECISION_IN_FAVOUR_OF_APPELLANT.getId());

        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentType()).isEqualTo(FINAL_DECISION_NOTICE.getValue());
        assertThat(result.getData().getDwpState()).isEqualTo(FINAL_DECISION_ISSUED);
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Addition B - Final Decision Notice issued on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-YYYY")) + ".pdf");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getBundleAddition()).isEqualTo("B");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");

    }

    @Test
    void callToAboutToSubmitHandlerForNonDescriptorUploadRoute_willMoveDraftDecisionToDecisionNotice() throws Exception {
        byte[] pdfBytes = IOUtils.toByteArray(getClass().getClassLoader().getResourceAsStream("pdf/sample.pdf"));
        when(evidenceManagementService.download(any(), anyString())).thenReturn(pdfBytes);

        UploadResponse uploadResponse = createUploadResponse();
        when(evidenceManagementService.upload(any(), anyString())).thenReturn(uploadResponse);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();
        assertThat(result.getData().getOutcome()).isEqualTo(DECISION_IN_FAVOUR_OF_APPELLANT.getId());

        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentType()).isEqualTo(FINAL_DECISION_NOTICE.getValue());
        assertThat(result.getData().getDwpState()).isEqualTo(FINAL_DECISION_ISSUED);
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Addition B - Final Decision Notice issued on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-YYYY")) + ".pdf");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getBundleAddition()).isEqualTo("B");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");

    }

    @Test
    void callToAboutToSubmitHandlerForDescriptorUploadRoute_willMoveDraftDecisionToDecisionNotice() throws Exception {
        byte[] pdfBytes = IOUtils.toByteArray(getClass().getClassLoader().getResourceAsStream("pdf/sample.pdf"));
        when(evidenceManagementService.download(any(), anyString())).thenReturn(pdfBytes);

        UploadResponse uploadResponse = createUploadResponse();
        when(evidenceManagementService.upload(any(), anyString())).thenReturn(uploadResponse);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();
        assertThat(result.getData().getOutcome()).isEqualTo(DECISION_IN_FAVOUR_OF_APPELLANT.getId());

        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentType()).isEqualTo(FINAL_DECISION_NOTICE.getValue());
        assertThat(result.getData().getDwpState()).isEqualTo(FINAL_DECISION_ISSUED);
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Addition B - Final Decision Notice issued on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-YYYY")) + ".pdf");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getBundleAddition()).isEqualTo("B");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");

    }


}
