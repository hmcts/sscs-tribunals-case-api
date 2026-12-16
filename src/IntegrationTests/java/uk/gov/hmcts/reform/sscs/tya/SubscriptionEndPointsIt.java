package uk.gov.hmcts.reform.sscs.tya;

import static java.util.Collections.singletonList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import uk.gov.hmcts.reform.ccd.client.model.CaseDetails;
import uk.gov.hmcts.reform.ccd.client.model.SearchResult;
import uk.gov.hmcts.reform.ccd.client.model.StartEventResponse;
import uk.gov.hmcts.reform.sscs.ccd.client.CcdClient;
import uk.gov.hmcts.reform.sscs.ccd.util.CaseDataUtils;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.service.AirLookupService;

@SpringBootTest
@TestPropertySource(locations = "classpath:config/application_it.properties")
@AutoConfigureMockMvc(addFilters = false)
class SubscriptionEndPointsIt {

    private static final String BENEFIT_TYPE_RESPONSE = "{\"benefitType\":\"pip\"}";
    private static final String SUBSCRIPTION_MANAGE_URL = "/appeals/abc2345/subscriptions/subscriptionId";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    CcdClient ccdClient;

    @MockitoBean
    IdamService idamService;

    @MockitoBean
    AirLookupService airLookupService;

    private final CaseDetails caseDetails = CaseDataUtils.buildCaseDetails();
    private final SearchResult searchResult = SearchResult.builder().cases(singletonList(caseDetails)).build();

    @Test
    void shouldReturnBenefitTypeForSubscriptionUpdate() throws Exception {

        String subscriptionRequest = "{\"subscription\":{\"email\":\"email@email.com\"}}";

        when(ccdClient.searchCases(any(), any())).thenReturn(searchResult);
        when(ccdClient.startEvent(any(), any(), any())).thenReturn(StartEventResponse.builder().build());
        when(ccdClient.submitEventForCaseworker(any(), any(), any())).thenReturn(caseDetails);

        MvcResult mvcResult = mockMvc
            .perform(post(SUBSCRIPTION_MANAGE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content(subscriptionRequest))
            .andExpect(status().isOk())
            .andReturn();

        String result = mvcResult.getResponse().getContentAsString();

        assertThat(result).isEqualTo(BENEFIT_TYPE_RESPONSE);
    }

    @Test
    void shouldReturnBenefitTypeForDeleteSubscription() throws Exception {

        when(ccdClient.searchCases(any(), any())).thenReturn(searchResult);
        when(ccdClient.startEvent(any(), any(), any())).thenReturn(StartEventResponse.builder().build());
        when(ccdClient.submitEventForCaseworker(any(), any(), any())).thenReturn(caseDetails);

        MvcResult mvcResult = mockMvc
            .perform(delete(SUBSCRIPTION_MANAGE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andReturn();

        String result = mvcResult.getResponse().getContentAsString();

        assertThat(result).isEqualTo(BENEFIT_TYPE_RESPONSE);
    }
}
