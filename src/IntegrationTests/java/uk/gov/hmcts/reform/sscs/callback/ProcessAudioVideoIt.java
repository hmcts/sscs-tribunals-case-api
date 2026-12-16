package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.ccd.domain.DwpState.DIRECTION_ACTION_REQUIRED;
import static uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReviewState.AWAITING_ADMIN_ACTION;
import static uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReviewState.AWAITING_INFORMATION;
import static uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReviewState.REVIEW_BY_JUDGE;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;

import jakarta.servlet.http.HttpServletResponse;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReferralReason;
import uk.gov.hmcts.reform.sscs.ccd.domain.ProcessedAction;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.service.CcdService;
import uk.gov.hmcts.reform.sscs.controller.CcdCallbackController;
import uk.gov.hmcts.reform.sscs.docassembly.GenerateFile;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;
import uk.gov.hmcts.reform.sscs.service.PdfStoreService;
import uk.gov.hmcts.reform.sscs.service.UserDetailsService;

@SpringBootTest
@AutoConfigureMockMvc
class ProcessAudioVideoIt extends AbstractEventIt {

    @MockitoBean
    private CcdService ccdService;

    @MockitoBean
    private IdamService idamService;

    @MockitoBean
    private PdfStoreService pdfStoreService;

    @MockitoBean
    private GenerateFile generateFile;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @BeforeEach
    void setup() throws IOException {
        when(generateFile.assemble(any())).thenReturn("document.url");

        byte[] pdfBytes = IOUtils.toByteArray(getClass().getClassLoader().getResourceAsStream("pdf/sample.pdf"));
        when(pdfStoreService.download(anyString())).thenReturn(pdfBytes);

        when(userDetailsService.buildLoggedInUserName(any())).thenReturn("Logged in user");

        CcdCallbackController controller = new CcdCallbackController(authorisationService, deserializer, dispatcher);
        this.mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        mapper.findAndRegisterModules();

        when(idamService.getIdamTokens()).thenReturn(IdamTokens.builder().build());
    }

