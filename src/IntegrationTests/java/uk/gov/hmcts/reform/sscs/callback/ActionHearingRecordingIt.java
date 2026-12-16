package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static uk.gov.hmcts.reform.sscs.ccd.callback.CallbackType.ABOUT_TO_START;
import static uk.gov.hmcts.reform.sscs.ccd.callback.CallbackType.ABOUT_TO_SUBMIT;
import static uk.gov.hmcts.reform.sscs.ccd.callback.CallbackType.MID_EVENT;
import static uk.gov.hmcts.reform.sscs.ccd.domain.EventType.ACTION_HEARING_RECORDING_REQUEST;
import static uk.gov.hmcts.reform.sscs.ccd.domain.YesNo.YES;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.actionhearingrecordingrequest.ActionHearingRecordingRequestAboutToStartHandlerTest.getHearingRecording;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.actionhearingrecordingrequest.ActionHearingRecordingRequestAboutToSubmitHandlerTest.getOtherPartyHearingRecordingReqUi;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.actionhearingrecordingrequest.ActionHearingRecordingRequestAboutToSubmitHandlerTest.getProcessHearingRecordingRequest;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.actionhearingrecordingrequest.ActionHearingRecordingRequestMidEventHandlerTest.HEARING;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.actionhearingrecordingrequest.ActionHearingRecordingRequestMidEventHandlerTest.buildOtherPartyWithAppointeeAndRep;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.actionhearingrecordingrequest.ActionHearingRecordingRequestMidEventHandlerTest.getProcessHearingRecordingRequestDetails;
import static uk.gov.hmcts.reform.sscs.ccd.presubmit.actionhearingrecordingrequest.ActionHearingRecordingRequestMidEventHandlerTest.setRefusedHearingsForParty;
import static uk.gov.hmcts.reform.sscs.model.PartyItemList.OTHER_PARTY;
import static uk.gov.hmcts.reform.sscs.model.RequestStatus.GRANTED;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.Appeal;
import uk.gov.hmcts.reform.sscs.ccd.domain.CcdValue;
import uk.gov.hmcts.reform.sscs.ccd.domain.DwpState;
import uk.gov.hmcts.reform.sscs.ccd.domain.DynamicList;
import uk.gov.hmcts.reform.sscs.ccd.domain.DynamicListItem;
import uk.gov.hmcts.reform.sscs.ccd.domain.Hearing;
import uk.gov.hmcts.reform.sscs.ccd.domain.HearingDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.HearingRecordingRequest;
import uk.gov.hmcts.reform.sscs.ccd.domain.HearingRecordingRequestDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.InterlocReviewState;
import uk.gov.hmcts.reform.sscs.ccd.domain.JointParty;
import uk.gov.hmcts.reform.sscs.ccd.domain.MrnDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.OtherParty;
import uk.gov.hmcts.reform.sscs.ccd.domain.ProcessHearingRecordingRequest;
import uk.gov.hmcts.reform.sscs.ccd.domain.Representative;
import uk.gov.hmcts.reform.sscs.ccd.domain.RequestStatus;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsHearingRecording;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsHearingRecordingCaseData;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsHearingRecordingDetails;
import uk.gov.hmcts.reform.sscs.ccd.domain.State;
import uk.gov.hmcts.reform.sscs.ccd.domain.Venue;
import uk.gov.hmcts.reform.sscs.domain.wrapper.pdf.PdfState;
import uk.gov.hmcts.reform.sscs.model.PartyItemList;
import uk.gov.hmcts.reform.sscs.service.FooterService;

@SpringBootTest
@AutoConfigureMockMvc
class ActionHearingRecordingIt extends AbstractEventIt {

    @MockitoBean
    private FooterService footerService;

    private SscsCaseData sscsCaseData;

    @Override
    @BeforeEach
    void setup() throws IOException {
        super.setup();

        Hearing hearing1 = Hearing.builder().value(
                HearingDetails.builder().hearingId(HEARING.getValue().getHearingId()).venue(Venue.builder().name("venue 1 name").build())
                        .hearingDate("2021-01-20")
                        .time("15:15").build()).build();


        SscsHearingRecording recording1 = SscsHearingRecording.builder().value(SscsHearingRecordingDetails.builder().hearingId("1").build()).build();
        DynamicListItem selectedHearing = new DynamicListItem("1", "Venue Name 12:00:00 01 Jan 2021");
        sscsCaseData = SscsCaseData.builder()
                .ccdCaseId("1")
                .state(State.WITH_DWP)
                .interlocReviewState(InterlocReviewState.REVIEW_BY_TCW)
                .hearings(List.of(hearing1))
                .sscsHearingRecordingCaseData(SscsHearingRecordingCaseData.builder()
                        .selectHearingDetails(new DynamicList(selectedHearing, List.of(selectedHearing)))
                        .sscsHearingRecordings(List.of(recording1))
                        .build())
                .appeal(Appeal.builder()
                        .mrnDetails(MrnDetails.builder().dwpIssuingOffice("3").build())
                        .rep(Representative.builder()
                                .hasRepresentative(YES.getValue())
                                .organisation("org")
                                .build())
                        .build())
                .jointParty(JointParty.builder().hasJointParty(YES).build())
                .build();


        setJson(sscsCaseData, ACTION_HEARING_RECORDING_REQUEST);
        given(footerService.isReadablePdf(any())).willReturn(PdfState.OK);
    }



