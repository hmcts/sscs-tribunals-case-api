package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import uk.gov.hmcts.reform.ccd.client.model.CaseDataContent;
import uk.gov.hmcts.reform.ccd.client.model.CaseDetails;
import uk.gov.hmcts.reform.ccd.client.model.StartEventResponse;
import uk.gov.hmcts.reform.document.domain.Document;
import uk.gov.hmcts.reform.document.domain.UploadResponse;
import uk.gov.hmcts.reform.idam.client.IdamClient;
import uk.gov.hmcts.reform.idam.client.models.UserInfo;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.DynamicList;
import uk.gov.hmcts.reform.sscs.ccd.domain.DynamicListItem;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsWelshDocument;
import uk.gov.hmcts.reform.sscs.service.EvidenceManagementService;
import uk.gov.hmcts.reform.sscs.thirdparty.pdfservice.DocmosisPdfService;

@SpringBootTest
@AutoConfigureMockMvc
class CreateWelshNoticeIt extends AbstractEventIt {

    @MockitoBean
    private DocmosisPdfService docmosisPdfService;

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

    @BeforeEach
    void setup() throws IOException {
        setup("callback/createWelshNotice.json");
    }

    @Test
    void callToAboutToStart_willThrowErrorForNonWelshCase() throws Exception {
        String json = getJson("callback/createWelshNoticeNonWelsh.json");
        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToStart"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        if (!result.getErrors().isEmpty()) {
            assertThat(result.getErrors().stream().findAny().get()).isEqualTo("Error: This action is only available for Welsh cases.");
        }
    }

    @Test
    void callToAboutToStart_willProgressCreateWelshNoticeDirection() throws Exception {
        String json = getJson("callback/createWelshNoticeDirection.json");
        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToStart"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        DynamicList expectedNoticeType = new DynamicList(
                new DynamicListItem("myfile2.jpg", "myfile2.jpg"),
                Collections.singletonList(new DynamicListItem("myfile2.jpg", "myfile2.jpg"))
        );

        DynamicList expectedDocumentType = new DynamicList(
                new DynamicListItem("Direction Notice", "Directions Notice"),
                Collections.singletonList(new DynamicListItem("Direction Notice", "Directions Notice"))
        );

        assertThat(result.getData().isLanguagePreferenceWelsh()).isTrue();
        assertThat(result.getData().getOriginalNoticeDocuments()).isEqualTo(expectedNoticeType);
        assertThat(result.getData().getDocumentTypes()).isEqualTo(expectedDocumentType);
    }

    @Test
    void callToAboutToStart_willProgressCreateWelshNoticeDecision() throws Exception {
        String json = getJson("callback/createWelshNoticeDecision.json");
        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToStart"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        DynamicList expectedNoticeType = new DynamicList(
                new DynamicListItem("myfile1.jpg", "myfile1.jpg"),
                Collections.singletonList(new DynamicListItem("myfile1.jpg", "myfile1.jpg"))
        );

        DynamicList expectedDocumentType = new DynamicList(
                new DynamicListItem("Decision Notice", "Decision Notice"),
                Collections.singletonList(new DynamicListItem("Decision Notice", "Decision Notice"))
        );

        assertThat(result.getData().isLanguagePreferenceWelsh()).isTrue();
        assertThat(result.getData().getOriginalNoticeDocuments()).isEqualTo(expectedNoticeType);
        assertThat(result.getData().getDocumentTypes()).isEqualTo(expectedDocumentType);
    }

    @Test
    void shouldHandleCreateWelshNoticeAndGenerateBilingualDocumentEventCallback() throws Exception {
        byte[] pdfBytes = IOUtils.toByteArray(getClass().getClassLoader().getResourceAsStream("pdf/sample.pdf"));
        when(evidenceManagementService.download(any(), anyString())).thenReturn(pdfBytes);

        UploadResponse createUploadResponse = createUploadResponse();
        when(evidenceManagementService.upload(any(), anyString())).thenReturn(createUploadResponse);

        when(docmosisPdfService.createPdf(any(),any())).thenReturn(pdfBytes);

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());
        List<SscsWelshDocument> documentList = result.getData().getSscsWelshDocuments();

        assertThat(documentList).hasSize(2);
        assertThat(documentList.getFirst().getValue().getDocumentType()).isEqualTo("Direction Notice");
        assertThat(documentList.getFirst().getValue().getDocumentFileName()).isEqualTo("22222.pdf");
        assertThat(result.getData().getTranslationWorkOutstanding()).isEqualTo("No");
        assertThat(result.getData().getSscsWelshPreviewNextEvent()).isEqualTo("directionIssuedWelsh");
        assertThat(documentList.get(1).getValue().getDocumentType()).isEqualTo("Direction Notice");
        assertThat(documentList.get(1).getValue().getDocumentFileName()).isNotNull();
    }

    @Test
    void givenSubmittedCallbackForCreateWelshNotice_shouldUpdateCaseAndTriggerEvent() throws Exception {
        mockIdam();
        mockCcd();

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdSubmittedEvent"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());
        assertThat(result.getData().getSscsWelshPreviewNextEvent()).isNull();
    }


    private void mockCcd() {
        given(coreCaseDataApi.startEventForCaseWorker(eq("Bearer authToken"), eq("s2s token"),
                eq("userId"), eq("SSCS"), eq("Benefit"), eq("12345656789"),
                eq("directionIssuedWelsh")))
                .willReturn(StartEventResponse.builder().build());

        Map<String, Object> data = new HashMap<>();
        data.put("sscsWelshPreviewNextEvent", null);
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
    }

    private UploadResponse createUploadResponse() {
        UploadResponse response = mock(UploadResponse.class);
        UploadResponse.Embedded embedded = mock(UploadResponse.Embedded.class);
        when(response.getEmbedded()).thenReturn(embedded);
        Document document = createDocument();
        when(embedded.getDocuments()).thenReturn(Collections.singletonList(document));
        return response;
    }

    private Document createDocument() {
        Document document = new Document();
        Document.Links links = new Document.Links();
        Document.Link link = new Document.Link();
        link.href = "www.logo.com";
        links.self = link;
        document.links = links;
        return document;
    }
}


