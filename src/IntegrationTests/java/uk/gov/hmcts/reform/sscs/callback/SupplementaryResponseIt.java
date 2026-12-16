package uk.gov.hmcts.reform.sscs.callback;

import static java.lang.Long.parseLong;
import static org.assertj.core.api.Assertions.assertThat;
import static uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReferralReason.REVIEW_AUDIO_VIDEO_EVIDENCE;
import static uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReviewState.REVIEW_BY_JUDGE;
import static uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReviewState.REVIEW_BY_TCW;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;

import com.fasterxml.jackson.core.JsonProcessingException;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import uk.gov.hmcts.reform.sscs.ccd.callback.Callback;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.Appeal;
import uk.gov.hmcts.reform.sscs.ccd.domain.CaseDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.DocumentLink;
import uk.gov.hmcts.reform.sscs.ccd.domain.DwpResponseDocument;
import uk.gov.hmcts.reform.sscs.ccd.domain.DwpState;
import uk.gov.hmcts.reform.sscs.ccd.domain.EventType;
import uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReviewState;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.State;
import uk.gov.hmcts.reform.sscs.ccd.domain.YesNo;
import uk.gov.hmcts.reform.sscs.ccd.presubmit.supplementaryresponse.SupplementaryResponseAboutToSubmitHandler;

@SpringBootTest
@AutoConfigureMockMvc
class SupplementaryResponseIt extends AbstractEventIt {

    private static final String JURISDICTION = "Benefit";
    private static final String SUP_RESPONSE_DOC_PDF_NAME = "supResponseDoc.pdf";
    private static final String SUP_RESPONSE_DOC_MP3_NAME = "supResponseDoc.mp3";
    private static final String SUP_RESPONSE_OTHER_DOC_PDF_NAME = "other" + SUP_RESPONSE_DOC_PDF_NAME;
    private SscsCaseData sscsCaseData;

    @BeforeEach
    void setup() throws IOException {
        super.setup();
        sscsCaseData = SscsCaseData.builder()
                .ccdCaseId("1")
                .state(State.WITH_DWP)
                .appeal(Appeal.builder().build()).build();
        setJson();
    }