    @ParameterizedTest
    @ValueSource(strings = {"REPRESENTATIVE", "APPELLANT", "DWP", "JOINT_PARTY"})
    void midEventChangingRequestFromRefusedToGrantedReturnsWarning(PartyItemList party) throws Exception {

        setRefusedHearingsForParty(sscsCaseData, party, null);

        sscsCaseData.getSscsHearingRecordingCaseData().setProcessHearingRecordingRequest(
                getProcessHearingRecordingRequestDetails(party, false)
        );
        setJson(sscsCaseData, ACTION_HEARING_RECORDING_REQUEST);

        PreSubmitCallbackResponse<SscsCaseData> response = assertResponseOkAndGetResult(MID_EVENT);

        assertThat(response.getErrors()).isEmpty();
        assertThat(response.getWarnings()).hasSize(1);
        assertThat(response.getWarnings().iterator().next()).isEqualTo("Are you sure you want to change the request status");
    }


    @Test
    void midEventGivenCaseWithOtherPartiesAndExistingHearingRecordingRequestForSelectedHearing_thenBuildTheOtherPartyUi() throws Exception {

        sscsCaseData.getSscsHearingRecordingCaseData().setProcessHearingRecordingRequest(ProcessHearingRecordingRequest.builder()
                .hearingId(HEARING.getValue().getHearingId())
                .build());

        List<HearingRecordingRequest> otherPartyHearingRecordingReq = new ArrayList<>();

        otherPartyHearingRecordingReq.add(HearingRecordingRequest.builder().value(HearingRecordingRequestDetails.builder()
                .otherPartyId("1")
                .status(GRANTED.getLabel())
                .requestingParty(OTHER_PARTY.getCode())
                .sscsHearingRecording(SscsHearingRecordingDetails.builder().hearingId("1").build()).build()).build());

        sscsCaseData.getSscsHearingRecordingCaseData().setCitizenReleasedHearings(otherPartyHearingRecordingReq);

        List<CcdValue<OtherParty>> otherParties = List.of(buildOtherPartyWithAppointeeAndRep("1", "2", "3"));
        sscsCaseData.setOtherParties(otherParties);

        setJson(sscsCaseData, ACTION_HEARING_RECORDING_REQUEST);

        PreSubmitCallbackResponse<SscsCaseData> response = assertResponseOkAndGetResult(MID_EVENT, "selectHearing");


        assertThat(response.getErrors()).isEmpty();
        assertThat(response.getWarnings()).isEmpty();
        assertThat(response.getData().getSscsHearingRecordingCaseData().getOtherPartyHearingRecordingReqUi()).hasSize(2);
        assertThat(response.getData().getSscsHearingRecordingCaseData().getOtherPartyHearingRecordingReqUi().getFirst().getValue().getOtherPartyName()).isEqualTo("Harry Kane");
        assertThat(response.getData().getSscsHearingRecordingCaseData().getOtherPartyHearingRecordingReqUi().getFirst().getValue().getHearingRecordingStatus().getValue().getCode()).isEqualTo("Granted");
        assertThat(response.getData().getSscsHearingRecordingCaseData().getOtherPartyHearingRecordingReqUi().getFirst().getValue().getHearingRecordingStatus().getListItems()).hasSize(2);
        assertThat(response.getData().getSscsHearingRecordingCaseData().getOtherPartyHearingRecordingReqUi().get(1).getValue().getOtherPartyName()).isEqualTo("Wendy Smith - Representative");
        assertThat(response.getData().getSscsHearingRecordingCaseData().getOtherPartyHearingRecordingReqUi().get(1).getValue().getHearingRecordingStatus().getValue().getCode()).isEqualTo("");
    }

