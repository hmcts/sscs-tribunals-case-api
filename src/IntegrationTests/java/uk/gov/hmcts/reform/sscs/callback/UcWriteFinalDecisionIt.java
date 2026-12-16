package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;

import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.presubmit.writefinaldecision.uc.UcTemplateContent;
import uk.gov.hmcts.reform.sscs.ccd.presubmit.writefinaldecision.uc.scenarios.UcScenario;
import uk.gov.hmcts.reform.sscs.model.docassembly.GenerateFileParams;
import uk.gov.hmcts.reform.sscs.model.docassembly.NoticeIssuedTemplateBody;
import uk.gov.hmcts.reform.sscs.model.docassembly.WriteFinalDecisionTemplateBody;

class UcWriteFinalDecisionIt extends WriteFinalDecisionItBase {

    @Test
    public void callToMidEventCallback_willValidateTheDate() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUC.json", "START_DATE_PLACEHOLDER", "2019-10-10");

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEvent"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().toArray()[0]).isEqualTo("Decision notice end date must be after decision notice start date");

    }

    @Test
    public void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForDescriptorRoute() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUC.json", "START_DATE_PLACEHOLDER", "2018-10-10");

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
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isTrue();
        assertThat(payload.getUcAwardRate()).isEqualTo("lower rate");
        assertThat(payload.getUcSchedule6Descriptors()).isNotNull();
        assertThat(payload.getUcSchedule6Descriptors()).hasSize(1);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerPoints()).isEqualTo(15);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerLetter()).isEqualTo("a");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerValue()).isEqualTo("Cannot, unaided by another person, either: (i) mobilise more than 50 metres on level ground without stopping in order to avoid significant discomfort or exhaustion; or (ii) repeatedly mobilise 50 metres within a reasonable timescale because of significant discomfort or exhaustion.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionValue()).isEqualTo("1. Mobilising unaided by another person with or without a walking stick, manual wheelchair or other aid if such aid is normally or could reasonably be worn or used.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionNumber()).isEqualTo("1");
        assertThat(payload.getUcNumberOfPoints()).isNotNull();
        assertThat(payload.getUcNumberOfPoints().intValue()).isEqualTo(15);
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent().toString()).isEqualTo("""
            The appeal is allowed.

            The decision made by the Secretary of State on 01/09/2018 is set aside.

            AN Test has limited capability for work.

            In applying the Work Capability Assessment 15 points were scored from the activities and descriptors in Schedule 6 of the Universal Credit (UC) Regulations 2013 made up as follows:

            1. Mobilising unaided by another person with or without a walking stick, manual wheelchair or other aid if such aid is normally or could reasonably be worn or used.\ta.Cannot, unaided by another person, either: (i) mobilise more than 50 metres on level ground without stopping in order to avoid significant discomfort or exhaustion; or (ii) repeatedly mobilise 50 metres within a reasonable timescale because of significant discomfort or exhaustion.\t15


            AN Test does not have limited capability for work-related activity because no descriptor from Schedule 7 of the UC Regulations applied. Schedule 9, paragraph 4 did not apply.

            My reasons for decision

            Something else.

            This has been an oral (face to face) hearing. The following people attended: AN Test the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page A1.

            """);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForUc_WhenNonWca_WhenQuestionsPreviouslyAnsweredAndOver15Points() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCNonWca.json", Arrays.asList("START_DATE_PLACEHOLDER", "ALLOWED_OR_REFUSED"), Arrays.asList("2018-10-10", "allowed"));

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
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isFalse();
        assertThat(payload.getUcAwardRate()).isNull();
        assertThat(payload.getUcSchedule6Descriptors()).isNull();
        assertThat(payload.getUcNumberOfPoints()).isNull();
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent().toString()).isEqualTo("""
            The appeal is allowed.

            The decision made by the Secretary of State on 01/09/2018 is set aside.

            This is my summary.

            My reasons for decision

            Something else.

            This has been an oral (face to face) hearing. The following people attended: AN Test the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page A1.

            """);
    }

    @Override
    protected String getBenefitType() {
        return "UC";
    }


    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForScenario1() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays
            .asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "ANSWER", "SCHEDULE_8_PARA_4", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\","), Arrays.asList("2018-10-10", "refused",  "No", "1c", "No", "", ""));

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
        assertThat(payload.isAllowed()).isFalse();
        assertThat(payload.isSetAside()).isFalse();
        assertThat(payload.getDateOfDecision()).isEqualTo("2018-09-01");
        assertThat(payload.getAppellantName()).isEqualTo(AN_TEST);
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isFalse();
        assertThat(payload.getUcAwardRate()).isEqualTo("no award");
        assertThat(payload.getUcSchedule6Descriptors()).isNotNull();
        assertThat(payload.getUcSchedule6Descriptors()).hasSize(1);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerPoints()).isEqualTo(9);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerLetter()).isEqualTo("c");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerValue()).isEqualTo("Cannot, unaided by another person, either: (i) mobilise more than 100 metres on level ground without stopping in order to avoid significant discomfort or exhaustion; or (ii) repeatedly mobilise 100 metres within a reasonable timescale because of significant discomfort or exhaustion.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionValue()).isEqualTo("1. Mobilising unaided by another person with or without a walking stick, manual wheelchair or other aid if such aid is normally or could reasonably be worn or used.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionNumber()).isEqualTo("1");
        assertThat(payload.getUcNumberOfPoints()).isNotNull();
        assertThat(payload.getUcNumberOfPoints().intValue()).isEqualTo(9);
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent().toString()).isEqualTo("""
            The appeal is refused.

            The decision made by the Secretary of State on 01/09/2018 is confirmed.

            AN Test does not have limited capability for work and cannot be treated as having limited capability for work.

            In applying the Work Capability Assessment 9 points were scored from the activities and descriptors in Schedule 6 of the Universal Credit (UC) Regulations 2013. This is insufficient to meet the threshold for the test. Schedule 8, paragraph 4 of the UC Regulations did not apply.

            1. Mobilising unaided by another person with or without a walking stick, manual wheelchair or other aid if such aid is normally or could reasonably be worn or used.\tc.Cannot, unaided by another person, either: (i) mobilise more than 100 metres on level ground without stopping in order to avoid significant discomfort or exhaustion; or (ii) repeatedly mobilise 100 metres within a reasonable timescale because of significant discomfort or exhaustion.\t9


            My reasons for decision

            Something else.

            This has been an oral (face to face) hearing. The following people attended: AN Test the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page A1.

            """);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForScenario1_ZeroPoints() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays
            .asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "ANSWER", "SCHEDULE_8_PARA_4", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\","), Arrays.asList("2018-10-10", "refused",  "No", "1e", "No", "", ""));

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
        assertThat(payload.isAllowed()).isFalse();
        assertThat(payload.isSetAside()).isFalse();
        assertThat(payload.getDateOfDecision()).isEqualTo("2018-09-01");
        assertThat(payload.getAppellantName()).isEqualTo(AN_TEST);
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isFalse();
        assertThat(payload.getUcAwardRate()).isEqualTo("no award");
        assertThat(payload.getUcSchedule6Descriptors()).isNotNull();
        assertThat(payload.getUcSchedule6Descriptors()).isEmpty();
        assertThat(payload.getUcNumberOfPoints().intValue()).isEqualTo(0);
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_1);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForScenario1_LowPoints() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "ANSWER", "SCHEDULE_8_PARA_4", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\","), Arrays.asList("2018-10-10", "refused",  "No", "1c", "No", "", ""));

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
        assertThat(payload.isAllowed()).isFalse();
        assertThat(payload.isSetAside()).isFalse();
        assertThat(payload.getDateOfDecision()).isEqualTo("2018-09-01");
        assertThat(payload.getAppellantName()).isEqualTo(AN_TEST);
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isFalse();
        assertThat(payload.getUcAwardRate()).isEqualTo("no award");
        assertThat(payload.getUcSchedule6Descriptors()).isNotNull();
        assertThat(payload.getUcSchedule6Descriptors()).hasSize(1);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerPoints()).isEqualTo(9);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerLetter()).isEqualTo("c");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerValue()).isEqualTo("Cannot, unaided by another person, either: (i) mobilise more than 100 metres on level ground without stopping in order to avoid significant discomfort or exhaustion; or (ii) repeatedly mobilise 100 metres within a reasonable timescale because of significant discomfort or exhaustion.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionValue()).isEqualTo("1. Mobilising unaided by another person with or without a walking stick, manual wheelchair or other aid if such aid is normally or could reasonably be worn or used.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionNumber()).isEqualTo("1");
        assertThat(payload.getUcNumberOfPoints()).isNotNull();
        assertThat(payload.getUcNumberOfPoints().intValue()).isEqualTo(9);
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_1);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario1_LowPoints_WhenIncorrectlyAllowed() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "ANSWER", "SCHEDULE_8_PARA_4", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\","), Arrays.asList("2018-10-10", "allowed",  "No", "1c", "No", "", ""));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        // Assert we get a user-friendly error message, as this combination is a possible (incorrect) combination selectable by the user
        assertThat(result.getErrors().iterator().next()).isEqualTo("You have awarded less than 15 points, specified that the appeal is allowed and specified that Support Group Only Appeal does not apply, "
            + "but have answered No for the Schedule 8 Paragraph 4 question. Please review your previous selection.");
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario1_LowPoints_WhenSchedule8Para4SetToYes() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "ANSWER", "SCHEDULE_8_PARA_4", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\","), Arrays.asList("2018-10-10", "refused",  "No", "1c", "Yes", "", ""));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario1_LowPoints_WhenSupportGroupOnlySetToYes() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "ANSWER", "SCHEDULE_8_PARA_4", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\","), Arrays.asList("2018-10-10", "refused",  "Yes", "1c", "No", "", ""));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario1_LowPoints_WhenSupportGroupOnlyNotSet() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "\"supportGroupOnlyAppeal\" : \"SUPPORT_GROUP_ONLY\",", "ANSWER", "SCHEDULE_8_PARA_4", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\","), Arrays.asList("2018-10-10", "refused",  "", "1c", "No", "", ""));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        // Assert we get a user-friendly error message, as this combination is a possible (incorrect) combination selectable by the user
        assertThat(result.getErrors().iterator().next()).isEqualTo("You have specified that the appeal is refused, but have a missing answer for the Support Group Only Appeal question. Please review your previous selection.");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario1_LowPoints_WhenSchedule8Para4NotSet() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "ANSWER", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\","), Arrays.asList("2018-10-10", "refused",  "No", "1c", "", "", ""));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }


    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario1_WhenHighPoints() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "ANSWER", "SCHEDULE_8_PARA_4", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\","), Arrays.asList("2018-10-10", "refused",  "No", "1a", "No", "", ""));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForScenario2() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "SCHEDULE_9_PARA_4", "SCHEDULE_7"), Arrays.asList("2018-10-10", "refused", "Yes", "", "No", "No"));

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
        assertThat(payload.isAllowed()).isFalse();
        assertThat(payload.isSetAside()).isFalse();
        assertThat(payload.getDateOfDecision()).isEqualTo("2018-09-01");
        assertThat(payload.getAppellantName()).isEqualTo(AN_TEST);
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isTrue();
        assertThat(payload.getUcAwardRate()).isEqualTo("lower rate");
        assertThat(payload.getUcSchedule6Descriptors()).isNull();
        assertThat(payload.getUcNumberOfPoints()).isNull();
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_2);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario2_WhenIncorrectlyAllowed() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "SCHEDULE_9_PARA_4", "SCHEDULE_7"), Arrays.asList("2018-10-10", "allowed", "Yes", "", "No", "No"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().iterator().next()).isEqualTo("You have specified that the appeal is allowed, specified that Support Group Only Appeal applies and made no selections for the Schedule 7 Activities question, but have answered No for the Schedule 9 Paragraph 4 question. Please review your previous selection.");

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario2_WhenSchedule9Para4NotSet() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7"), Arrays.asList("2018-10-10", "refused", "Yes", "", "", "No"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario2_WhenSchedule7NotSet() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "SCHEDULE_9_PARA_4", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\","), Arrays.asList("2018-10-10", "refused", "Yes", "", "No", ""));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }


    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForScenario3() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "SCHEDULE_9_PARA_4", "SCHEDULE_7"), Arrays.asList("2018-10-10", "allowed", "Yes", "", "Yes", "No"));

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
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isTrue();
        assertThat(payload.getUcAwardRate()).isEqualTo("higher rate");
        assertThat(payload.getUcSchedule6Descriptors()).isNull();
        assertThat(payload.getUcNumberOfPoints()).isNull();
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_3);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario3_WhenIncorrectlyRefused() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "SCHEDULE_9_PARA_4", "SCHEDULE_7"), Arrays.asList("2018-10-10", "refused", "Yes", "", "Yes", "No"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().iterator().next()).isEqualTo("You have awarded less than 15 points, specified that the appeal is refused and specified that Support Group Only Appeal applies, but have answered Yes for the Schedule 9 Paragraph 4 question. Please review your previous selection.");

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario3_WhenSchedule9Para4NotSet() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7"), Arrays.asList("2018-10-10", "allowed", "Yes", "", "", "No"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario3_WhenSchedule7NotSet() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "SCHEDULE_9_PARA_4", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\","), Arrays.asList("2018-10-10", "refused", "Yes", "", "Yes", ""));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForScenario4() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7"), Arrays.asList("2018-10-10", "allowed", "Yes", "", "", "Yes"));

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
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isTrue();
        assertThat(payload.getUcAwardRate()).isEqualTo("higher rate");
        assertThat(payload.getUcSchedule6Descriptors()).isNull();
        assertThat(payload.getUcNumberOfPoints()).isNull();
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_4);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario4_WhenIncorrectlyRefused() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7"), Arrays.asList("2018-10-10", "refused", "Yes", "", "", "Yes"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().iterator().next()).isEqualTo("You have awarded less than 15 points, specified that the appeal is refused and specified that Support Group Only Appeal applies, but have made selections for the Schedule 7 Activities question and a missing answer for the Schedule 9 Paragraph 4 question. Please review your previous selection.");

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }


    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario4_WhenNoSchedule7() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7"), Arrays.asList("2018-10-10", "allowed", "Yes", "", "", "No"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario5() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "SCHEDULE_9_PARA_4", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "", "No", "No", "1a"));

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
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isTrue();
        assertThat(payload.getUcAwardRate()).isEqualTo("lower rate");
        assertThat(payload.getUcSchedule6Descriptors()).isNotNull();
        assertThat(payload.getUcSchedule6Descriptors()).hasSize(1);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerPoints()).isEqualTo(15);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerLetter()).isEqualTo("a");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerValue()).isEqualTo("Cannot, unaided by another person, either: (i) mobilise more than 50 metres on level ground without stopping in order to avoid significant discomfort or exhaustion; or (ii) repeatedly mobilise 50 metres within a reasonable timescale because of significant discomfort or exhaustion.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionValue()).isEqualTo("1. Mobilising unaided by another person with or without a walking stick, manual wheelchair or other aid if such aid is normally or could reasonably be worn or used.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionNumber()).isEqualTo("1");
        assertThat(payload.getUcNumberOfPoints()).isNotNull();
        assertThat(payload.getUcNumberOfPoints().intValue()).isEqualTo(15);
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_5);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario5_WhenIncorrectlyRefused() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "SCHEDULE_9_PARA_4", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "refused", "No", "", "No", "No", "1a"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().iterator().next()).isEqualTo("You have specified that the appeal is refused and specified that Support Group Only Appeal does not apply, but have not awarded less than 15 points, a missing answer for the Schedule 8 Paragraph 4 question, submitted an unexpected answer for the Schedule 7 Activities question and submitted an unexpected answer for the Schedule 9 Paragraph 4 question. Please review your previous selection.");

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario5_Schedule9Para4NotSet() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "", "", "No", "1a"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario5_LowPoints() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "", "", "No", "1c"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForScenario6() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "", "", "Yes", "1a"));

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
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isTrue();
        assertThat(payload.getUcAwardRate()).isEqualTo("higher rate");
        assertThat(payload.getUcSchedule6Descriptors()).isNotNull();
        assertThat(payload.getUcSchedule6Descriptors()).hasSize(1);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerPoints()).isEqualTo(15);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerLetter()).isEqualTo("a");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerValue()).isEqualTo("Cannot, unaided by another person, either: (i) mobilise more than 50 metres on level ground without stopping in order to avoid significant discomfort or exhaustion; or (ii) repeatedly mobilise 50 metres within a reasonable timescale because of significant discomfort or exhaustion.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionValue()).isEqualTo("1. Mobilising unaided by another person with or without a walking stick, manual wheelchair or other aid if such aid is normally or could reasonably be worn or used.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionNumber()).isEqualTo("1");
        assertThat(payload.getUcNumberOfPoints()).isNotNull();
        assertThat(payload.getUcNumberOfPoints().intValue()).isEqualTo(15);
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_6);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario6_WhenIncorrectlyRefused() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "refused", "No", "", "", "Yes", "1a"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().iterator().next()).isEqualTo("You have specified that the appeal is refused and specified that Support Group Only Appeal does not apply, but have not awarded less than 15 points, a missing answer for the Schedule 8 Paragraph 4 question and submitted an unexpected answer for the Schedule 7 Activities question. Please review your previous selection.");

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario6_WhenSchedule7NotSet() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\",", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "", "", "", "1a"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario6_WhenNotSchedule7() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "", "", "No", "1a"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario6_WhenLowPoints() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "", "", "Yes", "1c"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForScenario7() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "SCHEDULE_8_PARA_4", "SCHEDULE_9_PARA_4", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "Yes", "No", "No", "1c"));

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
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isTrue();
        assertThat(payload.getUcAwardRate()).isEqualTo("lower rate");
        assertThat(payload.getUcSchedule6Descriptors()).isNotNull();
        assertThat(payload.getUcSchedule6Descriptors()).hasSize(1);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerPoints()).isEqualTo(9);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerLetter()).isEqualTo("c");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerValue()).isEqualTo("Cannot, unaided by another person, either: (i) mobilise more than 100 metres on level ground without stopping in order to avoid significant discomfort or exhaustion; or (ii) repeatedly mobilise 100 metres within a reasonable timescale because of significant discomfort or exhaustion.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionValue()).isEqualTo("1. Mobilising unaided by another person with or without a walking stick, manual wheelchair or other aid if such aid is normally or could reasonably be worn or used.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionNumber()).isEqualTo("1");
        assertThat(payload.getUcNumberOfPoints()).isNotNull();
        assertThat(payload.getUcNumberOfPoints().intValue()).isEqualTo(9);
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_7);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario7_WhenIncorrectlyRefused() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "SCHEDULE_8_PARA_4", "SCHEDULE_9_PARA_4", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "refused", "No", "Yes", "No", "No", "1c"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().iterator().next()).isEqualTo("You have specified that the appeal is refused and specified that Support Group Only Appeal does not apply, but have answered Yes for the Schedule 8 Paragraph 4 question, submitted an unexpected answer for the Schedule 7 Activities question and submitted an unexpected answer for the Schedule 9 Paragraph 4 question. Please review your previous selection.");

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario7_WhenSchedule9Para4NotSet() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "SCHEDULE_8_PARA_4", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "Yes", "", "No", "1c"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario7_WhenSchedule7NotSet() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "SCHEDULE_8_PARA_4", "SCHEDULE_9_PARA_4", "\"ucWriteFinalDecisionSchedule7ActivitiesApply\" : \"SCHEDULE_7\",", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "Yes", "No", "", "1c"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario7_WhenSchedule8Para4IncorrectlyDoesNotApply() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "SCHEDULE_8_PARA_4", "SCHEDULE_9_PARA_4", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "No", "No", "No", "1c"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().iterator().next()).isEqualTo("You have awarded less than 15 points, specified that the appeal is allowed and specified that Support Group Only Appeal does not apply, but have answered No for the Schedule 8 Paragraph 4 question. Please review your previous selection.");

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }


    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForScenario8() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "SCHEDULE_8_PARA_4", "SCHEDULE_9_PARA_4", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "Yes", "Yes", "No", "1c"));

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
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isTrue();
        assertThat(payload.getUcAwardRate()).isEqualTo("higher rate");
        assertThat(payload.getUcSchedule6Descriptors()).isNotNull();
        assertThat(payload.getUcSchedule6Descriptors()).hasSize(1);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerPoints()).isEqualTo(9);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerLetter()).isEqualTo("c");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerValue()).isEqualTo("Cannot, unaided by another person, either: (i) mobilise more than 100 metres on level ground without stopping in order to avoid significant discomfort or exhaustion; or (ii) repeatedly mobilise 100 metres within a reasonable timescale because of significant discomfort or exhaustion.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionValue()).isEqualTo("1. Mobilising unaided by another person with or without a walking stick, manual wheelchair or other aid if such aid is normally or could reasonably be worn or used.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionNumber()).isEqualTo("1");
        assertThat(payload.getUcNumberOfPoints()).isNotNull();
        assertThat(payload.getUcNumberOfPoints().intValue()).isEqualTo(9);
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_8);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario8_WhenIncorrectlyRefused() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "SCHEDULE_8_PARA_4", "SCHEDULE_9_PARA_4", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "refused", "No", "Yes", "Yes", "No", "1c"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().iterator().next()).isEqualTo("You have specified that the appeal is refused and specified that Support Group Only Appeal does not apply, but have answered Yes for the Schedule 8 Paragraph 4 question, submitted an unexpected answer for the Schedule 7 Activities question and submitted an unexpected answer for the Schedule 9 Paragraph 4 question. Please review your previous selection.");

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForScenario9() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "SCHEDULE_8_PARA_4", "SCHEDULE_9_PARA_4", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "Yes", "No", "Yes", "1c"));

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
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isTrue();
        assertThat(payload.getUcAwardRate()).isEqualTo("higher rate");
        assertThat(payload.getUcSchedule6Descriptors()).isNotNull();
        assertThat(payload.getUcSchedule6Descriptors()).hasSize(1);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerPoints()).isEqualTo(9);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerLetter()).isEqualTo("c");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerValue()).isEqualTo("Cannot, unaided by another person, either: (i) mobilise more than 100 metres on level ground without stopping in order to avoid significant discomfort or exhaustion; or (ii) repeatedly mobilise 100 metres within a reasonable timescale because of significant discomfort or exhaustion.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionValue()).isEqualTo("1. Mobilising unaided by another person with or without a walking stick, manual wheelchair or other aid if such aid is normally or could reasonably be worn or used.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionNumber()).isEqualTo("1");
        assertThat(payload.getUcNumberOfPoints()).isNotNull();
        assertThat(payload.getUcNumberOfPoints().intValue()).isEqualTo(9);
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_9);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario9_WhenIncorrectlyRefused() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "SCHEDULE_8_PARA_4", "SCHEDULE_9_PARA_4", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "refused", "No", "Yes", "No", "Yes", "1c"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().iterator().next()).isEqualTo("You have specified that the appeal is refused and specified that Support Group Only Appeal does not apply, but have answered Yes for the Schedule 8 Paragraph 4 question and submitted an unexpected answer for the Schedule 7 Activities question. Please review your previous selection.");

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForUcWcaScenario10Refused() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCNonWca.json", Arrays.asList("START_DATE_PLACEHOLDER", "ALLOWED_OR_REFUSED", "ANSWERED_QUESTIONS"), Arrays.asList("2018-10-10", "refused", ""));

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
        assertThat(payload.isAllowed()).isFalse();
        assertThat(payload.isSetAside()).isFalse();
        assertThat(payload.getDateOfDecision()).isEqualTo("2018-09-01");
        assertThat(payload.getAppellantName()).isEqualTo(AN_TEST);
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isFalse();
        assertThat(payload.getUcAwardRate()).isNull();
        assertThat(payload.getUcSchedule6Descriptors()).isNull();
        assertThat(payload.getUcNumberOfPoints()).isNull();
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent().toString()).isEqualTo("""
            The appeal is refused.

            The decision made by the Secretary of State on 01/09/2018 is confirmed.

            This is my summary.

            My reasons for decision

            Something else.

            This has been an oral (face to face) hearing. The following people attended: AN Test the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page A1.

            """);
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_10);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForUcNonWcaScenario10Allowed() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCNonWca.json", Arrays.asList("START_DATE_PLACEHOLDER", "ALLOWED_OR_REFUSED", "ANSWERED_QUESTIONS"), Arrays.asList("2018-10-10", "allowed", ""));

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
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isFalse();
        assertThat(payload.getUcAwardRate()).isNull();
        assertThat(payload.getUcSchedule6Descriptors()).isNull();
        assertThat(payload.getUcNumberOfPoints()).isNull();
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent().toString()).isEqualTo("""
            The appeal is allowed.

            The decision made by the Secretary of State on 01/09/2018 is set aside.

            This is my summary.

            My reasons for decision

            Something else.

            This has been an oral (face to face) hearing. The following people attended: AN Test the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page A1.

            """);
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_10);
    }


    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForUcNonWca_WhenPreviousQuestionsAnsweredAndOver15Points() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCNonWca.json", Arrays.asList("START_DATE_PLACEHOLDER", "ALLOWED_OR_REFUSED", "ANSWERED_QUESTIONS"), Arrays.asList("2018-10-10", "allowed", "mobilisingUnaided\", \"standingAndSitting"));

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
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isFalse();
        assertThat(payload.getUcAwardRate()).isNull();
        assertThat(payload.getUcSchedule6Descriptors()).isNull();
        assertThat(payload.getUcNumberOfPoints()).isNull();
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent().toString()).isEqualTo("""
            The appeal is allowed.

            The decision made by the Secretary of State on 01/09/2018 is set aside.

            This is my summary.

            My reasons for decision

            Something else.

            This has been an oral (face to face) hearing. The following people attended: AN Test the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page A1.

            """);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForScenario12() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "SCHEDULE_9_PARA_4", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "", "Yes", "No", "1a"));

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
        assertThat(payload.getStartDate()).isEqualTo("2018-10-10");
        assertThat(payload.getEndDate()).isEqualTo("2018-11-10");
        assertThat(payload.isIndefinite()).isFalse();
        assertThat(payload.isUcIsEntited()).isTrue();
        assertThat(payload.getUcAwardRate()).isEqualTo("higher rate");
        assertThat(payload.getUcSchedule6Descriptors()).isNotNull();
        assertThat(payload.getUcSchedule6Descriptors()).hasSize(1);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerPoints()).isEqualTo(15);
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerLetter()).isEqualTo("a");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityAnswerValue()).isEqualTo("Cannot, unaided by another person, either: (i) mobilise more than 50 metres on level ground without stopping in order to avoid significant discomfort or exhaustion; or (ii) repeatedly mobilise 50 metres within a reasonable timescale because of significant discomfort or exhaustion.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionValue()).isEqualTo("1. Mobilising unaided by another person with or without a walking stick, manual wheelchair or other aid if such aid is normally or could reasonably be worn or used.");
        assertThat(payload.getUcSchedule6Descriptors().getFirst().getActivityQuestionNumber()).isEqualTo("1");
        assertThat(payload.getUcNumberOfPoints()).isNotNull();
        assertThat(payload.getUcNumberOfPoints().intValue()).isEqualTo(15);
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
        assertThat(parentPayload.getWriteFinalDecisionTemplateContent()).isNotNull();
        UcTemplateContent ucTemplateContent = (UcTemplateContent)parentPayload.getWriteFinalDecisionTemplateContent();
        assertThat(ucTemplateContent.getScenario()).isEqualTo(UcScenario.SCENARIO_12);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario12_WhenIncorrectlyRefused() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "SCHEDULE_9_PARA_4", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "refused", "No", "", "Yes", "No", "1a"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().iterator().next()).isEqualTo("You have specified that the appeal is refused and specified that Support Group Only Appeal does not apply, but have not awarded less than 15 points, a missing answer for the Schedule 8 Paragraph 4 question, submitted an unexpected answer for the Schedule 7 Activities question and submitted an unexpected answer for the Schedule 9 Paragraph 4 question. Please review your previous selection.");

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }




    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario12_WhenSchedule9Para4NotSet() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "\"doesSchedule9Paragraph4Apply\" : \"SCHEDULE_9_PARA_4\",", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "", "", "No", "1a"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willNotPreviewTheDocumentForScenario12_WhenLowPoints() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorUCScenario.json", Arrays.asList("START_DATE_PLACEHOLDER","ALLOWED_OR_REFUSED", "SUPPORT_GROUP_ONLY", "\"doesSchedule8Paragraph4Apply\" : \"SCHEDULE_8_PARA_4\",", "SCHEDULE_9_PARA_4", "SCHEDULE_7", "ANSWER"), Arrays.asList("2018-10-10", "allowed", "No", "", "Yes", "No", "1c"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(userInfo.getGivenName()).thenReturn("Judge");
        when(userInfo.getFamilyName()).thenReturn("Full Name");

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);

        // This combination is not possible with the correctly configured ccd page flow - just assert that we defensively prevent document generation
        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo("http://dm-store:5005/documents/7539160a-b124-4539-b7c1-f3dcfbcea94c");
        verifyNoInteractions(generateFile);
    }
}
