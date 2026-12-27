package net.astryon.proxy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class AstryonProxyTest {
    @Test
    void bootstrapStartsWithoutThrowing() {
        assertDoesNotThrow(() -> AstryonProxy.main(new String[0]));
    }
}
