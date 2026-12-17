package uk.gov.hmcts.reform.sscs.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.ccd.domain.Benefit.INFECTED_BLOOD_COMPENSATION;

import ch.qos.logback.classic.Level;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.sscs.ccd.domain.Appeal;
import uk.gov.hmcts.reform.sscs.ccd.domain.Appellant;
import uk.gov.hmcts.reform.sscs.ccd.domain.BenefitType;
import uk.gov.hmcts.reform.sscs.ccd.domain.Identity;
import uk.gov.hmcts.reform.sscs.ccd.domain.MrnDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseDetails;
import uk.gov.hmcts.reform.sscs.ccd.service.CcdService;
import uk.gov.hmcts.reform.sscs.domain.wrapper.SyaAppellant;
import uk.gov.hmcts.reform.sscs.domain.wrapper.SyaBenefitType;
import uk.gov.hmcts.reform.sscs.domain.wrapper.SyaCaseWrapper;
import uk.gov.hmcts.reform.sscs.domain.wrapper.SyaContactDetails;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;
import uk.gov.hmcts.reform.sscs.model.SaveCaseResult;
import uk.gov.hmcts.reform.sscs.util.LogCaptureExtension;

@ExtendWith(MockitoExtension.class)
class SubmitAppealServiceBaseTest {

    private static final String NINO = "AB123456C";
    private static final String IBCA_REFERENCE = "E24D55";
    private static final String USER_ID = "user";
    private static final IdamTokens IDAM_TOKENS = IdamTokens.builder().userId(USER_ID).build();
    private static final String CCD_CASE_ID = "1234567890123456";
    private static final String PROCESSING_VENUE = "Middlesbrough";

    @RegisterExtension
    private final LogCaptureExtension logCapture = new LogCaptureExtension(SubmitAppealServiceBase.class);

    @Mock
    private CcdService ccdService;

    @Mock
    private RegionalProcessingCenterService regionalProcessingCenterService;

    @Mock
    private AirLookupService airLookupService;

    private SubmitAppealServiceBase service;

    @BeforeEach
    void setUp() {
        service = createService();
    }

    @Test
    void findEventTypeShouldLogValidAppealWhenMrnDateIsRecent() {
        final SscsCaseData caseData = buildCaseData(MrnDetails.builder().mrnDate(LocalDate.now().toString()).build());

        service.findEventType(caseData, false);

        logCapture.assertLogContainsExactly("Valid appeal to be created", Level.INFO);
    }

    @Test
    void findEventTypeShouldLogNonCompliantWhenMrnDateIsOlderThan13Months() {
        final SscsCaseData caseData = buildCaseData(
            MrnDetails.builder().mrnDate(LocalDate.now().minusYears(5).toString()).build());

        service.findEventType(caseData, false);

        logCapture.assertLogContainsExactly("Moving case to non-compliant as MRN Date is older than 13 months", Level.INFO);
    }

    @Test
    void findEventTypeShouldLogIncompleteWhenMrnDetailsMissing() {
        final SscsCaseData caseData = buildCaseData(null);

        service.findEventType(caseData, false);

        logCapture.assertLogContainsExactly(
                "Moving case to incomplete due to MRN Details not present and MRN Date not present", Level.INFO);
    }

    @Test
    void findEventTypeShouldLogIncompleteWhenMrnDateMissing() {
        final SscsCaseData caseData = buildCaseData(MrnDetails.builder().build());

        service.findEventType(caseData, false);

        logCapture.assertLogContainsExactly(
                "Moving case to incomplete due to MRN Details  present and MRN Date not present", Level.INFO);
    }

    @Test
    void findEventTypeShouldLogIbcaReferenceForIncompleteIbcCase() {
        final SscsCaseData caseData = buildIbcCaseData();

        service.findEventType(caseData, false);

        logCapture.assertLogContainsExactly("Moving case for Ibca Reference " + IBCA_REFERENCE
            + " to incomplete due to MRN Details not present and MRN Date not present", Level.INFO);
    }

    @Test
    void getMatchedNinoCasesAndCaseDetailsShouldLogWhenNoCasesMatch() {
        when(ccdService.findCaseBy(any(), any(), any())).thenReturn(List.of());

        service.getMatchedNinoCasesAndCaseDetails(buildCaseData(null), IDAM_TOKENS, NINO, null);

        logCapture.assertLogContainsExactly("No matching cases for Nino for new appeal", Level.INFO);
    }

    @Test
    void getMatchedNinoCasesAndCaseDetailsShouldLogCaseIdWhenDraftCase() {
        when(ccdService.findCaseBy(any(), any(), any())).thenReturn(List.of());
        final SscsCaseData caseData = buildCaseData(null);
        caseData.setCcdCaseId(CCD_CASE_ID);

        service.getMatchedNinoCasesAndCaseDetails(caseData, IDAM_TOKENS, NINO, null);

        logCapture.assertLogContainsExactly("No matching cases for Nino for case id " + CCD_CASE_ID, Level.INFO);
    }