    @Test
    void shouldHandleProcessAudioVideoEventCallbackWithAdmitEvidenceSelected() throws Exception {
        setJsonAndReplace("callback/processAudioVideoEvidenceCallback.json", "SELECTED_AUDIO_VIDEO_ACTION_PLACEHOLDER", "admitEvidence");

        HttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(((MockHttpServletResponse) response).getContentAsString());
        SscsCaseData caseData = result.getData();

        assertThat(caseData.getInterlocReviewState()).isNull();
        assertThat(caseData.getInterlocReferralReason()).isEqualTo(InterlocReferralReason.NONE);
        assertThat(caseData.getDwpState()).isEqualTo(DIRECTION_ACTION_REQUIRED);
        assertThat(caseData.getSscsDocument()).hasSize(2);
        assertThat(caseData.getSscsDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Addition A - Audio/Video evidence direction notice issued on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy")) + ".pdf");
        assertThat(caseData.getSscsDocument().getFirst().getValue().getBundleAddition()).isEqualTo("A");
        assertThat(caseData.getSscsDocument().getLast().getValue().getDocumentFileName()).isEqualTo("Addition B - Appellant - Statement for A/V file: evidence.mp3");
        assertThat(caseData.getSscsDocument().getLast().getValue().getAvDocumentLink().getDocumentFilename()).isEqualTo("evidence.mp3");
        assertThat(caseData.getSscsDocument().getLast().getValue().getBundleAddition()).isEqualTo("B");

        assertThat(caseData.getAudioVideoEvidence()).isNull();
    }

    @Test
    void shouldHandleProcessAudioVideoEventCallbackWithAdmitEvidenceSelectedAndRip1Document() throws Exception {
        setJsonAndReplace("callback/processAudioVideoEvidenceWithRip1DocumentCallback.json", "SELECTED_AUDIO_VIDEO_ACTION_PLACEHOLDER", "admitEvidence");

        HttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(((MockHttpServletResponse) response).getContentAsString());
        SscsCaseData caseData = result.getData();

        assertThat(caseData.getInterlocReviewState()).isNull();
        assertThat(caseData.getInterlocReferralReason()).isEqualTo(InterlocReferralReason.NONE);
        assertThat(caseData.getDwpState()).isEqualTo(DIRECTION_ACTION_REQUIRED);
        assertThat(caseData.getSscsDocument()).hasSize(2);
        assertThat(caseData.getSscsDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Addition A - Audio/Video evidence direction notice issued on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy")) + ".pdf");
        assertThat(caseData.getSscsDocument().getFirst().getValue().getBundleAddition()).isEqualTo("A");
        assertThat(caseData.getSscsDocument().getLast().getValue().getDocumentFileName()).isEqualTo("Addition B - DWP - RIP 1 document for A/V file: evidence.mp3");
        assertThat(caseData.getSscsDocument().getLast().getValue().getBundleAddition()).isEqualTo("B");
        assertThat(caseData.getSscsDocument().getLast().getValue().getPartyUploaded().getValue()).isEqualTo("dwp");
        assertThat(caseData.getDwpDocuments().getLast().getValue().getDocumentFileName()).isEqualTo("evidence.mp3");
        assertThat(caseData.getDwpDocuments().getLast().getValue().getAvDocumentLink().getDocumentFilename()).isEqualTo("evidence.mp3");
        assertThat(caseData.getDwpDocuments().getLast().getValue().getPartyUploaded().getValue()).isEqualTo("dwp");

        assertThat(caseData.getAudioVideoEvidence()).isNull();
    }

    @Test
    void shouldHandleProcessAudioVideoEventCallbackWithExcludeEvidenceSelected() throws Exception {
        setJsonAndReplace("callback/processAudioVideoEvidenceCallback.json", "SELECTED_AUDIO_VIDEO_ACTION_PLACEHOLDER", "excludeEvidence");

        HttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(((MockHttpServletResponse) response).getContentAsString());
        SscsCaseData caseData = result.getData();

        assertThat(caseData.getInterlocReviewState()).isNull();
        assertThat(caseData.getInterlocReferralReason()).isEqualTo(InterlocReferralReason.NONE);
        assertThat(caseData.getDwpState()).isEqualTo(DIRECTION_ACTION_REQUIRED);
        assertThat(caseData.getSscsDocument()).hasSize(1);
        assertThat(caseData.getAudioVideoEvidence()).isNull();
    }

    @Test
    void shouldHandleProcessAudioVideoEventCallbackWithSendToJudgeSelected() throws Exception {
        setJsonAndReplace("callback/processAudioVideoEvidenceCallback.json", "SELECTED_AUDIO_VIDEO_ACTION_PLACEHOLDER", "sendToJudge");

        HttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(((MockHttpServletResponse) response).getContentAsString());
        SscsCaseData caseData = result.getData();

        assertThat(caseData.getInterlocReviewState()).isEqualTo(REVIEW_BY_JUDGE);
        assertThat(caseData.getInterlocReferralReason()).isEqualTo(InterlocReferralReason.REVIEW_AUDIO_VIDEO_EVIDENCE);
        assertThat(caseData.getInterlocReferralDate()).isEqualTo(LocalDate.now());
        assertThat(caseData.getAppealNotePad().getNotesCollection()).hasSize(1);
        assertThat(caseData.getAudioVideoEvidence().getFirst().getValue().getProcessedAction().getValue()).isEqualTo(ProcessedAction.SENT_TO_JUDGE.getValue());
    }

    @Test
    void shouldHandleProcessAudioVideoEventCallbackWithSendToAdminSelected() throws Exception {
        setJsonAndReplace("callback/processAudioVideoEvidenceCallback.json", "SELECTED_AUDIO_VIDEO_ACTION_PLACEHOLDER", "sendToAdmin");

        HttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(((MockHttpServletResponse) response).getContentAsString());
        SscsCaseData caseData = result.getData();

        assertThat(caseData.getInterlocReviewState()).isEqualTo(AWAITING_ADMIN_ACTION);
        assertThat(caseData.getInterlocReferralReason()).isEqualTo(InterlocReferralReason.REVIEW_AUDIO_VIDEO_EVIDENCE);
        assertThat(caseData.getAppealNotePad().getNotesCollection()).hasSize(1);
        assertThat(caseData.getAudioVideoEvidence().getFirst().getValue().getProcessedAction().getValue()).isEqualTo(ProcessedAction.SENT_TO_ADMIN.getValue());
    }

    @Test
    void shouldHandleProcessAudioVideoEventCallbackWithIssueDirectionsNoticeSelected() throws Exception {
        setJsonAndReplace("callback/processAudioVideoEvidenceWithDueDateCallback.json", "SELECTED_AUDIO_VIDEO_ACTION_PLACEHOLDER", "issueDirectionsNotice");

        HttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(((MockHttpServletResponse) response).getContentAsString());
        SscsCaseData caseData = result.getData();

        assertThat(caseData.getInterlocReviewState()).isEqualTo(AWAITING_INFORMATION);
        assertThat(caseData.getInterlocReferralReason()).isEqualTo(InterlocReferralReason.REVIEW_AUDIO_VIDEO_EVIDENCE);
        assertThat(caseData.getDwpState()).isEqualTo(DIRECTION_ACTION_REQUIRED);
        assertThat(caseData.getSscsDocument()).hasSize(1);
        assertThat(caseData.getInterlocReferralReason()).isEqualTo(InterlocReferralReason.REVIEW_AUDIO_VIDEO_EVIDENCE);
        assertThat(caseData.getInterlocReferralDate()).isEqualTo(LocalDate.now());
        assertThat(caseData.getAudioVideoEvidence().getFirst().getValue().getProcessedAction().getValue()).isEqualTo(ProcessedAction.DIRECTION_ISSUED.getValue());
        assertThat(caseData.getDirectionDueDate()).isEqualTo("2120-10-10");
    }
}
