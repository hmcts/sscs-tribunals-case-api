package uk.gov.hmcts.reform.sscs.snapshots;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.Module;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class MapperFingerprint {

    private MapperFingerprint() {
    }

    public static List<String> discoverableModules() {
        return ObjectMapper.findModules().stream()
            .map(Module::getClass)
            .map(Class::getName)
            .sorted()
            .toList();
    }

    public static Map<String, Object> of(final ObjectMapper mapper) {
        final Map<String, Object> fingerprint = new LinkedHashMap<>();
        fingerprint.put("registeredModuleIds", mapper.getRegisteredModuleIds().stream()
            .map(Objects::toString).sorted().toList());
        fingerprint.put("serializationInclusion",
            String.valueOf(mapper.getSerializationConfig().getDefaultPropertyInclusion().getValueInclusion()));
        fingerprint.put("propertyNamingStrategy", mapper.getPropertyNamingStrategy() == null
            ? "none" : mapper.getPropertyNamingStrategy().getClass().getName());

        final Map<String, Boolean> deserialization = new LinkedHashMap<>();
        for (final DeserializationFeature feature : List.of(
            DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
            DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES,
            DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY,
            DeserializationFeature.READ_UNKNOWN_ENUM_VALUES_AS_NULL,
            DeserializationFeature.READ_UNKNOWN_ENUM_VALUES_USING_DEFAULT_VALUE,
            DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE,
            DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)) {
            deserialization.put(feature.name(), mapper.isEnabled(feature));
        }
        fingerprint.put("deserialization", deserialization);

        final Map<String, Boolean> serialization = new LinkedHashMap<>();
        for (final SerializationFeature feature : List.of(
            SerializationFeature.WRITE_DATES_AS_TIMESTAMPS,
            SerializationFeature.WRITE_DURATIONS_AS_TIMESTAMPS,
            SerializationFeature.WRITE_ENUMS_USING_TO_STRING,
            SerializationFeature.FAIL_ON_EMPTY_BEANS)) {
            serialization.put(feature.name(), mapper.isEnabled(feature));
        }
        fingerprint.put("serialization", serialization);

        final Map<String, Boolean> mapperFeatures = new LinkedHashMap<>();
        for (final MapperFeature feature : List.of(
            MapperFeature.DEFAULT_VIEW_INCLUSION,
            MapperFeature.ACCEPT_CASE_INSENSITIVE_PROPERTIES,
            MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS,
            MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)) {
            mapperFeatures.put(feature.name(), mapper.isEnabled(feature));
        }
        fingerprint.put("mapper", mapperFeatures);
        return fingerprint;
    }
}
