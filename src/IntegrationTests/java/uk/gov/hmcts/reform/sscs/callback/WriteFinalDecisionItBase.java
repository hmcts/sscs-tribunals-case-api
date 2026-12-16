package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.ccd.callback.DocumentType.DRAFT_DECISION_NOTICE;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import uk.gov.hmcts.reform.authorisation.generators.AuthTokenGenerator;
import uk.gov.hmcts.reform.ccd.client.CoreCaseDataApi;
import uk.gov.hmcts.reform.idam.client.IdamClient;
import uk.gov.hmcts.reform.idam.client.models.UserDetails;
import uk.gov.hmcts.reform.idam.client.models.UserInfo;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.docassembly.GenerateFile;
import uk.gov.hmcts.reform.sscs.model.docassembly.GenerateFileParams;
import uk.gov.hmcts.reform.sscs.model.docassembly.NoticeIssuedTemplateBody;
import uk.gov.hmcts.reform.sscs.model.docassembly.WriteFinalDecisionTemplateBody;
import uk.gov.hmcts.reform.sscs.service.EvidenceManagementService;

@SpringBootTest
@AutoConfigureMockMvc
abstract class WriteFinalDecisionItBase extends AbstractEventIt {

    @MockitoBean
    protected CoreCaseDataApi coreCaseDataApi;

    @MockitoBean
    protected IdamClient idamClient;

    @MockitoBean
    protected AuthTokenGenerator authTokenGenerator;

    @MockitoBean
    protected EvidenceManagementService evidenceManagementService;

    @MockitoBean
    protected GenerateFile generateFile;

    @MockitoBean
    protected UserDetails userDetails;
    @MockitoBean
    protected UserInfo userInfo;

    protected abstract String getBenefitType();

    abstract void callToMidEventCallback_willValidateTheDate() throws Exception;

    abstract void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForDescriptorRoute() throws Exception;

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForNonDescriptorRoute() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionNonDescriptor.json", Arrays.asList("START_DATE_PLACEHOLDER", "BENEFIT_TYPE"), Arrays.asList("2018-10-10", getBenefitType()));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateBody payload = parentPayload.getWriteFinalDecisionTemplateBody();

