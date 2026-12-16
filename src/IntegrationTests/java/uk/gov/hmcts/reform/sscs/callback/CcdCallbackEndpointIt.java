package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.furtherevidence.actionfurtherevidence.FurtherEvidenceActionDynamicListItems.INFORMATION_RECEIVED_FOR_INTERLOC_JUDGE;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.furtherevidence.actionfurtherevidence.FurtherEvidenceActionDynamicListItems.INFORMATION_RECEIVED_FOR_INTERLOC_TCW;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.furtherevidence.actionfurtherevidence.FurtherEvidenceActionDynamicListItems.ISSUE_FURTHER_EVIDENCE;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.furtherevidence.actionfurtherevidence.FurtherEvidenceActionDynamicListItems.OTHER_DOCUMENT_MANUAL;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.furtherevidence.actionfurtherevidence.FurtherEvidenceActionDynamicListItems.SEND_TO_INTERLOC_REVIEW_BY_JUDGE;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.furtherevidence.actionfurtherevidence.FurtherEvidenceActionDynamicListItems.SEND_TO_INTERLOC_REVIEW_BY_TCW;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.createUploadResponse;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.io.IOUtils;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.multipart.MultipartFile;
import uk.gov.hmcts.reform.authorisation.generators.AuthTokenGenerator;
import uk.gov.hmcts.reform.ccd.client.CoreCaseDataApi;
import uk.gov.hmcts.reform.ccd.client.model.CaseDataContent;
import uk.gov.hmcts.reform.ccd.client.model.CaseDetails;
import uk.gov.hmcts.reform.ccd.client.model.StartEventResponse;
import uk.gov.hmcts.reform.document.domain.Document;
import uk.gov.hmcts.reform.document.domain.UploadResponse;
import uk.gov.hmcts.reform.idam.client.IdamClient;
import uk.gov.hmcts.reform.idam.client.models.UserDetails;
import uk.gov.hmcts.reform.idam.client.models.UserInfo;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.DynamicList;
import uk.gov.hmcts.reform.sscs.ccd.domain.DynamicListItem;
import uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReviewState;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsDocument;
import uk.gov.hmcts.reform.sscs.service.EvidenceManagementService;

@SpringBootTest
@AutoConfigureMockMvc
class CcdCallbackEndpointIt extends AbstractEventIt {

    @MockitoBean
    private CoreCaseDataApi coreCaseDataApi;

    @MockitoBean
    private IdamClient idamClient;

    @MockitoBean
    private AuthTokenGenerator authTokenGenerator;

    @MockitoBean
    private EvidenceManagementService evidenceManagementService;

    @MockitoBean
    UploadResponse uploadResponse;

    @Override
    @BeforeEach
    void setup() throws IOException {
        setup("callback/actionFurtherEvidenceCallback.json");
    }

    private Document createDocument() {
        Document document = new Document();
        Document.Links links = new Document.Links();
        Document.Link link = new Document.Link();
        link.href = "a location";
        links.self = link;
        document.links = links;
        return document;
    }

    @ParameterizedTest
    @ValueSource(strings = {"form", "coversheet"})
    void shouldHandleActionFurtherEvidenceEventCallback(String documentType) throws Exception {
        json = getJson("callback/actionFurtherEvidenceCallback.json");
        json = json.replace("DOCUMENT_TYPE", documentType);

        byte[] pdfBytes = IOUtils.toByteArray(getClass().getClassLoader().getResourceAsStream("pdf/sample.pdf"));
        when(evidenceManagementService.download(any(), anyString())).thenReturn(pdfBytes);

        UploadResponse createUploadResponse = createUploadResponse();
        when(evidenceManagementService.upload(any(), anyString())).thenReturn(createUploadResponse);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        List<SscsDocument> documentList = result.getData().getSscsDocument();
        if (documentType.equalsIgnoreCase("coversheet")) {
            assertThat(CollectionUtils.isEmpty(documentList)).isTrue();
            assertThat(result.getData().getScannedDocuments()).isNull();
        } else {
            assertThat(documentList).hasSize(1);
            assertThat(result.getData().getScannedDocuments()).isNull();
            assertThat(documentList.getFirst().getValue().getDocumentType()).isEqualTo("appellantEvidence");
            assertThat(documentList.getFirst().getValue().getControlNumber()).isEqualTo("3");
            assertThat(documentList.getFirst().getValue().getDocumentFileName()).isEqualTo("Addition A - Appellant evidence received on 25-10-2010");
            assertThat(documentList.getFirst().getValue().getDocumentLink().getDocumentUrl()).isEqualTo("some location");
        }
    }

