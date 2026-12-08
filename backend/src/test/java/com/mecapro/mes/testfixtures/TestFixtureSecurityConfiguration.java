package com.mecapro.mes.testfixtures;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
@TestConfiguration public class TestFixtureSecurityConfiguration {
    @Bean @Order(1) SecurityFilterChain fixtureSecurityFilterChain(HttpSecurity http) throws Exception {
        return http.securityMatcher("/test-fixtures/**").authorizeHttpRequests(a -> a.anyRequest().permitAll()).build();
    }
}
