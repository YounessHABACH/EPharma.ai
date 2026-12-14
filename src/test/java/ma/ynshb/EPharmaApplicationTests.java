package ma.ynshb;

import ma.ynshb.support.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class EPharmaApplicationTests {

    @Test
    @DisplayName("application-context-loads-test")
    void contextLoads() {
    }

}
