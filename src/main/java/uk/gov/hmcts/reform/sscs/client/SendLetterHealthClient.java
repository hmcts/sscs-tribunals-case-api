package uk.gov.hmcts.reform.sscs.client;

import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(name = "sscs-send-letter-health", url = "${send-letter.url}")
public interface SendLetterHealthClient {

    @GetMapping(value = "/health", headers = "Content-Type=application/json")
    Map<String, Object> health();
}
