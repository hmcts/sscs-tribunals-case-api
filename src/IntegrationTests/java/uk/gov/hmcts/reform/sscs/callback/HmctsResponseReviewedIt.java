package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.ccd.domain.EventType.READY_TO_LIST;
import static uk.gov.hmcts.reform.sscs.ccd.domain.EventType.VALID_SEND_TO_INTERLOC;
import static uk.gov.hmcts.reform.sscs.ccd.domain.YesNo.NO;
import static uk.gov.hmcts.reform.sscs.ccd.domain.YesNo.YES;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.assertHttpStatus;
import static uk.gov.hmcts.reform.sscs.helper.IntegrationTestHelper.getRequestWithAuthHeader;

import java.io.IOException;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.DynamicListItem;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.service.UpdateCcdCaseService;
import uk.gov.hmcts.reform.sscs.controller.CcdCallbackController;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;
import uk.gov.hmcts.reform.sscs.service.HearingsService;

@SpringBootTest
@AutoConfigureMockMvc
class HmctsResponseReviewedIt extends AbstractEventIt {

    @MockitoBean
    private UpdateCcdCaseService updateCcdCaseService;

    @MockitoBean
    private IdamService idamService;

    @MockitoBean
    private HearingsService hearingsService;

    @BeforeEach
    void setup() throws IOException {
        CcdCallbackController controller = new CcdCallbackController(authorisationService, deserializer, dispatcher);
        this.mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        mapper.findAndRegisterModules();
        json = getJson("callback/hmctsResponseReviewedCallback.json");
        when(idamService.getIdamTokens()).thenReturn(IdamTokens.builder().build());
    }

    @Test
    void callAboutToStartHandler_willPopulateDropdowns() throws Exception {
        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToStart"));

        assertHttpStatus(response, HttpStatus.OK);

        DynamicListItem listItem = new DynamicListItem("DWP PIP (2)", "DWP PIP (2)");

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();
        assertThat(result.getData().getDwpPresentingOffice().getListItems()).hasSize(11);
        assertThat(result.getData().getDwpPresentingOffice().getValue()).isEqualTo(listItem);
        assertThat(result.getData().getDwpOriginatingOffice().getListItems()).hasSize(11);
        assertThat(result.getData().getDwpOriginatingOffice().getValue()).isEqualTo(listItem);
    }

    @Test
    void callToAboutToSubmitHandler_willSetCaseCode() throws Exception {
        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdAboutToSubmit"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();
        assertThat(result.getData().getCaseCode()).isEqualTo("002CC");
        assertThat(result.getData().getDwpResponseDate()).isEqualTo(LocalDate.now().toString());
    }


    @Test
    void callToSubmittedHandler_willTriggerValidSendToInterlocEvent() throws Exception {
        json = json.replace("IS_INTERLOC_REQUIRED_VALUE", YES.getValue());

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdSubmittedEvent"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();
        verify(updateCcdCaseService).updateCaseV2(
                eq(12345656789L),
                eq(VALID_SEND_TO_INTERLOC.getCcdType()),
                any(String.class),
                any(String.class),
                any(IdamTokens.class),
                any());
    }

    @Test
    void callToSubmittedHandler_willTriggerReadyToListEvent() throws Exception {
        json = json.replace("IS_INTERLOC_REQUIRED_VALUE", NO.getValue());

        MockHttpServletResponse response = getResponse(getRequestWithAuthHeader(json, "/ccdSubmittedEvent"));

        assertHttpStatus(response, HttpStatus.OK);

        PreSubmitCallbackResponse<SscsCaseData> result = deserialize(response.getContentAsString());

        assertThat(result.getErrors()).isEmpty();
        verify(updateCcdCaseService).updateCaseV2(
                eq(12345656789L),
                eq(READY_TO_LIST.getCcdType()),
                any(String.class),
                any(String.class),
                any(IdamTokens.class),
                any());
    }
}
