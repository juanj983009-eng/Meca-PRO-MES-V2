package com.mecapro.mes.error;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import java.io.IOException;

public class ProblemAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ApiProblemFactory factory;

    public ProblemAuthenticationEntryPoint(ApiProblemFactory factory) {
        this.factory = factory;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception) throws IOException {
        factory.writeResponse(
                request,
                response,
                HttpStatus.UNAUTHORIZED,
                ProblemCode.UNAUTHENTICATED,
                "Authentication is required"
        );
    }
}
