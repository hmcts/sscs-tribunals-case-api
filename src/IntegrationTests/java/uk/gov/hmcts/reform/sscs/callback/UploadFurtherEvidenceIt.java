package uk.gov.hmcts.reform.sscs.callback;

import static java.lang.String.format;
import static java.util.Collections.singletonList;
import static org.assertj.core.api.Assertions.assertThat;
import static uk.gov.hmcts.reform.sscs.ccd.callback.CallbackType.ABOUT_TO_SUBMIT;
import static uk.gov.hmcts.reform.sscs.ccd.domain.EventType.UPLOAD_FURTHER_EVIDENCE;
import static uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReferralReason.REVIEW_AUDIO_VIDEO_EVIDENCE;

import java.io.IOException;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.Appeal;
import uk.gov.hmcts.reform.sscs.ccd.domain.DocumentLink;
import uk.gov.hmcts.reform.sscs.ccd.domain.DraftSscsDocument;
import uk.gov.hmcts.reform.sscs.ccd.domain.DraftSscsDocumentDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReviewState;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.State;
import uk.gov.hmcts.reform.sscs.ccd.domain.UploadParty;
import uk.gov.hmcts.reform.sscs.ccd.domain.YesNo;

@SpringBootTest
@AutoConfigureMockMvc
class UploadFurtherEvidenceIt extends AbstractEventIt {

    static final String JURISDICTION = "Benefit";
    private SscsCaseData sscsCaseData;

    @BeforeEach
    void setup() throws IOException {
        super.setup();
        sscsCaseData = SscsCaseData.builder()
                .ccdCaseId("1")
                .state(State.READY_TO_LIST)
                .interlocReviewState(InterlocReviewState.REVIEW_BY_TCW)
                .appeal(Appeal.builder().build()).build();
        setJson(sscsCaseData, UPLOAD_FURTHER_EVIDENCE);
    }


    @ParameterizedTest
    @ValueSource(strings = {"pdf", "PDF", "mp3", "MP3", "mp4", "MP4"})
    void shouldMoveOneDraftUploadsToSscsDocumentsOrAudioVideoEvidence(String fileType) throws Exception {
        final List<DraftSscsDocument> draftDocs = getDraftSscsDocuments(format("document.%s", fileType));
        sscsCaseData.setDraftFurtherEvidenceDocuments(draftDocs);
        setJson(sscsCaseData, UPLOAD_FURTHER_EVIDENCE);
        
        PreSubmitCallbackResponse<SscsCaseData> result = assertResponseOkAndGetResult(ABOUT_TO_SUBMIT);

        assertThat(result.getErrors()).isEmpty();
        assertThat(result.getData().getDraftFurtherEvidenceDocuments()).isNull();
        if (fileType.equalsIgnoreCase("pdf")) {
            assertThat(result.getData().getSscsDocument()).hasSize(1);
            assertThat(result.getData().getAudioVideoEvidence()).isNull();
            assertThat(result.getData().getHasUnprocessedAudioVideoEvidence()).isEqualTo(YesNo.NO);
        } else {
            assertThat(result.getData().getSscsDocument()).isNull();
            assertThat(result.getData().getAudioVideoEvidence()).hasSize(1);
            assertThat(result.getData().getAudioVideoEvidence().getFirst().getValue().getPartyUploaded()).isEqualTo(UploadParty.CTSC);
            assertThat(result.getData().getInterlocReferralReason()).isEqualTo(REVIEW_AUDIO_VIDEO_EVIDENCE);
            assertThat(result.getData().getHasUnprocessedAudioVideoEvidence()).isEqualTo(YesNo.YES);
        }
    }

    @NotNull
    private List<DraftSscsDocument> getDraftSscsDocuments(String fileName) {
        final DraftSscsDocument doc = DraftSscsDocument.builder().value(DraftSscsDocumentDetails.builder()
                .documentFileName(fileName)
                .documentType("appellantEvidence")
                .documentLink(DocumentLink.builder().documentUrl(
                        "documentUrl").documentFilename(fileName).build())
                .build()).build();
        return singletonList(doc);
    }

}
