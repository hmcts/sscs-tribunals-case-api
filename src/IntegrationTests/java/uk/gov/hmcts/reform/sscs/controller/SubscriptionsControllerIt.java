package uk.gov.hmcts.reform.sscs.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import uk.gov.hmcts.reform.sscs.service.AirLookupService;
import uk.gov.hmcts.reform.sscs.service.MessageAuthenticationService;

@SpringBootTest
@TestPropertySource(locations = "classpath:config/application_it.properties")
@AutoConfigureMockMvc(addFilters = false)
class SubscriptionsControllerIt {

    @MockitoBean
    protected AirLookupService airLookupService;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    MessageAuthenticationService macService;

    @Test
    void shouldValidateMacToken() throws Exception {
        Map<String, Object> macResponseMap = getValidTokenResponseMap();

        when(macService.decryptMacToken("abcde12345"))
                .thenReturn(macResponseMap);

        MvcResult mvcResult = mockMvc.perform(get("/tokens/abcde12345"))
                .andExpect(status().isOk())
                .andReturn();

        String result = mvcResult.getResponse().getContentAsString();

        assertThat(result).isEqualTo("{\"token\":"
                + "{\"decryptedToken\":\"de-crypted-token\",\"benefitType\":\"002\","
                + "\"subscriptionId\":\"subscriptionId\","
                + "\"appealId\":\"dfdsf435345\"}}");
    }


    private Map<String, Object> getValidTokenResponseMap() {
        Map<String, Object> macResponseMap = new HashMap<>();
        macResponseMap.put("decryptedToken", "de-crypted-token");
        macResponseMap.put("benefitType", "002");
        macResponseMap.put("subscriptionId", "subscriptionId");
        macResponseMap.put("appealId", "dfdsf435345");
        return macResponseMap;
    }
}
