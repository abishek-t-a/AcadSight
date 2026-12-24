package com.acadsight.backend.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.sql.SQLException;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    public static class Body {
        @NotBlank(message = "name is required")
        @Size(min = 3, message = "name is too short")
        private String name;
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    @RestController
    static class ThrowingController {
        @GetMapping("/notfound") String notFound() { throw new ResourceNotFoundException("Thing not found with ID: 1"); }
        @GetMapping("/invalid") String invalid() { throw new InvalidRequestException("bad input"); }
        @GetMapping("/duplicate") String duplicate() { throw new DuplicateResourceException("already there"); }
        @GetMapping("/optimistic") String optimistic() { throw new OptimisticLockingFailureException("row 7 version 3"); }
        @GetMapping("/unique") String unique() {
            throw new DataIntegrityViolationException("could not execute statement [insert into secret_table]",
                    new SQLException("duplicate key value violates unique constraint \"uk_secret\"", "23505"));
        }
        @GetMapping("/exclusion") String exclusion() {
            throw new DataIntegrityViolationException("x", new SQLException("ex_teacher_assignment_no_overlap", "23P01"));
        }
        @GetMapping("/toolong") String tooLong() {
            throw new DataIntegrityViolationException("x", new SQLException("value too long", "22001"));
        }
        @GetMapping("/unmapped") String unmapped() {
            throw new DataIntegrityViolationException("x", new SQLException("weird", "99999"));
        }
        @GetMapping("/boom") String boom() { throw new IllegalStateException("password=hunter2 at Foo.java:12"); }
        @GetMapping("/typed/{id}") String typed(@PathVariable Long id) { return "x"; }
        @GetMapping("/param") String param(@RequestParam Long needed) { return "x"; }
        @PostMapping("/validated") String validated(@Valid @RequestBody Body body) { return "x"; }
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void notFoundIs404ProblemDetail() throws Exception {
        mvc.perform(get("/notfound"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Resource not found"))
                .andExpect(jsonPath("$.detail").value("Thing not found with ID: 1"));
    }

    @Test
    void invalidRequestIs400AndDuplicateIs409() throws Exception {
        mvc.perform(get("/invalid")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("bad input"));
        mvc.perform(get("/duplicate")).andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("already there"));
    }

    @Test
    void optimisticLockIs409WithoutInternals() throws Exception {
        mvc.perform(get("/optimistic"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", not(containsString("row 7"))));
    }

    @Test
    void integrityViolationsAreMappedByStateAndNeverLeakSql() throws Exception {
        mvc.perform(get("/unique")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", not(containsString("secret"))));
        mvc.perform(get("/exclusion")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", not(containsString("ex_teacher"))));
        mvc.perform(get("/toolong")).andExpect(status().isBadRequest());
        mvc.perform(get("/unmapped")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred."));
    }

    @Test
    void unexpectedExceptionIsGeneric500() throws Exception {
        mvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
                .andExpect(jsonPath("$.detail", not(containsString("hunter2"))));
    }

    @Test
    void validationErrorsKeepEveryViolationPerField() throws Exception {
        mvc.perform(post("/validated").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(2)))
                .andExpect(jsonPath("$.errors[*].field", everyItem(is("name"))))
                .andExpect(jsonPath("$.errors[*].message", containsInAnyOrder("name is required", "name is too short")));
    }

    @Test
    void malformedJsonTypeMismatchAndMissingParamAre400() throws Exception {
        mvc.perform(post("/validated").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/typed/abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/param")).andExpect(status().isBadRequest());
    }
}