    @Test
    void aboutToStartGivenThereAreNoHearingRecordings_ReturnError() throws Exception {
        sscsCaseData.getSscsHearingRecordingCaseData().setSscsHearingRecordings(null);
        setJson(sscsCaseData, ACTION_HEARING_RECORDING_REQUEST);
        PreSubmitCallbackResponse<SscsCaseData> response = assertResponseOkAndGetResult(ABOUT_TO_START);
        assertThat(response.getErrors()).hasSize(1);
        assertThat(response.getErrors().toArray()[0]).isEqualTo("No hearing recordings on this case");
    }

    @Test
    void aboutToStartGivenThereAreMultipleHearingWithRecordings_thenAddToDynamicList() throws Exception {
        SscsHearingRecording recording1 = getHearingRecording("1");
        SscsHearingRecording recording2 = getHearingRecording("2");
        sscsCaseData.getSscsHearingRecordingCaseData().setSscsHearingRecordings(Arrays.asList(recording1, recording2));

        sscsCaseData.setHearings(Arrays.asList(Hearing.builder().value(HearingDetails.builder()
                        .hearingDate("2021-01-01").time("12:00").hearingId("1").venue(Venue.builder().name("Venue Name").build()).build()).build(),
                Hearing.builder().value(HearingDetails.builder()
                        .hearingDate("2021-02-01").time("13:00").hearingId("2").venue(Venue.builder().name("Venue Name2").build()).build()).build()));

        setJson(sscsCaseData, ACTION_HEARING_RECORDING_REQUEST);
        PreSubmitCallbackResponse<SscsCaseData> response = assertResponseOkAndGetResult(ABOUT_TO_START);

        assertThat(response.getErrors()).isEmpty();
        assertThat(response.getData().getSscsHearingRecordingCaseData().getSelectHearingDetails().getListItems()).hasSize(2);
        assertThat(response.getData().getSscsHearingRecordingCaseData().getSelectHearingDetails().getListItems().getFirst().getLabel()).isEqualTo("Venue Name2 13:00:00 01 Feb 2021");
        assertThat(response.getData().getSscsHearingRecordingCaseData().getSelectHearingDetails().getListItems().getFirst().getCode()).isEqualTo("2");
        assertThat(response.getData().getSscsHearingRecordingCaseData().getSelectHearingDetails().getListItems().get(1).getLabel()).isEqualTo("Venue Name 12:00:00 01 Jan 2021");
        assertThat(response.getData().getSscsHearingRecordingCaseData().getSelectHearingDetails().getListItems().get(1).getCode()).isEqualTo("1");
    }


