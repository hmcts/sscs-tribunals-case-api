package uk.gov.hmcts.reform.sscs.service.v2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.ccd.domain.EventType.ASSOCIATE_CASE;
import static uk.gov.hmcts.reform.sscs.ccd.domain.EventType.DRAFT_TO_INCOMPLETE_APPLICATION;
import static uk.gov.hmcts.reform.sscs.ccd.domain.EventType.DRAFT_TO_NON_COMPLIANT;
import static uk.gov.hmcts.reform.sscs.ccd.domain.EventType.DRAFT_TO_VALID_APPEAL_CREATED;
import static uk.gov.hmcts.reform.sscs.ccd.domain.EventType.INCOMPLETE_APPLICATION_RECEIVED;
import static uk.gov.hmcts.reform.sscs.ccd.domain.EventType.NON_COMPLIANT;
import static uk.gov.hmcts.reform.sscs.ccd.domain.EventType.SEND_TO_DWP;
import static uk.gov.hmcts.reform.sscs.ccd.domain.EventType.VALID_APPEAL_CREATED;
import static uk.gov.hmcts.reform.sscs.ccd.domain.State.READY_TO_LIST;
import static uk.gov.hmcts.reform.sscs.util.SyaServiceHelper.getSyaCaseWrapper;

import ch.qos.logback.classic.Level;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.apache.http.HttpStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import uk.gov.hmcts.reform.ccd.client.model.CaseDetails;
import uk.gov.hmcts.reform.pdf.service.client.PDFServiceClient;
import uk.gov.hmcts.reform.sscs.ccd.domain.Appeal;
import uk.gov.hmcts.reform.sscs.ccd.domain.Appellant;
import uk.gov.hmcts.reform.sscs.ccd.domain.Benefit;
import uk.gov.hmcts.reform.sscs.ccd.domain.BenefitType;
import uk.gov.hmcts.reform.sscs.ccd.domain.CaseLink;
import uk.gov.hmcts.reform.sscs.ccd.domain.CaseLinkDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.EventType;
import uk.gov.hmcts.reform.sscs.ccd.domain.Identity;
import uk.gov.hmcts.reform.sscs.ccd.domain.MrnDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.RegionalProcessingCenter;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseDetails;
import uk.gov.hmcts.reform.sscs.ccd.exception.CcdException;
import uk.gov.hmcts.reform.sscs.ccd.service.CcdService;
import uk.gov.hmcts.reform.sscs.ccd.service.UpdateCcdCaseService;
import uk.gov.hmcts.reform.sscs.config.CitizenCcdService;
import uk.gov.hmcts.reform.sscs.domain.wrapper.SyaAppointee;
import uk.gov.hmcts.reform.sscs.domain.wrapper.SyaBenefitType;
import uk.gov.hmcts.reform.sscs.domain.wrapper.SyaCaseWrapper;
import uk.gov.hmcts.reform.sscs.domain.wrapper.SyaContactDetails;
import uk.gov.hmcts.reform.sscs.domain.wrapper.SyaMrn;
import uk.gov.hmcts.reform.sscs.exception.ApplicationErrorException;
import uk.gov.hmcts.reform.sscs.exception.DuplicateCaseException;
import uk.gov.hmcts.reform.sscs.helper.EmailHelper;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;
import uk.gov.hmcts.reform.sscs.idam.UserDetails;
import uk.gov.hmcts.reform.sscs.model.CourtVenue;
import uk.gov.hmcts.reform.sscs.model.SaveCaseOperation;
import uk.gov.hmcts.reform.sscs.model.SaveCaseResult;
import uk.gov.hmcts.reform.sscs.model.draft.SessionDraft;
import uk.gov.hmcts.reform.sscs.service.AirLookupService;
import uk.gov.hmcts.reform.sscs.service.RefDataService;
import uk.gov.hmcts.reform.sscs.service.RegionalProcessingCenterService;
import uk.gov.hmcts.reform.sscs.service.SubmitAppealServiceBase;
import uk.gov.hmcts.reform.sscs.service.VenueService;
import uk.gov.hmcts.reform.sscs.service.converter.ConvertAIntoBService;
import uk.gov.hmcts.reform.sscs.util.LogCaptureExtension;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SubmitAppealServiceTestV2 {

    private static final String SYSTEM_USER_ID = "system-user-id";
    private static final String CITIZEN_USER_ID = "citizen-user-id";
    private static final String NINO = "AB877533C";
    private static final String PIP = "PIP";
    private static final String IBC = "infectedBloodCompensation";
    private static final String BIRMINGHAM_RPC = """
        {
            "name" : "BIRMINGHAM",
            "address1" : "HM Courts & Tribunals Service",
            "address2" : "Social Security & Child Support Appeals",
            "address3" : "Administrative Support Centre",
            "address4" : "PO Box 14620",
            "city" : "BIRMINGHAM",
            "postcode" : "B16 6FR",
            "phoneNumber" : "0300 123 1142",
            "faxNumber" : "0126 434 7983",
            "email" : "Birmingham-SYA-Receipts@justice.gov.uk",
            "hearingRoute" : "gaps",
            "epimsId" : "815833"
          }""";
    private static final String BRADFORD_RPC = """
        {
            "name" : "BRADFORD",
            "address1": "HM Courts & Tribunals Service",
            "address2": "Social Security & Child Support Appeals",
            "address3": "Phoenix House",
            "address4": "Rushton Avenue",
            "city": "BRADFORD",
            "postcode": "BD3 7BH",
            "phoneNumber" : "0300 123 1142",
            "faxNumber" : "0126 434 7983",
            "email" : "SSCS_Bradford@justice.gov.uk",
            "hearingRoute" : "gaps",
            "epimsId" : "698118"
          }""";
    private static final String SUTTON_RPC = """
        {
            "name" : "SUTTON",
            "address1" : "HM Courts & Tribunals Service",
            "address2" : "Social Security & Child Support Appeals",
            "address3" : "Copthall House",
            "address4" : "9 The Pavement, Grove Road",
            "city" : "SUTTON",
            "postcode" : "SM1 1DA",
            "phoneNumber" : "0300 123 1142",
            "faxNumber" : "0870 739 4229",
            "email" : "Sutton_SYA_Respons@justice.gov.uk",
            "hearingRoute" : "gaps",
            "epimsId" : "37792"
          }""";
    protected final String userToken = "user token";
    private final SyaCaseWrapper appealData = getSyaCaseWrapper();
    @RegisterExtension
    private final LogCaptureExtension serviceLogs = new LogCaptureExtension(SubmitAppealService.class);
    @RegisterExtension
    private final LogCaptureExtension baseLogs = new LogCaptureExtension(SubmitAppealServiceBase.class);
    @Mock
    protected CcdService ccdService;
    @Mock
    protected RegionalProcessingCenterService regionalProcessingCenterService;
    @Mock
    protected AirLookupService airLookupService;
    @Mock
    protected RefDataService refDataService;
    @Mock
    protected VenueService venueService;
    @Mock
    protected PDFServiceClient pdfServiceClient;
    @Mock
    protected UpdateCcdCaseService updateCcdCaseService;
    @Captor
    protected ArgumentCaptor<SscsCaseData> capture;
    @Captor
    ArgumentCaptor<UnaryOperator<SscsCaseDetails>> unaryOperatorArgumentCaptor;
    @Mock
    private CitizenCcdService citizenCcdService;
    @Mock
    private IdamService idamService;
    @Mock
    private ConvertAIntoBService<SscsCaseData, SessionDraft> convertAIntoBService;
    @Mock
    private EmailHelper emailHelper;
    private SubmitAppealService submitAppealServiceV2;

    static Stream<Arguments> generateDifferentRpcScenarios() {
        return Stream.of(
            Arguments.of(BRADFORD_RPC, "TN32 6PL"),
            Arguments.of(BRADFORD_RPC, "OX1 1AE"),
            Arguments.of(BIRMINGHAM_RPC, "B1 1AA"),
            Arguments.of(SUTTON_RPC, "EN1 1AA"),
            Arguments.of(SUTTON_RPC, "KT19 0SZ"),
            Arguments.of(BIRMINGHAM_RPC, "DE23 2PD")
        );
    }

    static Stream<Arguments> generateDifferentRpcScenariosIba() {
        return Stream.of(
            Arguments.of(BRADFORD_RPC, "GB000084"),
            Arguments.of(BRADFORD_RPC, "GB003090")
        );
    }

    @BeforeEach
    void setup() {
        appealData.getMrn().setDate(LocalDate.now().minusMonths(1));

        submitAppealServiceV2 = new SubmitAppealService(
            ccdService,
            citizenCcdService,
            regionalProcessingCenterService,
            idamService,
            convertAIntoBService,
            airLookupService,
            refDataService,
            venueService,
            updateCcdCaseService,
            true);

        given(ccdService.createCase(any(SscsCaseData.class), any(String.class), any(String.class), any(String.class),
            any(IdamTokens.class)))
            .willReturn(SscsCaseDetails.builder().id(123L).build());

        given(ccdService.updateCase(any(SscsCaseData.class), any(), any(String.class), any(String.class),
            any(String.class), any(IdamTokens.class)))
            .willReturn(SscsCaseDetails.builder().id(123L).build());

        given(idamService.getIdamTokens()).willReturn(IdamTokens.builder().userId(SYSTEM_USER_ID).build());

        given(idamService.getUserDetails(anyString())).willReturn(
            UserDetails.builder().id(CITIZEN_USER_ID).roles(List.of("citizen")).build());
        given(emailHelper.generateUniqueEmailId(any(Appellant.class))).willReturn("Bloggs_33C");
    }

    void givenSaveCaseWillReturnSaveCaseOperation(CitizenCcdService citizenCcdService) {
        given(citizenCcdService.saveCaseV2(any(IdamTokens.class), any()))
            .willReturn(SaveCaseResult.builder()
                .caseDetailsId(123L)
                .saveCaseOperation(SaveCaseOperation.CREATE)
                .build());
    }

    void givenSaveCaseWillThrow(CitizenCcdService citizenCcdService, FeignException feignException) {
        given(citizenCcdService.saveCaseV2(any(IdamTokens.class), any()))
            .willThrow(feignException);
    }

    void verifyCitizenCcdService(CitizenCcdService citizenCcdService) {
        verify(citizenCcdService).saveCaseV2(any(IdamTokens.class), any());
    }

    Optional<SaveCaseResult> callSubmitDraftAppeal(SubmitAppealService submitAppealServiceV2,
        SyaCaseWrapper appealData, boolean forceCreate) {
        return submitAppealServiceV2.submitDraftAppeal("authorisation", appealData, forceCreate);
    }

    void givenUpdateCaseWillReturnCaseDetails(CitizenCcdService citizenCcdService, CaseDetails caseDetails) {
        given(citizenCcdService.updateCaseCitizenV2(any(String.class), any(String.class), any(String.class),
            any(String.class), any(IdamTokens.class), anyCaseDataOperator()))
            .willReturn(caseDetails);
    }

    void givenUpdateCaseWillThrowException(CitizenCcdService citizenCcdService, FeignException feignException) {
        given(citizenCcdService.updateCaseCitizenV2(any(), any(String.class), any(String.class), any(String.class),
            any(IdamTokens.class), anyCaseDataOperator()))
            .willThrow(feignException);
    }

    Optional<SaveCaseResult> callUpdateDraftAppeal(SubmitAppealService submitAppealServiceV2,
        SyaCaseWrapper appealData) {
        return submitAppealServiceV2.updateDraftAppeal("authorisation", appealData);
    }

    void verifyUpdateCaseCalledByUpdateDraftAppeal(CitizenCcdService citizenCcdService) {
        verify(citizenCcdService).updateCaseCitizenV2(any(), any(String.class), any(String.class), any(String.class),
            any(IdamTokens.class), anyCaseDataOperator());
    }

    Optional<SaveCaseResult> callArchiveDraftAppeal(SubmitAppealService submitAppealServiceV2,
        SyaCaseWrapper appealData, Long caseId) {
        return submitAppealServiceV2.archiveDraftAppeal("authorisation", appealData, caseId);
    }

    void verifyArchiveDraftAppeal(CitizenCcdService citizenCcdService) {
        verify(citizenCcdService).archiveDraftV2(any(IdamTokens.class), any(Long.class), any());
    }

    void givenArchiveDraftAppealWillReturnCaseDetails(CitizenCcdService citizenCcdService, CaseDetails caseDetails) {
        given(citizenCcdService.archiveDraftV2(any(IdamTokens.class), any(Long.class), any()))
            .willReturn(caseDetails);
    }

    void givenArchiveDraftAppealWillThrow(CitizenCcdService citizenCcdService, FeignException feignException) {
        given(citizenCcdService.archiveDraftV2(any(IdamTokens.class), any(Long.class), any()))
            .willThrow(feignException);
    }

    void verifyArchiveDraft(CitizenCcdService citizenCcdService) {
        verify(citizenCcdService).archiveDraftV2(any(IdamTokens.class), any(Long.class), any());
    }

    @Test
    void shouldCreateDraftCaseWithAppealDetailsWithDraftEventNotForcedCreate() {
        givenSaveCaseWillReturnSaveCaseOperation(citizenCcdService);

        Optional<SaveCaseResult> result = callSubmitDraftAppeal(submitAppealServiceV2, appealData, false);

        verifyCitizenCcdService(citizenCcdService);
        assertThat(result).isPresent();

        serviceLogs.assertLogContains("SubmitAppealServiceV2 saveDraftCaseInCcd false", Level.INFO);
        serviceLogs.assertLogContains("SubmitAppealServiceV2 saveDraftCaseInCcd saveCaseV2", Level.INFO);
        serviceLogs.assertLogContains("SubmitAppealServiceV2 Draft case with CCD Id 123 successfully CREATE, IDAM id "
            + CITIZEN_USER_ID
            + " and roles [citizen]", Level.INFO);
    }

    @Test
    void shouldUpdateDraftCase() {

        uk.gov.hmcts.reform.ccd.client.model.CaseDetails caseDetails =
            uk.gov.hmcts.reform.ccd.client.model.CaseDetails.builder().id(12L).build();

        givenUpdateCaseWillReturnCaseDetails(citizenCcdService, caseDetails);

        SyaCaseWrapper caseWrapper = getSyaCaseWrapper("json/sya_with_ccdId.json");
        Optional<SaveCaseResult> result = callUpdateDraftAppeal(submitAppealServiceV2, caseWrapper);

        verifyUpdateCaseCalledByUpdateDraftAppeal(citizenCcdService);
        assertThat(result).isPresent();
    }

    @Test
    void shouldRaiseExceptionOnUpdateDraftEvent() {
        FeignException feignException = mock(FeignException.class);
        given(feignException.status()).willReturn(404);
        givenUpdateCaseWillThrowException(citizenCcdService, feignException);

        assertThatThrownBy(() -> callUpdateDraftAppeal(submitAppealServiceV2, appealData))
            .isSameAs(feignException);

        verifyUpdateCaseCalledByUpdateDraftAppeal(citizenCcdService);
    }

    @Test
    void shouldSuppressExceptionIfIts409OnUpdateDraftCaseWithAppealDetailsWithDraftEvent() {
        FeignException feignException = mock(FeignException.class);
        given(feignException.status()).willReturn(409);
        givenUpdateCaseWillThrowException(citizenCcdService, feignException);

        Optional<SaveCaseResult> result = callUpdateDraftAppeal(submitAppealServiceV2, appealData);

        verifyUpdateCaseCalledByUpdateDraftAppeal(citizenCcdService);
        assertThat(result).isEmpty();

        baseLogs.assertLogContains(
            "The case data has been altered outside of this transaction for case with idam id " + CITIZEN_USER_ID,
            Level.ERROR);
    }

    @Test
    void shouldRaisedExceptionOnUpdateDraftWhenCitizenRoleIsNotPresent() {
        given(idamService.getUserDetails(anyString())).willReturn(UserDetails.builder().build()); // no citizen role

        assertThatThrownBy(() -> callUpdateDraftAppeal(submitAppealServiceV2, appealData))
            .isInstanceOf(ApplicationErrorException.class);
    }

    @Test
    void shouldArchiveDraftCase() {
        givenArchiveDraftAppealWillReturnCaseDetails(citizenCcdService, CaseDetails.builder().build());

        Optional<SaveCaseResult> result = callArchiveDraftAppeal(submitAppealServiceV2, appealData, 112L);

        verifyArchiveDraft(citizenCcdService);
        assertThat(result).isPresent();
    }

    @Test
    void shouldRaiseExceptionOnArchiveDraftEvent() {
        FeignException feignException = mock(FeignException.class);
        given(feignException.status()).willReturn(404);
        givenArchiveDraftAppealWillThrow(citizenCcdService, feignException);

        assertThatThrownBy(() -> callArchiveDraftAppeal(submitAppealServiceV2, appealData, 112L))
            .isSameAs(feignException);

        verifyArchiveDraftAppeal(citizenCcdService);
    }

    @Test
    void shouldRaisedExceptionOnArchiveDraftWhenCitizenRoleIsNotPresent() {
        given(idamService.getUserDetails(anyString())).willReturn(UserDetails.builder().build()); // no citizen role

        assertThatThrownBy(() -> callArchiveDraftAppeal(submitAppealServiceV2, appealData, 121L))
            .isInstanceOf(ApplicationErrorException.class);
    }

    @Test
    void shouldCreateDraftCaseWithAppealDetailsWithDraftEventForcedCreate() {
        given(citizenCcdService.createDraft(any(SscsCaseData.class), any(IdamTokens.class)))
            .willReturn(SaveCaseResult.builder()
                .caseDetailsId(123L)
                .saveCaseOperation(SaveCaseOperation.CREATE)
                .build());

        Optional<SaveCaseResult> result = callSubmitDraftAppeal(submitAppealServiceV2, appealData, true);

        verify(citizenCcdService).createDraft(any(SscsCaseData.class), any(IdamTokens.class));
        assertThat(result).isPresent();

        serviceLogs.assertLogContains("SubmitAppealServiceV2 saveDraftCaseInCcd true", Level.INFO);
        serviceLogs.assertLogContains("SubmitAppealServiceV2 saveDraftCaseInCcd createDraft", Level.INFO);
        serviceLogs.assertLogContains("SubmitAppealServiceV2 Draft case with CCD Id 123 successfully CREATE, IDAM id "
            + CITIZEN_USER_ID
            + " and roles [citizen]", Level.INFO);
    }

    @Test
    void shouldRaisedExceptionOnCreateDraftCaseWithAppealDetailsWithDraftEvent() {
        FeignException feignException = mock(FeignException.class);
        given(feignException.status()).willReturn(404);
        givenSaveCaseWillThrow(citizenCcdService, feignException);

        assertThatThrownBy(() -> callSubmitDraftAppeal(submitAppealServiceV2, appealData, false))
            .isSameAs(feignException);

        verifyCitizenCcdService(citizenCcdService);

        serviceLogs.assertLogContains("SubmitAppealServiceV2 saveDraftCaseInCcd false", Level.INFO);
        serviceLogs.assertLogContains("SubmitAppealServiceV2 saveDraftCaseInCcd saveCaseV2", Level.INFO);
        serviceLogs.assertLogDoesNotContain("Draft case with CCD Id", Level.INFO);
    }

    @Test
    void shouldHandleScConflictWithNullNinoForSubmitDraftAppeal() {
        FeignException feignException = mock(FeignException.class);
        given(feignException.status()).willReturn(HttpStatus.SC_CONFLICT);
        givenSaveCaseWillThrow(citizenCcdService, feignException);
        appealData.getAppellant().setNino(null);


        Optional<SaveCaseResult> result = callSubmitDraftAppeal(submitAppealServiceV2, appealData, false);

        verifyCitizenCcdService(citizenCcdService);
        assertThat(result).isEmpty();

        serviceLogs.assertLogContains("SubmitAppealServiceV2 saveDraftCaseInCcd false", Level.INFO);
        serviceLogs.assertLogContains("SubmitAppealServiceV2 saveDraftCaseInCcd saveCaseV2", Level.INFO);
        baseLogs.assertLogContains(
            "The case data has been altered outside of this transaction for idam id " + CITIZEN_USER_ID, Level.ERROR);
        baseLogs.assertLogDoesNotContain("for case with idam id", Level.ERROR);
    }

    @Test
    void shouldHandleScConflictWithNullNinoForUpdateDraftAppeal() {
        FeignException feignException = mock(FeignException.class);
        given(feignException.status()).willReturn(409);
        givenUpdateCaseWillThrowException(citizenCcdService, feignException);
        appealData.getAppellant().setNino(null);

        Optional<SaveCaseResult> result = callUpdateDraftAppeal(submitAppealServiceV2, appealData);

        verifyUpdateCaseCalledByUpdateDraftAppeal(citizenCcdService);
        assertThat(result).isEmpty();

        baseLogs.assertLogContains(
            "The case data has been altered outside of this transaction for idam id " + CITIZEN_USER_ID, Level.ERROR);
        baseLogs.assertLogDoesNotContain("for case with idam id", Level.ERROR);
    }

    @Test
    void shouldRaisedExceptionOnCreateDraftWhenCitizenRoleIsNotPresent() {
        given(idamService.getUserDetails(anyString())).willReturn(UserDetails.builder().build()); // no citizen role

        assertThatThrownBy(() -> callSubmitDraftAppeal(submitAppealServiceV2, appealData, false))
            .isInstanceOf(ApplicationErrorException.class);
    }

    @Test
    void shouldSuppressExceptionIfIts409OnCreateDraftCaseWithAppealDetailsWithDraftEvent() {
        FeignException feignException = mock(FeignException.class);
        given(feignException.status()).willReturn(409);
        givenSaveCaseWillThrow(citizenCcdService, feignException);

        Optional<SaveCaseResult> result = callSubmitDraftAppeal(submitAppealServiceV2, appealData, false);

        verifyCitizenCcdService(citizenCcdService);
        assertThat(result).isEmpty();

        serviceLogs.assertLogContains("SubmitAppealServiceV2 saveDraftCaseInCcd false", Level.INFO);
        serviceLogs.assertLogContains("SubmitAppealServiceV2 saveDraftCaseInCcd saveCaseV2", Level.INFO);
        baseLogs.assertLogContains(
            "The case data has been altered outside of this transaction for case with idam id " + CITIZEN_USER_ID,
            Level.ERROR);
    }

    @Test
    void shouldGetADraftIfItExists() {
        when(citizenCcdService.findCase(any())).thenReturn(Collections.singletonList(SscsCaseData.builder().build()));
        when(convertAIntoBService.convert(any(SscsCaseData.class))).thenReturn(SessionDraft.builder().build());
        Optional<SessionDraft> optionalSessionDraft = submitAppealServiceV2.getDraftAppeal("authorisation");
        assertThat(optionalSessionDraft).isPresent();

        baseLogs.assertLogContains(
            "GET Draft case with CCD Id null , IDAM Id " + CITIZEN_USER_ID + " and roles [citizen]", Level.INFO);
    }

    @Test
    void shouldGetNoDraftIfNoneExists() {
        when(citizenCcdService.findCase(any())).thenReturn(Collections.emptyList());
        Optional<SessionDraft> optionalSessionDraft = submitAppealServiceV2.getDraftAppeal("authorisation");
        assertThat(optionalSessionDraft).isEmpty();

        baseLogs.assertLogContains(
            "GET Draft case with CCD Id null , IDAM Id " + CITIZEN_USER_ID + " and roles [citizen]", Level.INFO);
    }

    @Test
    void shouldThrowExceptionOnGetDraftWhenCitizenRoleNotPresent() {
        given(idamService.getUserDetails(anyString())).willReturn(UserDetails.builder().build()); // no citizen role

        assertThatThrownBy(() -> submitAppealServiceV2.getDraftAppeal("authorisation"))
            .isInstanceOf(ApplicationErrorException.class);
    }

    @Test
    void shouldGetAllDraftsIfItExists() {

        SscsCaseData caseData = SscsCaseData.builder().build();

        when(citizenCcdService.findCase(any())).thenReturn(List.of(caseData, caseData, caseData));
        when(convertAIntoBService.convert(any(SscsCaseData.class))).thenReturn(SessionDraft.builder().build());
        List<SessionDraft> sessionDrafts = submitAppealServiceV2.getDraftAppeals("authorisation");
        assertThat(sessionDrafts).hasSize(3);

        baseLogs.assertLogContains("GET all Draft cases with IDAM Id " + CITIZEN_USER_ID + " and roles [citizen]",
            Level.INFO);
    }

    @Test
    void shouldGetEmptyListIfNoDraftsExists() {
        when(citizenCcdService.findCase(any())).thenReturn(Collections.emptyList());
        List<SessionDraft> sessionDrafts = submitAppealServiceV2.getDraftAppeals("authorisation");
        assertThat(sessionDrafts).isEmpty();

        baseLogs.assertLogContains("GET all Draft cases with IDAM Id " + CITIZEN_USER_ID + " and roles [citizen]",
            Level.INFO);
    }

    @Test
    void shouldThrowExceptionOnGetDraftsWhenCitizenRoleNotPresent() {
        given(idamService.getUserDetails(anyString())).willReturn(UserDetails.builder().build()); // no citizen role

        assertThatThrownBy(() -> submitAppealServiceV2.getDraftAppeals("authorisation"))
            .isInstanceOf(ApplicationErrorException.class);
    }

    SyaCaseWrapper getSyaWrapperWithAppointee(SyaContactDetails appointeeContact) {
        SyaAppointee appointee = new SyaAppointee();
        appointee.setContactDetails(appointeeContact);

        appealData.getAppellant().getContactDetails().setPostCode("TN32 6PL");
        appealData.setAppointee(appointee);
        appealData.setIsAppointee(true);

        return appealData;
    }

    RegionalProcessingCenter getRpcObjectForGivenJsonRpc(String jsonRpc) throws JsonProcessingException {
        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(jsonRpc, RegionalProcessingCenter.class);
    }

    void assertRpc(SscsCaseData caseData, String expectedRpc) throws JsonProcessingException {
        RegionalProcessingCenter actualRpc = caseData.getRegionalProcessingCenter();
        RegionalProcessingCenter expectedRpcObject = getRpcObjectForGivenJsonRpc(expectedRpc);
        assertThat(actualRpc)
            .usingRecursiveComparison()
            .ignoringFields("hearingRoute", "epimsId")
            .isEqualTo(expectedRpcObject);
        assertThat(actualRpc)
            .extracting("hearingRoute", "epimsId")
            .doesNotContainNull();

        assertThat(caseData.getRegion()).isEqualTo(expectedRpcObject.getName());
    }

    @Test
    void givenCaseDoesNotExistInCcd_shouldCreateCaseWithAppealDetailsWithValidAppealCreatedEvent() {
        byte[] expected = {};
        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCcdCaseByNinoAndBenefitTypeAndMrnDate(anyString(), anyString(), anyString(),
            any())).willReturn(null);

        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(ccdService).createCase(capture.capture(), eq(VALID_APPEAL_CREATED.getCcdType()), any(String.class),
            any(String.class), any(IdamTokens.class));
        assertThat(capture.getValue().getIsSaveAndReturn()).isEqualTo("No");

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNoNinoMatchLogs("null");
        assertCaseCreatedLogs(VALID_APPEAL_CREATED, PIP, 0);
        assertNinoNotLogged();
    }

    @Test
    void givenCaseIsIbca_shouldCreateCaseWithAppealDetailsWithValidAppealCreatedEvent() {
        byte[] expected = {};
        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCcdCaseByNinoAndBenefitTypeAndMrnDate(anyString(), anyString(), anyString(),
            any())).willReturn(null);
        appealData.setBenefitType(new SyaBenefitType("Infected Blood Compensation", "infectedBloodCompensation"));
        submitAppealServiceV2.submitAppeal(appealData, userToken);
        appealData.setBenefitType(null);
        verify(ccdService).createCase(capture.capture(), eq(VALID_APPEAL_CREATED.getCcdType()), any(String.class),
            any(String.class), any(IdamTokens.class));
        assertThat(capture.getValue().getIsSaveAndReturn()).isEqualTo("No");
        Optional<Benefit> benefitType = capture.getValue().getBenefitType();
        assertThat(benefitType).isPresent().contains(Benefit.INFECTED_BLOOD_COMPENSATION);
        assertThat(capture.getValue().getAppeal().getBenefitType().getCode()).isEqualTo(
            Benefit.INFECTED_BLOOD_COMPENSATION.getShortName());
        assertThat(capture.getValue().getBenefitCode()).isEqualTo(Benefit.INFECTED_BLOOD_COMPENSATION.getBenefitCode());

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        baseLogs.assertLogContains("Case is IBA with reference null", Level.INFO);
        assertCaseCreatedLogs(VALID_APPEAL_CREATED, IBC, 0);
    }

    @Test
    void givenDraftCaseDoesExistAndCaseSubmitted_shouldUpdateCaseWithAppealDetailsWithDraftToValidAppealCreatedEvent() {
        byte[] expected = {};
        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCcdCaseByNinoAndBenefitTypeAndMrnDate(anyString(), anyString(), anyString(),
            any())).willReturn(null);

        SscsCaseDetails sscsCaseDetails = SscsCaseDetails.builder()
            .id(12345678L)
            .data(SscsCaseData.builder()
                .appeal(Appeal.builder()
                    .appellant(Appellant.builder()
                        .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                    .mrnDetails(MrnDetails.builder()
                        .mrnDate(appealData.getMrn().getDate().plusDays(5).format(DateTimeFormatter.ISO_LOCAL_DATE))
                        .build()).build()).build()).build();
        given(updateCcdCaseService.updateCaseV2WithUnaryFunction(
            anyLong(),
            eq(DRAFT_TO_VALID_APPEAL_CREATED.getCcdType()),
            any(String.class),
            any(String.class),
            any(IdamTokens.class),
            unaryOperatorArgumentCaptor.capture()))
            .willReturn(sscsCaseDetails);


        long submittedCaseId = 999L;
        appealData.setCcdCaseId(String.valueOf(submittedCaseId));
        appealData.setIsSaveAndReturn("Yes");
        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(updateCcdCaseService).updateCaseV2WithUnaryFunction(
            eq(submittedCaseId),
            eq(DRAFT_TO_VALID_APPEAL_CREATED.getCcdType()),
            any(String.class),
            any(String.class),
            any(IdamTokens.class),
            unaryOperatorArgumentCaptor.capture());

        SscsCaseDetails updatedSscsCaseDetails = unaryOperatorArgumentCaptor.getValue().apply(sscsCaseDetails);

        assertThat(updatedSscsCaseDetails.getData().getIsSaveAndReturn())
            .isEqualTo("Yes");

        assertSubmitAppealStartLogs("999");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNoNinoMatchLogs("999");
        assertDraftConvertedLogs(12345678L, DRAFT_TO_VALID_APPEAL_CREATED);
        baseLogs.assertLogContains("Adding 0 associated cases for case id 999", Level.INFO);
        assertNinoNotLogged();
    }

    @Test
    void givenDraftCaseDoesExistAndCaseSubmittedHasNullBenefitType_shouldUpdateCaseWithAppealDetailsWithDraftToValidAppealCreatedEvent() {
        byte[] expected = {};
        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        SscsCaseDetails sscsCaseDetails = SscsCaseDetails.builder()
            .id(12345678L)
            .data(SscsCaseData.builder()
                .appeal(Appeal.builder()
                    .appellant(Appellant.builder()
                        .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                    .mrnDetails(MrnDetails.builder()
                        .mrnDate(appealData.getMrn().getDate().plusDays(5).format(DateTimeFormatter.ISO_LOCAL_DATE))
                        .build()).build()).build()).build();

        long linkedCaseId = 123L;
        given(ccdService.findCaseBy(eq("data.appeal.appellant.identity.nino"), eq(appealData.getAppellant().getNino()),
            any()))
            .willReturn(Collections.singletonList(
                SscsCaseDetails.builder()
                    .id(linkedCaseId)
                    .data(SscsCaseData.builder()
                        .appeal(Appeal.builder()
                            .appellant(Appellant.builder()
                                .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                            .mrnDetails(MrnDetails.builder().mrnDate(
                                    appealData.getMrn().getDate().plusDays(5).format(DateTimeFormatter.ISO_LOCAL_DATE))
                                .build()).build()).build()).build()));

        given(updateCcdCaseService.updateCaseV2WithUnaryFunction(
            anyLong(),
            eq(DRAFT_TO_VALID_APPEAL_CREATED.getCcdType()),
            any(String.class),
            any(String.class),
            any(IdamTokens.class),
            unaryOperatorArgumentCaptor.capture()))
            .willReturn(sscsCaseDetails);

        long submittedCaseId = 999L;
        appealData.setCcdCaseId(String.valueOf(submittedCaseId));
        appealData.setIsSaveAndReturn("Yes");
        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(updateCcdCaseService).updateCaseV2WithUnaryFunction(
            eq(submittedCaseId),
            eq(DRAFT_TO_VALID_APPEAL_CREATED.getCcdType()),
            any(String.class),
            any(String.class),
            any(IdamTokens.class),
            unaryOperatorArgumentCaptor.capture());
        SscsCaseDetails updatedSscsCaseDetails = unaryOperatorArgumentCaptor.getValue().apply(sscsCaseDetails);

        assertThat(updatedSscsCaseDetails.getData().getLinkedCasesBoolean())
            .isEqualTo("Yes");
        assertThat(updatedSscsCaseDetails.getData().getAssociatedCase())
            .hasSize(1);
        assertThat(updatedSscsCaseDetails.getData().getAssociatedCase().getFirst())
            .isEqualTo(CaseLink.builder().value(
                CaseLinkDetails.builder().caseReference(String.valueOf(linkedCaseId)).build()).build());
        assertThat(updatedSscsCaseDetails.getData().getIsSaveAndReturn())
            .isEqualTo("Yes");

        assertSubmitAppealStartLogs("999");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNinoMatchLogs("999", 1);
        serviceLogs.assertLogContains("Found 1 matching cases for Nino for " + caseDescription("999"), Level.INFO);
        assertDraftConvertedLogs(12345678L, DRAFT_TO_VALID_APPEAL_CREATED);
        baseLogs.assertLogContains("Adding 1 associated cases for case id 999", Level.INFO);
        assertNinoNotLogged();
    }

    @Test
    void givenDraftCaseDoesExistAndCaseSubmittedHasNullNino_shouldUpdateCaseWithAppealDetailsWithDraftToValidAppealCreatedEvent() {
        byte[] expected = {};
        SscsCaseDetails sscsCaseDetails = SscsCaseDetails.builder()
            .id(12345678L)
            .data(SscsCaseData.builder()
                .appeal(Appeal.builder()
                    .appellant(Appellant.builder()
                        .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                    .mrnDetails(MrnDetails.builder()
                        .mrnDate(appealData.getMrn().getDate().plusDays(5).format(DateTimeFormatter.ISO_LOCAL_DATE))
                        .build()).build()).build()).build();

        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCaseBy(eq("data.appeal.appellant.identity.nino"), eq(appealData.getAppellant().getNino()),
            any()))
            .willReturn(Collections.singletonList(
                SscsCaseDetails.builder()
                    .id(12345678L)
                    .data(SscsCaseData.builder()
                        .appeal(Appeal.builder()
                            .appellant(Appellant.builder().build())
                            .benefitType(BenefitType.builder().code(appealData.getBenefitType().getCode()).build())
                            .mrnDetails(MrnDetails.builder().mrnDate(
                                    appealData.getMrn().getDate().plusDays(5).format(DateTimeFormatter.ISO_LOCAL_DATE))
                                .build()).build()).build()).build()));

        given(updateCcdCaseService.updateCaseV2WithUnaryFunction(
            anyLong(),
            eq(DRAFT_TO_VALID_APPEAL_CREATED.getCcdType()),
            any(String.class),
            any(String.class),
            any(IdamTokens.class),
            unaryOperatorArgumentCaptor.capture()))
            .willReturn(sscsCaseDetails);

        long submittedCaseId = 999L;
        appealData.setCcdCaseId(String.valueOf(submittedCaseId));
        appealData.setIsSaveAndReturn("Yes");
        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(updateCcdCaseService).updateCaseV2WithUnaryFunction(
            eq(submittedCaseId),
            eq(DRAFT_TO_VALID_APPEAL_CREATED.getCcdType()),
            any(String.class),
            any(String.class),
            any(IdamTokens.class),
            unaryOperatorArgumentCaptor.capture());

        SscsCaseDetails updatedSscsCaseDetails = unaryOperatorArgumentCaptor.getValue().apply(sscsCaseDetails);
        assertThat(updatedSscsCaseDetails.getId()).isEqualTo(sscsCaseDetails.getId());
        assertThat(updatedSscsCaseDetails.getData().getIsSaveAndReturn())
            .isEqualTo("Yes");

        assertSubmitAppealStartLogs("999");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNinoMatchLogs("999", 1);
        serviceLogs.assertLogContains("Found 1 matching cases for Nino for " + caseDescription("999"), Level.INFO);
        assertDraftConvertedLogs(12345678L, DRAFT_TO_VALID_APPEAL_CREATED);
        baseLogs.assertLogContains("Adding 1 associated cases for case id 999", Level.INFO);
        assertNinoNotLogged();
    }

    @Test
    void givenAssociatedCaseAlreadyExistsInCcd_shouldCreateCaseWithAppealDetailsAndAssociatedCase() {
        byte[] expected = {};
        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCaseBy(eq("data.appeal.appellant.identity.nino"), eq(appealData.getAppellant().getNino()),
            any()))
            .willReturn(Collections.singletonList(
                SscsCaseDetails.builder()
                    .id(12345678L)
                    .data(SscsCaseData.builder()
                        .appeal(Appeal.builder()
                            .appellant(Appellant.builder()
                                .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                            .benefitType(BenefitType.builder().code(appealData.getBenefitType().getCode()).build())
                            .mrnDetails(MrnDetails.builder().mrnDate(
                                    appealData.getMrn().getDate().plusDays(5).format(DateTimeFormatter.ISO_LOCAL_DATE))
                                .build()).build()).build()).build()
            ));

        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(ccdService).createCase(capture.capture(), eq(VALID_APPEAL_CREATED.getCcdType()), any(String.class),
            any(String.class), any(IdamTokens.class));
        assertThat(capture.getValue().getAssociatedCase()).hasSize(1);
        assertThat(capture.getValue().getAssociatedCase().getFirst().getValue().getCaseReference()).isEqualTo(
            "12345678");

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNinoMatchLogs("null", 1);
        serviceLogs.assertLogContains("Found 1 matching cases for Nino for " + caseDescription("null"), Level.INFO);
        assertCaseCreatedLogs(VALID_APPEAL_CREATED, PIP, 1);
        assertNinoNotLogged();
    }

    @Test
    void givenAssociatedCaseAlreadyExistsInCcd_shouldCreateCaseWithAppealDetailsAndAssociatedCaseWithoutMrn() {
        byte[] expected = {};
        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCaseBy(eq("data.appeal.appellant.identity.nino"), eq(appealData.getAppellant().getNino()),
            any()))
            .willReturn(Collections.singletonList(
                SscsCaseDetails.builder()
                    .id(12345678L)
                    .data(SscsCaseData.builder()
                        .appeal(Appeal.builder()
                            .appellant(Appellant.builder()
                                .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                            .benefitType(BenefitType.builder().code(appealData.getBenefitType().getCode()).build())
                            .mrnDetails(MrnDetails.builder().build())
                            .build()).build()).build()
            ));

        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(ccdService).createCase(capture.capture(), eq(VALID_APPEAL_CREATED.getCcdType()), any(String.class),
            any(String.class), any(IdamTokens.class));
        assertThat(capture.getValue().getAssociatedCase()).hasSize(1);
        assertThat(capture.getValue().getAssociatedCase().getFirst().getValue().getCaseReference()).isEqualTo(
            "12345678");

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNinoMatchLogs("null", 1);
        serviceLogs.assertLogContains("Found 1 matching cases for Nino for " + caseDescription("null"), Level.INFO);
        assertCaseCreatedLogs(VALID_APPEAL_CREATED, PIP, 1);
        assertNinoNotLogged();
    }

    @Test
    void givenCaseDoesNotExistInCcdAndMrnDateIsMissing_shouldCreateCaseWithAppealDetailsWithIncompleteApplicationEvent() {
        byte[] expected = {};
        appealData.getMrn().setDate(null);

        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCcdCaseByNinoAndBenefitTypeAndMrnDate(anyString(), anyString(), anyString(),
            any())).willReturn(null);

        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(ccdService).createCase(capture.capture(), eq(INCOMPLETE_APPLICATION_RECEIVED.getCcdType()),
            any(String.class), any(String.class), any(IdamTokens.class));
        verify(ccdService, times(0)).updateCase(any(SscsCaseData.class), eq(123L), eq(SEND_TO_DWP.getCcdType()),
            any(String.class), any(String.class), any(IdamTokens.class));
        assertThat(capture.getValue().getIsSaveAndReturn()).isEqualTo("No");

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Moving case to incomplete due to MRN Details  present and MRN Date not present",
            Level.INFO);
        assertNoNinoMatchLogs("null");
        assertCaseCreatedLogs(INCOMPLETE_APPLICATION_RECEIVED, PIP, 0);
        assertNinoNotLogged();
    }

    @Test
    void givenCaseDoesNotExistInCcdAndMrnDateIsMissing_shouldCreateCaseWithAppealDetailsWithIncompleteApplicationEventIba() {
        byte[] expected = {};
        appealData.getMrn().setDate(null);

        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCcdCaseByNinoAndBenefitTypeAndMrnDate(anyString(), anyString(), anyString(),
            any())).willReturn(null);
        appealData.setBenefitType(new SyaBenefitType("Infected Blood Compensation", "infectedBloodCompensation"));
        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(ccdService).createCase(capture.capture(), eq(INCOMPLETE_APPLICATION_RECEIVED.getCcdType()),
            any(String.class), any(String.class), any(IdamTokens.class));
        verify(ccdService, times(0)).updateCase(any(SscsCaseData.class), eq(123L), eq(SEND_TO_DWP.getCcdType()),
            any(String.class), any(String.class), any(IdamTokens.class));
        assertThat(capture.getValue().getIsSaveAndReturn()).isEqualTo("No");

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains(
            "Moving case for Ibca Reference null to incomplete due to MRN Details  present and MRN Date not present",
            Level.INFO);
        baseLogs.assertLogContains("Case is IBA with reference null", Level.INFO);
        assertCaseCreatedLogs(INCOMPLETE_APPLICATION_RECEIVED, IBC, 0);
    }

    @Test
    void givenDraftCaseDoesExistAndMrnDateIsMissingAndCaseSubmitted_shouldUpdateCaseWithAppealDetailsWithDraftToIncompleteApplicationEvent() {
        byte[] expected = {};
        appealData.getMrn().setDate(null);

        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCcdCaseByNinoAndBenefitTypeAndMrnDate(anyString(), anyString(), anyString(),
            any())).willReturn(null);

        given(ccdService.getByCaseId(eq(123L), any())).willReturn(SscsCaseDetails.builder().build());


        SscsCaseDetails sscsCaseDetails = SscsCaseDetails.builder()
            .id(12345678L)
            .data(SscsCaseData.builder()
                .appeal(Appeal.builder()
                    .appellant(Appellant.builder()
                        .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                    .build()).build()).build();

        given(updateCcdCaseService.updateCaseV2WithUnaryFunction(
            anyLong(),
            eq(DRAFT_TO_INCOMPLETE_APPLICATION.getCcdType()),
            any(String.class),
            any(String.class),
            any(IdamTokens.class),
            unaryOperatorArgumentCaptor.capture()))
            .willReturn(sscsCaseDetails);


        long submittedCaseId = 999L;
        appealData.setCcdCaseId(String.valueOf(submittedCaseId));
        appealData.setIsSaveAndReturn("Yes");
        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(updateCcdCaseService).updateCaseV2WithUnaryFunction(
            eq(submittedCaseId),
            eq(DRAFT_TO_INCOMPLETE_APPLICATION.getCcdType()),
            any(String.class),
            any(String.class),
            any(IdamTokens.class),
            unaryOperatorArgumentCaptor.capture());

        SscsCaseDetails updatedSscsCaseDetails = unaryOperatorArgumentCaptor.getValue().apply(sscsCaseDetails);

        assertThat(updatedSscsCaseDetails.getData().getIsSaveAndReturn())
            .isEqualTo("Yes");

        assertSubmitAppealStartLogs("999");
        baseLogs.assertLogContains("Moving case to incomplete due to MRN Details  present and MRN Date not present",
            Level.INFO);
        assertNoNinoMatchLogs("999");
        assertDraftConvertedLogs(12345678L, DRAFT_TO_INCOMPLETE_APPLICATION);
        baseLogs.assertLogContains("Adding 0 associated cases for case id 999", Level.INFO);
        assertNinoNotLogged();
    }

    @Test
    void givenCaseDoesNotExistInCcdAndMrnIsMissing_shouldCreateCaseWithAppealDetailsWithIncompleteApplicationEvent() {
        byte[] expected = {};
        appealData.setMrn(null);

        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCcdCaseByNinoAndBenefitTypeAndMrnDate(anyString(), anyString(), anyString(),
            any())).willReturn(null);

        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(ccdService).createCase(capture.capture(), eq(INCOMPLETE_APPLICATION_RECEIVED.getCcdType()),
            any(String.class), any(String.class), any(IdamTokens.class));
        verify(ccdService, times(0)).updateCase(any(SscsCaseData.class), eq(123L), eq(SEND_TO_DWP.getCcdType()),
            any(String.class), any(String.class), any(IdamTokens.class));
        assertThat(capture.getValue().getIsSaveAndReturn()).isEqualTo("No");

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Moving case to incomplete due to MRN Details  present and MRN Date not present",
            Level.INFO);
        assertNoNinoMatchLogs("null");
        assertCaseCreatedLogs(INCOMPLETE_APPLICATION_RECEIVED, PIP, 0);
        assertNinoNotLogged();
    }

    @Test
    void givenCaseDoesNotExistInCcdAndMrnIsMissing_shouldCreateCaseWithAppealDetailsWithIncompleteApplicationEventIba() {
        byte[] expected = {};
        appealData.setMrn(null);

        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCcdCaseByNinoAndBenefitTypeAndMrnDate(anyString(), anyString(), anyString(),
            any())).willReturn(null);
        appealData.setBenefitType(new SyaBenefitType("Infected Blood Compensation", "infectedBloodCompensation"));
        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(ccdService).createCase(capture.capture(), eq(INCOMPLETE_APPLICATION_RECEIVED.getCcdType()),
            any(String.class), any(String.class), any(IdamTokens.class));
        verify(ccdService, times(0)).updateCase(any(SscsCaseData.class), eq(123L), eq(SEND_TO_DWP.getCcdType()),
            any(String.class), any(String.class), any(IdamTokens.class));
        assertThat(capture.getValue().getIsSaveAndReturn()).isEqualTo("No");

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains(
            "Moving case for Ibca Reference null to incomplete due to MRN Details  present and MRN Date not present",
            Level.INFO);
        baseLogs.assertLogContains("Case is IBA with reference null", Level.INFO);
        assertCaseCreatedLogs(INCOMPLETE_APPLICATION_RECEIVED, IBC, 0);
    }

    @Test
    void givenCaseDoesNotExistInCcdAndMrnDateIsGreaterThan13Months_shouldCreateCaseWithAppealDetailsWithNonCompliantReceivedEvent() {
        byte[] expected = {};
        appealData.getMrn().setDate(LocalDate.now().minusMonths(13).minusDays(1));

        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCcdCaseByNinoAndBenefitTypeAndMrnDate(anyString(), anyString(), anyString(),
            any())).willReturn(null);

        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(ccdService).createCase(capture.capture(), eq(NON_COMPLIANT.getCcdType()), any(String.class),
            any(String.class), any(IdamTokens.class));
        assertThat(capture.getValue().getIsSaveAndReturn()).isEqualTo("No");

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Moving case to non-compliant as MRN Date is older than 13 months", Level.INFO);
        assertNoNinoMatchLogs("null");
        assertCaseCreatedLogs(NON_COMPLIANT, PIP, 0);
        assertNinoNotLogged();
    }

    @Test
    void givenDraftCaseDoesExistAndMrnIsMissingAndCaseSubmitted_shouldUpdateCaseWithAppealDetailsWithDraftToIncompleteApplicationEvent() {
        byte[] expected = {};
        appealData.setMrn(null);

        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.findCcdCaseByNinoAndBenefitTypeAndMrnDate(anyString(), anyString(), anyString(),
            any())).willReturn(null);

        given(ccdService.getByCaseId(eq(123L), any())).willReturn(SscsCaseDetails.builder().build());

        appealData.setCcdCaseId("123");
        appealData.setIsSaveAndReturn("Yes");
        SscsCaseDetails sscsCaseDetails = SscsCaseDetails.builder()
            .id(12345678L)
            .data(SscsCaseData.builder()
                .appeal(Appeal.builder()
                    .appellant(Appellant.builder()
                        .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                    .build()).build()).build();

        given(updateCcdCaseService.updateCaseV2WithUnaryFunction(
            anyLong(),
            eq(DRAFT_TO_INCOMPLETE_APPLICATION.getCcdType()),
            any(String.class),
            any(String.class),
            any(IdamTokens.class),
            unaryOperatorArgumentCaptor.capture()))
            .willReturn(sscsCaseDetails);

        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(updateCcdCaseService).updateCaseV2WithUnaryFunction(
            eq(Long.valueOf(appealData.getCcdCaseId())),
            eq(DRAFT_TO_INCOMPLETE_APPLICATION.getCcdType()),
            any(String.class),
            any(String.class),
            any(IdamTokens.class),
            unaryOperatorArgumentCaptor.capture());

        SscsCaseDetails updatedSscsCaseDetails = unaryOperatorArgumentCaptor.getValue().apply(sscsCaseDetails);

        assertThat(updatedSscsCaseDetails.getData().getIsSaveAndReturn())
            .isEqualTo("Yes");

        assertSubmitAppealStartLogs("123");
        baseLogs.assertLogContains("Moving case to incomplete due to MRN Details  present and MRN Date not present",
            Level.INFO);
        assertNoNinoMatchLogs("123");
        assertDraftConvertedLogs(12345678L, DRAFT_TO_INCOMPLETE_APPLICATION);
        baseLogs.assertLogContains("Adding 0 associated cases for case id 123", Level.INFO);
        assertNinoNotLogged();
    }

    @Test
    void givenDraftCaseDoesExistAndMrnDateIsGreaterThan13MonthsAndCaseSubmitted_shouldUpdateCaseWithAppealDetailsWithDraftToNonCompliantEvent() {
        byte[] expected = {};
        SscsCaseDetails sscsCaseDetails = SscsCaseDetails.builder()
            .id(12345678L)
            .data(SscsCaseData.builder()
                .appeal(Appeal.builder()
                    .appellant(Appellant.builder()
                        .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                    .mrnDetails(MrnDetails.builder()
                        .mrnDate(appealData.getMrn().getDate().plusDays(5).format(DateTimeFormatter.ISO_LOCAL_DATE))
                        .build()).build()).build()).build();


        given(updateCcdCaseService.updateCaseV2WithUnaryFunction(
            anyLong(),
            eq(DRAFT_TO_NON_COMPLIANT.getCcdType()),
            any(String.class),
            any(String.class),
            any(IdamTokens.class),
            unaryOperatorArgumentCaptor.capture()))
            .willReturn(sscsCaseDetails);

        appealData.getMrn().setDate(LocalDate.now().minusMonths(13).minusDays(1));

        given(pdfServiceClient.generateFromHtml(any(byte[].class), any())).willReturn(expected);

        given(ccdService.getByCaseId(eq(123L), any())).willReturn(SscsCaseDetails.builder().build());

        long submittedCaseId = 999L;
        appealData.setCcdCaseId(String.valueOf(submittedCaseId));
        appealData.setIsSaveAndReturn("Yes");

        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(updateCcdCaseService).updateCaseV2WithUnaryFunction(
            eq(submittedCaseId),
            eq(DRAFT_TO_NON_COMPLIANT.getCcdType()),
            any(String.class),
            any(String.class),
            any(IdamTokens.class),
            unaryOperatorArgumentCaptor.capture());

        SscsCaseDetails updatedSscsCaseDetails = unaryOperatorArgumentCaptor.getValue().apply(sscsCaseDetails);

        assertThat(updatedSscsCaseDetails.getData().getIsSaveAndReturn())
            .isEqualTo("Yes");

        assertSubmitAppealStartLogs("999");
        baseLogs.assertLogContains("Moving case to non-compliant as MRN Date is older than 13 months", Level.INFO);
        assertNoNinoMatchLogs("999");
        assertDraftConvertedLogs(12345678L, DRAFT_TO_NON_COMPLIANT);
        baseLogs.assertLogContains("Adding 0 associated cases for case id 999", Level.INFO);
        assertNinoNotLogged();
    }

    @Test
    void givenExceptionWhenSearchingForCaseInCcd_shouldThrowException() {
        given(ccdService.findCaseBy(eq("data.appeal.appellant.identity.nino"), eq(appealData.getAppellant().getNino()),
            any(IdamTokens.class)))
            .willThrow(RuntimeException.class);

        assertThatThrownBy(() -> submitAppealServiceV2.submitAppeal(appealData, userToken))
            .isInstanceOf(CcdException.class);

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        baseLogs.assertLogDoesNotContain("matching cases for Nino", Level.INFO);
        serviceLogs.assertLogDoesNotContain("About to attempt creating case", Level.INFO);
        assertNinoNotLogged();
    }

    @Test
    void givenCaseDoesNotExistInCcdAndGivenExceptionWhenCreatingCaseInCcd_shouldThrowException() {
        given(ccdService.findCcdCaseByNinoAndBenefitTypeAndMrnDate(anyString(), anyString(), anyString(),
            any(IdamTokens.class)))
            .willReturn(null);

        given(ccdService.createCase(any(SscsCaseData.class), any(String.class), any(String.class), any(String.class),
            any(IdamTokens.class)))
            .willThrow(RuntimeException.class);

        assertThatThrownBy(() -> submitAppealServiceV2.submitAppeal(appealData, userToken))
            .isInstanceOf(CcdException.class);

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNoNinoMatchLogs("null");
        assertAboutToCreateLog(VALID_APPEAL_CREATED, PIP);
        baseLogs.assertLogContains("Adding 0 associated cases for case id null", Level.INFO);
        serviceLogs.assertLogDoesNotContain("successfully created in CCD", Level.INFO);
        assertNinoNotLogged();
    }

    @Test
    void givenCaseIsADuplicate_shouldNotResendEmails() {
        given(ccdService.findCaseBy(eq("data.appeal.appellant.identity.nino"), eq(appealData.getAppellant().getNino()),
            any()))
            .willReturn(Collections.singletonList(
                SscsCaseDetails.builder()
                    .id(12345678L)
                    .data(SscsCaseData.builder()
                        .appeal(Appeal.builder()
                            .appellant(Appellant.builder()
                                .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                            .benefitType(BenefitType.builder().code(appealData.getBenefitType().getCode()).build())
                            .mrnDetails(MrnDetails.builder()
                                .mrnDate(appealData.getMrn().getDate().format(DateTimeFormatter.ISO_LOCAL_DATE))
                                .build()).build()).build()).build()
            ));

        assertThatThrownBy(() -> submitAppealServiceV2.submitAppeal(appealData, userToken))
            .isInstanceOf(DuplicateCaseException.class);

        then(pdfServiceClient).should(never()).generateFromHtml(any(byte[].class), anyMap());

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNinoMatchLogs("null", 1);
        serviceLogs.assertLogContains("Duplicate case 12345678 found for benefit type PIP. No need to continue with post create case processing.", Level.INFO);
        serviceLogs.assertLogDoesNotContain("About to attempt creating case", Level.INFO);
        assertNinoNotLogged();
    }

    @Test
    void givenCaseAlreadyExistsInCcd_shouldNotCreateCaseWithAppealDetails() {
        given(ccdService.findCaseBy(eq("data.appeal.appellant.identity.nino"), eq(appealData.getAppellant().getNino()),
            any()))
            .willReturn(Arrays.asList(
                SscsCaseDetails.builder()
                    .data(SscsCaseData.builder()
                        .appeal(Appeal.builder()
                            .appellant(Appellant.builder()
                                .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                            .benefitType(BenefitType.builder().code(appealData.getBenefitType().getCode()).build())
                            .mrnDetails(MrnDetails.builder()
                                .mrnDate(appealData.getMrn().getDate().format(DateTimeFormatter.ISO_LOCAL_DATE))
                                .build()).build()).build()).build(),
                SscsCaseDetails.builder()
                    .data(SscsCaseData.builder()
                        .appeal(Appeal.builder()
                            .appellant(Appellant.builder()
                                .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                            .benefitType(BenefitType.builder().code("ESA").build())
                            .mrnDetails(MrnDetails.builder()
                                .mrnDate(appealData.getMrn().getDate().format(DateTimeFormatter.ISO_LOCAL_DATE))
                                .build()).build()).build()).build(),
                SscsCaseDetails.builder()
                    .data(SscsCaseData.builder()
                        .appeal(Appeal.builder()
                            .appellant(Appellant.builder()
                                .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build()).build())
                            .benefitType(BenefitType.builder().code(appealData.getBenefitType().getCode()).build())
                            .mrnDetails(
                                MrnDetails.builder().mrnDate(LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE))
                                    .build()).build()).build()).build()
            ));

        assertThatThrownBy(() -> submitAppealServiceV2.submitAppeal(appealData, userToken))
            .isInstanceOf(DuplicateCaseException.class);

        verify(ccdService, never()).createCase(any(SscsCaseData.class), any(String.class), any(String.class),
            any(String.class), any(IdamTokens.class));

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNinoMatchLogs("null", 3);
        serviceLogs.assertLogContains("Duplicate case null found for benefit type PIP. No need to continue with post create case processing.", Level.INFO);
        serviceLogs.assertLogDoesNotContain("About to attempt creating case", Level.INFO);
        assertNinoNotLogged();
    }

    @ParameterizedTest
    @MethodSource("generateDifferentRpcScenarios")
    void givenAppellantPostCode_shouldSetRegionAndRpcCorrectly(String expectedRpc,
        String appellantPostCode) throws JsonProcessingException {
        RegionalProcessingCenter rpc = getRpcObjectForGivenJsonRpc(expectedRpc);
        when(regionalProcessingCenterService.getByPostcode(
            eq(RegionalProcessingCenterService.getFirstHalfOfPostcode(appellantPostCode)), anyBoolean()))
            .thenReturn(getRpcObjectForGivenJsonRpc(expectedRpc));
        when(airLookupService.lookupAirVenueNameByPostCode(eq(appellantPostCode), any())).thenReturn(rpc.getCity());
        when(venueService.getEpimsIdForVenue(rpc.getCity())).thenReturn("1234");
        when(refDataService.getCourtVenueRefDataByEpimsId("1234")).thenReturn(
            CourtVenue.builder().courtStatus("Open").regionId("1").build());

        appealData.getAppellant().getContactDetails().setPostCode(appellantPostCode);

        SscsCaseData caseData = submitAppealServiceV2.convertAppealToSscsCaseData(appealData,
            SscsCaseData.builder().build());

        RegionalProcessingCenter actualRpc = caseData.getRegionalProcessingCenter();
        RegionalProcessingCenter expectedRpcObject = getRpcObjectForGivenJsonRpc(expectedRpc);
        assertThat(actualRpc)
            .usingRecursiveComparison()
            .ignoringFields("hearingRoute", "epimsId")
            .isEqualTo(expectedRpcObject);
        assertThat(actualRpc)
            .extracting("hearingRoute", "epimsId")
            .doesNotContainNull();
        assertThat(caseData.getRegion()).isEqualTo(expectedRpcObject.getName());

        baseLogs.assertLogContains(
            "Successfully updated case management location details for case null. Processing venue "
                + rpc.getCity()
                + ", epimsId "
                + "1234", Level.INFO);
        baseLogs.assertLogContains("Setting venue name to " + rpc.getCity() + " for new appeal", Level.INFO);
    }

    @ParameterizedTest
    @MethodSource("generateDifferentRpcScenariosIba")
    void givenAppellantPostCode_shouldSetRegionAndRpcCorrectlyIba(String expectedRpc,
        String appellantLocationCode) throws JsonProcessingException {
        RegionalProcessingCenter rpc = getRpcObjectForGivenJsonRpc(expectedRpc);
        when(regionalProcessingCenterService.getByPostcode(appellantLocationCode, true))
            .thenReturn(getRpcObjectForGivenJsonRpc(expectedRpc));
        when(airLookupService.lookupAirVenueNameByPostCode(eq(appellantLocationCode), any())).thenReturn(rpc.getCity());
        when(venueService.getEpimsIdForVenue(rpc.getCity())).thenReturn("1234");
        when(refDataService.getCourtVenueRefDataByEpimsId("1234")).thenReturn(
            CourtVenue.builder().courtStatus("Open").regionId("1").build());
        SyaBenefitType syaBenefitType = new SyaBenefitType("Infected Blood Compensation", "infectedBloodCompensation");
        appealData.setBenefitType(syaBenefitType);
        appealData.getAppellant().getContactDetails().setPortOfEntry(appellantLocationCode);
        appealData.getAppellant().getContactDetails().setInMainlandUk(Boolean.FALSE);
        SscsCaseData caseData = submitAppealServiceV2.convertAppealToSscsCaseData(appealData,
            SscsCaseData.builder().build());
        RegionalProcessingCenter actualRpc = caseData.getRegionalProcessingCenter();
        RegionalProcessingCenter expectedRpcObject = getRpcObjectForGivenJsonRpc(expectedRpc);
        assertThat(actualRpc)
            .usingRecursiveComparison()
            .ignoringFields("hearingRoute", "epimsId")
            .isEqualTo(expectedRpcObject);
        assertThat(actualRpc)
            .extracting("hearingRoute", "epimsId")
            .doesNotContainNull();
        assertThat(caseData.getRegion()).isEqualTo(expectedRpcObject.getName());

        baseLogs.assertLogContains(
            "Successfully updated case management location details for case null. Processing venue "
                + rpc.getCity()
                + ", epimsId "
                + "1234", Level.INFO);
        baseLogs.assertLogContains("Setting venue name to " + rpc.getCity() + " for new appeal", Level.INFO);
    }

    @Test
    void givenAppointeePostCode_shouldSetRegionAndRpcToAppointee() throws JsonProcessingException {
        when(regionalProcessingCenterService.getByPostcode(eq("B1"), anyBoolean())).thenReturn(
            getRpcObjectForGivenJsonRpc(BIRMINGHAM_RPC));
        when(airLookupService.lookupAirVenueNameByPostCode(eq("B1 1AA"), any())).thenReturn("Birmingham");

        when(venueService.getEpimsIdForVenue("Birmingham")).thenReturn("1234");
        when(refDataService.getCourtVenueRefDataByEpimsId("1234")).thenReturn(
            CourtVenue.builder().courtStatus("Open").regionId("1").build());

        SyaContactDetails appointeeContactDetails = new SyaContactDetails();
        appointeeContactDetails.setPostCode("B1 1AA");

        SscsCaseData caseData = submitAppealServiceV2.convertAppealToSscsCaseData(
            getSyaWrapperWithAppointee(appointeeContactDetails), SscsCaseData.builder().build());

        assertRpc(caseData, BIRMINGHAM_RPC);

        baseLogs.assertLogContains(
            "Successfully updated case management location details for case null. Processing venue "
                + "Birmingham"
                + ", epimsId "
                + "1234", Level.INFO);
        baseLogs.assertLogContains("Setting venue name to " + "Birmingham" + " for new appeal", Level.INFO);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void givenAppointeeWithNoPostCode_shouldSetRegionAndRpcToNull(final String postCode) {
        SyaContactDetails appointeeContactDetails = new SyaContactDetails();
        appointeeContactDetails.setPostCode(postCode);

        SscsCaseData caseData = submitAppealServiceV2.convertAppealToSscsCaseData(
            getSyaWrapperWithAppointee(appointeeContactDetails), SscsCaseData.builder().build());

        assertThat(caseData.getRegionalProcessingCenter()).isNull();

        baseLogs.assertLogContains("Setting venue name to null for new appeal", Level.INFO);
        baseLogs.assertLogDoesNotContain("Successfully updated case management location", Level.INFO);
    }

    @Test
    void givenAppointeeWithNoContactData_shouldSetRegionAndRpcToAppellant() throws JsonProcessingException {
        when(regionalProcessingCenterService.getByPostcode(eq("TN32"), anyBoolean())).thenReturn(
            getRpcObjectForGivenJsonRpc(BRADFORD_RPC));
        when(airLookupService.lookupAirVenueNameByPostCode(eq("TN32 6PL"), any())).thenReturn("Bradford");
        when(venueService.getEpimsIdForVenue("Bradford")).thenReturn("1234");
        when(refDataService.getCourtVenueRefDataByEpimsId("1234")).thenReturn(
            CourtVenue.builder().courtStatus("Open").regionId("1").build());

        SyaCaseWrapper caseWrapper = getSyaWrapperWithAppointee(null);
        caseWrapper.setIsAppointee(false);

        SscsCaseData caseData = submitAppealServiceV2.convertAppealToSscsCaseData(caseWrapper,
            SscsCaseData.builder().build());

        assertRpc(caseData, BRADFORD_RPC);

        baseLogs.assertLogContains(
            "Successfully updated case management location details for case null. Processing venue "
                + "Bradford"
                + ", epimsId "
                + "1234", Level.INFO);
        baseLogs.assertLogContains("Setting venue name to " + "Bradford" + " for new appeal", Level.INFO);
    }

    @Test
    void givenAPipCase_thenSetCreatedInGapsFromFieldToReadyToList() {
        SyaBenefitType syaBenefitType = new SyaBenefitType("PIP", "PIP");
        appealData.setBenefitType(syaBenefitType);

        SyaMrn mrn = new SyaMrn();
        mrn.setDwpIssuingOffice("2");
        appealData.setMrn(mrn);

        SscsCaseData caseData = submitAppealServiceV2.convertAppealToSscsCaseData(appealData,
            SscsCaseData.builder().build());
        assertThat(caseData.getCreatedInGapsFrom()).isEqualTo(READY_TO_LIST.getId());

        baseLogs.assertLogContains("Setting venue name to null for new appeal", Level.INFO);
    }

    @Test
    void givenAEsaCase_thenSetCreatedInGapsFromToReadyToList() {
        SyaBenefitType syaBenefitType = new SyaBenefitType("ESA", "ESA");
        appealData.setBenefitType(syaBenefitType);

        SyaMrn mrn = new SyaMrn();
        mrn.setDwpIssuingOffice("Chesterfield DRT");
        appealData.setMrn(mrn);

        SscsCaseData caseData = submitAppealServiceV2.convertAppealToSscsCaseData(appealData,
            SscsCaseData.builder().build());
        assertThat(caseData.getCreatedInGapsFrom()).isEqualTo(READY_TO_LIST.getId());

        baseLogs.assertLogContains("Setting venue name to null for new appeal", Level.INFO);
    }

    @Test
    void givenAUcCaseWithRecoveryFromEstatesOffice_thenSetOfficeCorrectly() {
        SyaBenefitType syaBenefitType = new SyaBenefitType("Universal Credit", "UC");
        appealData.setBenefitType(syaBenefitType);

        SyaMrn mrn = new SyaMrn();
        mrn.setDwpIssuingOffice("Recovery from Estates");
        appealData.setMrn(mrn);

        SscsCaseData caseData = submitAppealServiceV2.convertAppealToSscsCaseData(appealData,
            SscsCaseData.builder().build());
        assertThat(caseData.getCreatedInGapsFrom()).isEqualTo(READY_TO_LIST.getId());
        assertThat(caseData.getDwpRegionalCentre()).isEqualTo("RfE");
        assertThat(caseData.getAppeal().getMrnDetails().getDwpIssuingOffice()).isEqualTo("UC Recovery from Estates");

        baseLogs.assertLogContains("Setting venue name to null for new appeal", Level.INFO);
    }

    @Test
    void givenExceptionWhenCreatingOrUpdatingIbaCase_shouldThrowException() {
        SyaBenefitType syaBenefitType = new SyaBenefitType("Infected Blood Compensation", "infectedBloodCompensation");
        appealData.setBenefitType(syaBenefitType);
        given(ccdService.createCase(any(SscsCaseData.class), anyString(), anyString(), anyString(),
            any(IdamTokens.class)))
            .willThrow(RuntimeException.class);

        assertThatThrownBy(() -> submitAppealServiceV2.submitAppeal(appealData, userToken))
            .isInstanceOf(CcdException.class);

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        baseLogs.assertLogContains("Case is IBA with reference null", Level.INFO);
        assertAboutToCreateLog(VALID_APPEAL_CREATED, IBC);
        baseLogs.assertLogContains("Adding 0 associated cases for case id null", Level.INFO);
        serviceLogs.assertLogDoesNotContain("successfully created in CCD", Level.INFO);
    }

    @Test
    void givenAssociatedCase_thenAddAssociatedCaseLinkToCase() {
        SscsCaseDetails matchingCase = SscsCaseDetails.builder().id(12345678L).data(SscsCaseData.builder().build())
            .build();
        List<SscsCaseDetails> matchedByNinoCases = new ArrayList<>();
        matchedByNinoCases.add(matchingCase);

        SscsCaseData caseData = SscsCaseData.builder().ccdCaseId("00000000").build();
        submitAppealServiceV2.addAssociatedCases(
            caseData,
            matchedByNinoCases);

        assertThat(caseData.getAssociatedCase()).hasSize(1);
        assertThat(caseData.getLinkedCasesBoolean()).isEqualTo("Yes");
        assertThat(caseData.getAssociatedCase().getFirst().getValue().getCaseReference()).isEqualTo("12345678");

        baseLogs.assertLogContains("Adding 1 associated cases for case id 00000000", Level.INFO);
    }

    @Test
    void givenMultipleAssociatedCases_thenAddAllAssociatedCaseLinksToCase() {
        SscsCaseDetails matchingCase1 = SscsCaseDetails.builder().id(12345678L).data(SscsCaseData.builder().build())
            .build();
        SscsCaseDetails matchingCase2 = SscsCaseDetails.builder().id(56765676L).data(SscsCaseData.builder().build())
            .build();
        List<SscsCaseDetails> matchedByNinoCases = new ArrayList<>();
        matchedByNinoCases.add(matchingCase1);
        matchedByNinoCases.add(matchingCase2);

        SscsCaseData caseData = SscsCaseData.builder().ccdCaseId("00000000").build();
        submitAppealServiceV2.addAssociatedCases(
            caseData,
            matchedByNinoCases);

        assertThat(caseData.getAssociatedCase()).hasSize(2);
        assertThat(caseData.getLinkedCasesBoolean()).isEqualTo("Yes");
        assertThat(caseData.getAssociatedCase().get(0).getValue().getCaseReference()).isEqualTo("12345678");
        assertThat(caseData.getAssociatedCase().get(1).getValue().getCaseReference()).isEqualTo("56765676");

        baseLogs.assertLogContains("Adding 2 associated cases for case id 00000000", Level.INFO);
    }

    @Test
    void addNoAssociatedCases() {
        List<SscsCaseDetails> matchedByNinoCases = new ArrayList<>();

        SscsCaseData caseData = SscsCaseData.builder().ccdCaseId("00000000").build();
        submitAppealServiceV2.addAssociatedCases(
            caseData,
            matchedByNinoCases);

        assertThat(caseData.getAssociatedCase()).isNull();
        assertThat(caseData.getLinkedCasesBoolean()).isEqualTo("No");
        verify(ccdService, times(0)).updateCase(any(), any(), eq(ASSOCIATE_CASE.getCcdType()), eq("Associate case"),
            eq("Associated case added"), any());

        baseLogs.assertLogContains("Adding 0 associated cases for case id 00000000", Level.INFO);
    }

    @ParameterizedTest
    @CsvSource({
        "PIP, n1w1 wal, Birmingham, appellant, 1, 21",
        "ESA, n1w1 wal, Birmingham, appellant, 1, 21",
        "UC, n1w1 wal, Birmingham, appellant, 1, 21",
        "PIP, NN85 1ss, Northampton, appellant, 2, 30",
        "ESA, NN85 1ss, Northampton, appellant, 2, 30",
        "UC, NN85 1ss, Northampton, appellant, 2, 30",
        "PIP, n1w1 wal, Birmingham, appointee, 1, 21",
        "ESA, n1w1 wal, Birmingham, appointee, 1, 21",
        "UC, n1w1 wal, Birmingham, appointee, 1, 21",
        "PIP, NN85 1ss, Northampton, appointee, 2, 30",
        "ESA, NN85 1ss, Northampton, appointee, 2, 30",
        "UC, NN85 1ss, Northampton, appointee, 2, 30",
    })
    void shouldSetProcessingVenueBasedOnBenefitTypeAndPostCode(String benefitCode, String postcode,
        String expectedVenue, String appellantOrAppointee, String epimsId, String regionId) {
        String firstHalfOfPostcode = RegionalProcessingCenterService.getFirstHalfOfPostcode(postcode);
        when(regionalProcessingCenterService.getByPostcode(eq(firstHalfOfPostcode), anyBoolean())).thenReturn(
            RegionalProcessingCenter.builder()
                .name("rpcName")
                .postcode("rpcPostcode")
                .epimsId(epimsId)
                .build());

        when(venueService.getEpimsIdForVenue(expectedVenue)).thenReturn(epimsId);
        when(airLookupService.lookupAirVenueNameByPostCode(eq(postcode), any())).thenReturn(expectedVenue);
        when(refDataService.getCourtVenueRefDataByEpimsId(epimsId)).thenReturn(
            CourtVenue.builder().courtStatus("Open").regionId(regionId).build());

        boolean isAppellant = appellantOrAppointee.equals("appellant");
        SyaCaseWrapper caseWrapper = getSyaCaseWrapper(
            isAppellant ? "json/sya.json" : "sya/allDetailsWithAppointeeWithDifferentAddress.json");
        SyaBenefitType syaBenefitType = new SyaBenefitType(benefitCode, benefitCode);
        caseWrapper.setBenefitType(syaBenefitType);
        if (isAppellant) {
            caseWrapper.getAppellant().getContactDetails().setPostCode(postcode);
        } else {
            caseWrapper.getAppointee().getContactDetails().setPostCode(postcode);
        }

        SscsCaseData caseData = submitAppealServiceV2.convertAppealToSscsCaseData(caseWrapper,
            SscsCaseData.builder().build());

        assertThat(caseData.getProcessingVenue()).isEqualTo(expectedVenue);
        assertThat(caseData.getCaseManagementLocation()).isNotNull();
        assertThat(caseData.getCaseManagementLocation().getBaseLocation()).isEqualTo(epimsId);
        assertThat(caseData.getCaseManagementLocation().getRegion()).isEqualTo(regionId);

        baseLogs.assertLogContains(
            "Successfully updated case management location details for case null. Processing venue "
                + expectedVenue
                + ", epimsId "
                + epimsId, Level.INFO);
        baseLogs.assertLogContains("Setting venue name to " + expectedVenue + " for new appeal", Level.INFO);
    }

    @Test
    void givenNewCase_shouldReturnCreatedCaseId() {
        final Long result = submitAppealServiceV2.submitAppeal(appealData, userToken);

        assertThat(result).isEqualTo(123L);

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNoNinoMatchLogs("null");
        assertCaseCreatedLogs(VALID_APPEAL_CREATED, PIP, 0);
        assertNinoNotLogged();
    }

    @Test
    void givenDraftCase_shouldReturnUpdatedDraftCaseId() {
        final long draftCaseId = 999L;
        appealData.setCcdCaseId(String.valueOf(draftCaseId));
        given(updateCcdCaseService.updateCaseV2WithUnaryFunction(eq(draftCaseId),
            eq(DRAFT_TO_VALID_APPEAL_CREATED.getCcdType()), anyString(), anyString(), any(IdamTokens.class), any()))
            .willReturn(SscsCaseDetails.builder().id(draftCaseId).build());

        final Long result = submitAppealServiceV2.submitAppeal(appealData, userToken);

        assertThat(result).isEqualTo(draftCaseId);
        verify(ccdService, never()).createCase(any(SscsCaseData.class), anyString(), anyString(), anyString(),
            any(IdamTokens.class));

        assertSubmitAppealStartLogs("999");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNoNinoMatchLogs("999");
        assertDraftConvertedLogs(draftCaseId, DRAFT_TO_VALID_APPEAL_CREATED);
        assertNinoNotLogged();
    }

    @Test
    void givenUserToken_shouldAssociateCreatedCaseWithCitizen() {
        submitAppealServiceV2.submitAppeal(appealData, userToken);

        verify(idamService).getUserDetails(userToken);
        verify(citizenCcdService).associateCaseToCitizen(any(IdamTokens.class), eq(123L), any(IdamTokens.class));

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNoNinoMatchLogs("null");
        assertCaseCreatedLogs(VALID_APPEAL_CREATED, PIP, 0);
        assertNinoNotLogged();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void givenNoUserToken_shouldNotAssociateCaseWithCitizen(final String missingUserToken) {
        final Long result = submitAppealServiceV2.submitAppeal(appealData, missingUserToken);

        assertThat(result).isEqualTo(123L);
        verify(citizenCcdService, never()).associateCaseToCitizen(any(), anyLong(), any());

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNoNinoMatchLogs("null");
        assertCaseCreatedLogs(VALID_APPEAL_CREATED, PIP, 0);
        assertNinoNotLogged();
    }

    @Test
    void givenExactMatchingCaseExists_shouldThrowDuplicateCaseExceptionWithoutCreatingOrAssociating() {
        final String mrnDate = appealData.getMrn().getDate().format(DateTimeFormatter.ISO_LOCAL_DATE);
        given(ccdService.findCaseBy(eq("data.appeal.appellant.identity.nino"), eq(appealData.getAppellant().getNino()),
            any()))
            .willReturn(List.of(SscsCaseDetails.builder()
                .id(12345678L)
                .data(SscsCaseData.builder()
                    .appeal(Appeal.builder()
                        .appellant(Appellant.builder()
                            .identity(Identity.builder().nino(appealData.getAppellant().getNino()).build())
                            .build())
                        .benefitType(BenefitType.builder().code(appealData.getBenefitType().getCode()).build())
                        .mrnDetails(MrnDetails.builder().mrnDate(mrnDate).build())
                        .build())
                    .build())
                .build()));

        assertThatThrownBy(() -> submitAppealServiceV2.submitAppeal(appealData, userToken))
            .isInstanceOf(DuplicateCaseException.class)
            .hasMessage("An appeal has already been submitted, for that decision date " + mrnDate + " ");

        verify(ccdService, never()).createCase(any(SscsCaseData.class), anyString(), anyString(), anyString(),
            any(IdamTokens.class));
        verify(citizenCcdService, never()).associateCaseToCitizen(any(), anyLong(), any());

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNinoMatchLogs("null", 1);
        serviceLogs.assertLogContains("Duplicate case 12345678 found for benefit type PIP. No need to continue with post create case processing.", Level.INFO);
        serviceLogs.assertLogDoesNotContain("About to attempt creating case", Level.INFO);
        assertNinoNotLogged();
    }

    @Test
    void givenCreateCaseFails_shouldThrowCcdException() {
        final RuntimeException cause = new RuntimeException("CCD unavailable");
        given(ccdService.createCase(any(SscsCaseData.class), anyString(), anyString(), anyString(),
            any(IdamTokens.class)))
            .willThrow(cause);
        final String nino = appealData.getAppellant().getNino();

        assertThatThrownBy(() -> submitAppealServiceV2.submitAppeal(appealData, userToken))
            .isInstanceOf(CcdException.class)
            .hasCause(cause)
            .hasMessage("Error found in the creating case process for case with Id -  and Benefit type - PIP and exception: CCD unavailable")
            .message().doesNotContain(nino);

        verify(citizenCcdService, never()).associateCaseToCitizen(any(), anyLong(), any());

        assertSubmitAppealStartLogs("null");
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        assertNoNinoMatchLogs("null");
        assertAboutToCreateLog(VALID_APPEAL_CREATED, PIP);
        baseLogs.assertLogContains("Adding 0 associated cases for case id null", Level.INFO);
        serviceLogs.assertLogDoesNotContain("successfully created in CCD", Level.INFO);
        assertNinoNotLogged();
    }

    @Test
    void givenCreateCaseFailsForIbcCase_shouldThrowCcdExceptionWithIbcaReference() {
        final String ibcaReference = "E24D55";
        appealData.setBenefitType(new SyaBenefitType("Infected Blood Compensation", "infectedBloodCompensation"));
        appealData.getAppellant().setIbcaReference(ibcaReference);
        given(ccdService.createCase(any(SscsCaseData.class), anyString(), anyString(), anyString(),
            any(IdamTokens.class)))
            .willThrow(new RuntimeException("CCD unavailable"));

        assertThatThrownBy(() -> submitAppealServiceV2.submitAppeal(appealData, userToken))
            .isInstanceOf(CcdException.class)
            .hasMessage("Error found in the creating case process for case with Id -  and IBCA Reference - "
                + ibcaReference + " and Benefit type - infectedBloodCompensation and exception: CCD unavailable");

        verify(ccdService, never()).findCaseBy(anyString(), anyString(), any());

        assertSubmitAppealStartLogsForIbc(ibcaReference);
        baseLogs.assertLogContains("Valid appeal to be created", Level.INFO);
        baseLogs.assertLogContains("Case is IBA with reference " + ibcaReference, Level.INFO);
        assertAboutToCreateLog(VALID_APPEAL_CREATED, IBC);
        baseLogs.assertLogContains("Adding 0 associated cases for case id null", Level.INFO);
        serviceLogs.assertLogDoesNotContain("successfully created in CCD", Level.INFO);
    }

    private static UnaryOperator<SscsCaseData> anyCaseDataOperator() {
        return any();
    }

    private void assertSubmitAppealStartLogs(final String caseReference) {
        serviceLogs.assertLogContains("Converting sya appeal data to sscs case", Level.INFO);
        baseLogs.assertLogContains("Setting venue name to null for " + caseDescription(caseReference), Level.INFO);
    }

    private void assertSubmitAppealStartLogsForIbc(final String ibcaReference) {
        serviceLogs.assertLogContains("Converting sya appeal data to sscs case", Level.INFO);
        baseLogs.assertLogContains("Setting venue name to null for " + ibcaReference, Level.INFO);
    }

    private void assertNoNinoMatchLogs(final String caseReference) {
        baseLogs.assertLogContains("No matching cases for Nino for " + caseDescription(caseReference), Level.INFO);
        assertSystemUserIdNotLogged();
    }

    private void assertNinoMatchLogs(final String caseReference, final int matches) {
        baseLogs.assertLogContains("Found " + matches + " matching cases for Nino before filtering non exact matches for "
            + caseDescription(caseReference), Level.INFO);
        assertSystemUserIdNotLogged();
    }

    private void assertSystemUserIdNotLogged() {
        baseLogs.assertLogDoesNotContain(SYSTEM_USER_ID, Level.INFO);
        serviceLogs.assertLogDoesNotContain(SYSTEM_USER_ID, Level.INFO);
    }

    private static String caseDescription(final String caseReference) {
        return "null".equals(caseReference) ? "new appeal" : "case id " + caseReference;
    }

    private void assertAboutToCreateLog(final EventType eventType, final String benefitCode) {
        serviceLogs.assertLogContains(
            "About to attempt creating case or updating draft case in CCD with event " + eventType
                + " for benefit type " + benefitCode + " and event " + eventType
                + " and isScottish null and languagePreference english", Level.INFO);
    }

    private void assertCaseCreatedLogs(final EventType eventType, final String benefitCode, final int associatedCases) {
        assertAboutToCreateLog(eventType, benefitCode);
        baseLogs.assertLogContains("Adding " + associatedCases + " associated cases for case id null", Level.INFO);
        serviceLogs.assertLogContains("Case 123 successfully created in CCD for benefit type " + benefitCode
            + " with event " + eventType, Level.INFO);
    }

    private void assertDraftConvertedLogs(final long updatedCaseId, final EventType eventType) {
        assertAboutToCreateLog(eventType, PIP);
        serviceLogs.assertLogContains("Case " + updatedCaseId
                + " successfully converted from Draft to SSCS case in CCD for benefit type PIP with event " + eventType,
            Level.INFO);
    }

    private void assertNinoNotLogged() {
        serviceLogs.assertLogDoesNotContain(NINO, Level.INFO);
        baseLogs.assertLogDoesNotContain(NINO, Level.INFO);
    }
}
