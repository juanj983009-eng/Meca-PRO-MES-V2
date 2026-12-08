package com.mecapro.mes.error;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;

public class ProblemAccessDeniedHandler implements AccessDeniedHandler {

    private final ApiProblemFactory factory;

    public ProblemAccessDeniedHandler(ApiProblemFactory factory) {
        this.factory = factory;
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException exception) throws IOException {
        factory.writeResponse(
                request,
                response,
                HttpStatus.FORBIDDEN,
                ProblemCode.ACCESS_DENIED,
                "Access is denied"
        );
    }
}