    @Test
    void shouldReturnAnErrorWhenNoResponseDocumentAdded() throws Exception {
        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().iterator().next()).isEqualTo(SupplementaryResponseAboutToSubmitHandler.SUPPLEMENTARY_RESPONSE_DOCUMENT_CANNOT_BE_EMPTY);
    }

    @Test
    void shouldReturnScannedDocumentWhenResponseDocumentAdded() throws Exception {

        sscsCaseData.setDwpSupplementaryResponseDoc(getGenericDwpResponseDocument(SUP_RESPONSE_DOC_PDF_NAME));
        setJson();

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getData().getEvidenceHandled()).isEqualTo(YesNo.NO.getValue());
        assertThat(result.getData().getDwpState()).isEqualTo(DwpState.SUPPLEMENTARY_RESPONSE);
        assertThat(result.getData().getScannedDocuments()).hasSize(1);
        assertThat(result.getData().getScannedDocuments().getFirst().getValue().getFileName()).isEqualTo(SUP_RESPONSE_DOC_PDF_NAME);
    }

    @Test
    void shouldReturnScannedDocumentsWhenResponseAndOtherDocumentAdded() throws Exception {

        sscsCaseData.setDwpSupplementaryResponseDoc(getGenericDwpResponseDocument(SUP_RESPONSE_DOC_PDF_NAME));
        sscsCaseData.setDwpOtherDoc(getGenericDwpResponseDocument(SUP_RESPONSE_OTHER_DOC_PDF_NAME));
        setJson();

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getData().getEvidenceHandled()).isEqualTo(YesNo.NO.getValue());
        assertThat(result.getData().getDwpState()).isEqualTo(DwpState.SUPPLEMENTARY_RESPONSE);
        assertThat(result.getData().getScannedDocuments()).hasSize(2);
        assertThat(result.getData().getScannedDocuments().stream()
                .anyMatch(sd -> sd.getValue().getFileName().equals(SUP_RESPONSE_DOC_PDF_NAME))).isTrue();
        assertThat(result.getData().getScannedDocuments().stream()
                .anyMatch(sd -> sd.getValue().getFileName().equals("other" + SUP_RESPONSE_DOC_PDF_NAME))).isTrue();
    }

    @Test
    void shouldReturnScannedDocumentsAndReviewStateAndReferralReasonWhenResponseAndOtherAvDocumentAddedAndNotReviewedByJudge() throws Exception {

        sscsCaseData.setDwpSupplementaryResponseDoc(getGenericDwpResponseDocument(SUP_RESPONSE_DOC_PDF_NAME));
        sscsCaseData.setDwpOtherDoc(getGenericDwpResponseDocument(SUP_RESPONSE_DOC_MP3_NAME));
        sscsCaseData.setInterlocReviewState(InterlocReviewState.NONE);
        setJson();

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getData().getEvidenceHandled()).isEqualTo(YesNo.NO.getValue());
        assertThat(result.getData().getDwpState()).isEqualTo(DwpState.SUPPLEMENTARY_RESPONSE);
        assertThat(result.getData().getScannedDocuments()).hasSize(1);
        assertThat(result.getData().getScannedDocuments().getFirst().getValue().getFileName()).isEqualTo(SUP_RESPONSE_DOC_PDF_NAME);
        assertThat(result.getData().getAudioVideoEvidence()).hasSize(1);
        assertThat(result.getData().getAudioVideoEvidence().getFirst().getValue().getFileName()).isEqualTo(SUP_RESPONSE_DOC_MP3_NAME);
        assertThat(result.getData().getInterlocReferralReason()).isEqualTo(REVIEW_AUDIO_VIDEO_EVIDENCE);
        assertThat(result.getData().getInterlocReviewState()).isEqualTo(REVIEW_BY_TCW);
    }

    @Test
    void shouldReturnScannedDocumentsAndReferralReasonWhenResponseAndOtherAvDocumentAddedAndReviewedByJudge() throws Exception {

        sscsCaseData.setDwpSupplementaryResponseDoc(getGenericDwpResponseDocument(SUP_RESPONSE_DOC_PDF_NAME));
        sscsCaseData.setDwpOtherDoc(getGenericDwpResponseDocument(SUP_RESPONSE_DOC_MP3_NAME));
        sscsCaseData.setInterlocReviewState(REVIEW_BY_JUDGE);
        setJson();

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getData().getEvidenceHandled()).isEqualTo(YesNo.NO.getValue());
        assertThat(result.getData().getDwpState()).isEqualTo(DwpState.SUPPLEMENTARY_RESPONSE);
        assertThat(result.getData().getScannedDocuments()).hasSize(1);
        assertThat(result.getData().getScannedDocuments().getFirst().getValue().getFileName()).isEqualTo(SUP_RESPONSE_DOC_PDF_NAME);
        assertThat(result.getData().getAudioVideoEvidence()).hasSize(1);
        assertThat(result.getData().getAudioVideoEvidence().getFirst().getValue().getFileName()).isEqualTo(SUP_RESPONSE_DOC_MP3_NAME);
        assertThat(result.getData().getInterlocReferralReason()).isEqualTo(REVIEW_AUDIO_VIDEO_EVIDENCE);
    }

    @NotNull
    private DwpResponseDocument getGenericDwpResponseDocument(String fileName) {
        return DwpResponseDocument.builder()
                .documentFileName(fileName)
                .documentLink(DocumentLink.builder().documentUrl(
                        "documentUrl").documentFilename(fileName).build())
                .build();
    }

    private void setJson() throws JsonProcessingException {
        CaseDetails<SscsCaseData> caseDetails = new CaseDetails<>(parseLong(sscsCaseData.getCcdCaseId()), JURISDICTION,
                sscsCaseData.getState(), sscsCaseData, LocalDateTime.now(), "Benefit");
        Callback<SscsCaseData> callback = new Callback<>(caseDetails, Optional.empty(),
                EventType.DWP_SUPPLEMENTARY_RESPONSE, false);
        json = mapper.writeValueAsString(callback);
    }

}
