package ma.ynshb.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Zone that defines "today" (Q6). */
class PharmacyPropertiesTest {

    @Test
    @DisplayName("clock-uses-configured-time-zone-test")
    void usesConfiguredZone() {
        // ARRANGE
        PharmacyProperties properties = new PharmacyProperties("Africa/Casablanca");

        // ACT
        Clock clock = new ClockConfig().clock(properties);

        // ASSERT
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("Africa/Casablanca"));
    }

    @ParameterizedTest
    @DisplayName("clock-falls-back-to-system-time-zone-test")
    @NullSource
    @ValueSource(strings = {"", " "})
    void fallsBackToSystemZone(String timeZone) {
        // ARRANGE
        PharmacyProperties properties = new PharmacyProperties(timeZone);

        // ACT
        ZoneId zone = properties.zoneId();

        // ASSERT
        assertThat(zone).isEqualTo(ZoneId.systemDefault());
    }

    @Test
    @DisplayName("unknown-time-zone-is-refused-test")
    void refusesUnknownZone() {
        // ARRANGE
        PharmacyProperties properties = new PharmacyProperties("Nowhere/Unknown");

        // ACT and ASSERT
        assertThatThrownBy(properties::zoneId).isInstanceOf(DateTimeException.class);
    }
}