        assertThat(parentPayload.getAppellantFullName()).isEqualTo(AN_TEST);
        assertThat(parentPayload.getCaseId()).isEqualTo("12345656789");
        assertThat(parentPayload.getNino()).isEqualTo("JT 12 34 56 D");
        assertThat(parentPayload.getNoticeType()).isEqualTo("DRAFT DECISION NOTICE");
        assertThat(parentPayload.getUserName()).isEqualTo("Judge Full Name");
        assertThat(payload.getHeldOn()).isEqualTo(LocalDate.parse("2017-07-17"));
        assertThat(payload.getHeldAt()).isEqualTo("Chester Magistrate's Court");
        assertThat(payload.getHeldBefore()).isEqualTo("Tribunal Judge Full Name, Panel Member 1 and Panel Member 2");
        assertThat(payload.isAllowed()).isTrue();
        assertThat(payload.isSetAside()).isTrue();
        assertThat(payload.getDateOfDecision()).isEqualTo("2018-09-01");
        assertThat(payload.getAppellantName()).isEqualTo(AN_TEST);
        assertThat(payload.getStartDate()).isNull();
        assertThat(payload.getEndDate()).isNull();
        assertThat(payload.isIndefinite()).isTrue();
        assertThat(payload.isDailyLivingIsEntited()).isFalse();
        assertThat(payload.isDailyLivingIsSeverelyLimited()).isFalse();
        assertThat(payload.getDailyLivingAwardRate()).isNull();
        assertThat(payload.getDailyLivingDescriptors()).isNull();
        assertThat(payload.getDailyLivingNumberOfPoints()).isNull();
        assertThat(payload.isMobilityIsEntited()).isFalse();
        assertThat(payload.isMobilityIsSeverelyLimited()).isFalse();
        assertThat(payload.getMobilityAwardRate()).isNull();
        assertThat(payload.getMobilityDescriptors()).isNull();
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getDetailsOfDecision()).isNotNull();
        assertThat(payload.getDetailsOfDecision()).isEqualTo("The details of the decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
    }

    @Test
    void callToAboutToSubmitHandler_willWriteDraftFinalDecisionToCase() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptor" + getBenefitType() + ".json", Arrays.asList("START_DATE_PLACEHOLDER", "GENERATED_DATE"), Arrays.asList("2018-10-10", "2018-10-12"));

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getOutcome()).isNull();

        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentType()).isEqualTo(DRAFT_DECISION_NOTICE.getValue());
        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentDateAdded()).isEqualTo(LocalDate.now().toString());
        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Draft Decision Notice generated on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-YYYY")) + ".pdf");
    }

    /**
     * Due to a CCD bug ( https://tools.hmcts.net/jira/browse/RDM-8200 ) we have had
     * to implement a workaround in WriteFinalDecisionAboutToSubmitHandler to set
     * the generated date to now, even though it is already being determined by the
     * preview document handler.  This is because on submission, the correct generated date
     * (the one referenced in the preview document) is being overwritten to a null value.
     * Once RDM-8200 is fixed and we remove the workaround, this test should be changed
     * to assert that a "something has gone wrong" error is displayed instead of
     * previewing the document, as a null generated date would indicate that the
     * date in the preview document hasn't been set.
     *
     */
    @Test
    void callToAboutToSubmitHandler_willWriteDraftFinalDecisionToCaseWithGeneratedDateAsNowWhenSubmittedGeneratedDateIsNull() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptor" + getBenefitType() + ".json", Arrays.asList("START_DATE_PLACEHOLDER", " \"writeFinalDecisionGeneratedDate\" : \"GENERATED_DATE\","), Arrays.asList("2018-10-10", " \"writeFinalDecisionGeneratedDate\" : null,"));

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getOutcome()).isNull();


        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionGeneratedDate()).isNotNull();
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionGeneratedDate()).isEqualTo(LocalDate.now().toString());

        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentType()).isEqualTo(DRAFT_DECISION_NOTICE.getValue());
        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentDateAdded()).isEqualTo(LocalDate.now().toString());
        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Draft Decision Notice generated on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-YYYY")) + ".pdf");
    }

    /**
     * This test asserts that whatever the value of the existing generated date from CCD
     * submitted as part of the payload to the WriterFinalSubmissionAboutToSubmitHandler,
     * then that date is updated to now() after the WriterFinalSubmissionAboutToSubmitHandler is called.
     * This is due to a workaround we have implemented in the WriterFinalSubmissionAboutToSubmitHandler
     *
     */
    @Test
    void callToAboutToSubmitHandler_willWriteDraftFinalDecisionToCaseWithGeneratedDateAsNowWhenSubmittedGeneratedDateIsSet() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptor" + getBenefitType() + ".json", Arrays.asList("START_DATE_PLACEHOLDER", "GENERATED_DATE"), Arrays.asList("2018-10-10", "2018-10-12"));

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getOutcome()).isNull();


        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionGeneratedDate()).isNotNull();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionGeneratedDate()).isEqualTo(LocalDate.now().toString());

        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentType()).isEqualTo(DRAFT_DECISION_NOTICE.getValue());
        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentDateAdded()).isEqualTo(LocalDate.now().toString());
        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Draft Decision Notice generated on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-YYYY")) + ".pdf");
    }

    @Test
    void callToAboutToSubmitHandler_willWriteDraftFinalDecisionToCaseForNonDescriptorRoute() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionNonDescriptor.json", Arrays.asList("START_DATE_PLACEHOLDER", "BENEFIT_TYPE"), Arrays.asList("2018-10-10", getBenefitType()));

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getOutcome()).isNull();

        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentType()).isEqualTo(DRAFT_DECISION_NOTICE.getValue());
        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentDateAdded()).isEqualTo(LocalDate.now().toString());
        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Draft Decision Notice generated on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-YYYY")) + ".pdf");
    }

    @Test
    void callToAboutToSubmitHandler_willWriteManuallyUploadedFinalDecisionToCaseForNonDescriptorRoute() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionManualUploadNonDescriptor.json", Arrays.asList("BENEFIT_TYPE"), Arrays.asList(getBenefitType()));

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getOutcome()).isNull();

        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentType()).isEqualTo(DRAFT_DECISION_NOTICE.getValue());
        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentDateAdded()).isEqualTo(LocalDate.now().toString());
        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Draft Decision Notice generated on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy")) + ".pdf");
    }
}
