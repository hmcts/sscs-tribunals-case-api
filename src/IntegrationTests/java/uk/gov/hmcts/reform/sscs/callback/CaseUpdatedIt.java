package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;
import static uk.gov.hmcts.reform.sscs.idam.UserRole.SUPER_USER;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.service.CcdService;
import uk.gov.hmcts.reform.sscs.client.RefDataApi;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;
import uk.gov.hmcts.reform.sscs.idam.UserDetails;
import uk.gov.hmcts.reform.sscs.model.CourtVenue;

@SpringBootTest
@AutoConfigureMockMvc
class CaseUpdatedIt extends AbstractEventIt {

    @MockitoBean
    private IdamService idamService;

    @MockitoBean
    private CcdService ccdService;

    @MockitoBean
    private RefDataApi refDataApi;

    @BeforeEach
    void setup() throws IOException {
        setup("callback/caseUpdated.json");

        when(idamService.getIdamTokens()).thenReturn(IdamTokens.builder().idamOauth2Token("Bearer Token:")
            .serviceAuthorization("sscs").build());
        when(idamService.getUserDetails(anyString())).thenReturn(UserDetails.builder()
            .roles(List.of(SUPER_USER.getValue())).build());
        when(refDataApi.courtVenueByEpimsId(eq("Bearer Token:"), eq("sscs"), eq("BBA3"),
            anyString())).thenReturn(List.of(CourtVenue.builder().courtTypeId("31")
            .regionId("2").venueName("Basildon CC").courtStatus("Open").build()));
    }

    @Test
    void callToAboutToSubmit_willUpdateProcessingVenueWhenChanged() throws Exception {
        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));
        assertHttpStatus(response, HttpStatus.OK);
        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());
        assertThat(result.getErrors()).isEmpty();
        assertThat(result.getData().getProcessingVenue()).isEqualTo("Basildon CC");
        assertThat(result.getData().getCaseManagementLocation().getBaseLocation()).isEqualTo("698118");
        assertThat(result.getData().getCaseManagementLocation().getRegion()).isEqualTo("2");
    }

}


