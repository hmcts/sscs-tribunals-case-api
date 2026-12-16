package uk.gov.hmcts.reform.sscs.postcode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@TestPropertySource(locations = "classpath:config/application_it.properties")
@AutoConfigureMockMvc(addFilters = false)
class PostCodeEndpointsIt {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturnRegionalCentreFromPostCode() throws Exception {
        MvcResult mvcResult = mockMvc.perform(get("/regionalcentre/br2 8pn")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andReturn();

        String result = mvcResult.getResponse().getContentAsString();

        assertThat(result).isEqualTo("{" + "\"regionalCentre\": \"Sutton\"" + "}");

        assertThat(mvcResult.getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void shouldReturnNotFoundFromPostCodeThatDoesNotExist() throws Exception {
        mockMvc.perform(get("/regionalcentre/aa1")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound())
            .andReturn();

    }
}