    @Test
    void actionFurtherEvidenceDropdownAboutToStartCallback() throws Exception {
        json = getJson("callback/actionFurtherEvidenceWithEmptyFurtherEvidenceActionFieldCallback.json");

        HttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToStart"));

        assertHttpStatus(response, HttpStatus.OK);

        @SuppressWarnings({"CastCanBeRemovedNarrowingVariableType"})
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(((MockHttpServletResponse) response).getContentAsString());

        assertThat(result.getData().getOriginalSender().getListItems()).hasSize(4);
        assertThat(result.getData().getFurtherEvidenceAction().getListItems()).hasSize(6);
        assertThat(result.getData().getFurtherEvidenceAction().getListItems().getFirst().getCode()).isEqualTo(ISSUE_FURTHER_EVIDENCE.getCode());
        assertThat(result.getData().getFurtherEvidenceAction().getListItems().get(1).getCode()).isEqualTo(OTHER_DOCUMENT_MANUAL.getCode());
        assertThat(result.getData().getFurtherEvidenceAction().getListItems().get(2).getCode()).isEqualTo(INFORMATION_RECEIVED_FOR_INTERLOC_JUDGE.getCode());
        assertThat(result.getData().getFurtherEvidenceAction().getListItems().get(3).getCode()).isEqualTo(INFORMATION_RECEIVED_FOR_INTERLOC_TCW.getCode());
        assertThat(result.getData().getFurtherEvidenceAction().getListItems().get(4).getCode()).isEqualTo(SEND_TO_INTERLOC_REVIEW_BY_JUDGE.getCode());
        assertThat(result.getData().getFurtherEvidenceAction().getListItems().get(5).getCode()).isEqualTo(SEND_TO_INTERLOC_REVIEW_BY_TCW.getCode());
    }

