package ma.ynshb.config;

import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.validation.autoconfigure.ValidationConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Provides the single clock used by the business rules and by Bean Validation. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PharmacyProperties.class)
public class ClockConfig {

    /**
     * Creates the application clock.
     *
     * @param properties pharmacy settings
     * @return a clock in the pharmacy's time zone
     */
    @Bean
    public Clock clock(PharmacyProperties properties) {
        return Clock.system(properties.zoneId());
    }

    /**
     * Makes date constraints such as {@code @FutureOrPresent} use the application clock.
     *
     * @param clock application clock
     * @return the Bean Validation customizer
     */
    @Bean
    public ValidationConfigurationCustomizer clockValidationCustomizer(Clock clock) {
        return configuration -> configuration.clockProvider(() -> clock);
    }
}
