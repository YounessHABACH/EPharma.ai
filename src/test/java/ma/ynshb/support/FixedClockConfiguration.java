package ma.ynshb.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Replaces the application clock with one controlled by the tests. */
@TestConfiguration(proxyBeanMethods = false)
public class FixedClockConfiguration {

    /**
     * Creates the controlled clock, used by the business rules and by Bean Validation.
     *
     * @return the clock
     */
    @Bean
    @Primary
    MutableClock testClock() {
        return new MutableClock();
    }
}
