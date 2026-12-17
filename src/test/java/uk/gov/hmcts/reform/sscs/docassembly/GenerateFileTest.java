package uk.gov.hmcts.reform.sscs.docassembly;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Base64;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import uk.gov.hmcts.reform.docassembly.DocAssemblyClient;
import uk.gov.hmcts.reform.docassembly.domain.DocAssemblyRequest;
import uk.gov.hmcts.reform.docassembly.domain.DocAssemblyResponse;
import uk.gov.hmcts.reform.docassembly.domain.FormPayload;
import uk.gov.hmcts.reform.docassembly.domain.OutputType;
import uk.gov.hmcts.reform.sscs.ccd.config.CcdRequestDetails;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;
import uk.gov.hmcts.reform.sscs.model.docassembly.GenerateFileParams;

@RunWith(MockitoJUnitRunner.class)
public class GenerateFileTest {

    private static final String USER_TOKEN = "Bearer Token";
    private static final String SERVICE_TOKEN = "sscs";
    private static final String DOCUMENT_URL = "http://dm-store/documents/123";

    @Mock
    private DocAssemblyClient docAssemblyClient;

    @Mock
    private IdamService idamService;

    @Mock
    private DocAssemblyResponse response;

    @Captor
    private ArgumentCaptor<DocAssemblyRequest> requestCaptor;

    private final FormPayload formPayload = mock(FormPayload.class);

    private final CcdRequestDetails ccdRequestDetails = CcdRequestDetails.builder()
            .caseTypeId("Benefit")
            .jurisdictionId("SSCS")
            .build();

    private final GenerateFileParams params = GenerateFileParams.builder()
            .templateId("templateId")
            .formPayload(formPayload)
            .userAuthentication(USER_TOKEN)
            .build();

    @Before
    public void setUp() {
        when(idamService.getIdamTokens()).thenReturn(IdamTokens.builder().idamOauth2Token("oauth").serviceAuthorization(SERVICE_TOKEN).build());
        when(docAssemblyClient.generateOrder(eq(USER_TOKEN), eq(SERVICE_TOKEN), any())).thenReturn(response);
        when(response.getRenditionOutputLocation()).thenReturn(DOCUMENT_URL);
    }

    @Test
    public void givenSecureDocGenerationIsDisabled_thenDoNotUseCdam() {
        DocAssemblyRequest request = assembleAndCaptureRequest(false);

        assertFalse(request.isSecureDocStoreEnabled());
        assertTemplateDetails(request);
    }

    @Test
    public void givenSecureDocGenerationIsEnabled_thenUseCdamWithCaseTypeAndJurisdiction() {
        DocAssemblyRequest request = assembleAndCaptureRequest(true);

        assertTrue(request.isSecureDocStoreEnabled());
        assertEquals("Benefit", request.getCaseTypeId());
        assertEquals("SSCS", request.getJurisdictionId());
        assertTemplateDetails(request);
    }

    private DocAssemblyRequest assembleAndCaptureRequest(boolean secureDocGenerationEnabled) {
        GenerateFile generateFile = new GenerateFile(docAssemblyClient, idamService, ccdRequestDetails, secureDocGenerationEnabled);

        assertEquals(DOCUMENT_URL, generateFile.assemble(params));

        verify(docAssemblyClient).generateOrder(eq(USER_TOKEN), eq(SERVICE_TOKEN), requestCaptor.capture());
        return requestCaptor.getValue();
    }

    private void assertTemplateDetails(DocAssemblyRequest request) {
        assertEquals(Base64.getEncoder().encodeToString("templateId".getBytes()), request.getTemplateId());
        assertEquals(OutputType.PDF, request.getOutputType());
        assertSame(formPayload, request.getFormPayload());
    }
}
