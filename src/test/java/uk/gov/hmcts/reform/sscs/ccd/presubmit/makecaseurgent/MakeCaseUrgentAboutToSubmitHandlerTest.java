package uk.gov.hmcts.reform.sscs.ccd.presubmit.makecaseurgent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static uk.gov.hmcts.reform.sscs.ccd.callback.CallbackType.ABOUT_TO_SUBMIT;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uk.gov.hmcts.reform.sscs.ccd.callback.Callback;
import uk.gov.hmcts.reform.sscs.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.Appeal;
import uk.gov.hmcts.reform.sscs.ccd.domain.CaseDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.EventType;
import uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReviewState;
import uk.gov.hmcts.reform.sscs.ccd.domain.RequestOutcome;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;

@ExtendWith(MockitoExtension.class)
public class MakeCaseUrgentAboutToSubmitHandlerTest {

    private static final String USER_AUTHORISATION = "Bearer token";
    private MakeCaseUrgentAboutToSubmitHandler handler;

    @Mock
    private Callback<SscsCaseData> callback;

    @Mock
    private CaseDetails<SscsCaseData> caseDetails;

    private SscsCaseData sscsCaseData;

    @BeforeEach
    public void setUp() {
        handler = new MakeCaseUrgentAboutToSubmitHandler();
    }

    private void setUpCaseData() {
        when(callback.getEvent()).thenReturn(EventType.MAKE_CASE_URGENT);
        when(callback.getCaseDetails()).thenReturn(caseDetails);
        sscsCaseData = SscsCaseData.builder().ccdCaseId("ccdId")
            .appeal(Appeal.builder().build())
            .build();
        when(caseDetails.getCaseData()).thenReturn(sscsCaseData);
    }

    @Test
    public void givenANonMakeCaseUrgentEvent_thenReturnFalse() {
        when(callback.getEvent()).thenReturn(EventType.APPEAL_RECEIVED);
        assertThat(handler.canHandle(ABOUT_TO_SUBMIT, callback)).isFalse();
    }

    @Test
    public void givenMakeCaseUrgentEvent_thenSetUrgentCaseParameters() {
        setUpCaseData();
        callback.getCaseDetails().getCaseData().setUrgentCase(null);
        callback.getCaseDetails().getCaseData().setUrgentHearingRegistered(null);
        callback.getCaseDetails().getCaseData().setUrgentHearingOutcome(null);
        PreSubmitCallbackResponse<SscsCaseData> response = handler.handle(ABOUT_TO_SUBMIT, callback, USER_AUTHORISATION);

        assertThat(response.getData().getUrgentCase()).isEqualTo("Yes");
        assertThat(response.getData().getUrgentHearingRegistered()).isNotNull();
        assertThat(response.getData().getInterlocReviewState()).isEqualTo(InterlocReviewState.REVIEW_BY_JUDGE);
        assertThat(response.getData().getUrgentHearingOutcome()).isEqualTo(RequestOutcome.IN_PROGRESS.getValue());

    }

    @Test
    public void givenMakeCaseUrgentEventHasAlreadyBeenRun_thenOnlySetInterlocReviewState() {
        setUpCaseData();
        String urgentHearingRegistered = String.valueOf(LocalDateTime.of(2026, 12, 8, 0, 0));
        callback.getCaseDetails().getCaseData().setUrgentCase("Yes");
        callback.getCaseDetails().getCaseData().setUrgentHearingRegistered(urgentHearingRegistered);
        callback.getCaseDetails().getCaseData().setUrgentHearingOutcome(null);
        PreSubmitCallbackResponse<SscsCaseData> response = handler.handle(ABOUT_TO_SUBMIT, callback, USER_AUTHORISATION);

        assertThat(response.getData().getUrgentCase()).isEqualTo("Yes");
        assertThat(response.getData().getUrgentHearingRegistered()).isEqualTo(urgentHearingRegistered);
        assertThat(response.getData().getInterlocReviewState()).isEqualTo(InterlocReviewState.REVIEW_BY_JUDGE);
        assertThat(response.getData().getUrgentHearingOutcome()).isNull();

    }

    @ParameterizedTest
    @EnumSource(value = CallbackType.class, names = {"ABOUT_TO_START", "MID_EVENT", "SUBMITTED"})
    public void givenANonCallbackType_thenReturnFalse(CallbackType callbackType) {
        assertThat(handler.canHandle(callbackType, callback)).isFalse();
    }

    @Test
    public void throwsExceptionIfItCannotHandleTheAppeal() {
        when(callback.getEvent()).thenReturn(EventType.APPEAL_RECEIVED);
        assertThatThrownBy(() -> handler.handle(ABOUT_TO_SUBMIT, callback, USER_AUTHORISATION))
            .isInstanceOf(IllegalStateException.class);
    }
}
