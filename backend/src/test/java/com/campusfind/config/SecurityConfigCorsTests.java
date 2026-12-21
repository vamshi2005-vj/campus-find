package com.campusfind.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class SecurityConfigCorsTests {
    @Test
    void allowsLocalAndConfiguredFrontendOrigins() {
        var config = new SecurityConfig(mock(JwtAuthenticationFilter.class),
                "http://localhost:5173, http://127.0.0.1:5173, https://campusfind.pages.dev");

        var cors = config.corsConfigurationSource()
                .getCorsConfiguration(new MockHttpServletRequest());

        assertEquals(List.of("http://localhost:5173", "http://127.0.0.1:5173",
                "https://campusfind.pages.dev"), cors.getAllowedOrigins());
        assertEquals(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"), cors.getAllowedMethods());
    }
}
