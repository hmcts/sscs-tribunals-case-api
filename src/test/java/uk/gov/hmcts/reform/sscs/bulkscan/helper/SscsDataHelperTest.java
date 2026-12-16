package uk.gov.hmcts.reform.sscs.bulkscan.helper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import uk.gov.hmcts.reform.sscs.bulkscan.domain.CaseEvent;
import uk.gov.hmcts.reform.sscs.ccd.domain.Appeal;
import uk.gov.hmcts.reform.sscs.ccd.domain.Appellant;
import uk.gov.hmcts.reform.sscs.ccd.domain.BenefitType;
import uk.gov.hmcts.reform.sscs.ccd.domain.CcdValue;
import uk.gov.hmcts.reform.sscs.ccd.domain.DynamicList;
import uk.gov.hmcts.reform.sscs.ccd.domain.DynamicListItem;
import uk.gov.hmcts.reform.sscs.ccd.domain.FormType;
import uk.gov.hmcts.reform.sscs.ccd.domain.MrnDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.Name;
import uk.gov.hmcts.reform.sscs.ccd.domain.OtherParty;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsDocument;
import uk.gov.hmcts.reform.sscs.ccd.domain.YesNoUndetermined;
import uk.gov.hmcts.reform.sscs.domain.CaseResponse;
import uk.gov.hmcts.reform.sscs.model.dwp.Mapping;
import uk.gov.hmcts.reform.sscs.model.dwp.OfficeMapping;
import uk.gov.hmcts.reform.sscs.service.AirLookupService;
import uk.gov.hmcts.reform.sscs.service.DwpAddressLookupService;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SscsDataHelperTest {

    private static final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Mock
    private DwpAddressLookupService dwpAddressLookupService;

    @Mock
    private AirLookupService airLookupService;

    private SscsDataHelper sscsDataHelper;

    @BeforeEach
    void setUp() {
        sscsDataHelper = new SscsDataHelper(
            new CaseEvent(
                "appealCreated",
                "validAppealCreated",
                "incompleteApplicationReceived",
                "nonCompliant"),
            airLookupService,
            dwpAddressLookupService,
            true);
    }

    @Test
    void givenACaseResponseWithWarnings_thenReturnIncompleteCaseEvent() {
        LocalDate localDate = LocalDate.now();

        Appeal appeal = Appeal.builder().mrnDetails(MrnDetails.builder().mrnDate(localDate.format(formatter)).build()).build();
        Map<String, Object> transformedCase = new HashMap<>();
        transformedCase.put("appeal", appeal);

        List<String> warnings = new ArrayList<>();
        warnings.add("Warnings");
        assertThat(sscsDataHelper.findEventToCreateCase(CaseResponse.builder()
            .transformedCase(transformedCase)
            .warnings(warnings)
            .build())).isEqualTo("incompleteApplicationReceived");
    }

    @Test
    void givenACaseResponseWithMrnDateGreaterThan13Months_thenReturnIncompleteCaseEvent() {
        LocalDate localDate = LocalDate.now().minusMonths(14);

        Appeal appeal = Appeal.builder().mrnDetails(MrnDetails.builder().mrnDate(localDate.format(formatter)).build()).build();
        Map<String, Object> transformedCase = new HashMap<>();
        transformedCase.put("appeal", appeal);

        assertThat(sscsDataHelper.findEventToCreateCase(CaseResponse.builder().transformedCase(transformedCase).build())).isEqualTo("nonCompliant");
    }

    @Test
    void givenACaseResponseWithNoWarningsAndRecentMrnDate_thenReturnCaseCreatedEvent() {
        LocalDate localDate = LocalDate.now();

        Appeal appeal = Appeal.builder().mrnDetails(MrnDetails.builder().mrnDate(localDate.format(formatter)).build()).build();
        Map<String, Object> transformedCase = new HashMap<>();
        transformedCase.put("appeal", appeal);

        assertThat(sscsDataHelper.findEventToCreateCase(CaseResponse.builder().transformedCase(transformedCase).build())).isEqualTo("validAppealCreated");
    }

    @Test
    void givenEvidenceExists_thenReturnYes() {
        List<SscsDocument> evidence = new ArrayList<>();
        evidence.add(SscsDocument.builder().build());

        assertThat(sscsDataHelper.hasEvidence(evidence)).isEqualTo("Yes");
    }

    @Test
    void givenEvidenceDoesNotExist_thenReturnNo() {
        List<SscsDocument> evidence = new ArrayList<>();

        assertThat(sscsDataHelper.hasEvidence(evidence)).isEqualTo("No");
    }

    @Test
    void givenAppellantExists_andBenefitTypeCodeIsValid_thenReturnProcessingVenue() {
        BenefitType testBenefitType = BenefitType.builder().code("PIP").build();
        when(airLookupService.lookupAirVenueNameByPostCode("CR2 8YY", testBenefitType)).thenReturn("Cardiff");

        String result = sscsDataHelper.findProcessingVenue("CR2 8YY", testBenefitType);

        assertThat(result).isEqualTo("Cardiff");
    }

    @Test
    void givenASscs2CaseResponseWithChildMaintenance_thenReturnSscsDataMapSet() {
        Map<String, Object> transformedCase = new HashMap<>();
        sscsDataHelper.addSscsDataToMap(transformedCase, null, null, null, FormType.SSCS2, "Test1234", null);
        assertThat(transformedCase).containsEntry("childMaintenanceNumber", "Test1234");
    }

    @Test
    void givenASscs1CaseResponseWithChildMaintenance_thenReturnSscsDataMapIgnoresValue() {
        Map<String, Object> transformedCase = new HashMap<>();
        sscsDataHelper.addSscsDataToMap(transformedCase, null, null, null, FormType.SSCS1U, "Test1234", null);
        assertThat(transformedCase.get("childMaintenanceNumber")).isNull();
    }

    @Test
    void givenCaseResponseWithNoMrnDetails_thenReturnDefaultDwpHandingOffice() {
        Map<String, Object> transformedCase = new HashMap<>();
        String expectedPipDwpHandingOffice = "Bellevale";
        Appeal appeal = Appeal.builder().benefitType(BenefitType.builder().code("PIP").build()).build();
        Optional<OfficeMapping> officeMapping = Optional.of(OfficeMapping.builder().isDefault(true).mapping(Mapping.builder().ccd("DWP PIP (3)").build()).build());
        when(dwpAddressLookupService.getDefaultDwpMappingByBenefitType(appeal.getBenefitType().getCode())).thenReturn(officeMapping);
        when(dwpAddressLookupService.getDwpRegionalCenterByBenefitTypeAndOffice(appeal.getBenefitType().getCode(), officeMapping.get().getMapping().getCcd())).thenReturn(expectedPipDwpHandingOffice);

        sscsDataHelper.addSscsDataToMap(transformedCase, appeal, null, null, FormType.SSCS1U, "", null);

        assertThat(transformedCase).containsEntry("dwpRegionalCentre", expectedPipDwpHandingOffice);
        verify(dwpAddressLookupService, times(1)).getDefaultDwpMappingByBenefitType(appeal.getBenefitType().getCode());
        verify(dwpAddressLookupService, times(1)).getDwpRegionalCenterByBenefitTypeAndOffice(appeal.getBenefitType().getCode(), officeMapping.get().getMapping().getCcd());
    }

    @Test
    void givenCaseResponseWithMrnDetailsAndWithoutOffice_thenReturnDefaultDwpHandingOffice() {
        Map<String, Object> transformedCase = new HashMap<>();
        String expectedPipDwpHandingOffice = "Bellevale";
        Appeal appeal = Appeal.builder().benefitType(BenefitType.builder().code("PIP").build()).mrnDetails(MrnDetails.builder().dwpIssuingOffice(null).build()).build();
        Optional<OfficeMapping> officeMapping = Optional.of(OfficeMapping.builder().isDefault(true).mapping(Mapping.builder().ccd("DWP PIP (3)").build()).build());
        when(dwpAddressLookupService.getDefaultDwpMappingByBenefitType(appeal.getBenefitType().getCode())).thenReturn(officeMapping);
        when(dwpAddressLookupService.getDwpRegionalCenterByBenefitTypeAndOffice(appeal.getBenefitType().getCode(), officeMapping.get().getMapping().getCcd())).thenReturn(expectedPipDwpHandingOffice);

        sscsDataHelper.addSscsDataToMap(transformedCase, appeal, null, null, FormType.SSCS1U, "", null);

        assertThat(transformedCase).containsEntry("dwpRegionalCentre", expectedPipDwpHandingOffice);
        verify(dwpAddressLookupService, times(1)).getDefaultDwpMappingByBenefitType(appeal.getBenefitType().getCode());
        verify(dwpAddressLookupService, times(1)).getDwpRegionalCenterByBenefitTypeAndOffice(appeal.getBenefitType().getCode(), officeMapping.get().getMapping().getCcd());
    }

    @Test
    void givenCaseResponseWithMrnDetailsAndWithOffice_thenReturnDwpHandingOffice() {
        Map<String, Object> transformedCase = new HashMap<>();
        String expectedPipDwpHandingOffice = "Newcastle";
        Appeal appeal = Appeal.builder().benefitType(BenefitType.builder().code("PIP").build()).mrnDetails(MrnDetails.builder().dwpIssuingOffice("DWP PIP (1)").build()).build();
        when(dwpAddressLookupService.getDwpRegionalCenterByBenefitTypeAndOffice(appeal.getBenefitType().getCode(), appeal.getMrnDetails().getDwpIssuingOffice())).thenReturn(expectedPipDwpHandingOffice);

        sscsDataHelper.addSscsDataToMap(transformedCase, appeal, null, null, FormType.SSCS1U, "", null);

        assertThat(transformedCase).containsEntry("dwpRegionalCentre", expectedPipDwpHandingOffice);
        verify(dwpAddressLookupService, times(1)).getDwpRegionalCenterByBenefitTypeAndOffice(appeal.getBenefitType().getCode(), appeal.getMrnDetails().getDwpIssuingOffice());
    }

    @Test
    void givenAppellantRequestsConfidentialityOnSscs2_thenIsConfidentialCase() {
        Map<String, Object> transformedCase = new HashMap<>();
        Appeal appeal = Appeal.builder().benefitType(BenefitType.builder().code("childSupport").build()).appellant(Appellant.builder().confidentialityRequirement(
            YesNoUndetermined.YES).build()).build();

        sscsDataHelper.addSscsDataToMap(transformedCase, appeal, null, null, FormType.SSCS2, "", null);

        assertThat(transformedCase).containsEntry("isConfidentialCase", "Yes");
    }

    @Test
    void givenAppellantRequestsConfidentialityOnSscs5_thenIsConfidentialCase() {
        Map<String, Object> transformedCase = new HashMap<>();
        Appeal appeal = Appeal.builder().benefitType(BenefitType.builder().code("taxCredit").build()).appellant(Appellant.builder().confidentialityRequirement(YesNoUndetermined.YES).build()).build();

        sscsDataHelper.addSscsDataToMap(transformedCase, appeal, null, null, FormType.SSCS5, "", null);

        assertThat(transformedCase).containsEntry("isConfidentialCase", "Yes");
    }

    @Test
    void givenAppellantDoesNotRequestConfidentialityOnSscs2_thenIsConfidentialCase() {
        Map<String, Object> transformedCase = new HashMap<>();
        Appeal appeal = Appeal.builder().benefitType(BenefitType.builder().code("childSupport").build()).appellant(Appellant.builder().confidentialityRequirement(YesNoUndetermined.NO).build()).build();

        sscsDataHelper.addSscsDataToMap(transformedCase, appeal, null, null, FormType.SSCS2, "", null);

        assertThat(transformedCase.get("isConfidentialCase")).isNull();
    }

    @Test
    void givenAppellantRequestsConfidentialityOnSscs1_thenIsNotConfidentialCase() {
        Map<String, Object> transformedCase = new HashMap<>();
        Appeal appeal = Appeal.builder().benefitType(BenefitType.builder().code("childSupport").build()).appellant(Appellant.builder().confidentialityRequirement(YesNoUndetermined.YES).build()).build();

        sscsDataHelper.addSscsDataToMap(transformedCase, appeal, null, null, FormType.SSCS1PEU, "", null);

        assertThat(transformedCase.get("isConfidentialCase")).isNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenOtherPartiesAndChildMaintenanceOnSscs2_thenSetOtherPartiesAndChildMaintenanceOnCase() {
        Map<String, Object> transformedCase = new HashMap<>();
        Appeal appeal = Appeal.builder().benefitType(BenefitType.builder().code("benefit").build()).appellant(Appellant.builder().confidentialityRequirement(YesNoUndetermined.YES).build()).build();

        List<CcdValue<OtherParty>> otherParties =
            List.of(CcdValue.<OtherParty>builder().value(OtherParty.builder().id("other_party_1").build()).build());

        sscsDataHelper.addSscsDataToMap(transformedCase, appeal, null, null, FormType.SSCS2, "123456", otherParties);

        OtherParty otherParty = ((List<CcdValue<OtherParty>>) transformedCase.get("otherParties")).getFirst().getValue();
        assertThat(otherParty.getId()).isEqualTo("other_party_1");
        assertThat(transformedCase).containsEntry("childMaintenanceNumber", "123456");
    }

    @Test
    void givenAppellantExistsAndCaseAccessManagementFeatureIsTrue_thenCaseAccessManagementFieldsAreSet() {
        Map<String, Object> transformedCase = new HashMap<>();
        Appeal appeal = Appeal.builder()
            .appellant(Appellant.builder().name(Name.builder().firstName("Harry").lastName("Potter").build()).build())
            .benefitType(BenefitType.builder().code("PIP").description("Personal Independence Payment").build())
            .build();

        sscsDataHelper.addSscsDataToMap(transformedCase, appeal, null, null, FormType.SSCS1PEU, "", null);

        assertThat(transformedCase).containsEntry("caseNameHmctsInternal", "Harry Potter")
            .containsEntry("caseNameHmctsRestricted", "Harry Potter").containsEntry("caseNamePublic", "Harry Potter")
            .containsEntry("CaseAccessCategory", "personalIndependencePayment");
        DynamicListItem caseManagementCategory = new DynamicListItem("PIP", "Personal Independence Payment");
        assertThat(transformedCase).containsEntry("caseManagementCategory",
            new DynamicList(caseManagementCategory, List.of(caseManagementCategory))).containsEntry("ogdType", "DWP");
    }

    @Test
    void givenAppellantExistsBenefitTypeBlankSscs1_thenUnknownValueSet() {
        Map<String, Object> transformedCase = new HashMap<>();
        Appeal appeal = Appeal.builder()
            .appellant(Appellant.builder().name(Name.builder().firstName("Harry").lastName("Potter").build()).build())
            .benefitType(BenefitType.builder().code("").description("").build())
            .build();

        sscsDataHelper.addSscsDataToMap(transformedCase, appeal, null, null, FormType.SSCS1PEU, "", null);

        assertThat(transformedCase).containsEntry("caseNameHmctsInternal", "Harry Potter")
            .containsEntry("caseNameHmctsRestricted", "Harry Potter").containsEntry("caseNamePublic", "Harry Potter");

        DynamicListItem caseManagementCategory = new DynamicListItem("sscs12Unknown", "SSCS1/2 Unknown");
        List<DynamicListItem> listItems = List.of(caseManagementCategory);
        assertThat(transformedCase).containsEntry("caseManagementCategory",
            new DynamicList(caseManagementCategory, listItems)).containsEntry("ogdType", "DWP");
    }

    @Test
    void givenAppellantExistsBenefitTypeBlankSscs2_thenUnknownValueSet() {
        Map<String, Object> transformedCase = new HashMap<>();
        Appeal appeal = Appeal.builder()
            .appellant(Appellant.builder().name(Name.builder().firstName("Harry").lastName("Potter").build()).build())
            .benefitType(BenefitType.builder().code("").description("").build())
            .build();

        sscsDataHelper.addSscsDataToMap(transformedCase, appeal, null, null, FormType.SSCS2, "", null);

        assertThat(transformedCase).containsEntry("caseNameHmctsInternal", "Harry Potter")
            .containsEntry("caseNameHmctsRestricted", "Harry Potter").containsEntry("caseNamePublic", "Harry Potter");

        DynamicListItem caseManagementCategory = new DynamicListItem("sscs12Unknown", "SSCS1/2 Unknown");
        List<DynamicListItem> listItems = List.of(caseManagementCategory);
        assertThat(transformedCase).containsEntry("caseManagementCategory",
            new DynamicList(caseManagementCategory, listItems)).containsEntry("ogdType", "DWP");
    }

    @Test
    void givenAppellantExistsBenefitTypeBlankSscs5_thenUnknownValueSet() {
        Map<String, Object> transformedCase = new HashMap<>();
        Appeal appeal = Appeal.builder()
            .appellant(Appellant.builder().name(Name.builder().firstName("Harry").lastName("Potter").build()).build())
            .benefitType(BenefitType.builder().code("").description("").build())
            .build();

        sscsDataHelper.addSscsDataToMap(transformedCase, appeal, null, null, FormType.SSCS5, "", null);

        assertThat(transformedCase).containsEntry("caseNameHmctsInternal", "Harry Potter")
            .containsEntry("caseNameHmctsRestricted", "Harry Potter").containsEntry("caseNamePublic", "Harry Potter");

        DynamicListItem caseManagementCategory = new DynamicListItem("sscs5Unknown", "SSCS5 Unknown");
        List<DynamicListItem> listItems = List.of(caseManagementCategory);
        assertThat(transformedCase).containsEntry("caseManagementCategory",
            new DynamicList(caseManagementCategory, listItems)).containsEntry("ogdType", "HMRC");
    }
}
