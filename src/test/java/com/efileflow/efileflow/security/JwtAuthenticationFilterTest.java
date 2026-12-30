package com.efileflow.efileflow.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.efileflow.efileflow.enums.Role;

class JwtAuthenticationFilterTest {

    private final JwtService jwtService = new JwtService("test-secret-key-for-unit-tests-only-1234567890", 60);
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private MockFilterChain runFilterWithHeader(String headerValue) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (headerValue != null) {
            request.addHeader("Authorization", headerValue);
        }
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        return chain;
    }

    @Test
    void validTokenSetsAuthenticationWithRole() throws Exception {
        String token = jwtService.generateToken("officer1", Role.OFFICER);

        runFilterWithHeader("Bearer " + token);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(authentication);
        assertEquals("officer1", authentication.getName());
        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_OFFICER")));
    }

    @Test
    void missingHeaderLeavesRequestUnauthenticated() throws Exception {
        MockFilterChain chain = runFilterWithHeader(null);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(chain.getRequest());
    }

    @Test
    void invalidTokenLeavesRequestUnauthenticated() throws Exception {
        MockFilterChain chain = runFilterWithHeader("Bearer not-a-real-token");

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(chain.getRequest());
    }

    @Test
    void headerWithoutBearerPrefixIsIgnored() throws Exception {
        String token = jwtService.generateToken("clerk1", Role.CLERK);

        runFilterWithHeader(token);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}