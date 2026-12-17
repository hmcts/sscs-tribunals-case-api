package uk.gov.hmcts.reform.sscs.ccd.presubmit.writefinaldecision.esa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static uk.gov.hmcts.reform.sscs.ccd.domain.YesNo.NO;
import static uk.gov.hmcts.reform.sscs.ccd.domain.YesNo.YES;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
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
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsEsaCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsFinalDecisionCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.YesNo;
import uk.gov.hmcts.reform.sscs.ccd.presubmit.writefinaldecision.esa.scenarios.EsaScenario;
import uk.gov.hmcts.reform.sscs.service.DecisionNoticeQuestionService;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EsaPointsRegulationsAndSchedule3ActivitiesConditionTest {

    @Mock
    private DecisionNoticeQuestionService questionService;

    private static Stream<Arguments> wcaAppealAndScheduleAndRegulationQuestionCombinations() {
        return Stream.of(
            Arguments.of(false, null, null, null),
            Arguments.of(false, null, null, false),
            Arguments.of(false, null, null, true),
            Arguments.of(false, null, false, null),
            Arguments.of(false, null, false, false),
            Arguments.of(false, null, false, true),
            Arguments.of(false, null, true, null),
            Arguments.of(false, null, true, false),
            Arguments.of(false, null, true, true),
            Arguments.of(false, false, null, null),
            Arguments.of(false, false, null, false),
            Arguments.of(false, false, null, true),
            Arguments.of(false, false, false, null),
            Arguments.of(false, false, false, false),
            Arguments.of(false, false, false, true),
            Arguments.of(false, false, true, null),
            Arguments.of(false, false, true, false),
            Arguments.of(false, false, true, true),
            Arguments.of(false, true, null, null),
            Arguments.of(false, true, null, false),
            Arguments.of(false, true, null, true),
            Arguments.of(false, true, false, null),
            Arguments.of(false, true, false, false),
            Arguments.of(false, true, false, true),
            Arguments.of(false, true, true, null),
            Arguments.of(false, true, true, false),
            Arguments.of(false, true, true, true),

            Arguments.of(true, null, null, null),
            Arguments.of(true, null, null, false),
            Arguments.of(true, null, null, true),
            Arguments.of(true, null, false, null),
            Arguments.of(true, null, false, false),
            Arguments.of(true, null, false, true),
            Arguments.of(true, null, true, null),
            Arguments.of(true, null, true, false),
            Arguments.of(true, null, true, true),
            Arguments.of(true, false, null, null),
            Arguments.of(true, false, null, false),
            Arguments.of(true, false, null, true),
            Arguments.of(true, false, false, null),
            Arguments.of(true, false, false, false),
            Arguments.of(true, false, false, true),
            Arguments.of(true, false, true, null),
            Arguments.of(true, false, true, false),
            Arguments.of(true, false, true, true),
            Arguments.of(true, true, null, null),
            Arguments.of(true, true, null, false),
            Arguments.of(true, true, null, true),
            Arguments.of(true, true, false, null),
            Arguments.of(true, true, false, false),
            Arguments.of(true, true, false, true),
            Arguments.of(true, true, true, null),
            Arguments.of(true, true, true, false),
            Arguments.of(true, true, true, true)
        );
    }

    private boolean isValidCombinationFromSelectSchedule3ActivitiesOnwards(Boolean schedule3ActivitiesSelected,
        Boolean doesRegulation35Apply) {
        if (schedule3ActivitiesSelected == null) {
            return false;
        } else {
            return schedule3ActivitiesSelected || doesRegulation35Apply != null;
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
    private boolean isValidAllowedOrRefusedCombinationExpected(int points, Boolean wcaAppeal, Boolean doesRegulation29Apply, Boolean schedule3ActivitiesSelected,
        Boolean doesRegulation35Apply, boolean allowed, Boolean supportGroupOnly) {
        if (!wcaAppeal) {
            return true;
        }
        if (supportGroupOnly == null) {
            return false;
        }
        if (allowed && !supportGroupOnly) {
            if (points >= 15) {
                return true;
            } else {
                return doesRegulation29Apply != null && doesRegulation29Apply;
            }
        } else if (allowed) {
            if (schedule3ActivitiesSelected != null && schedule3ActivitiesSelected) {
                return true;
            } else {
                if (schedule3ActivitiesSelected != null) {
                    return doesRegulation35Apply != null && doesRegulation35Apply;
                }
            }
        } else if (!supportGroupOnly) {
            return points < 15 && doesRegulation29Apply != null && !doesRegulation29Apply;
        } else {
            return schedule3ActivitiesSelected != null
                && !schedule3ActivitiesSelected
                && doesRegulation35Apply != null
                && !doesRegulation35Apply;
        }
        return false;
    }

    private boolean isValidPointsBasedCombinationExpected(int points, Boolean wcaAppeal, Boolean doesRegulation29Apply, Boolean schedule3ActivitiesSelected,
        Boolean doesRegulation35Apply, Boolean supportGroupOnly) {

        // If it's not a wca appeal we don't do any points-based validation - always valid
        if (!wcaAppeal) {
            return true;
        }
        // For WCA appeals, if points < 15
        if (points < 15) {
            if (doesRegulation29Apply == null) {
                if (supportGroupOnly != null && supportGroupOnly) {
                    return isValidCombinationFromSelectSchedule3ActivitiesOnwards(schedule3ActivitiesSelected, doesRegulation35Apply);
                } else {
                    return false;
                }
            } else {
                if (supportGroupOnly != null && supportGroupOnly) {
                    return false;
                } else {
                    if (!doesRegulation29Apply) {
                        return schedule3ActivitiesSelected == null;
                    } else {
                        return isValidCombinationFromSelectSchedule3ActivitiesOnwards(schedule3ActivitiesSelected, doesRegulation35Apply);
                    }
                }
            }
        } else {
            // For WCA appeals, if points >= 15
            if (supportGroupOnly != null && supportGroupOnly) {
                // If points >= 15 there must have been an error, because we skip the points pages and we should be
                return false;
            }
            if (doesRegulation29Apply != null) {
                return false;
            }
            return isValidCombinationFromSelectSchedule3ActivitiesOnwards(schedule3ActivitiesSelected, doesRegulation35Apply);
        }
    }

    private YesNo getYesNoFieldValue(Boolean value) {
        return value == null ? null : (value ? YES : YesNo.NO);
    }

    /**
     * Test the continuity of boundaries between point ranges and regulation and schedule answers. (ie. this test will fail if there are any gaps, or overlap between the boundaries)
     */
    @ParameterizedTest
    @MethodSource("wcaAppealAndScheduleAndRegulationQuestionCombinations")
    void testThatAtExactlyOneConditionIsApplicableForAllPointsAndActivityCombinations(
        Boolean wcaAppeal,
        Boolean doesRegulation29Apply, Boolean schedule3ActivitiesSelected,
        Boolean doesRegulation35Apply) {

        int minPointsValue = 0;
        int maxPointsValue = 0;

        if (wcaAppeal != null && wcaAppeal) {
            minPointsValue = 14;
            maxPointsValue = 15;
        }

        for (Boolean supportGroupOnly : Arrays.asList(null, false, true)) {

            for (boolean allowed : Arrays.asList(false, true)) {

                for (int points = minPointsValue; points <= maxPointsValue; points++) {

                    final boolean isValidCombinationExpected =
                        isValidPointsBasedCombinationExpected(points, wcaAppeal, doesRegulation29Apply, schedule3ActivitiesSelected,
                            doesRegulation35Apply, supportGroupOnly);

                    List<String> schedule3Activities = null;
                    String schedule3ActivitesApply = null;
                    if (schedule3ActivitiesSelected != null) {
                        schedule3Activities = schedule3ActivitiesSelected ? List.of("someActivity") : new ArrayList<>();
                        schedule3ActivitesApply = schedule3ActivitiesSelected ? "Yes" : "No";
                    }

                    SscsCaseData caseData;

                    if (Boolean.TRUE.equals(wcaAppeal)) {

                        caseData = SscsCaseData.builder()
                            .finalDecisionCaseData(SscsFinalDecisionCaseData.builder()
                                .writeFinalDecisionGenerateNotice(YES)
                                .writeFinalDecisionAllowedOrRefused(allowed ? "allowed" : "refused")
                                .build())
                            .supportGroupOnlyAppeal(supportGroupOnly == null ? null : supportGroupOnly ? "Yes" : "No")
                            .dwpReassessTheAward(null)
                            .wcaAppeal(YES)
                            .sscsEsaCaseData(
                                SscsEsaCaseData.builder().esaWriteFinalDecisionSchedule3ActivitiesApply(schedule3ActivitesApply)
                                    .esaWriteFinalDecisionSchedule3ActivitiesQuestion(schedule3Activities)
                                    .doesRegulation29Apply(getYesNoFieldValue(doesRegulation29Apply))
                                    .doesRegulation35Apply(getYesNoFieldValue(doesRegulation35Apply)).build()).build();
                    } else {
                        caseData = SscsCaseData.builder()
                            .finalDecisionCaseData(SscsFinalDecisionCaseData.builder()
                                .writeFinalDecisionGenerateNotice(YES)
                                .writeFinalDecisionAllowedOrRefused(allowed ? "allowed" : "refused")
                                .build())
                            .supportGroupOnlyAppeal(supportGroupOnly == null ? null : supportGroupOnly ? "Yes" : "No")
                            .wcaAppeal(NO)
                            .sscsEsaCaseData(
                                SscsEsaCaseData.builder().esaWriteFinalDecisionSchedule3ActivitiesApply(schedule3ActivitesApply)
                                    .esaWriteFinalDecisionSchedule3ActivitiesQuestion(schedule3Activities).build()).build();
                    }

                    Mockito.when(questionService.getTotalPoints(Mockito.eq(caseData), Mockito.any())).thenReturn(points);

                    EsaPointsRegulationsAndSchedule3ActivitiesCondition matchingCondition = null;

                    int conditionApplicableCount = 0;
                    for (EsaPointsRegulationsAndSchedule3ActivitiesCondition esaPointsCondition : EsaPointsRegulationsAndSchedule3ActivitiesCondition.values()) {
                        if (esaPointsCondition.isApplicable(questionService, caseData)) {
                            conditionApplicableCount++;
                            matchingCondition = esaPointsCondition;
                        }
                    }

                    assertThat(conditionApplicableCount)
                        .as("Expected 1 condition to be satisfied for points:" + points + ":" + wcaAppeal + ":" + doesRegulation29Apply + ":" + schedule3ActivitiesSelected + ":" + doesRegulation35Apply + ":" + supportGroupOnly +  " but "
                            + conditionApplicableCount + " were satisfied")
                        .isEqualTo(1);

                    if (isValidCombinationExpected) {

                        assertNotNull(matchingCondition);
                        assertThat(matchingCondition.getOptionalErrorMessage(questionService, caseData))
                            .as("Unexpected error for:" + points + ":" + wcaAppeal + ":" + doesRegulation29Apply
                                + ":" + schedule3ActivitiesSelected + ":" + doesRegulation35Apply + ":" + supportGroupOnly)
                            .isEmpty();
                    } else {
                        assertNotNull(matchingCondition);
                        assertThat(matchingCondition.getOptionalErrorMessage(questionService, caseData))
                            .as("Expected an error for:" + points + ":" + wcaAppeal + ":" + doesRegulation29Apply
                                + ":" + schedule3ActivitiesSelected + ":" + doesRegulation35Apply + ":" + supportGroupOnly)
                            .isPresent();
                    }

                    if (matchingCondition
                                            .getOptionalErrorMessage(questionService, caseData).isEmpty()) {
                        // If we have a matching condition and the errors are null, now check the allowed/refused conditions
                        int allowedOrRefusedConditionApplicableCount = 0;

                        final boolean isValidAllowedOrRefusedCombinationExpected =
                            isValidAllowedOrRefusedCombinationExpected(points, wcaAppeal, doesRegulation29Apply, schedule3ActivitiesSelected,
                                doesRegulation35Apply, allowed, supportGroupOnly);

                        EsaAllowedOrRefusedCondition matchingAllowedOrRefusedCondition = null;
                        for (EsaAllowedOrRefusedCondition esaPointsCondition : EsaAllowedOrRefusedCondition.values()) {

                            if (esaPointsCondition.isApplicable(questionService, caseData)) {
                                allowedOrRefusedConditionApplicableCount++;
                                matchingAllowedOrRefusedCondition = esaPointsCondition;
                            }
                        }

                        assertThat(allowedOrRefusedConditionApplicableCount)
                            .as("Expected 1 allowed or refused condition to be satisfied for points:" + points + ":" + wcaAppeal + ":" + doesRegulation29Apply + ":" + schedule3ActivitiesSelected + ":" + doesRegulation35Apply + ":" + allowed
                                + ":" + supportGroupOnly + " but "
                                + allowedOrRefusedConditionApplicableCount + " were satisfied")
                            .isEqualTo(1);

                        if (isValidAllowedOrRefusedCombinationExpected) {

                            assertNotNull(matchingAllowedOrRefusedCondition);
                            assertThat(matchingAllowedOrRefusedCondition.getOptionalErrorMessage(questionService, caseData))
                                .as("Unexpected error for:" + points + ":" + wcaAppeal + ":" + doesRegulation29Apply
                                    + ":" + schedule3ActivitiesSelected + ":" + doesRegulation35Apply)
                                .isEmpty();


                            // Assert that for a valid allowed/refused condition, we can always retrieve a single scenario
                            // which we will use to generate content
                            EsaScenario scenario = matchingAllowedOrRefusedCondition.getEsaScenario(caseData);
                            assertThat(scenario).isNotNull();

                        } else {
                            assertNotNull(matchingAllowedOrRefusedCondition);
                            assertThat(matchingAllowedOrRefusedCondition.getOptionalErrorMessage(questionService, caseData))
                                .as("Expected an error for:" + points + ":" + wcaAppeal + ":" + doesRegulation29Apply
                                    + ":" + schedule3ActivitiesSelected + ":" + doesRegulation35Apply)
                                .isPresent();
                        }

                    }

                }

            }
        }
    }

    @Test
    void testAllPointsConditionAttributesAreNotNull() {
        for (EsaPointsRegulationsAndSchedule3ActivitiesCondition esaPointsCondition : EsaPointsRegulationsAndSchedule3ActivitiesCondition.values()) {
            assertThat(esaPointsCondition.getAnswersExtractor()).isNotNull();
            assertThat(esaPointsCondition.getAnswersExtractor()).isSameAs(EsaPointsRegulationsAndSchedule3ActivitiesCondition.getAllAnswersExtractor());
            assertThat(esaPointsCondition.getEnumClass()).isNotNull();
            assertThat(esaPointsCondition.getEnumClass()).isEqualTo(EsaPointsRegulationsAndSchedule3ActivitiesCondition.class);
            assertThat(esaPointsCondition.getPointsRequirementCondition()).isNotNull();
        }
    }
}