    @Test
    void givenFurtherEvidenceIssueToAllParties_shouldUpdateDwpFurtherEvidenceState() throws Exception {
        json = getJson("callback/actionFurtherEvidenceWithInterlocOptionCallback.json");
        json = json.replaceFirst("informationReceivedForInterlocJudge", "issueFurtherEvidence");
        json = json.replaceFirst("Information received for interlocutory review", "Issue further evidence to all parties");

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());
        assertThat(result.getData().getInterlocReviewState()).isNull();
        assertThat(result.getData().getDwpFurtherEvidenceStates()).isEqualTo("furtherEvidenceReceived");
    }

    @Test
    void givenFurtherEvidenceIssueToAllParties_onSubmitted_willStart_IssueFurtherEvidenceEvent() throws Exception {
        mockIdam();
        given(coreCaseDataApi.startEventForCaseWorker(eq("Bearer authToken"), eq("s2s token"),
                eq("userId"), eq("SSCS"), eq("Benefit"), eq("12345656789"),
                eq("issueFurtherEvidence")))
                .willReturn(StartEventResponse.builder()
                        .caseDetails(CaseDetails.builder()
                                .id(12345656789L)
                                .data(new HashMap<>())
                                .build())
                        .build());

        given(coreCaseDataApi.startEventForCaseWorker(eq("Bearer authToken"), eq("s2s token"),
                eq("userId"), eq("SSCS"), eq("Benefit"), eq("12345656789"),
                eq("updateCaseOnly")))
                .willReturn(StartEventResponse.builder()
                        .caseDetails(CaseDetails.builder()
                                .id(12345656789L)
                                .data(new HashMap<>())
                                .build())
                        .build());

        given(coreCaseDataApi.submitEventForCaseWorker(eq("Bearer authToken"), eq("s2s token"),
                eq("userId"), eq("SSCS"), eq("Benefit"), eq("12345656789"),
                eq(true), any(CaseDataContent.class)))
                .willReturn(CaseDetails.builder()
                        .id(12345656789L)
                        .data(new HashMap<>())
                        .build());

        json = getJson("callback/actionFurtherEvidenceWithInterlocOptionCallback.json");
        json = json.replaceFirst("informationReceivedForInterlocJudge", "issueFurtherEvidence");
        json = json.replaceFirst("Information received for interlocutory review", "Issue further evidence to all parties");

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdSubmittedEvent"));

        assertHttpStatus(response, HttpStatus.OK);


        verify(coreCaseDataApi).startEventForCaseWorker(any(), anyString(), anyString(), anyString(),
                anyString(), eq("12345656789"), eq("issueFurtherEvidence"));
    }

    @Test
    void givenSubmittedCallbackForActionFurtherEvidence_shouldUpdateFieldAndTriggerEvent() throws Exception {
        mockIdam();

        mockCcd();

        json = getJson("callback/actionFurtherEvidenceWithInterlocOptionCallback.json");

        Map<String, Object> data = new HashMap<>();
        data.put("interlocReviewState", InterlocReviewState.WELSH_TRANSLATION);

        DynamicListItem option = new DynamicListItem(ISSUE_FURTHER_EVIDENCE.getCode(), ISSUE_FURTHER_EVIDENCE.getLabel());
        DynamicListItem value = new DynamicListItem("informationReceivedForInterlocJudge", "AInformation received for interlocutory review Judge");
        DynamicList dynamicList = new DynamicList(value, Collections.singletonList(option));
        data.put("furtherEvidenceAction", dynamicList);

        given(coreCaseDataApi.startEventForCaseWorker(eq("Bearer authToken"), eq("s2s token"),
                eq("userId"), eq("SSCS"), eq("Benefit"), eq("12345656789"),
                eq("updateCaseOnly")))
                .willReturn(StartEventResponse.builder()
                        .caseDetails(CaseDetails.builder()
                                .id(12345656789L)
                                .data(data)
                                .build())
                        .build());

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdSubmittedEvent"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());
        assertThat(result.getData().getInterlocReviewState()).isEqualTo(InterlocReviewState.WELSH_TRANSLATION);
        assertThat(result.getData().getDwpFurtherEvidenceStates()).isNull();
    }

    private void mockCcd() {
        Map<String, Object> data = new HashMap<>();
        data.put("interlocReviewState", InterlocReviewState.WELSH_TRANSLATION);

        given(coreCaseDataApi.startEventForCaseWorker(eq("Bearer authToken"), eq("s2s token"),
                eq("userId"), eq("SSCS"), eq("Benefit"), eq("12345656789"),
                eq("interlocInformationReceivedActionFurtherEvidence")))
                .willReturn(StartEventResponse.builder()
                        .caseDetails(
                                CaseDetails.builder()
                                        .id(123L)
                                        .data(data)
                                        .build())
                        .build()
            );

        given(coreCaseDataApi.submitEventForCaseWorker(eq("Bearer authToken"), eq("s2s token"),
            eq("userId"), eq("SSCS"), eq("Benefit"), eq("12345656789"),
            eq(true), any(CaseDataContent.class)))
            .willReturn(CaseDetails.builder()
                .id(123L)
                .data(data)
                .build());
    }

    private void mockIdam() {
        given(idamClient.getAccessToken(anyString(), anyString()))
                .willReturn("Bearer authToken");

        given(idamClient.getUserInfo(anyString()))
                    .willReturn(new UserInfo("16", "userId", "", "", "", Arrays.asList("caseworker", "citizen")));

        given(authTokenGenerator.generate()).willReturn("s2s token");

        given(idamClient.getUserDetails(anyString())).willReturn(UserDetails.builder()
                .forename("Chris").surname("Davis").build());
    }

    @Test
    void coversheetFurtherEvidence_shouldNotAddToDocuments() throws Exception {
        json = getJson("callback/actionFurtherEvidenceWithInterlocOptionCallback.json");
        json = json.replaceFirst("informationReceivedForInterlocJudge", "otherDocumentManual");
        json = json.replaceFirst("Information received for interlocutory review", "Other document type - action manually");
        json = json.replaceFirst("appellantEvidence", "coversheet");

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getData().getInterlocReviewState()).isNull();
        assertThat(result.getData().getScannedDocuments()).isNull();
        assertThat(result.getData().getSscsDocument()).isNull();
        assertThat(result.getData().getEvidenceHandled()).isEqualTo("Yes");
    }

    @Test
    void shouldHandleInterlocEventCallback() throws Exception {
        mockIdam();
        json = getJson("callback/interlocEventCallback.json");

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getData().getLinkedCasesBoolean()).isEqualTo("No");
        assertThat(result.getData().getDirectionDueDate()).isNull();
    }

    @Test
    void shouldHandleSendToDwpOfflineEventCallback() throws Exception {
        json = getJson("callback/sendToDwpOfflineEventCallback.json");

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getData().getHmctsDwpState()).isNull();
    }

    @Test
    void shouldHandleTcwDecisionAppealToProceedEventCallback() throws Exception {
        json = getJson("callback/tcwDecisionAppealToProceedEventCallback.json");

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();
    }

    @Test
    void shouldHandleJudgeDecisionAppealToProceedEventCallback() throws Exception {
        json = getJson("callback/judgeDecisionAppealToProceedEventCallback.json");

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"dormantAppealState", "readyToList", "responseReceived"})
    void shouldAddAppendixToFooterOfPdfOnEventCallback(String state) throws Exception {
        json = getJson("callback/appealDormantCallback.json");
        json = json.replace("dormantAppealState", state);

        ArgumentCaptor<List<MultipartFile>> captor = ArgumentCaptor.forClass(List.class);
        byte[] pdfBytes = IOUtils.toByteArray(getClass().getClassLoader().getResourceAsStream("pdf/sample.pdf"));
        when(evidenceManagementService.download(any(), anyString())).thenReturn(pdfBytes);

        UploadResponse.Embedded embedded = mock(UploadResponse.Embedded.class);
        List<Document> documents = Collections.singletonList(createDocument());
        when(embedded.getDocuments()).thenReturn(documents);
        when(uploadResponse.getEmbedded()).thenReturn(embedded);
        when(evidenceManagementService.upload(captor.capture(), anyString())).thenReturn(uploadResponse);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getData().getScannedDocuments()).isNull();
        assertThat(result.getData().getSscsDocument()).hasSize(1);
        byte[] newBytes = captor.getValue().getFirst().getBytes();
        PDDocument newPdf = Loader.loadPDF(newBytes);
        String text = new PDFTextStripper().getText(newPdf);
        assertThat(text).endsWith(String.format("Appellant evidence Addition A | Page 1%n"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"appealCreated", "incompleteApplication", "validAppeal"})
    void shouldNotAddAppendixToFooterOfPdfOnEventCallback(String state) throws Exception {
        json = getJson("callback/appealDormantCallback.json");
        json = json.replace("dormantAppealState", state);
        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getData().getScannedDocuments()).isNull();
        assertThat(result.getData().getSscsDocument()).hasSize(1);
        verifyNoMoreInteractions(evidenceManagementService);
    }

    @Test
    void shouldNotAddAppendixToFooterOfPdfOnIfNotIssuingFurtherEvidenceToAllPartiesEventCallback() throws Exception {
        json = getJson("callback/appealDormantCallback.json");
        json = json.replaceFirst("issueFurtherEvidence", "otherDocumentManual");
        json = json.replaceFirst("Issue further evidence to all parties", "Other document type - action manually");
        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getData().getScannedDocuments()).isNull();
        assertThat(result.getData().getSscsDocument()).hasSize(1);
        verifyNoMoreInteractions(evidenceManagementService);
    }

}
