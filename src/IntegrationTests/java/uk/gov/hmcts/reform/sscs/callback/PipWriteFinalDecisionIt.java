package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.ccd.callback.DocumentType.DRAFT_DECISION_NOTICE;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.model.docassembly.Descriptor;
import uk.gov.hmcts.reform.sscs.model.docassembly.DescriptorTable;
import uk.gov.hmcts.reform.sscs.model.docassembly.GenerateFileParams;
import uk.gov.hmcts.reform.sscs.model.docassembly.NoticeIssuedTemplateBody;
import uk.gov.hmcts.reform.sscs.model.docassembly.Paragraph;
import uk.gov.hmcts.reform.sscs.model.docassembly.TemplateComponent;
import uk.gov.hmcts.reform.sscs.model.docassembly.WriteFinalDecisionTemplateBody;
import uk.gov.hmcts.reform.sscs.model.docassembly.WriteFinalDecisionTemplateContent;

class PipWriteFinalDecisionIt extends WriteFinalDecisionItBase {

    @Test
    public void callToMidEventCallback_willValidateTheDate() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorPIP.json", "START_DATE_PLACEHOLDER", "2019-10-10");

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEvent"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().toArray()[0]).isEqualTo("Decision notice end date must be after decision notice start date");
    }

    @Test
    public void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForDescriptorRoute() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorPIP.json", "START_DATE_PLACEHOLDER", "2018-10-10");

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
        assertThat(payload.isDailyLivingIsEntited()).isTrue();
        assertThat(payload.isDailyLivingIsSeverelyLimited()).isTrue();
        assertThat(payload.getDailyLivingAwardRate()).isEqualTo("enhanced rate");
        assertThat(payload.getDailyLivingDescriptors()).isNotNull();
        assertThat(payload.getDailyLivingDescriptors()).hasSize(2);
        assertThat(payload.getDailyLivingDescriptors().getFirst()).isNotNull();
        assertThat(payload.getDailyLivingDescriptors().getFirst().getActivityAnswerPoints()).isEqualTo(8);
        assertThat(payload.getDailyLivingDescriptors().getFirst().getActivityAnswerLetter()).isEqualTo("f");
        assertThat(payload.getDailyLivingDescriptors().getFirst().getActivityAnswerValue()).isEqualTo("Cannot prepare and cook food.");
        assertThat(payload.getDailyLivingDescriptors().get(0).getActivityQuestionValue()).isEqualTo("1. Preparing food");
        assertThat(payload.getDailyLivingDescriptors().get(0).getActivityQuestionNumber()).isEqualTo("1");
        assertThat(payload.getDailyLivingDescriptors().get(1)).isNotNull();
        assertThat(payload.getDailyLivingDescriptors().get(1).getActivityAnswerPoints()).isEqualTo(10);
        assertThat(payload.getDailyLivingDescriptors().get(1).getActivityAnswerLetter()).isEqualTo("f");
        assertThat(payload.getDailyLivingDescriptors().get(1).getActivityAnswerValue()).isEqualTo("Cannot convey food and drink to their mouth and needs another person to do so.");
        assertThat(payload.getDailyLivingDescriptors().get(1).getActivityQuestionValue()).isEqualTo("2. Taking nutrition");
        assertThat(payload.getDailyLivingDescriptors().get(1).getActivityQuestionNumber()).isEqualTo("2");
        assertThat(payload.getDailyLivingNumberOfPoints()).isNotNull();
        assertThat(payload.getDailyLivingNumberOfPoints().intValue()).isEqualTo(18);
        assertThat(payload.isMobilityIsEntited()).isFalse();
        assertThat(payload.isMobilityIsSeverelyLimited()).isFalse();
        assertThat(payload.getMobilityAwardRate()).isNull();
        assertThat(payload.getMobilityDescriptors()).isNull();
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
    }

    @Test
    void callToMidEventPreviewFinalDecisionCallback_willPreviewTheDocumentForNotConsideredDescriptorRoute() throws Exception {
        setup();
        setJsonAndReplace("callback/writeFinalDecisionDescriptorNotConsidered.json", "START_DATE_PLACEHOLDER", "2018-10-10");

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
        assertThat(payload.isDailyLivingIsEntited()).isTrue();
        assertThat(payload.isDailyLivingIsSeverelyLimited()).isTrue();
        assertThat(payload.getDailyLivingAwardRate()).isEqualTo("enhanced rate");
        assertThat(payload.getDailyLivingDescriptors()).isNotNull();
        assertThat(payload.getDailyLivingDescriptors()).hasSize(2);
        assertThat(payload.getDailyLivingDescriptors().getFirst()).isNotNull();
        assertThat(payload.getDailyLivingDescriptors().getFirst().getActivityAnswerPoints()).isEqualTo(8);
        assertThat(payload.getDailyLivingDescriptors().getFirst().getActivityAnswerLetter()).isEqualTo("f");
        assertThat(payload.getDailyLivingDescriptors().getFirst().getActivityAnswerValue()).isEqualTo("Cannot prepare and cook food.");
        assertThat(payload.getDailyLivingDescriptors().get(0).getActivityQuestionValue()).isEqualTo("1. Preparing food");
        assertThat(payload.getDailyLivingDescriptors().get(0).getActivityQuestionNumber()).isEqualTo("1");
        assertThat(payload.getDailyLivingDescriptors().get(1)).isNotNull();
        assertThat(payload.getDailyLivingDescriptors().get(1).getActivityAnswerPoints()).isEqualTo(10);
        assertThat(payload.getDailyLivingDescriptors().get(1).getActivityAnswerLetter()).isEqualTo("f");
        assertThat(payload.getDailyLivingDescriptors().get(1).getActivityAnswerValue()).isEqualTo("Cannot convey food and drink to their mouth and needs another person to do so.");
        assertThat(payload.getDailyLivingDescriptors().get(1).getActivityQuestionValue()).isEqualTo("2. Taking nutrition");
        assertThat(payload.getDailyLivingDescriptors().get(1).getActivityQuestionNumber()).isEqualTo("2");
        assertThat(payload.getDailyLivingNumberOfPoints()).isNotNull();
        assertThat(payload.getDailyLivingNumberOfPoints().intValue()).isEqualTo(18);
        assertThat(payload.isMobilityIsEntited()).isFalse();
        assertThat(payload.isMobilityIsSeverelyLimited()).isFalse();
        assertThat(payload.getMobilityAwardRate()).isNotNull();
        assertThat(payload.getMobilityAwardRate()).isEqualTo("not considered");
        assertThat(payload.getMobilityDescriptors()).isNull();
        assertThat(payload.getReasonsForDecision()).isNotNull();
        assertThat(payload.getReasonsForDecision()).hasSize(1);
        assertThat(payload.getReasonsForDecision().getFirst()).isEqualTo("My reasons for decision");
        assertThat(payload.getAnythingElse()).isEqualTo("Something else.");
    }

    @Test
    void callToAboutToSubmitHandler_willWriteManuallyUploadedFinalDecisionToCase() throws Exception {
        setup("callback/writeFinalDecisionManualUploadDescriptor.json");

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getOutcome()).isNull();

        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentType()).isEqualTo(DRAFT_DECISION_NOTICE.getValue());
        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentDateAdded()).isEqualTo(LocalDate.now().toString());
        assertThat(result.getData().getInternalCaseDocumentData().getSscsInternalDocument().getFirst().getValue().getDocumentFileName()).isEqualTo("Draft Decision Notice generated on " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy")) + ".pdf");
    }

    private static Object[] noAwardComparisons() {
        return new Object[] {
            new Object[] {"lower", false, true, false},
            new Object[] {"same", false, false, false},
            new Object[] {"lower", false, true, true},
            new Object[] {"same", false, false, true}
        };
    }

    private static Object[] noAwardNoAwardComparisons() {
        return new Object[] {
            new Object[] {"lower", "lower", false, true, false},
            new Object[] {"lower", "same", false, true, false},
            new Object[] {"same", "lower", false, true, false},
            new Object[] {"same", "same", false, false, false},
            new Object[] {"lower", "lower", false, true, true},
            new Object[] {"lower", "same", false, true, true},
            new Object[] {"same", "lower", false, true, true},
            new Object[] {"same", "same", false, false, true}
        };
    }

    private static Object[] noAwardStandardRateComparisons() {
        return new Object[] {
            new Object[] {"lower", "lower", false, true, false},
            new Object[] {"lower", "same", false, true, false},
            new Object[] {"lower", "higher", true, true, false},
            new Object[] {"same", "lower", false, true, false},
            new Object[] {"same", "same", false, false, false},
            new Object[] {"same", "higher", true, true, false},
            new Object[] {"lower", "lower", false, true, true},
            new Object[] {"lower", "same", false, true, true},
            new Object[] {"lower", "higher", true, true, true},
            new Object[] {"same", "lower", false, true, true},
            new Object[] {"same", "same", false, false, true},
            new Object[] {"same", "higher", true, true, true}
        };
    }

    private static Object[] noAwardEnhancedRateComparisons() {
        return new Object[] {
            new Object[] {"lower", "same", false, true, false},
            new Object[] {"lower", "higher", true, true, false},
            new Object[] {"same", "same", false, false, false},
            new Object[] {"same", "higher", true, true, false},
            new Object[] {"lower", "same", false, true, true},
            new Object[] {"lower", "higher", true, true, true},
            new Object[] {"same", "same", false, false, true},
            new Object[] {"same", "higher", true, true, true}
        };
    }

    private static Object[] standardRateComparisons() {
        return new Object[] {
            new Object[] {"lower", false, true, false},
            new Object[] {"same", false, false, false},
            new Object[] {"higher", true, true, false},
            new Object[] {"lower", false, true, true},
            new Object[] {"same", false, false, true},
            new Object[] {"higher", true, true, true}
        };
    }

    private static Object[] allowed() {
        return new Object[] {
            new Object[] {false},
            new Object[] {true}
        };
    }

    private static Object[] standardRateStandardRateComparisons() {
        return new Object[] {
            new Object[] {"lower", "lower", false, true, false},
            new Object[] {"same", "lower", false, true, false},
            new Object[] {"higher", "lower", true, true, false},
            new Object[] {"lower", "same", false, true, false},
            new Object[] {"same", "same", false, false, false},
            new Object[] {"higher", "same", true, true, false},
            new Object[] {"lower", "higher", true, true, false},
            new Object[] {"same", "higher", true, true, false},
            new Object[] {"higher", "higher", true, true, false},
            new Object[] {"lower", "lower", false, true, true},
            new Object[] {"same", "lower", false, true, true},
            new Object[] {"higher", "lower", true, true, true},
            new Object[] {"lower", "same", false, true, true},
            new Object[] {"same", "same", false, false, true},
            new Object[] {"higher", "same", true, true, true},
            new Object[] {"lower", "higher", true, true, true},
            new Object[] {"same", "higher", true, true, true},
            new Object[] {"higher", "higher", true, true, true},
        };
    }

    private static Object[] standardRateEnhancedRateComparisons() {
        return new Object[] {
            new Object[] {"lower", "same", false, true, false},
            new Object[] {"same", "same", false, false, false},
            new Object[] {"higher", "same", true, true, false},
            new Object[] {"lower", "higher", true, true, false},
            new Object[] {"same", "higher", true, true, false},
            new Object[] {"higher", "higher", true, true, false},
            new Object[] {"lower", "same", false, true, true},
            new Object[] {"same", "same", false, false, true},
            new Object[] {"higher", "same", true, true, true},
            new Object[] {"lower", "higher", true, true, true},
            new Object[] {"same", "higher", true, true, true},
            new Object[] {"higher", "higher", true, true, true}
        };
    }

    private static Object[] enhancedRateEnhancedRateComparisons() {
        return new Object[] {
            new Object[] {"same", "same", false, false, false},
            new Object[] {"higher", "same", true, true, false},
            new Object[] {"same", "higher", true, true, false},
            new Object[] {"higher", "higher", true, true, false},
            new Object[] {"same", "same", false, false, true},
            new Object[] {"higher", "same", true, true, true},
            new Object[] {"same", "higher", true, true, true},
            new Object[] {"higher", "higher", true, true, true}
        };
    }

    private static Object[] enhancedRateComparisons() {
        return new Object[] {
            new Object[] {"same", false, false, false},
            new Object[] {"higher", true, true, false},
            new Object[] {"same", false, false, true},
            new Object[] {"higher", true, true, true}
        };
    }

    private static Object[] hearingTypeCombinations() {
        return new Object[] {
            new Object[] {"video", true, true},
            new Object[] {"video", true, false},
            new Object[] {"video", false, true},
            new Object[] {"video", false, false},
            new Object[] {"paper", false, false},
            new Object[] {"paper", false, true},
            new Object[] {"paper", true, false},
            new Object[] {"paper", true, true},
            new Object[] {"telephone", true, false},
            new Object[] {"telephone", true, true},
            new Object[] {"telephone", false, false},
            new Object[] {"telephone", false, true},
            new Object[] {"triage", false, false},
            new Object[] {"triage", false, true},
            new Object[] {"triage", true, false},
            new Object[] {"triage", true, true},
            new Object[] {"faceToFace", true, false},
            new Object[] {"faceToFace", true, true},
            new Object[] {"faceToFace", false, false},
            new Object[] {"faceToFace", false, true},
        };
    }

    String getJsonCallbackForTestAndReplace(String fileLocation, List<String> replaceKeys, List<String> replaceValues) throws IOException {
        String result = getJson(fileLocation);
        for (int i = 0; i < replaceKeys.size(); i++) {
            result = result.replace(replaceKeys.get(i), replaceValues.get(i));
        }
        return result;
    }

    private void assertIsParagraphWithText(List<TemplateComponent<?>> components, int paragraphNumber, String text) {
        List<TemplateComponent<?>> filteredComponents = components.stream().filter(TemplateComponent::isParagraph).toList();
        Paragraph paragraph = (Paragraph) filteredComponents.get(paragraphNumber - 1);
        assertThat(paragraph.getContent()).isEqualTo(text);
    }

    private void assertIsDescriptorTableWithDescriptors(List<TemplateComponent<?>> components, int componentIndex, Descriptor... descriptors) {
        DescriptorTable table = (DescriptorTable) components.get(componentIndex);
        List<Descriptor> tableDescriptors = table.getContent();
        assertThat(tableDescriptors.size()).isEqualTo(descriptors.length);
        for (int i = 0; i < descriptors.length; i++) {
            assertThat(tableDescriptors.get(i).getActivityAnswerPoints()).isEqualTo(descriptors[i].getActivityAnswerPoints());
            assertThat(tableDescriptors.get(i).getActivityAnswerValue()).isEqualTo(descriptors[i].getActivityAnswerValue());
            assertThat(tableDescriptors.get(i).getActivityQuestionValue()).isEqualTo(descriptors[i].getActivityQuestionValue());
            assertThat(tableDescriptors.get(i).getActivityQuestionNumber()).isEqualTo(descriptors[i].getActivityQuestionNumber());
            assertThat(tableDescriptors.get(i).getActivityAnswerLetter()).isEqualTo(descriptors[i].getActivityAnswerLetter());
        }
    }

    @ParameterizedTest
    @MethodSource("allowed")
    void nonDescriptorFlow_shouldGeneratePdfWithExpectedText(boolean allowed) throws Exception {
        setup();
        String json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallbackNonDescriptorFlow.json",
            List.of("ALLOWED_OR_REFUSED"),
            List.of(allowed ? "allowed" : "refused"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        assertIsParagraphWithText(components, 3, "My summary.");
        assertIsParagraphWithText(components, 4, "Reasons for decision 1");
        assertIsParagraphWithText(components, 5, "Reasons for decision 2");
        assertIsParagraphWithText(components, 6, "Anything else.");
        assertIsParagraphWithText(components, 7,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(7);
    }

    @ParameterizedTest
    @MethodSource("allowed")
    void nonDescriptorFlow_shouldGeneratePdfWithExpectedTextWithOtherParties(boolean allowed) throws Exception {
        setup();
        String json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallbackNonDescriptorFlowWithOtherParties.json",
            List.of("ALLOWED_OR_REFUSED"),
            List.of(allowed ? "allowed" : "refused"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        assertIsParagraphWithText(components, 3, "My summary.");
        assertIsParagraphWithText(components, 4, "Reasons for decision 1");
        assertIsParagraphWithText(components, 5, "Reasons for decision 2");
        assertIsParagraphWithText(components, 6, "Anything else.");
        assertIsParagraphWithText(components, 7,
            "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant, John Smith the second respondent, Jane Smith the third respondent and a representative from the First Tier Agency. David Jones the fourth respondent and Sarah Jones the fifth respondent did not attend. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(7);
    }

    @ParameterizedTest
    @MethodSource("allowed")
    void nonDescriptorFlow_shouldGeneratePdfWithExpectedTextWithTenOtherPartiesAttended(boolean allowed) throws Exception {
        setup();
        String json = getJsonCallbackForTestAndReplace(
            "callback/pipScenarioCallbackNonDescriptorFlowWithTenOtherPartiesAttended.json",
            List.of("ALLOWED_OR_REFUSED"),
            List.of(allowed ? "allowed" : "refused"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 01/01/2026 is set aside.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 01/01/2026 is confirmed.");
        }
        assertIsParagraphWithText(components, 3, "Decision");
        assertIsParagraphWithText(components, 4, "Reason");
        assertIsParagraphWithText(components, 5,
            "This has been an oral (face to face) hearing. The following people attended: Joe Bloggs the appellant, John Smith, Jane Smith, David Jones, Sarah Jones, Billy Jones, Julia Jones, Bridget Jones, Adam Jones, Billy Beane, Clare Bennett respondents and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(5);
    }

    @ParameterizedTest
    @MethodSource("allowed")
    void nonDescriptorFlow_shouldGeneratePdfWithExpectedTextWithTenOtherPartiesDidNotAttend(boolean allowed) throws Exception {
        setup();
        String json = getJsonCallbackForTestAndReplace(
            "callback/pipScenarioCallbackNonDescriptorFlowWithTenOtherPartiesDidNotAttend.json",
            List.of("ALLOWED_OR_REFUSED"),
            List.of(allowed ? "allowed" : "refused"));

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 01/01/2026 is set aside.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 01/01/2026 is confirmed.");
        }
        assertIsParagraphWithText(components, 3, "Decision");
        assertIsParagraphWithText(components, 4, "Reason");
        assertIsParagraphWithText(components, 5,
            "This has been an oral (face to face) hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. John Smith, Jane Smith, David Jones, Sarah Jones, Billy Jones, Julia Jones, Bridget Jones, Adam Jones, Billy Beane and Clare Bennett respondents did not attend. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(5);
    }

    @ParameterizedTest
    @MethodSource("hearingTypeCombinations")
    void notConsideredNoAward_shouldGeneratePdfWithExpectedTextForHearingType(String hearingType, boolean appellantAttended, boolean presentingOfficerAttended) throws Exception {
        setup();
        String comparedToDwpMobility = "lower";

        boolean indefinite = false;

        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallbackHearingType.json", Arrays
                .asList("\"pipWriteFinalDecisionComparedToDWPDailyLivingQuestion\": \"COMPARED_TO_DWP_DAILY_LIVING\",", "DAILY_LIVING_RATE",
                    "\"pipWriteFinalDecisionDailyLivingActivitiesQuestion\" : [\"preparingFood\", \"takingNutrition\"],", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE", "MOBILITY_ACTIVITIES_ANSWER",
                    "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\",", "TYPE_OF_HEARING", "APPELLANT_ATTENDED", "PRESENTING_OFFICER_ATTENDED"), Arrays
                .asList("", "notConsidered", "", comparedToDwpMobility, "noAward", "movingAround", "movingAround12a", "", hearingType, appellantAttended ? "Yes" : "No",
                    presentingOfficerAttended ? "Yes" : "No"));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallbackHearingType.json", Arrays
                .asList("\"pipWriteFinalDecisionComparedToDWPDailyLivingQuestion\": \"COMPARED_TO_DWP_DAILY_LIVING\",", "DAILY_LIVING_RATE",
                    "\"pipWriteFinalDecisionDailyLivingActivitiesQuestion\" : [\"preparingFood\", \"takingNutrition\"],", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE", "MOBILITY_ACTIVITIES_ANSWER",
                    "MOVING_AROUND_ANSWER", "TYPE_OF_HEARING", "APPELLANT_ATTENDED", "PRESENTING_OFFICER_ATTENDED"), Arrays
                .asList("", "notConsidered", "", comparedToDwpMobility, "noAward", "movingAround", "movingAround12a", hearingType, appellantAttended ? "Yes" : "No",
                    presentingOfficerAttended ? "Yes" : "No"));
        }


        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();

        assertIsParagraphWithText(components, 1, "The appeal is refused.");
        assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");

        assertIsParagraphWithText(components, 3, "Only the mobility component was in issue on this appeal and the daily living component was not considered.");
        assertIsParagraphWithText(components, 4,
            "Joe Bloggs does not qualify for an award of the mobility component from 17/12/2020. They score 0 points. This is insufficient to meet the threshold for the test.");
        assertIsDescriptorTableWithDescriptors(components, 4, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("a").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move more than 200 metres, either aided or unaided.").activityAnswerPoints(0).build());
        assertIsParagraphWithText(components, 5, "Reasons for decision 1");
        assertIsParagraphWithText(components, 6, "Reasons for decision 2");
        assertIsParagraphWithText(components, 7, "Anything else.");

        boolean additionalParagraph = false;
        if ("video".equals(hearingType)) {
            if (appellantAttended && presentingOfficerAttended) {
                assertIsParagraphWithText(components, 8,
                    "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
            }

            if (appellantAttended && !presentingOfficerAttended) {
                assertIsParagraphWithText(components, 8,
                    "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant. A representative from the First Tier Agency did not attend. The Tribunal considered the appeal bundle to page B7.");
            }

            if (!appellantAttended && presentingOfficerAttended) {
                assertIsParagraphWithText(components, 8,
                    "This has been a remote hearing in the form of a video hearing. The following people attended: A representative from the First Tier Agency. Joe Bloggs the appellant did not attend.");
                assertIsParagraphWithText(components, 9,
                    "Having considered the appeal bundle to page B7 and the requirements of rules 2 and 31 of The Tribunal Procedure (First-tier Tribunal)(Social Entitlement Chamber) Rules 2008 the Tribunal is satisfied that reasonable steps were taken to notify Joe Bloggs of the hearing and that it is in the interests of justice to proceed today. ");
                additionalParagraph = true;
            }

            if (!appellantAttended && !presentingOfficerAttended) {
                assertIsParagraphWithText(components, 8,
                    "This has been a remote hearing in the form of a video hearing. Joe Bloggs the appellant and a representative from the First Tier Agency did not attend.");
                assertIsParagraphWithText(components, 9, (
                    "Having considered the appeal bundle to page B7 and the requirements of rules 2 and 31 of The Tribunal Procedure (First-tier Tribunal)(Social Entitlement Chamber) Rules 2008 the Tribunal is satisfied that reasonable steps were taken to notify Joe Bloggs of the hearing and that it is in the interests of justice to proceed today. "));
                additionalParagraph = true;
            }
        } else if ("telephone".equals(hearingType)) {
            if (appellantAttended && presentingOfficerAttended) {
                assertIsParagraphWithText(components, 8,
                    "This has been a remote hearing in the form of a telephone hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
            }

            if (appellantAttended && !presentingOfficerAttended) {
                assertIsParagraphWithText(components, 8,
                    "This has been a remote hearing in the form of a telephone hearing. The following people attended: Joe Bloggs the appellant. A representative from the First Tier Agency did not attend. The Tribunal considered the appeal bundle to page B7.");
            }

            if (!appellantAttended && presentingOfficerAttended) {
                assertIsParagraphWithText(components, 8,
                    "This has been a remote hearing in the form of a telephone hearing. The following people attended: A representative from the First Tier Agency. Joe Bloggs the appellant did not attend.");
                assertIsParagraphWithText(components, 9,
                    "Having considered the appeal bundle to page B7 and the requirements of rules 2 and 31 of The Tribunal Procedure (First-tier Tribunal)(Social Entitlement Chamber) Rules 2008 the Tribunal is satisfied that reasonable steps were taken to notify Joe Bloggs of the hearing and that it is in the interests of justice to proceed today. ");
                additionalParagraph = true;
            }

            if (!appellantAttended && !presentingOfficerAttended) {
                assertIsParagraphWithText(components, 8,
                    "This has been a remote hearing in the form of a telephone hearing. Joe Bloggs the appellant and a representative from the First Tier Agency did not attend.");
                assertIsParagraphWithText(components, 9,
                    "Having considered the appeal bundle to page B7 and the requirements of rules 2 and 31 of The Tribunal Procedure (First-tier Tribunal)(Social Entitlement Chamber) Rules 2008 the Tribunal is satisfied that reasonable steps were taken to notify Joe Bloggs of the hearing and that it is in the interests of justice to proceed today. ");
                additionalParagraph = true;
            }
        } else if ("paper".equals(hearingType)) {
            assertIsParagraphWithText(components, 8, "No party has objected to the matter being decided without a hearing.");
            assertIsParagraphWithText(components, 9,
                "Having considered the appeal bundle to page B7 and the requirements of rules 2 and 27 of the Tribunal Procedure (First-tier Tribunal)(Social Entitlement Chamber) Rules 2008 the Tribunal is satisfied that it is able to decide the case in this way.");
            additionalParagraph = true;
        } else if ("faceToFace".equals(hearingType)) {
            if (appellantAttended && presentingOfficerAttended) {
                assertIsParagraphWithText(components, 8,
                    "This has been an oral (face to face) hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
            }

            if (appellantAttended && !presentingOfficerAttended) {
                assertIsParagraphWithText(components, 8,
                    "This has been an oral (face to face) hearing. The following people attended: Joe Bloggs the appellant. A representative from the First Tier Agency did not attend. The Tribunal considered the appeal bundle to page B7.");
            }

            if (!appellantAttended && presentingOfficerAttended) {
                assertIsParagraphWithText(components, 8,
                    "This has been an oral (face to face) hearing. The following people attended: A representative from the First Tier Agency. Joe Bloggs the appellant did not attend.");
                assertIsParagraphWithText(components, 9,
                    "Having considered the appeal bundle to page B7 and the requirements of rules 2 and 31 of The Tribunal Procedure (First-tier Tribunal)(Social Entitlement Chamber) Rules 2008 the Tribunal is satisfied that reasonable steps were taken to notify Joe Bloggs of the hearing and that it is in the interests of justice to proceed today. ");
                additionalParagraph = true;
            }

            if (!appellantAttended && !presentingOfficerAttended) {
                assertIsParagraphWithText(components, 8,
                    "This has been an oral (face to face) hearing. Joe Bloggs the appellant and a representative from the First Tier Agency did not attend.");
                assertIsParagraphWithText(components, 9,
                    "Having considered the appeal bundle to page B7 and the requirements of rules 2 and 31 of The Tribunal Procedure (First-tier Tribunal)(Social Entitlement Chamber) Rules 2008 the Tribunal is satisfied that reasonable steps were taken to notify Joe Bloggs of the hearing and that it is in the interests of justice to proceed today. ");
                additionalParagraph = true;
            }
        } else if ("triage".equals(hearingType)) {
            assertIsParagraphWithText(components, 8,
                "The tribunal considered the appeal bundle to page B7.");
        }

        if (additionalParagraph) {
            assertThat(components).hasSize(10);
        } else {
            assertThat(components).hasSize(9);
        }
    }

    @ParameterizedTest
    @MethodSource("noAwardComparisons")
    void notConsideredNoAward_shouldGeneratePdfWithExpectedText(String comparedToDwpMobility, boolean allowed, boolean setAside, boolean indefinite) throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("\"pipWriteFinalDecisionComparedToDWPDailyLivingQuestion\": \"COMPARED_TO_DWP_DAILY_LIVING\",", "DAILY_LIVING_RATE",
                        "\"pipWriteFinalDecisionDailyLivingActivitiesQuestion\" : [\"preparingFood\", \"takingNutrition\"],", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE", "MOBILITY_ACTIVITIES_ANSWER",
                        "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList("", "notConsidered", "", comparedToDwpMobility, "noAward", "movingAround", "movingAround12a", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                .asList("\"pipWriteFinalDecisionComparedToDWPDailyLivingQuestion\": \"COMPARED_TO_DWP_DAILY_LIVING\",", "DAILY_LIVING_RATE",
                    "\"pipWriteFinalDecisionDailyLivingActivitiesQuestion\" : [\"preparingFood\", \"takingNutrition\"],", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE", "MOBILITY_ACTIVITIES_ANSWER",
                    "MOVING_AROUND_ANSWER"), Arrays.asList("", "notConsidered", "", comparedToDwpMobility, "noAward", "movingAround", "movingAround12a"));
        }

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();

        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        assertIsParagraphWithText(components, 3, "Only the mobility component was in issue on this appeal and the daily living component was not considered.");
        assertIsParagraphWithText(components, 4,
            "Joe Bloggs does not qualify for an award of the mobility component from 17/12/2020. They score 0 points. This is insufficient to meet the threshold for the test.");

        assertIsDescriptorTableWithDescriptors(components, 4, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("a").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move more than 200 metres, either aided or unaided.").activityAnswerPoints(0).build());

        assertIsDescriptorTableWithDescriptors(components, 4, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("a").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move more than 200 metres, either aided or unaided.").activityAnswerPoints(0).build());

        assertIsParagraphWithText(components, 5, "Reasons for decision 1");
        assertIsParagraphWithText(components, 6, "Reasons for decision 2");
        assertIsParagraphWithText(components, 7, "Anything else.");
        assertIsParagraphWithText(components, 8,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(9);
    }

    @ParameterizedTest
    @MethodSource("standardRateComparisons")
    void notConsideredStandardRate_shouldGeneratePdfWithExpectedText(String comparedToDwpMobility, boolean allowed, boolean setAside, boolean indefinite) throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("\"pipWriteFinalDecisionComparedToDWPDailyLivingQuestion\": \"COMPARED_TO_DWP_DAILY_LIVING\",", "DAILY_LIVING_RATE",
                        "\"pipWriteFinalDecisionDailyLivingActivitiesQuestion\" : [\"preparingFood\", \"takingNutrition\"],", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE", "MOBILITY_ACTIVITIES_ANSWER",
                        "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList("", "notConsidered", "", comparedToDwpMobility, "standardRate", "movingAround", "movingAround12c", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                .asList("\"pipWriteFinalDecisionComparedToDWPDailyLivingQuestion\": \"COMPARED_TO_DWP_DAILY_LIVING\",", "DAILY_LIVING_RATE",
                    "\"pipWriteFinalDecisionDailyLivingActivitiesQuestion\" : [\"preparingFood\", \"takingNutrition\"],", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE", "MOBILITY_ACTIVITIES_ANSWER",
                    "MOVING_AROUND_ANSWER"), Arrays.asList("", "notConsidered", "", comparedToDwpMobility, "standardRate", "movingAround", "movingAround12c"));
        }

        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();

        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }

        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }

        assertIsParagraphWithText(components, 3, "Only the mobility component was in issue on this appeal and the daily living component was not considered.");

        if (indefinite) {
            assertIsParagraphWithText(components, 4, "Joe Bloggs is entitled to the mobility component at the standard rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 4, "Joe Bloggs is entitled to the mobility component at the standard rate from 17/12/2020 to 17/12/2021.");
        }

        assertIsParagraphWithText(components, 5, "Joe Bloggs is limited in their ability to mobilise. They score 8 points. They satisfy the following descriptors:");

        assertIsDescriptorTableWithDescriptors(components, 5, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("c").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move unaided more than 20 metres but no more than 50 metres.").activityAnswerPoints(8).build());

        assertIsParagraphWithText(components, 6, "Reasons for decision 1");
        assertIsParagraphWithText(components, 7, "Reasons for decision 2");
        assertIsParagraphWithText(components, 8, "Anything else.");
        assertIsParagraphWithText(components, 9,
            "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(10);
    }

    @ParameterizedTest
    @MethodSource("enhancedRateComparisons")
    void notConsideredEnhancedRate_shouldGeneratePdfWithExpectedText(String comparedToDwpMobility, boolean allowed, boolean setAside, boolean indefinite) throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("\"pipWriteFinalDecisionComparedToDWPDailyLivingQuestion\": \"COMPARED_TO_DWP_DAILY_LIVING\",", "DAILY_LIVING_RATE",
                        "\"pipWriteFinalDecisionDailyLivingActivitiesQuestion\" : [\"preparingFood\", \"takingNutrition\"],", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE", "MOBILITY_ACTIVITIES_ANSWER",
                        "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList("", "notConsidered", "", comparedToDwpMobility, "enhancedRate", "movingAround", "movingAround12e", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                .asList("\"pipWriteFinalDecisionComparedToDWPDailyLivingQuestion\": \"COMPARED_TO_DWP_DAILY_LIVING\",", "DAILY_LIVING_RATE",
                    "\"pipWriteFinalDecisionDailyLivingActivitiesQuestion\" : [\"preparingFood\", \"takingNutrition\"],", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE", "MOBILITY_ACTIVITIES_ANSWER",
                    "MOVING_AROUND_ANSWER"), Arrays.asList("", "notConsidered", "", comparedToDwpMobility, "enhancedRate", "movingAround", "movingAround12e"));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);
        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        assertIsParagraphWithText(components, 3, "Only the mobility component was in issue on this appeal and the daily living component was not considered.");
        if (indefinite) {
            assertIsParagraphWithText(components, 4, "Joe Bloggs is entitled to the mobility component at the enhanced rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 4, "Joe Bloggs is entitled to the mobility component at the enhanced rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 5, "Joe Bloggs is severely limited in their ability to mobilise. They score 12 points. They satisfy the following descriptors:");

        assertIsDescriptorTableWithDescriptors(components, 5, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("e").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move more than 1 metre but no more than 20 metres, either aided or unaided.").activityAnswerPoints(12).build());

        assertIsParagraphWithText(components, 6, "Reasons for decision 1");
        assertIsParagraphWithText(components, 7, "Reasons for decision 2");
        assertIsParagraphWithText(components, 8, "Anything else.");
        assertIsParagraphWithText(components, 9,
            "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(10);
    }

    @ParameterizedTest
    @MethodSource("noAwardComparisons")
    void noAwardNotConsidered_shouldGeneratePdfWithExpectedText(String comparedToDwpDailyLiving, boolean allowed, boolean setAside, boolean indefinite) throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER",
                    "\"pipWriteFinalDecisionComparedToDWPMobilityQuestion\": \"COMPARED_TO_DWP_MOBILITY\",", "MOBILITY_RATE",
                    "\"pipWriteFinalDecisionMobilityActivitiesQuestion\" : [\"MOBILITY_ACTIVITIES_ANSWER\"],", "\"pipWriteFinalDecisionMovingAroundQuestion\" : \"MOVING_AROUND_ANSWER\",",
                    "\"writeFinalDecisionEndDate\": \"2021-12-17\","), Arrays.asList(comparedToDwpDailyLiving, "noAward", "preparingFood1d", "takingNutrition2d", "", "notConsidered", "", "", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER",
                        "\"pipWriteFinalDecisionComparedToDWPMobilityQuestion\": \"COMPARED_TO_DWP_MOBILITY\",", "MOBILITY_RATE",
                        "\"pipWriteFinalDecisionMobilityActivitiesQuestion\" : [\"MOBILITY_ACTIVITIES_ANSWER\"],", "\"pipWriteFinalDecisionMovingAroundQuestion\" : \"MOVING_AROUND_ANSWER\","),
                Arrays.asList(comparedToDwpDailyLiving, "noAward", "preparingFood1d", "takingNutrition2d", "", "notConsidered", "", ""));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();

        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        assertIsParagraphWithText(components, 3,
            "Joe Bloggs is not entitled to the daily living component from 17/12/2020. They score 6 points. This is insufficient to meet the threshold for the test.");
        assertIsDescriptorTableWithDescriptors(components, 3, Descriptor.builder().activityQuestionNumber("1").activityAnswerLetter("d").activityQuestionValue("1. Preparing food")
                .activityAnswerValue("Needs prompting to be able to either prepare or cook a simple meal.").activityAnswerPoints(2).build(),
            Descriptor.builder().activityQuestionNumber("2").activityAnswerLetter("d").activityQuestionValue("2. Taking nutrition")
                .activityAnswerValue("Needs prompting to be able to take nutrition.").activityAnswerPoints(4).build());
        assertIsParagraphWithText(components, 4, "Only the daily living component was in issue on this appeal and the mobility component was not considered. ");
        assertIsParagraphWithText(components, 5, "Reasons for decision 1");
        assertIsParagraphWithText(components, 6, "Reasons for decision 2");
        assertIsParagraphWithText(components, 7, "Anything else.");
        assertIsParagraphWithText(components, 8,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(9);
    }

    @ParameterizedTest
    @MethodSource("noAwardNoAwardComparisons")
    void noAwardNoAward_shouldGeneratePdfWithExpectedText(String comparedToDwpDailyLiving, String comparedToDwpMobility, boolean allowed, boolean setAside, boolean indefinite)
        throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList(comparedToDwpDailyLiving, "noAward", "preparingFood1d", "takingNutrition2d", comparedToDwpMobility, "noAward", "movingAround", "movingAround12a", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER"),
                Arrays.asList(comparedToDwpDailyLiving, "noAward", "preparingFood1d", "takingNutrition2d", comparedToDwpMobility, "noAward", "movingAround", "movingAround12a"));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        assertIsParagraphWithText(components, 3,
            "Joe Bloggs is not entitled to the daily living component from 17/12/2020. They score 6 points. This is insufficient to meet the threshold for the test.");
        assertIsDescriptorTableWithDescriptors(components, 3, Descriptor.builder().activityQuestionNumber("1").activityAnswerLetter("d").activityQuestionValue("1. Preparing food")
                .activityAnswerValue("Needs prompting to be able to either prepare or cook a simple meal.").activityAnswerPoints(2).build(),
            Descriptor.builder().activityQuestionNumber("2").activityAnswerLetter("d").activityQuestionValue("2. Taking nutrition")
                .activityAnswerValue("Needs prompting to be able to take nutrition.").activityAnswerPoints(4).build());
        assertIsDescriptorTableWithDescriptors(components, 5, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("a").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move more than 200 metres, either aided or unaided.").activityAnswerPoints(0).build());
        assertIsParagraphWithText(components, 5, "Reasons for decision 1");
        assertIsParagraphWithText(components, 6, "Reasons for decision 2");
        assertIsParagraphWithText(components, 7, "Anything else.");
        assertIsParagraphWithText(components, 8,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(10);
    }

    @ParameterizedTest
    @MethodSource("noAwardStandardRateComparisons")
    void noAwardStandardRate_shouldGeneratePdfWithExpectedText(String comparedToDwpDailyLiving, String comparedToDwpMobility, boolean allowed, boolean setAside, boolean indefinite)
        throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList(comparedToDwpDailyLiving, "noAward", "preparingFood1d", "takingNutrition2d", comparedToDwpMobility, "standardRate", "movingAround", "movingAround12c", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER"),
                Arrays.asList(comparedToDwpDailyLiving, "noAward", "preparingFood1d", "takingNutrition2d", comparedToDwpMobility, "standardRate", "movingAround", "movingAround12c"));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        assertIsParagraphWithText(components, 3,
            "Joe Bloggs is not entitled to the daily living component from 17/12/2020. They score 6 points. This is insufficient to meet the threshold for the test.");
        assertIsDescriptorTableWithDescriptors(components, 3, Descriptor.builder().activityQuestionNumber("1").activityAnswerLetter("d").activityQuestionValue("1. Preparing food")
                .activityAnswerValue("Needs prompting to be able to either prepare or cook a simple meal.").activityAnswerPoints(2).build(),
            Descriptor.builder().activityQuestionNumber("2").activityAnswerLetter("d").activityQuestionValue("2. Taking nutrition")
                .activityAnswerValue("Needs prompting to be able to take nutrition.").activityAnswerPoints(4).build());
        assertIsParagraphWithText(components, 5, "Joe Bloggs is limited in their ability to mobilise. They score 8 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 6, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("c").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move unaided more than 20 metres but no more than 50 metres.").activityAnswerPoints(8).build());
        assertIsParagraphWithText(components, 6, "Reasons for decision 1");
        assertIsParagraphWithText(components, 7, "Reasons for decision 2");
        assertIsParagraphWithText(components, 8, "Anything else.");
        assertIsParagraphWithText(components, 9,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(11);
    }

    @ParameterizedTest
    @MethodSource("noAwardEnhancedRateComparisons")
    void noAwardEnhancedRate_shouldGeneratePdfWithExpectedText(String comparedToDwpDailyLiving, String comparedToDwpMobility, boolean allowed, boolean setAside, boolean indefinite)
        throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList(comparedToDwpDailyLiving, "noAward", "preparingFood1d", "takingNutrition2d", comparedToDwpMobility, "enhancedRate", "movingAround", "movingAround12e", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER"),
                Arrays.asList(comparedToDwpDailyLiving, "noAward", "preparingFood1d", "takingNutrition2d", comparedToDwpMobility, "enhancedRate", "movingAround", "movingAround12e"));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();

        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        assertIsParagraphWithText(components, 3,
            "Joe Bloggs is not entitled to the daily living component from 17/12/2020. They score 6 points. This is insufficient to meet the threshold for the test.");
        assertIsDescriptorTableWithDescriptors(components, 3, Descriptor.builder().activityQuestionNumber("1").activityAnswerLetter("d").activityQuestionValue("1. Preparing food")
                .activityAnswerValue("Needs prompting to be able to either prepare or cook a simple meal.").activityAnswerPoints(2).build(),
            Descriptor.builder().activityQuestionNumber("2").activityAnswerLetter("d").activityQuestionValue("2. Taking nutrition")
                .activityAnswerValue("Needs prompting to be able to take nutrition.").activityAnswerPoints(4).build());
        if (indefinite) {
            assertIsParagraphWithText(components, 4, "Joe Bloggs is entitled to the mobility component at the enhanced rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 4, "Joe Bloggs is entitled to the mobility component at the enhanced rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 5, "Joe Bloggs is severely limited in their ability to mobilise. They score 12 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 6, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("e").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move more than 1 metre but no more than 20 metres, either aided or unaided.").activityAnswerPoints(12).build());
        assertIsParagraphWithText(components, 6, "Reasons for decision 1");
        assertIsParagraphWithText(components, 7, "Reasons for decision 2");
        assertIsParagraphWithText(components, 8, "Anything else.");
        assertIsParagraphWithText(components, 9,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(11);
    }


    @ParameterizedTest
    @MethodSource("standardRateComparisons")
    void standardRateNotConsidered_shouldGeneratePdfWithExpectedText(String comparedToDwpDailyLiving, boolean allowed, boolean setAside, boolean indefinite) throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER",
                        "\"pipWriteFinalDecisionComparedToDWPMobilityQuestion\": \"COMPARED_TO_DWP_MOBILITY\",", "MOBILITY_RATE",
                        "\"pipWriteFinalDecisionMobilityActivitiesQuestion\" : [\"MOBILITY_ACTIVITIES_ANSWER\"],", "\"pipWriteFinalDecisionMovingAroundQuestion\" : \"MOVING_AROUND_ANSWER\",",
                        "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList(comparedToDwpDailyLiving, "standardRate", "preparingFood1e", "takingNutrition2d", "", "notConsidered", "", "", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER",
                        "\"pipWriteFinalDecisionComparedToDWPMobilityQuestion\": \"COMPARED_TO_DWP_MOBILITY\",", "MOBILITY_RATE",
                        "\"pipWriteFinalDecisionMobilityActivitiesQuestion\" : [\"MOBILITY_ACTIVITIES_ANSWER\"],", "\"pipWriteFinalDecisionMovingAroundQuestion\" : \"MOVING_AROUND_ANSWER\","),
                Arrays.asList(comparedToDwpDailyLiving, "standardRate", "preparingFood1e", "takingNutrition2d", "", "notConsidered", "", ""));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        if (indefinite) {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the standard rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the standard rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 4,
            "Joe Bloggs has limited ability to carry out the activities of daily living set out below. They score 8 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 4, Descriptor.builder().activityQuestionNumber("1").activityAnswerLetter("e").activityQuestionValue("1. Preparing food")
                .activityAnswerValue("Needs supervision or assistance to either prepare or cook a simple meal.").activityAnswerPoints(4).build(),
            Descriptor.builder().activityQuestionNumber("2").activityAnswerLetter("d").activityQuestionValue("2. Taking nutrition")
                .activityAnswerValue("Needs prompting to be able to take nutrition.").activityAnswerPoints(4).build());
        assertIsParagraphWithText(components, 5, "Only the daily living component was in issue on this appeal and the mobility component was not considered. ");
        assertIsParagraphWithText(components, 6, "Reasons for decision 1");
        assertIsParagraphWithText(components, 7, "Reasons for decision 2");
        assertIsParagraphWithText(components, 8, "Anything else.");
        assertIsParagraphWithText(components, 9,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(10);
    }

    @ParameterizedTest
    @MethodSource("noAwardStandardRateComparisons")
    void standardRateNoAward_shouldGeneratePdfWithExpectedText(String comparedToDwpMobility, String comparedToDwpDailyLiving, boolean allowed, boolean setAside, boolean indefinite)
        throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList(comparedToDwpDailyLiving, "standardRate", "preparingFood1e", "takingNutrition2d", comparedToDwpMobility, "noAward", "movingAround", "movingAround12a", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER"),
                Arrays.asList(comparedToDwpDailyLiving, "standardRate", "preparingFood1e", "takingNutrition2d", comparedToDwpMobility, "noAward", "movingAround", "movingAround12a"));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        if (indefinite) {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the standard rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the standard rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 4,
            "Joe Bloggs has limited ability to carry out the activities of daily living set out below. They score 8 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 4, Descriptor.builder().activityQuestionNumber("1").activityAnswerLetter("e").activityQuestionValue("1. Preparing food")
                .activityAnswerValue("Needs supervision or assistance to either prepare or cook a simple meal.").activityAnswerPoints(4).build(),
            Descriptor.builder().activityQuestionNumber("2").activityAnswerLetter("d").activityQuestionValue("2. Taking nutrition")
                .activityAnswerValue("Needs prompting to be able to take nutrition.").activityAnswerPoints(4).build());

        assertIsDescriptorTableWithDescriptors(components, 6, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("a").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move more than 200 metres, either aided or unaided.").activityAnswerPoints(0).build());
        assertIsParagraphWithText(components, 5,
            "Joe Bloggs does not qualify for an award of the mobility component from 17/12/2020. They score 0 points. This is insufficient to meet the threshold for the test.");
        assertIsDescriptorTableWithDescriptors(components, 6, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("a").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move more than 200 metres, either aided or unaided.").activityAnswerPoints(0).build());
        assertIsParagraphWithText(components, 6, "Reasons for decision 1");
        assertIsParagraphWithText(components, 7, "Reasons for decision 2");
        assertIsParagraphWithText(components, 8, "Anything else.");
        assertIsParagraphWithText(components, 9,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(11);
    }


    @ParameterizedTest
    @MethodSource("standardRateStandardRateComparisons")
    void standardRateStandardRate_shouldGeneratePdfWithExpectedText(String comparedToDwpDailyLiving, String comparedToDwpMobility, boolean allowed, boolean setAside, boolean indefinite)
        throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList(comparedToDwpDailyLiving, "standardRate", "preparingFood1e", "takingNutrition2d", comparedToDwpMobility, "standardRate", "movingAround", "movingAround12c", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER"),
                Arrays.asList(comparedToDwpDailyLiving, "standardRate", "preparingFood1e", "takingNutrition2d", comparedToDwpMobility, "standardRate", "movingAround", "movingAround12c"));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        if (indefinite) {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the standard rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the standard rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 4,
            "Joe Bloggs has limited ability to carry out the activities of daily living set out below. They score 8 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 4, Descriptor.builder().activityQuestionNumber("1").activityAnswerLetter("e").activityQuestionValue("1. Preparing food")
                .activityAnswerValue("Needs supervision or assistance to either prepare or cook a simple meal.").activityAnswerPoints(4).build(),
            Descriptor.builder().activityQuestionNumber("2").activityAnswerLetter("d").activityQuestionValue("2. Taking nutrition")
                .activityAnswerValue("Needs prompting to be able to take nutrition.").activityAnswerPoints(4).build());
        if (indefinite) {
            assertIsParagraphWithText(components, 5, "Joe Bloggs is entitled to the mobility component at the standard rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 5, "Joe Bloggs is entitled to the mobility component at the standard rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 6, "Joe Bloggs is limited in their ability to mobilise. They score 8 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 7, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("c").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move unaided more than 20 metres but no more than 50 metres.").activityAnswerPoints(8).build());
        assertIsParagraphWithText(components, 7, "Reasons for decision 1");
        assertIsParagraphWithText(components, 8, "Reasons for decision 2");
        assertIsParagraphWithText(components, 9, "Anything else.");
        assertIsParagraphWithText(components, 10,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(12);
    }

    @ParameterizedTest
    @MethodSource("standardRateEnhancedRateComparisons")
    void standardRateEnhancedRate_shouldGeneratePdfWithExpectedText(String comparedToDwpDailyLiving, String comparedToDwpMobility, boolean allowed, boolean setAside, boolean indefinite)
        throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList(comparedToDwpDailyLiving, "standardRate", "preparingFood1e", "takingNutrition2d", comparedToDwpMobility, "enhancedRate", "movingAround", "movingAround12e", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER"),
                Arrays.asList(comparedToDwpDailyLiving, "standardRate", "preparingFood1e", "takingNutrition2d", comparedToDwpMobility, "enhancedRate", "movingAround", "movingAround12e"));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        if (indefinite) {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the standard rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the standard rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 4,
            "Joe Bloggs has limited ability to carry out the activities of daily living set out below. They score 8 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 4, Descriptor.builder().activityQuestionNumber("1").activityAnswerLetter("e").activityQuestionValue("1. Preparing food")
                .activityAnswerValue("Needs supervision or assistance to either prepare or cook a simple meal.").activityAnswerPoints(4).build(),
            Descriptor.builder().activityQuestionNumber("2").activityAnswerLetter("d").activityQuestionValue("2. Taking nutrition")
                .activityAnswerValue("Needs prompting to be able to take nutrition.").activityAnswerPoints(4).build());
        if (indefinite) {
            assertIsParagraphWithText(components, 5, "Joe Bloggs is entitled to the mobility component at the enhanced rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 5, "Joe Bloggs is entitled to the mobility component at the enhanced rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 6, "Joe Bloggs is severely limited in their ability to mobilise. They score 12 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 7, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("e").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move more than 1 metre but no more than 20 metres, either aided or unaided.").activityAnswerPoints(12).build());
        assertIsParagraphWithText(components, 7, "Reasons for decision 1");
        assertIsParagraphWithText(components, 8, "Reasons for decision 2");
        assertIsParagraphWithText(components, 9, "Anything else.");
        assertIsParagraphWithText(components, 10,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(12);
    }

    @ParameterizedTest
    @MethodSource("enhancedRateComparisons")
    void enhancedRateNotConsidered_shouldGeneratePdfWithExpectedText(String comparedToDwpDailyLiving, boolean allowed, boolean setAside, boolean indefinite) throws Exception {
        String json;
        setup();
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER",
                        "\"pipWriteFinalDecisionComparedToDWPMobilityQuestion\": \"COMPARED_TO_DWP_MOBILITY\",", "MOBILITY_RATE",
                        "\"pipWriteFinalDecisionMobilityActivitiesQuestion\" : [\"MOBILITY_ACTIVITIES_ANSWER\"],", "\"pipWriteFinalDecisionMovingAroundQuestion\" : \"MOVING_AROUND_ANSWER\",",
                        "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList(comparedToDwpDailyLiving, "enhancedRate", "preparingFood1f", "takingNutrition2d", "", "notConsidered", "", "", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER",
                        "\"pipWriteFinalDecisionComparedToDWPMobilityQuestion\": \"COMPARED_TO_DWP_MOBILITY\",", "MOBILITY_RATE",
                        "\"pipWriteFinalDecisionMobilityActivitiesQuestion\" : [\"MOBILITY_ACTIVITIES_ANSWER\"],", "\"pipWriteFinalDecisionMovingAroundQuestion\" : \"MOVING_AROUND_ANSWER\","),
                Arrays.asList(comparedToDwpDailyLiving, "enhancedRate", "preparingFood1f", "takingNutrition2d", "", "notConsidered", "", ""));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        if (indefinite) {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the enhanced rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the enhanced rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 4,
            "Joe Bloggs has severely limited ability to carry out the activities of daily living set out below. They score 12 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 4, Descriptor.builder().activityQuestionNumber("1").activityAnswerLetter("f").activityQuestionValue("1. Preparing food")
                .activityAnswerValue("Cannot prepare and cook food.").activityAnswerPoints(8).build(),
            Descriptor.builder().activityQuestionNumber("2").activityAnswerLetter("d").activityQuestionValue("2. Taking nutrition")
                .activityAnswerValue("Needs prompting to be able to take nutrition.").activityAnswerPoints(4).build());
        assertIsParagraphWithText(components, 5, "Only the daily living component was in issue on this appeal and the mobility component was not considered. ");
        assertIsParagraphWithText(components, 6, "Reasons for decision 1");
        assertIsParagraphWithText(components, 7, "Reasons for decision 2");
        assertIsParagraphWithText(components, 8, "Anything else.");
        assertIsParagraphWithText(components, 9,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(10);
    }

    @ParameterizedTest
    @MethodSource("noAwardEnhancedRateComparisons")
    void enhancedRateNoAward_shouldGeneratePdfWithExpectedText(String comparedToDwpMobility, String comparedToDwpDailyLiving, boolean allowed, boolean setAside, boolean indefinite)
        throws Exception {
        String json;
        setup();
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList(comparedToDwpDailyLiving, "enhancedRate", "preparingFood1f", "takingNutrition2d", comparedToDwpMobility, "noAward", "movingAround", "movingAround12a", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER"),
                Arrays.asList(comparedToDwpDailyLiving, "enhancedRate", "preparingFood1f", "takingNutrition2d", comparedToDwpMobility, "noAward", "movingAround", "movingAround12a"));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();

        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        if (indefinite) {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the enhanced rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the enhanced rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 4,
            "Joe Bloggs has severely limited ability to carry out the activities of daily living set out below. They score 12 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 4, Descriptor.builder().activityQuestionNumber("1").activityAnswerLetter("f").activityQuestionValue("1. Preparing food")
                .activityAnswerValue("Cannot prepare and cook food.").activityAnswerPoints(8).build(),
            Descriptor.builder().activityQuestionNumber("2").activityAnswerLetter("d").activityQuestionValue("2. Taking nutrition")
                .activityAnswerValue("Needs prompting to be able to take nutrition.").activityAnswerPoints(4).build());
        assertIsParagraphWithText(components, 5,
            "Joe Bloggs does not qualify for an award of the mobility component from 17/12/2020. They score 0 points. This is insufficient to meet the threshold for the test.");
        assertIsDescriptorTableWithDescriptors(components, 6, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("a").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move more than 200 metres, either aided or unaided.").activityAnswerPoints(0).build());
        assertIsParagraphWithText(components, 6, "Reasons for decision 1");
        assertIsParagraphWithText(components, 7, "Reasons for decision 2");
        assertIsParagraphWithText(components, 8, "Anything else.");
        assertIsParagraphWithText(components, 9,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(11);
    }

    @ParameterizedTest
    @MethodSource("standardRateEnhancedRateComparisons")
    void enhancedRateStandardRate_shouldGeneratePdfWithExpectedText(String comparedToDwpMobility, String comparedToDwpDailyLiving, boolean allowed, boolean setAside, boolean indefinite)
        throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList(comparedToDwpDailyLiving, "enhancedRate", "preparingFood1f", "takingNutrition2d", comparedToDwpMobility, "standardRate", "movingAround", "movingAround12c", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER"),
                Arrays.asList(comparedToDwpDailyLiving, "enhancedRate", "preparingFood1f", "takingNutrition2d", comparedToDwpMobility, "standardRate", "movingAround", "movingAround12c"));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();

        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, ("The decision made by the Secretary of State on 17/11/2020 is confirmed."));
        }
        if (indefinite) {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the enhanced rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the enhanced rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 4,
            "Joe Bloggs has severely limited ability to carry out the activities of daily living set out below. They score 12 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 4, Descriptor.builder().activityQuestionNumber("1").activityAnswerLetter("f").activityQuestionValue("1. Preparing food")
                .activityAnswerValue("Cannot prepare and cook food.").activityAnswerPoints(8).build(),
            Descriptor.builder().activityQuestionNumber("2").activityAnswerLetter("d").activityQuestionValue("2. Taking nutrition")
                .activityAnswerValue("Needs prompting to be able to take nutrition.").activityAnswerPoints(4).build());
        if (indefinite) {
            assertIsParagraphWithText(components, 5, "Joe Bloggs is entitled to the mobility component at the standard rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 5, "Joe Bloggs is entitled to the mobility component at the standard rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 6, "Joe Bloggs is limited in their ability to mobilise. They score 8 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 7, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("c").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move unaided more than 20 metres but no more than 50 metres.").activityAnswerPoints(8).build());
        assertIsParagraphWithText(components, 7, "Reasons for decision 1");
        assertIsParagraphWithText(components, 8, "Reasons for decision 2");
        assertIsParagraphWithText(components, 9, "Anything else.");
        assertIsParagraphWithText(components, 10,
                "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(12);
    }

    @ParameterizedTest
    @MethodSource("enhancedRateEnhancedRateComparisons")
    void enhancedRateEnhancedRate_shouldGeneratePdfWithExpectedText(String comparedToDwpDailyLiving, String comparedToDwpMobility, boolean allowed, boolean setAside, boolean indefinite)
        throws Exception {
        setup();
        String json;
        if (indefinite) {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER", "\"writeFinalDecisionEndDate\": \"2021-12-17\","),
                Arrays.asList(comparedToDwpDailyLiving, "enhancedRate", "preparingFood1f", "takingNutrition2d", comparedToDwpMobility, "enhancedRate", "movingAround", "movingAround12e", ""));
        } else {
            json = getJsonCallbackForTestAndReplace("callback/pipScenarioCallback.json", Arrays
                    .asList("COMPARED_TO_DWP_DAILY_LIVING", "DAILY_LIVING_RATE", "PREPARING_FOOD_ANSWER", "TAKING_NUTRITION_ANSWER", "COMPARED_TO_DWP_MOBILITY", "MOBILITY_RATE",
                        "MOBILITY_ACTIVITIES_ANSWER", "MOVING_AROUND_ANSWER"),
                Arrays.asList(comparedToDwpDailyLiving, "enhancedRate", "preparingFood1f", "takingNutrition2d", comparedToDwpMobility, "enhancedRate", "movingAround", "movingAround12e"));
        }
        String documentUrl = "document.url";
        when(generateFile.assemble(any())).thenReturn(documentUrl);

        when(idamClient.getUserInfo("Bearer userToken")).thenReturn(userInfo);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdMidEventPreviewFinalDecision"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();

        assertThat(result.getData().getSscsFinalDecisionCaseData().getWriteFinalDecisionPreviewDocument().getDocumentUrl()).isEqualTo(documentUrl);

        ArgumentCaptor<GenerateFileParams> capture = ArgumentCaptor.forClass(GenerateFileParams.class);
        verify(generateFile).assemble(capture.capture());
        final NoticeIssuedTemplateBody parentPayload = (NoticeIssuedTemplateBody) capture.getValue().getFormPayload();
        final WriteFinalDecisionTemplateContent content = parentPayload.getWriteFinalDecisionTemplateContent();
        List<TemplateComponent<?>> components = content.getComponents();
        if (allowed) {
            assertIsParagraphWithText(components, 1, "The appeal is allowed.");
        } else {
            assertIsParagraphWithText(components, 1, "The appeal is refused.");
        }
        if (setAside) {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is set aside.");
        } else {
            assertIsParagraphWithText(components, 2, "The decision made by the Secretary of State on 17/11/2020 is confirmed.");
        }
        if (indefinite) {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the enhanced rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 3, "Joe Bloggs is entitled to the daily living component at the enhanced rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 4,
            "Joe Bloggs has severely limited ability to carry out the activities of daily living set out below. They score 12 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 4, Descriptor.builder().activityQuestionNumber("1").activityAnswerLetter("f").activityQuestionValue("1. Preparing food")
                .activityAnswerValue("Cannot prepare and cook food.").activityAnswerPoints(8).build(),
            Descriptor.builder().activityQuestionNumber("2").activityAnswerLetter("d").activityQuestionValue("2. Taking nutrition")
                .activityAnswerValue("Needs prompting to be able to take nutrition.").activityAnswerPoints(4).build());
        if (indefinite) {
            assertIsParagraphWithText(components, 5, "Joe Bloggs is entitled to the mobility component at the enhanced rate from 17/12/2020 for an indefinite period.");
        } else {
            assertIsParagraphWithText(components, 5, "Joe Bloggs is entitled to the mobility component at the enhanced rate from 17/12/2020 to 17/12/2021.");
        }
        assertIsParagraphWithText(components, 6, "Joe Bloggs is severely limited in their ability to mobilise. They score 12 points. They satisfy the following descriptors:");
        assertIsDescriptorTableWithDescriptors(components, 7, Descriptor.builder().activityQuestionNumber("12").activityAnswerLetter("e").activityQuestionValue("12. Moving around")
            .activityAnswerValue("Can stand and then move more than 1 metre but no more than 20 metres, either aided or unaided.").activityAnswerPoints(12).build());
        assertIsParagraphWithText(components, 7, "Reasons for decision 1");
        assertIsParagraphWithText(components, 8, "Reasons for decision 2");
        assertIsParagraphWithText(components, 9, "Anything else.");
        assertIsParagraphWithText(components, 10,
            "This has been a remote hearing in the form of a video hearing. The following people attended: Joe Bloggs the appellant and a representative from the First Tier Agency. The Tribunal considered the appeal bundle to page B7.");
        assertThat(components).hasSize(12);
    }

    @Override
    protected String getBenefitType() {
        return "PIP";
    }
}
