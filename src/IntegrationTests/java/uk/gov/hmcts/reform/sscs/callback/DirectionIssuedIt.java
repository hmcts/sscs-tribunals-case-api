package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReviewState.AWAITING_INFORMATION;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.createUploadResponse;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;
import static uk.gov.hmcts.reform.sscs.idam.UserRole.SUPER_USER;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import uk.gov.hmcts.reform.authorisation.generators.AuthTokenGenerator;
import uk.gov.hmcts.reform.ccd.client.CoreCaseDataApi;
import uk.gov.hmcts.reform.document.domain.UploadResponse;
import uk.gov.hmcts.reform.sscs.ccd.callback.DocumentType;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.DwpState;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.State;
import uk.gov.hmcts.reform.sscs.docassembly.GenerateFile;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.UserDetails;
import uk.gov.hmcts.reform.sscs.model.docassembly.GenerateFileParams;
import uk.gov.hmcts.reform.sscs.model.docassembly.NoticeIssuedTemplateBody;
import uk.gov.hmcts.reform.sscs.service.EvidenceManagementService;

@SpringBootTest
@AutoConfigureMockMvc
class DirectionIssuedIt extends AbstractEventIt {

    @MockitoBean
    private CoreCaseDataApi coreCaseDataApi;

    @MockitoBean
    private AuthTokenGenerator authTokenGenerator;

    @MockitoBean
    private EvidenceManagementService evidenceManagementService;

    @MockitoBean
    private GenerateFile generateFile;

    @MockitoBean
    private IdamService idamService;

    @BeforeEach
    void setup() throws IOException {
        setup("callback/directionIssuedForPreview.json");
        when(idamService.getUserDetails(anyString())).thenReturn(UserDetails.builder()
            .roles(List.of(SUPER_USER.getValue())).build());
    }

    @Test
    void callToMidEventHandler_willPreviewTheDocument() throws Exception {
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEvent"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getDocumentStaging().getPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        NoticeIssuedTemplateBody payload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        assertThat(payload.getNoticeBody()).isEqualTo("Hello, you have been instructed to provide further information. Please do so at your earliest convenience.");
        assertThat(payload.getUserName()).isEqualTo("Maple Magoo");
        assertThat(payload.getUserRole()).isEqualTo("Proxy Judge");
    }

    @Test
    void callToAboutToSubmitEventHandler_willSaveTheInterlocDirectionDocumentFromPreview() throws Exception {
        byte[] pdfBytes = IOUtils.toByteArray(getClass().getClassLoader().getResourceAsStream("pdf/sample.pdf"));
        when(evidenceManagementService.download(any(), anyString())).thenReturn(pdfBytes);

        UploadResponse uploadResponse = createUploadResponse();
        when(evidenceManagementService.upload(any(), anyString())).thenReturn(uploadResponse);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getDocumentStaging().getPreviewDocument()).isNull();
        assertThat(result.getData().getDocumentGeneration().getSignedRole()).isNull();
        assertThat(result.getData().getDocumentGeneration().getSignedBy()).isNull();
        assertThat(result.getData().getDocumentGeneration().getGenerateNotice()).isNull();
        assertThat(result.getData().getDocumentStaging().getDateAdded()).isNull();
        assertThat(result.getData().getExtensionNextEventDl()).isNull();
        assertThat(result.getData().getReinstatementOutcome()).isNull();
        assertThat(result.getData().getSscsDocument()).hasSize(4);
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentType()).isEqualTo(DocumentType.DIRECTION_NOTICE.getValue());
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Addition B - Directions Notice issued on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-YYYY")) + ".pdf");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getBundleAddition()).isEqualTo("B");
        assertThat(result.getData().getSscsDocument().getFirst().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");
        assertThat(result.getData().getDwpState()).isEqualTo(DwpState.DIRECTION_ACTION_REQUIRED);
        assertThat(result.getData().getInterlocReviewState()).isEqualTo(AWAITING_INFORMATION);

    }

    @Test
    void callToAboutToSubmitEventHandlerForReinstamentRequest_willHandle() throws Exception {
        setup("callback/directionIssuedManualInterloc.json");

        byte[] pdfBytes = IOUtils.toByteArray(getClass().getClassLoader().getResourceAsStream("pdf/sample.pdf"));
        when(evidenceManagementService.download(any(), anyString())).thenReturn(pdfBytes);

        UploadResponse uploadResponse = createUploadResponse();
        when(evidenceManagementService.upload(any(), anyString())).thenReturn(uploadResponse);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getDocumentStaging().getPreviewDocument()).isNull();
        assertThat(result.getData().getDocumentGeneration().getSignedRole()).isNull();
        assertThat(result.getData().getDocumentGeneration().getSignedBy()).isNull();
        assertThat(result.getData().getDocumentGeneration().getGenerateNotice()).isNull();
        assertThat(result.getData().getDocumentStaging().getDateAdded()).isNull();
        assertThat(result.getData().getExtensionNextEventDl()).isNull();
        assertThat(result.getData().getReinstatementOutcome()).isNull();
        assertThat(result.getData().getSscsDocument()).hasSize(4);
        assertThat(result.getData().getSscsDocument().getLast().getValue().getDocumentType()).isEqualTo(DocumentType.DIRECTION_NOTICE.getValue());
        assertThat(result.getData().getSscsDocument().getLast().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");
        assertThat(result.getData().getSscsDocument().getLast().getValue().getDocumentFileName()).isEqualTo("Addition B - Directions Notice issued on 09-02-2018.pdf");
        assertThat(result.getData().getSscsDocument().getLast().getValue().getBundleAddition()).isEqualTo("B");
        assertThat(result.getData().getSscsDocument().getLast().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");
        assertThat(result.getData().getDwpState()).isEqualTo(DwpState.DIRECTION_ACTION_REQUIRED);
        assertThat(result.getData().getInterlocReviewState()).isEqualTo(AWAITING_INFORMATION);
    }

    @Test
    void callToAboutToSubmitEventHandler_willSaveTheManuallyUploadedInterlocDirectionDocument() throws Exception {
        setup("callback/directionIssuedReinstatementRequest.json");

        byte[] pdfBytes = IOUtils.toByteArray(getClass().getClassLoader().getResourceAsStream("pdf/sample.pdf"));
        when(evidenceManagementService.download(any(), anyString())).thenReturn(pdfBytes);

        UploadResponse uploadResponse = createUploadResponse();
        when(evidenceManagementService.upload(any(), anyString())).thenReturn(uploadResponse);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getData().getReinstatementOutcome().getValue()).isEqualTo("granted");
        assertThat(result.getData().getState()).isEqualTo(State.VALID_APPEAL);
        assertThat(result.getData().getSscsDocument().getLast().getValue().getDocumentType()).isEqualTo(DocumentType.DIRECTION_NOTICE.getValue());
    }

}
