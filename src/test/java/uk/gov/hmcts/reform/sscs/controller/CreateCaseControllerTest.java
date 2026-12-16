package uk.gov.hmcts.reform.sscs.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;
import static uk.gov.hmcts.reform.sscs.utility.StringUtils.getMaskedNino;

import ch.qos.logback.classic.Level;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import uk.gov.hmcts.reform.sscs.ccd.domain.EventType;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.Subscription;
import uk.gov.hmcts.reform.sscs.ccd.domain.Subscriptions;
import uk.gov.hmcts.reform.sscs.ccd.service.CcdService;
import uk.gov.hmcts.reform.sscs.domain.wrapper.SyaCaseWrapper;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;
import uk.gov.hmcts.reform.sscs.service.v2.SubmitAppealService;
import uk.gov.hmcts.reform.sscs.util.LogCaptureExtension;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CreateCaseControllerTest {

    private CcdService ccdService;
    private IdamService idamService;
    private SubmitAppealService submitAppealService;
    private MockMvc mockMvc;
    private CreateCaseController controller;

    @RegisterExtension
    private final LogCaptureExtension logCapture = new LogCaptureExtension(CreateCaseController.class);

    @BeforeEach
    void setUp() {
        ccdService = mock(CcdService.class);
        submitAppealService = mock(SubmitAppealService.class);
        idamService = mock(IdamService.class);
        controller = new CreateCaseController(submitAppealService,ccdService, idamService);
        when(idamService.getIdamTokens()).thenReturn(IdamTokens.builder().build());
        mockMvc = standaloneSetup(controller)
            .setMessageConverters(new StringHttpMessageConverter(), new MappingJackson2HttpMessageConverter())
            .build();
    }

    @Test
    void createTestCase() throws URISyntaxException {
        Long caseId = 123L;
        String caseRef = "someCaseRef";
        String someTyaValue = "someTyaValue";
        SscsCaseDetails sscsCaseDetails = SscsCaseDetails.builder().id(caseId).data(SscsCaseData.builder()
                .caseReference(caseRef)
                .subscriptions(Subscriptions.builder()
                        .appellantSubscription(Subscription.builder()
                                .tya(someTyaValue)
                                .build())
                        .build())
                .build()
        ).build();
        when(ccdService.createCase(any(SscsCaseData.class), eq(EventType.CREATE_TEST_CASE.getCcdType()), eq("SSCS - create test case event"), eq("Created SSCS"), any(IdamTokens.class))).thenReturn(sscsCaseDetails);

        ResponseEntity<Map<String, String>> createCaseResponse = controller.createCase("someEmail", "someMobile", "oral");

        assertThat(createCaseResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createCaseResponse.getBody().get("id")).isEqualTo(caseId.toString());
        assertThat(createCaseResponse.getBody().get("case_reference")).isEqualTo(caseRef);
        assertThat(createCaseResponse.getBody().get("appellant_tya")).isEqualTo(someTyaValue);
    }

    @Test
    void shouldReturnHttpStatusCode201ForTheSubmittedTestAppeal() throws Exception {
        when(submitAppealService.submitAppeal(any(SyaCaseWrapper.class), nullable(String.class))).thenReturn(1L);

        String json = getSyaCaseWrapperJson("json/sya.json");

        mockMvc.perform(post("/api/appeals")
                .header("Authorization", "auth-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated());
    }

    @Test
    void shouldMaskNinoInCreateAppealsLogs() throws Exception {
        ArgumentCaptor<SyaCaseWrapper> captor = ArgumentCaptor.forClass(SyaCaseWrapper.class);
        when(submitAppealService.submitAppeal(captor.capture(), nullable(String.class))).thenReturn(1L);

        String json = getSyaCaseWrapperJson("json/sya.json");

        mockMvc.perform(post("/api/appeals")
                .header("Authorization", "auth-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated());

        String loggedNino = captor.getValue().getAppellant().getNino();
        logCapture.assertLogContains("Appeal with (test) Nino - " + getMaskedNino(loggedNino), Level.INFO)
            .assertLogDoesNotContain(loggedNino, Level.INFO);
    }

    @Test
    void twoCallsToRandomNinoAreDifferent() {
        String nino1 = controller.getRandomNino();
        String nino2 = controller.getRandomNino();
        assertThat(nino1).isNotEqualTo(nino2);
    }

    @Test
    void twoCallsToRandomMrnDateHaveAGoodChanceOfBeingDifferent() {
        LocalDate mrnDate1 = controller.getRandomMrnDate();
        LocalDate mrnDate2 = controller.getRandomMrnDate();
        if (mrnDate2.equals(mrnDate1)) {
            mrnDate2 = controller.getRandomMrnDate();
        }
        assertThat(mrnDate1).isNotEqualTo(mrnDate2);
    }

    private String getSyaCaseWrapperJson(String resourcePath) throws IOException, URISyntaxException {
        URL resource = getClass().getClassLoader().getResource(resourcePath);
        return String.join("\n", Files.readAllLines(Paths.get(Objects.requireNonNull(resource).toURI())));
    }
}
