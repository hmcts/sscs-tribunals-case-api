package uk.gov.hmcts.reform.sscs.callback;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import uk.gov.hmcts.reform.sscs.ccd.callback.CallbackType;
import uk.gov.hmcts.reform.sscs.ccd.callback.PreSubmitCallbackResponse;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;

@SpringBootTest
@AutoConfigureMockMvc
class ConfidentialityConfirmedIt extends AbstractEventIt {

    @Override
    @BeforeEach
    void setup() throws IOException {
        setup("callback/confidentialityConfirmedMidEventMissingConfidentiality.json");
    }

    @Test
    void callToMidEventHandler_returnsErrorWhenConfidentialityMissing() throws Exception {
        PreSubmitCallbackResponse<SscsCaseData> result = assertResponseOkAndGetResult(CallbackType.MID_EVENT);

        assertThat(result.getErrors()).contains("Confidentiality for all parties must be determined to either Yes or No.");
    }
}
