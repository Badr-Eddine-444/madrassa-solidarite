package ma.emsi.madrassa.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "jwt.secret=TestJwtSecretKeyForGatewayTests2026Madrassa!")
class GatewayApplicationTests {

    @Test
    void contextLoads() {
    }

}
