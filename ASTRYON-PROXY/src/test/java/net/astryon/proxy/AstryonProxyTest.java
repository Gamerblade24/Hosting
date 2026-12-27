package net.astryon.proxy;

import org.junit.jupiter.api.Test;
import java.util.Properties;
import static org.junit.jupiter.api.Assertions.*;

class AstryonProxyTest {
    @Test
    void usesDefaultPortWhenUnset() {
        assertEquals(25565, AstryonProxy.integer(new Properties(), "proxy.bind-port", 25565));
    }

    @Test
    void parsesConfiguredPort() {
        Properties config = new Properties();
        config.setProperty("proxy.bind-port", "25570");
        assertEquals(25570, AstryonProxy.integer(config, "proxy.bind-port", 25565));
    }

    @Test
    void rejectsOutOfRangePort() {
        Properties config = new Properties();
        config.setProperty("proxy.bind-port", "70000");
        assertThrows(IllegalArgumentException.class,
                () -> AstryonProxy.integer(config, "proxy.bind-port", 25565));
    }
}
