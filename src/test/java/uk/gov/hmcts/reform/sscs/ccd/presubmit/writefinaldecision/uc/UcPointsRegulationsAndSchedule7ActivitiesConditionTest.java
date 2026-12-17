package uk.gov.hmcts.reform.sscs.ccd.presubmit.writefinaldecision.uc;

import static org.apache.commons.lang3.BooleanUtils.isTrue;
import static org.assertj.core.api.Assertions.assertThat;
import static uk.gov.hmcts.reform.sscs.ccd.domain.YesNo.NO;
import static uk.gov.hmcts.reform.sscs.ccd.domain.YesNo.YES;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.writefinaldecision.uc.UcPointsRegulationsAndSchedule7ActivitiesCondition.HIGH_POINTS_SCHEDULE_9_PARAGRAPH_4_UNSPECIFIED;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.writefinaldecision.uc.UcPointsRegulationsAndSchedule7ActivitiesCondition.LOW_POINTS_SCHEDULE6_AND_REG_29_SKIPPED_SCHEDULE_9_PARAGRAPH_4_UNSPECIFIED_SUPPORT_GROUP_ONLY;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.writefinaldecision.uc.UcPointsRegulationsAndSchedule7ActivitiesCondition.SEVERE_CONDITIONS_WITH_SV_ISSUE_CODE;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import uk.gov.hmcts.reform.sscs.ccd.domain.ExtendedSscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsFinalDecisionCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsUcCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.YesNo;
import uk.gov.hmcts.reform.sscs.ccd.presubmit.writefinaldecision.uc.scenarios.UcScenario;
import uk.gov.hmcts.reform.sscs.service.DecisionNoticeQuestionService;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UcPointsRegulationsAndSchedule7ActivitiesConditionTest {

    @Mock
    private DecisionNoticeQuestionService questionService;

    private SscsCaseData caseData;

    @BeforeEach
    void setUp() {
        caseData = SscsCaseData.builder()
                .finalDecisionCaseData(SscsFinalDecisionCaseData.builder()
                        .writeFinalDecisionGenerateNotice(YES)
                        .writeFinalDecisionAllowedOrRefused("allowed")
                        .build())
                .supportGroupOnlyAppeal("no")
                .extendedSscsCaseData(ExtendedSscsCaseData.builder()
                        .writeFinalDecisionSevereCriteriaApply(YES).build())
                .dwpReassessTheAward(null)
                .wcaAppeal(YES)
                .sscsUcCaseData(
                        SscsUcCaseData.builder().ucWriteFinalDecisionSchedule7ActivitiesApply("Yes")
                                .ucWriteFinalDecisionMobilisingUnaidedQuestion("someAnswer")
                                .ucWriteFinalDecisionSchedule7ActivitiesQuestion(List.of("someActivity"))
                                .build()).build();
    }

    private static Stream<Arguments> wcaAppealAndScheduleAndRegulationQuestionCombinations() {
        return Stream.of(
            Arguments.of(false, null, null, null, false),
            Arguments.of(false, null, null, false, false),
            Arguments.of(false, null, null, true, false),
            Arguments.of(false, null, false, null, false),
            Arguments.of(false, null, false, false, false),
            Arguments.of(false, null, false, true, false),
            Arguments.of(false, null, true, null, false),
            Arguments.of(false, null, true, false, false),
            Arguments.of(false, null, true, true, false),
            Arguments.of(false, false, null, null, false),
            Arguments.of(false, false, null, false, false),
            Arguments.of(false, false, null, true, false),
            Arguments.of(false, false, false, null, false),
            Arguments.of(false, false, false, false, false),
            Arguments.of(false, false, false, true, false),
            Arguments.of(false, false, true, null, false),
            Arguments.of(false, false, true, false, false),
            Arguments.of(false, false, true, true, false),
            Arguments.of(false, true, null, null, false),
            Arguments.of(false, true, null, false, false),
            Arguments.of(false, true, null, true, false),
            Arguments.of(false, true, false, null, false),
            Arguments.of(false, true, false, false, false),
            Arguments.of(false, true, false, true, false),
            Arguments.of(false, true, true, null, false),
            Arguments.of(false, true, true, false, false),
            Arguments.of(false, true, true, true, false),

            Arguments.of(true, null, null, null, false),
            Arguments.of(true, null, null, false, false),
            Arguments.of(true, null, null, true, false),
            Arguments.of(true, null, false, null, false),
            Arguments.of(true, null, false, false, false),
            Arguments.of(true, null, false, true, false),
            Arguments.of(true, null, true, null, false),
            Arguments.of(true, null, true, false, false),
            Arguments.of(true, null, true, true, false),
            Arguments.of(true, false, null, null, false),
            Arguments.of(true, false, null, false, false),
            Arguments.of(true, false, null, true, false),
            Arguments.of(true, false, false, null, false),
            Arguments.of(true, false, false, false, false),
            Arguments.of(true, false, false, true, false),
            Arguments.of(true, false, true, null, false),
            Arguments.of(true, false, true, false, false),
            Arguments.of(true, false, true, true, false),
            Arguments.of(true, true, null, null, false),
            Arguments.of(true, true, null, false, false),
            Arguments.of(true, true, null, true, false),
            Arguments.of(true, true, false, null, false),
            Arguments.of(true, true, false, false, false),
            Arguments.of(true, true, false, true, false),
            Arguments.of(true, true, true, null, false),
            Arguments.of(true, true, true, false, false),
            Arguments.of(true, true, true, true, false),
            Arguments.of(true, null, null, null, true)
        );
    }

    private boolean isValidCombinationFromSelectSchedule7ActivitiesOnwards(Boolean schedule7ActivitiesSelected,
        Boolean doesSchedule9Paragraph4Apply) {
        if (schedule7ActivitiesSelected == null) {
            return false;
        } else {
            return schedule7ActivitiesSelected || doesSchedule9Paragraph4Apply != null;
        }
    }

    /**
     * Valid allowed/refused combinations described by the following logic after discussion with PO.
     * If you select allowed, then 15 points or more points awarded. If less than 15 points, then reg 29 needs to apply.
     * If you select refused less than 15 points awarded & reg 29 doesn’t apply.
     * There are also appeals when the App is already in the WRAG and appeals because they want to be in the Support Group.
     * If allowed then at least one schedule 3 activity selected. If no Sch 3 activity then Reg 35 needs to apply.
     * If refused no sch 3 activity and Reg 35 doesn’t apply.
     *
     */
    private boolean isValidAllowedOrRefusedCombinationExpected(int points, Boolean wcaAppeal, Boolean isSevereCondition, Boolean doesSchedule8Paragraph4Apply, Boolean schedule7ActivitiesSelected,
        Boolean doesSchedule9Paragraph4Apply, boolean allowed, Boolean supportGroupOnly) {
        if (!wcaAppeal) {
            return true;
        }
        if (supportGroupOnly == null) {
            return false;
        }
        if (isSevereCondition && !isTrue(supportGroupOnly)) {
            return true;
        }
        if (allowed && !supportGroupOnly) {
            if (points >= 15) {
                return true;
            } else {
                return doesSchedule8Paragraph4Apply != null && doesSchedule8Paragraph4Apply;
            }
        } else if (allowed) {
            if (schedule7ActivitiesSelected != null && schedule7ActivitiesSelected) {
                return true;
            } else {
                if (schedule7ActivitiesSelected != null) {
                    return doesSchedule9Paragraph4Apply != null && doesSchedule9Paragraph4Apply;
                }
            }
        } else if (!supportGroupOnly) {
            return points < 15 && doesSchedule8Paragraph4Apply != null && !doesSchedule8Paragraph4Apply;
        } else {
            return schedule7ActivitiesSelected != null && !schedule7ActivitiesSelected
                && doesSchedule9Paragraph4Apply != null && !doesSchedule9Paragraph4Apply;
        }
        return false;
    }

    private boolean isValidPointsBasedCombinationExpected(int points, Boolean wcaAppeal, Boolean isSevereCondition, Boolean doesSchedule8Paragraph4Apply, Boolean schedule7ActivitiesSelected,
        Boolean doesSchedule9Paragraph4, Boolean supportGroupOnly) {

        // If it's not a wca appeal we don't do any points-based validation - always valid
        if (!wcaAppeal) {
            return true;
        }
        // For WCA appeals, if severe condition only appeal, then valid regardless of points or schedule/regulation answers
        if (isSevereCondition && !isTrue(supportGroupOnly)) {
            return true;
        }
        // For WCA appeals, if points < 15
        if (points < 15) {
            if (doesSchedule8Paragraph4Apply == null) {
                if (supportGroupOnly != null && supportGroupOnly) {
                    return isValidCombinationFromSelectSchedule7ActivitiesOnwards(schedule7ActivitiesSelected, doesSchedule9Paragraph4);
                } else {
                    return false;
                }
            } else {
                if (supportGroupOnly != null && supportGroupOnly) {
                    return false;
                } else {
                    if (!doesSchedule8Paragraph4Apply) {
                        return schedule7ActivitiesSelected == null;
                    } else {
                        return isValidCombinationFromSelectSchedule7ActivitiesOnwards(schedule7ActivitiesSelected, doesSchedule9Paragraph4);
                    }
                }
            }
        } else {
            // For WCA appeals, if points >= 15
            if (supportGroupOnly != null && supportGroupOnly) {
                // If points >= 15 there must have been an error, because we skip the points pages and we should be
                return false;
            }
            if (doesSchedule8Paragraph4Apply != null) {
                return false;
            }
            return isValidCombinationFromSelectSchedule7ActivitiesOnwards(schedule7ActivitiesSelected, doesSchedule9Paragraph4);
        }
    }

    private YesNo getYesNoFieldValue(Boolean value) {
        return value == null ? null : (value ? YES : NO);
    }

    /**
     * Test the continuity of boundaries between point ranges and regulation and schedule answers. (ie. this test will fail if there are any gaps, or overlap between the boundaries)
     */
    @ParameterizedTest
    @MethodSource("wcaAppealAndScheduleAndRegulationQuestionCombinations")
    void testThatAtExactlyOneConditionIsApplicableForAllPointsAndActivityCombinations(
        Boolean wcaAppeal, Boolean doesSchedule8Paragraph4Apply, Boolean schedule7ActivitiesSelected,
        Boolean doesSchedule9Paragraph4Apply, Boolean isSevereCondition) {

        int minPointsValue = 0;
        int maxPointsValue = 0;

        if (wcaAppeal != null && wcaAppeal && !isTrue(isSevereCondition)) {
            minPointsValue = 14;
            maxPointsValue = 15;
        }

        for (Boolean supportGroupOnly : Arrays.asList(null, false, true)) {

            for (boolean allowed : Arrays.asList(false, true)) {

                if (isTrue(isSevereCondition) && isTrue(supportGroupOnly)) {
                    minPointsValue = 14;
                    maxPointsValue = 15;
                }

                for (int points = minPointsValue; points <= maxPointsValue; points++) {

                    final boolean isValidCombinationExpected =
                        isValidPointsBasedCombinationExpected(points, wcaAppeal, isSevereCondition, doesSchedule8Paragraph4Apply, schedule7ActivitiesSelected,
                            doesSchedule9Paragraph4Apply, supportGroupOnly);

                    List<String> schedule7Activities = null;
                    String schedule7ActivitesApply = null;
                    if (schedule7ActivitiesSelected != null) {
                        schedule7Activities = schedule7ActivitiesSelected ? List.of("someActivity") : new ArrayList<>();
                        schedule7ActivitesApply = schedule7ActivitiesSelected ? "Yes" : "No";
                    }

                    SscsCaseData data;

                    if (Boolean.TRUE.equals(wcaAppeal)) {

                        data = SscsCaseData.builder()
                            .finalDecisionCaseData(SscsFinalDecisionCaseData.builder()
                                .writeFinalDecisionGenerateNotice(YES)
                                .writeFinalDecisionAllowedOrRefused(allowed ? "allowed" : "refused")
                                .build())
                            .supportGroupOnlyAppeal(supportGroupOnly == null ? null : supportGroupOnly ? "Yes" : "No")
                            .extendedSscsCaseData(ExtendedSscsCaseData.builder().writeFinalDecisionSevereCriteriaApply(isSevereCondition ? YES : null).build())
                            .dwpReassessTheAward(null)
                            .wcaAppeal(YES)
                            .sscsUcCaseData(
                                SscsUcCaseData.builder().ucWriteFinalDecisionSchedule7ActivitiesApply(schedule7ActivitesApply)
                                    .ucWriteFinalDecisionSchedule7ActivitiesQuestion(schedule7Activities)
                                    .doesSchedule8Paragraph4Apply(getYesNoFieldValue(doesSchedule8Paragraph4Apply))
                                    .doesSchedule9Paragraph4Apply(getYesNoFieldValue(doesSchedule9Paragraph4Apply)).build()).build();
                    } else {
                        data = SscsCaseData.builder()
                            .finalDecisionCaseData(SscsFinalDecisionCaseData.builder()
                                .writeFinalDecisionGenerateNotice(YES)
                                .writeFinalDecisionAllowedOrRefused(allowed ? "allowed" : "refused")
                                .build())
                            .supportGroupOnlyAppeal(supportGroupOnly == null ? null : supportGroupOnly ? "Yes" : "No")
                            .wcaAppeal(NO)
                            .sscsUcCaseData(
                                SscsUcCaseData.builder().ucWriteFinalDecisionSchedule7ActivitiesApply(schedule7ActivitesApply)
                                    .ucWriteFinalDecisionSchedule7ActivitiesQuestion(schedule7Activities).build()).build();
                    }

                    Mockito.when(questionService.getTotalPoints(Mockito.eq(data), Mockito.any())).thenReturn(points);

                    UcPointsRegulationsAndSchedule7ActivitiesCondition matchingCondition = null;

                    int conditionApplicableCount = 0;
                    for (UcPointsRegulationsAndSchedule7ActivitiesCondition ucPointsCondition : UcPointsRegulationsAndSchedule7ActivitiesCondition.values()) {
                        if (ucPointsCondition.isApplicable(questionService, data)) {
                            conditionApplicableCount++;
                            matchingCondition = ucPointsCondition;
                        }
                    }

                    assertThat(conditionApplicableCount)
                        .as("Expected 1 condition to be satisfied for points:" + points + ":" + wcaAppeal + ":" + doesSchedule8Paragraph4Apply + ":" + schedule7ActivitiesSelected + ":" + doesSchedule9Paragraph4Apply + ":" + supportGroupOnly +  " but "
                            + conditionApplicableCount + " were satisfied")
                        .isEqualTo(1);

                    assertThat(matchingCondition).isNotNull();
                    if (isValidCombinationExpected) {
                        assertThat(matchingCondition.getOptionalErrorMessage(questionService, data))
                            .as("Unexpected error for:" + points + ":" + wcaAppeal + ":" + doesSchedule8Paragraph4Apply
                                + ":" + schedule7ActivitiesSelected + ":" + doesSchedule9Paragraph4Apply + ":" + supportGroupOnly)
                            .isEmpty();
                    } else {
                        assertThat(matchingCondition.getOptionalErrorMessage(questionService, data))
                            .as("Expected an error for:" + points + ":" + wcaAppeal + ":" + doesSchedule8Paragraph4Apply
                                + ":" + schedule7ActivitiesSelected + ":" + doesSchedule9Paragraph4Apply + ":" + supportGroupOnly)
                            .isPresent();
                    }

                    if (matchingCondition
                                            .getOptionalErrorMessage(questionService, data).isEmpty()) {
                        // If we have a matching condition and the errors are null, now check the allowed/refused conditions
                        int allowedOrRefusedConditionApplicableCount = 0;

                        final boolean isValidAllowedOrRefusedCombinationExpected =
                            isValidAllowedOrRefusedCombinationExpected(points, wcaAppeal, isSevereCondition, doesSchedule8Paragraph4Apply, schedule7ActivitiesSelected,
                                doesSchedule9Paragraph4Apply, allowed, supportGroupOnly);

                        UcAllowedOrRefusedCondition matchingAllowedOrRefusedCondition = null;
                        for (UcAllowedOrRefusedCondition ucPointsCondition : UcAllowedOrRefusedCondition.values()) {

                            if (ucPointsCondition.isApplicable(questionService, data)) {
                                allowedOrRefusedConditionApplicableCount++;
                                matchingAllowedOrRefusedCondition = ucPointsCondition;
                            }
                        }

                        assertThat(allowedOrRefusedConditionApplicableCount)
                            .as("Expected 1 allowed or refused condition to be satisfied for points:" + points + ":" + wcaAppeal + ":" + doesSchedule8Paragraph4Apply + ":" + schedule7ActivitiesSelected + ":" + doesSchedule9Paragraph4Apply + ":" + allowed
                                + ":" + supportGroupOnly + " but "
                                + allowedOrRefusedConditionApplicableCount + " were satisfied")
                            .isEqualTo(1);

                        assertThat(matchingAllowedOrRefusedCondition).isNotNull();
                        if (isValidAllowedOrRefusedCombinationExpected) {

                            assertThat(matchingAllowedOrRefusedCondition.getOptionalErrorMessage(questionService, data))
                                .as("Unexpected error for:" + points + ":" + wcaAppeal + ":" + doesSchedule8Paragraph4Apply
                                    + ":" + schedule7ActivitiesSelected + ":" + doesSchedule9Paragraph4Apply)
                                .isEmpty();


                            // Assert that for a valid allowed/refused condition, we can always retrieve a single scenario
                            // which we will use to generate content
                            UcScenario scenario = matchingAllowedOrRefusedCondition.getUcScenario(data);
                            assertThat(scenario).isNotNull();

                        } else {
                            assertThat(matchingAllowedOrRefusedCondition.getOptionalErrorMessage(questionService, data))
                                .as("Expected an error for:" + points + ":" + wcaAppeal + ":" + doesSchedule8Paragraph4Apply
                                    + ":" + schedule7ActivitiesSelected + ":" + doesSchedule9Paragraph4Apply)
                                .isPresent();
                        }

                    }

                }

            }
        }
    }

    @Test
    void testAllPointsConditionAttributesAreNotNull() {
        for (UcPointsRegulationsAndSchedule7ActivitiesCondition ucPointsCondition : UcPointsRegulationsAndSchedule7ActivitiesCondition.values()) {
            assertThat(ucPointsCondition.getAnswersExtractor()).isNotNull();
            assertThat(ucPointsCondition.getAnswersExtractor()).isSameAs(UcPointsRegulationsAndSchedule7ActivitiesCondition.getAllAnswersExtractor());
            assertThat(ucPointsCondition.getEnumClass()).isNotNull();
            assertThat(ucPointsCondition.getEnumClass()).isEqualTo(UcPointsRegulationsAndSchedule7ActivitiesCondition.class);
            assertThat(ucPointsCondition.getPointsRequirementCondition()).isNotNull();
        }
    }

    @Test
    void testThatWcaAppealSevereConditionsOnlyCasePassesWithoutError() {

        caseData.getExtendedSscsCaseData().setWriteFinalDecisionSevereYesNo(YES);
        caseData.setSscsUcCaseData(SscsUcCaseData.builder().build());

        Mockito.when(questionService.getTotalPoints(Mockito.eq(caseData), Mockito.any())).thenReturn(0);

        List<UcPointsRegulationsAndSchedule7ActivitiesCondition> applicableConditions = getAllApplicableRegulationsAndSchedule7ActivitiesConditionsForCaseData(caseData);

        assertThat(applicableConditions).hasSize(1);
        assertThat(applicableConditions.getFirst()).isEqualTo(SEVERE_CONDITIONS_WITH_SV_ISSUE_CODE);
        assertThat(applicableConditions.getFirst().getOptionalErrorMessage(questionService, caseData)).isEmpty();

        List<UcAllowedOrRefusedCondition> applicableAllowedOrRefusedConditions = getAllApplicableUcAllowedOrRefusedConditionsForCaseData(caseData);

        assertThat(applicableAllowedOrRefusedConditions).hasSize(1);
        assertThat(applicableAllowedOrRefusedConditions.getFirst()).isEqualTo(
            UcAllowedOrRefusedCondition.SEVERE_CONDITIONS_ALLOWED_SV_ISSUE_CODE_CASE);
        assertThat(applicableAllowedOrRefusedConditions.getFirst().getOptionalErrorMessage(questionService, caseData)).isEmpty();
    }


    @Test
    void testThatWcaAppealWithHighPointsSchedule7AndSevereCriteriaApplyPassesWithoutError() {

        Mockito.when(questionService.getTotalPoints(Mockito.eq(caseData), Mockito.any())).thenReturn(15);

        List<UcPointsRegulationsAndSchedule7ActivitiesCondition> applicableConditions = getAllApplicableRegulationsAndSchedule7ActivitiesConditionsForCaseData(caseData);

        assertThat(applicableConditions).hasSize(1);
        assertThat(applicableConditions.getFirst()).isEqualTo(HIGH_POINTS_SCHEDULE_9_PARAGRAPH_4_UNSPECIFIED);
        assertThat(applicableConditions.getFirst().getOptionalErrorMessage(questionService, caseData)).isEmpty();

        List<UcAllowedOrRefusedCondition> applicableAllowedOrRefusedConditions = getAllApplicableUcAllowedOrRefusedConditionsForCaseData(caseData);

        assertThat(applicableAllowedOrRefusedConditions).hasSize(1);
        assertThat(applicableAllowedOrRefusedConditions.getFirst()).isEqualTo(
            UcAllowedOrRefusedCondition.SEVERE_CONDITIONS_ALLOWED_HIGH_POINTS_SEVERE_CONDITIONS_CASE);
        assertThat(applicableAllowedOrRefusedConditions.getFirst().getOptionalErrorMessage(questionService, caseData)).isEmpty();
    }


    @Test
    void testThatWcaAppealSupportGroupOnlySchedule7AndSevereCriteriaApplyPassesWithoutError() {

        caseData.setSupportGroupOnlyAppeal("yes");

        Mockito.when(questionService.getTotalPoints(Mockito.eq(caseData), Mockito.any())).thenReturn(0);

        List<UcPointsRegulationsAndSchedule7ActivitiesCondition> applicableConditions = getAllApplicableRegulationsAndSchedule7ActivitiesConditionsForCaseData(caseData);

        assertThat(applicableConditions).hasSize(1);
        assertThat(applicableConditions.getFirst()).isEqualTo(
            LOW_POINTS_SCHEDULE6_AND_REG_29_SKIPPED_SCHEDULE_9_PARAGRAPH_4_UNSPECIFIED_SUPPORT_GROUP_ONLY);
        assertThat(applicableConditions.getFirst().getOptionalErrorMessage(questionService, caseData)).isEmpty();

        List<UcAllowedOrRefusedCondition> applicableAllowedOrRefusedConditions = getAllApplicableUcAllowedOrRefusedConditionsForCaseData(caseData);

        assertThat(applicableAllowedOrRefusedConditions).hasSize(1);
        assertThat(applicableAllowedOrRefusedConditions.getFirst()).isEqualTo(
            UcAllowedOrRefusedCondition.ALLOWED_SUPPORT_GROUP_ONLY_SEVERE_CONDITIONS_CASE);
        assertThat(applicableAllowedOrRefusedConditions.getFirst().getOptionalErrorMessage(questionService, caseData)).isEmpty();
    }

    @Test
    void testThatWcaAppealLowPointsSchedule8Paragraph4Schedule7AndSevereCriteriaApplyPassesWithoutError() {

        caseData.getSscsUcCaseData().setDoesSchedule8Paragraph4Apply(YES);

        Mockito.when(questionService.getTotalPoints(Mockito.eq(caseData), Mockito.any())).thenReturn(10);

        List<UcPointsRegulationsAndSchedule7ActivitiesCondition> applicableConditions = getAllApplicableRegulationsAndSchedule7ActivitiesConditionsForCaseData(caseData);

        assertThat(applicableConditions).hasSize(1);
        assertThat(applicableConditions.getFirst()).isEqualTo(
            UcPointsRegulationsAndSchedule7ActivitiesCondition.LOW_POINTS_SCHEDULE_8_PARAGRAPH_4_DOES_APPLY_SCHEDULE_9_PARAGRAPH_4_UNSPECIFIED_NON_SUPPORT_GROUP_ONLY);
        assertThat(applicableConditions.getFirst().getOptionalErrorMessage(questionService, caseData)).isEmpty();

        List<UcAllowedOrRefusedCondition> applicableAllowedOrRefusedConditions = getAllApplicableUcAllowedOrRefusedConditionsForCaseData(caseData);

        assertThat(applicableAllowedOrRefusedConditions).hasSize(1);
        assertThat(applicableAllowedOrRefusedConditions.getFirst()).isEqualTo(
            UcAllowedOrRefusedCondition.ALLOWED_NON_SUPPORT_GROUP_ONLY_LOW_POINTS_SEVERE_CONDITIONS_CASE);
        assertThat(applicableAllowedOrRefusedConditions.getFirst().getOptionalErrorMessage(questionService, caseData)).isEmpty();
    }

    private List<UcPointsRegulationsAndSchedule7ActivitiesCondition> getAllApplicableRegulationsAndSchedule7ActivitiesConditionsForCaseData(SscsCaseData caseData) {
        List<UcPointsRegulationsAndSchedule7ActivitiesCondition> applicablePointsConditions = new ArrayList<>();

        for (UcPointsRegulationsAndSchedule7ActivitiesCondition ucPointsCondition : UcPointsRegulationsAndSchedule7ActivitiesCondition.values()) {

            if (ucPointsCondition.isApplicable(questionService, caseData)) {
                applicablePointsConditions.add(ucPointsCondition);
            }
        }
        return applicablePointsConditions;
    }

    private List<UcAllowedOrRefusedCondition> getAllApplicableUcAllowedOrRefusedConditionsForCaseData(SscsCaseData caseData) {
        List<UcAllowedOrRefusedCondition> applicableUcConditions = new ArrayList<>();

        for (UcAllowedOrRefusedCondition ucPointsCondition : UcAllowedOrRefusedCondition.values()) {

            if (ucPointsCondition.isApplicable(questionService, caseData)) {
                applicableUcConditions.add(ucPointsCondition);
            }
        }
        return applicableUcConditions;
    }
}