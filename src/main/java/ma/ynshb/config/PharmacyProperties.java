package ma.ynshb.config;

import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * Settings of the pharmacy.
 *
 * @param timeZone identifier of the zone that defines "today", e.g. {@code Africa/Casablanca}; may be empty
 */
@ConfigurationProperties("pharmacy")
public record PharmacyProperties(String timeZone) {

    /**
     * Resolves the zone that defines "today".
     *
     * @return the configured zone, or the system zone if none is configured
     * @throws java.time.DateTimeException if the configured zone does not exist
     */
    public ZoneId zoneId() {
        return StringUtils.hasText(timeZone) ? ZoneId.of(timeZone.strip()) : ZoneId.systemDefault();
    }
}