    @ParameterizedTest
    @ValueSource(strings = {"appellant", "representative", "jointParty"})
    void aboutToSubmitGivenAGrantedFromRequestedCitizenHearingRecording_thenRemoveFromRequestedListAndAddToReleasedList(String party) throws Exception {
        SscsHearingRecordingDetails recording1 = SscsHearingRecordingDetails.builder().hearingId("1").build();
        HearingRecordingRequest request1 = HearingRecordingRequest.builder().value(HearingRecordingRequestDetails
                .builder().sscsHearingRecording(recording1)
                .requestingParty(party).build()).build();
        sscsCaseData.getSscsHearingRecordingCaseData().setRequestedHearings(List.of(request1));
        sscsCaseData.getSscsHearingRecordingCaseData().setProcessHearingRecordingRequest(
                getProcessHearingRecordingRequest(RequestStatus.GRANTED, "1", party));

        setJson(sscsCaseData, ACTION_HEARING_RECORDING_REQUEST);
        PreSubmitCallbackResponse<SscsCaseData> response = assertResponseOkAndGetResult(ABOUT_TO_SUBMIT);

        SscsHearingRecordingCaseData sscsHearingRecordingCaseDataResponse = response.getData()
                .getSscsHearingRecordingCaseData();
        assertThat(sscsHearingRecordingCaseDataResponse.getRequestedHearings()).as("Check RequestedHearings has been reduced").isEmpty();
        assertThat(sscsHearingRecordingCaseDataResponse.getCitizenReleasedHearings()).as("Check DwpReleasedHearings is populated").isNotEmpty();
        assertThat(sscsHearingRecordingCaseDataResponse.getCitizenReleasedHearings().getFirst().getValue()
                        .getSscsHearingRecording().getHearingId()).as("Check DwpReleasedHearings has the correct Hearing").isEqualTo("1");
        assertThat(sscsHearingRecordingCaseDataResponse.getCitizenReleasedHearings().getFirst().getValue()
                        .getDateApproved()).as("Check DwpReleasedHearings has the correct approved date").isEqualTo(LocalDate.now().toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"otherParty", "otherPartyRep"})
    void aboutToSubmitGivenAGrantedFromRequestedCitizenHearingRecordingForOtherPartyRequest_thenRemoveFromRequestedListAndAddToReleasedList(String party) throws Exception {
        SscsHearingRecordingDetails recording1 = SscsHearingRecordingDetails.builder().hearingId("1").build();
        HearingRecordingRequest request1 = HearingRecordingRequest.builder().value(HearingRecordingRequestDetails
                .builder().sscsHearingRecording(recording1)
                .requestingParty(party)
                .otherPartyId("op_id1").build()).build();
        sscsCaseData.getSscsHearingRecordingCaseData().setRequestedHearings(List.of(request1));
        sscsCaseData.getSscsHearingRecordingCaseData().setProcessHearingRecordingRequest(
                getProcessHearingRecordingRequest(RequestStatus.GRANTED, "1", party));
        sscsCaseData.getSscsHearingRecordingCaseData().setOtherPartyHearingRecordingReqUi(
                getOtherPartyHearingRecordingReqUi(RequestStatus.GRANTED, "op_id1", party));

        setJson(sscsCaseData, ACTION_HEARING_RECORDING_REQUEST);
        PreSubmitCallbackResponse<SscsCaseData> response = assertResponseOkAndGetResult(ABOUT_TO_SUBMIT);

        SscsHearingRecordingCaseData sscsHearingRecordingCaseDataResponse = response.getData()
                .getSscsHearingRecordingCaseData();
        assertThat(sscsHearingRecordingCaseDataResponse.getRequestedHearings()).as("Check RequestedHearings has been reduced").isEmpty();
        assertThat(sscsHearingRecordingCaseDataResponse.getCitizenReleasedHearings()).as("Check DwpReleasedHearings is populated").isNotEmpty();
        assertThat(sscsHearingRecordingCaseDataResponse.getCitizenReleasedHearings().getFirst().getValue()
                        .getSscsHearingRecording().getHearingId()).as("Check DwpReleasedHearings has the correct Hearing").isEqualTo("1");
        assertThat(sscsHearingRecordingCaseDataResponse.getCitizenReleasedHearings().getFirst().getValue()
                        .getDateApproved()).as("Check DwpReleasedHearings has the correct approved date").isEqualTo(LocalDate.now().toString());
        assertThat(sscsHearingRecordingCaseDataResponse.getCitizenReleasedHearings().getFirst().getValue()
                        .getOtherPartyId()).as("Check DwpReleasedHearings has the correct other party id").isEqualTo("op_id1");
    }


    @Test
    void aboutToSubmitGivenAGrantedFromRequestedDwpHearingRecording_thenRemoveFromRequestedListAndAddToReleasedListAndDwpStatusReleased() throws Exception {
        SscsHearingRecordingDetails recording1 = SscsHearingRecordingDetails.builder().hearingId("1").build();
        HearingRecordingRequest request1 = HearingRecordingRequest.builder().value(HearingRecordingRequestDetails
                .builder().sscsHearingRecording(recording1)
                .requestingParty(PartyItemList.DWP.getCode()).build()).build();
        sscsCaseData.getSscsHearingRecordingCaseData().setRequestedHearings(List.of(request1));
        sscsCaseData.getSscsHearingRecordingCaseData().setProcessHearingRecordingRequest(
                getProcessHearingRecordingRequest(RequestStatus.GRANTED, HEARING.getValue().getHearingId(),
                PartyItemList.DWP.getCode()));

        setJson(sscsCaseData, ACTION_HEARING_RECORDING_REQUEST);
        PreSubmitCallbackResponse<SscsCaseData> response = assertResponseOkAndGetResult(ABOUT_TO_SUBMIT);

        SscsHearingRecordingCaseData sscsHearingRecordingCaseDataResponse = response.getData()
                .getSscsHearingRecordingCaseData();
        assertThat(sscsHearingRecordingCaseDataResponse.getRequestedHearings()).as("Check RequestedHearings has been reduced").isEmpty();
        assertThat(sscsHearingRecordingCaseDataResponse.getDwpReleasedHearings()).as("Check DwpReleasedHearings is populated").isNotEmpty();
        assertThat(sscsHearingRecordingCaseDataResponse.getDwpReleasedHearings().getFirst().getValue()
                        .getSscsHearingRecording().getHearingId()).as("Check DwpReleasedHearings has the correct Hearing").isEqualTo("1");
        assertThat(sscsHearingRecordingCaseDataResponse.getDwpReleasedHearings().getFirst().getValue()
                        .getDateApproved()).as("Check DwpReleasedHearings has the correct approved date").isEqualTo(LocalDate.now().toString());
        assertThat(response.getData().getDwpState()).as("Check DwpState is PROCESSED").isEqualTo(DwpState.HEARING_RECORDING_PROCESSED);
    }

}
