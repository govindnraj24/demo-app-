package com.demo;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppTest {
    @Test
    void homeReturnsGreeting() {
        assertTrue(new App().home().startsWith("Hello"));
    }
}
