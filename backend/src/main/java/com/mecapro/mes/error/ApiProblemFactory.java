package com.mecapro.mes.error;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Locale;

public class ApiProblemFactory {

    private final Clock clock;
    private final ObjectMapper objectMapper;

    public ApiProblemFactory() {
        this(Clock.systemUTC(), JsonMapper.builder().build());
    }

    public ApiProblemFactory(Clock clock) {
        this(clock, JsonMapper.builder().build());
    }

    public ApiProblemFactory(ObjectMapper objectMapper) {
        this(Clock.systemUTC(), objectMapper);
    }

    public ApiProblemFactory(Clock clock, ObjectMapper objectMapper) {
        this.clock = clock;
        this.objectMapper = objectMapper;
    }

    public ProblemDetail create(HttpStatusCode status, ProblemCode code, String detail, URI instance) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("urn:mecapro:problem:" + code.name().toLowerCase(Locale.ROOT).replace('_', '-')));
        problem.setInstance(instance);
        problem.setProperty("code", code.name());
        problem.setProperty("timestamp", clock.instant().toString());
        return problem;
    }

    public void writeResponse(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            ProblemCode code,
            String detail) throws IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        ProblemDetail problem = create(status, code, detail, URI.create(request.getRequestURI()));
        objectMapper.writeValue(response.getWriter(), problem);
    }
}
