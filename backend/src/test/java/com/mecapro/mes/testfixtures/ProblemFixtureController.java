package com.mecapro.mes.testfixtures;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController @RequestMapping("/test-fixtures")
class ProblemFixtureController {
    @PostMapping("/validation") void validate(@Valid @RequestBody NameRequest request) { }
    @RequestMapping("/conflict") void conflict() { throw new ResponseStatusException(HttpStatus.CONFLICT, "Conflict"); }
    @RequestMapping("/data-integrity") void dataIntegrity() { throw new org.springframework.dao.DataIntegrityViolationException("violates foreign key constraint fk_operations_hp on table app.operations; nested exception is org.postgresql.util.PSQLException: ERROR: insert or update on table operations violates foreign key constraint fk_operations_hp"); }
    @RequestMapping("/unexpected") void unexpected() { throw new IllegalStateException("internal SQL secret"); }
    record NameRequest(@NotBlank String name) { }
}
