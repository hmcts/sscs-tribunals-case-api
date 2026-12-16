package uk.gov.hmcts.reform.sscs.snapshots;

import static org.assertj.core.api.Assertions.assertThat;
import static uk.gov.hmcts.reform.sscs.snapshots.SnapshotFiles.assertMatchesSnapshot;
import static uk.gov.hmcts.reform.sscs.snapshots.SnapshotFiles.canonical;

import com.fasterxml.jackson.core.Version;
import com.fasterxml.jackson.databind.cfg.PackageVersion;
import org.junit.jupiter.api.Test;

class JacksonVersionTest {

    @Test
    void jacksonDatabindIsThePinnedJackson2Version() {
        final Version databind = PackageVersion.VERSION;

        assertThat(databind.getMajorVersion()).isEqualTo(2);
        assertThat(databind.getMinorVersion()).isEqualTo(22);
        assertThat(databind.getPatchLevel()).isEqualTo(1);
    }

    @Test
    void discoverableModulesMatchBaseline() {
        assertMatchesSnapshot("jackson/discoverable-modules.json", canonical(MapperFingerprint.discoverableModules()));
    }
}
