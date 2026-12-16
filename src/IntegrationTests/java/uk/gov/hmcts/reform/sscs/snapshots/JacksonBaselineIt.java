package uk.gov.hmcts.reform.sscs.snapshots;

import static org.assertj.core.api.Assertions.assertThat;
import static uk.gov.hmcts.reform.sscs.snapshots.SnapshotFiles.assertMatchesSnapshot;
import static uk.gov.hmcts.reform.sscs.snapshots.SnapshotFiles.canonical;
import static uk.gov.hmcts.reform.sscs.snapshots.SnapshotFiles.canonicalJson;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.openfeign.support.FeignHttpMessageConverters;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;
import uk.gov.hmcts.reform.sscs.ccd.callback.Callback;
import uk.gov.hmcts.reform.sscs.ccd.deserialisation.SscsCaseCallbackDeserializer;
import uk.gov.hmcts.reform.sscs.ccd.domain.SscsCaseData;

@SpringBootTest
@TestPropertySource(locations = "classpath:config/application_it.properties")
class JacksonBaselineIt {

    private static final String CALLBACK_FIXTURE = "evidenceshare/validAppealCreatedCallback.json";
    private static final String UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    @Autowired
    private ObjectMapper springObjectMapper;

    @Autowired
    private SscsCaseCallbackDeserializer deserializer;

    @Autowired
    private RequestMappingHandlerAdapter handlerAdapter;

    @Autowired
    private FeignHttpMessageConverters feignHttpMessageConverters;

    @Autowired
    private Map<String, RestTemplate> restTemplates;

    @Test
    void springContextMapperMatchesBaseline() {
        assertMatchesSnapshot("jackson/spring-context-mapper.json", canonical(MapperFingerprint.of(springObjectMapper)));
    }

    @Test
    void callbackRoundTripMatchesBaseline() throws IOException {
        final String json = new String(Objects.requireNonNull(getClass().getClassLoader()
            .getResourceAsStream(CALLBACK_FIXTURE)).readAllBytes(), StandardCharsets.UTF_8);

        final Callback<SscsCaseData> callback = deserializer.deserialize(json);

        assertMatchesSnapshot("jackson/callback-round-trip.json",
            canonicalJson(springObjectMapper.writeValueAsString(callback.getCaseDetails().getCaseData()))
                .replaceAll(UUID_PATTERN, "<uuid>"));
    }

    @Test
    void jsonConvertersUseJackson2() {
        assertThat(firstJsonConverter(handlerAdapter.getMessageConverters()))
            .isInstanceOf(MappingJackson2HttpMessageConverter.class);
        assertThat(firstJsonConverter(feignHttpMessageConverters.getConverters()))
            .isInstanceOf(MappingJackson2HttpMessageConverter.class);
        assertThat(restTemplates).isNotEmpty();
        restTemplates.forEach((name, restTemplate) -> assertThat(firstJsonConverter(restTemplate.getMessageConverters()))
            .as(name)
            .isInstanceOf(MappingJackson2HttpMessageConverter.class));
    }

    private static HttpMessageConverter<?> firstJsonConverter(final List<HttpMessageConverter<?>> converters) {
        return converters.stream()
            .filter(converter -> converter.canWrite(Map.class, MediaType.APPLICATION_JSON))
            .findFirst()
            .orElseThrow();
    }
}