    @Test
    void getMatchedNinoCasesAndCaseDetailsShouldLogNumberOfMatches() {
        final SscsCaseData matchedCaseData = buildCaseData(MrnDetails.builder().build());
        when(ccdService.findCaseBy(any(), any(), any())).thenReturn(
            List.of(SscsCaseDetails.builder().id(1L).data(matchedCaseData).build(),
                SscsCaseDetails.builder().id(2L).data(matchedCaseData).build()));

        service.getMatchedNinoCasesAndCaseDetails(buildCaseData(null), IDAM_TOKENS, NINO, null);

        logCapture.assertLogContainsExactly(
            "Found 2 matching cases for Nino before filtering non exact matches for new appeal", Level.INFO);
    }

    @Test
    void logErrorShouldLogIdamUserWhenNinoPresent() {
        service.logError(buildSyaAppeal(NINO, "PIP"), IDAM_TOKENS);

        logCapture.assertLogContainsExactly(
                "The case data has been altered outside of this transaction for case with idam id " + USER_ID,
                Level.ERROR);
    }

    @Test
    void convertAppealToSscsCaseDataShouldLogCaseIdAndVenue() {
        when(airLookupService.lookupAirVenueNameByPostCode(any(), any())).thenReturn(PROCESSING_VENUE);

        service.convertAppealToSscsCaseData(buildSyaAppeal(NINO, "PIP"), rpc -> buildCaseData(null));

        logCapture.assertLogContainsExactly("Setting venue name to " + PROCESSING_VENUE + " for case id " + CCD_CASE_ID,
            Level.INFO);
    }

    @Test
    void convertAppealToSscsCaseDataShouldLogNewAppealWhenNoCaseId() {
        when(airLookupService.lookupAirVenueNameByPostCode(any(), any())).thenReturn(PROCESSING_VENUE);
        final SyaCaseWrapper appeal = buildSyaAppeal(NINO, "PIP");
        appeal.setCcdCaseId(null);

        service.convertAppealToSscsCaseData(appeal, rpc -> buildCaseData(null));

        logCapture.assertLogContainsExactly("Setting venue name to " + PROCESSING_VENUE + " for new appeal", Level.INFO);
    }

    @Test
    void convertAppealToSscsCaseDataShouldLogIbcaReferenceAndVenueForIbcCase() {
        when(airLookupService.lookupAirVenueNameByPostCode(any(), any())).thenReturn(PROCESSING_VENUE);

        service.convertAppealToSscsCaseData(buildSyaAppeal(NINO, INFECTED_BLOOD_COMPENSATION.getShortName()),
            rpc -> buildIbcCaseData());

        logCapture.assertLogContainsExactly("Setting venue name to " + PROCESSING_VENUE + " for " + IBCA_REFERENCE,
            Level.INFO);
    }

    private static SscsCaseData buildCaseData(final MrnDetails mrnDetails) {
        return SscsCaseData.builder()
            .appeal(Appeal.builder()
                .appellant(Appellant.builder().identity(Identity.builder().nino(NINO).build()).build())
                .benefitType(BenefitType.builder().code("PIP").build())
                .mrnDetails(mrnDetails)
                .build())
            .build();
    }

    private static SscsCaseData buildIbcCaseData() {
        final SscsCaseData caseData = buildCaseData(null);
        caseData.setBenefitCode(INFECTED_BLOOD_COMPENSATION.getBenefitCode());
        caseData.getAppeal().getAppellant().setIdentity(Identity.builder().ibcaReference(IBCA_REFERENCE).build());
        return caseData;
    }

    private static SyaCaseWrapper buildSyaAppeal(final String nino, final String benefitCode) {
        final SyaContactDetails contactDetails = new SyaContactDetails();
        contactDetails.setPostCode("TS1 1AA");
        final SyaAppellant appellant = new SyaAppellant();
        appellant.setNino(nino);
        appellant.setContactDetails(contactDetails);
        final SyaCaseWrapper appeal = new SyaCaseWrapper();
        appeal.setAppellant(appellant);
        appeal.setBenefitType(new SyaBenefitType("benefit", benefitCode));
        appeal.setCcdCaseId(CCD_CASE_ID);
        return appeal;
    }

    private @NonNull SubmitAppealServiceBase createService() {
        return new SubmitAppealServiceBase(ccdService, null, null, null, regionalProcessingCenterService,
            airLookupService, null, null, false) {
            @Override
            public Long submitAppeal(final SyaCaseWrapper appeal, final String userToken) {
                return null;
            }

            @Override
            public Optional<SaveCaseResult> submitDraftAppeal(final String oauth2Token, final SyaCaseWrapper appeal,
                final Boolean forceCreate) {
                return Optional.empty();
            }

            @Override
            public Optional<SaveCaseResult> updateDraftAppeal(final String oauth2Token,
                final SyaCaseWrapper syaCaseWrapper) {
                return Optional.empty();
            }

            @Override
            public Optional<SaveCaseResult> archiveDraftAppeal(final String oauth2Token,
                final SyaCaseWrapper syaCaseWrapper, final Long ccdCaseId) {
                return Optional.empty();
            }
        };
    }
}
