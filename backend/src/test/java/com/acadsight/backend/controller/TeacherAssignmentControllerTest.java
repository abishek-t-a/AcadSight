package com.acadsight.backend.controller;

import com.acadsight.backend.dto.TeacherAssignmentResponse;
import com.acadsight.backend.exception.GlobalExceptionHandler;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.service.TeacherAssignmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TeacherAssignmentControllerTest {

    private TeacherAssignmentService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = Mockito.mock(TeacherAssignmentService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new TeacherAssignmentController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    private TeacherAssignmentResponse response(long id) {
        TeacherAssignmentResponse r = new TeacherAssignmentResponse();
        r.setId(id);
        return r;
    }

    @Test
    void createReturns201WithLocationOfNewAssignment() throws Exception {
        when(service.createAssignment(eq(1L), any())).thenReturn(response(9L));

        mvc.perform(post("/api/schools/1/teacher-assignments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherProfileId\":2,\"subjectId\":3,\"classSectionId\":4,\"startDate\":\"2026-06-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/schools/1/teacher-assignments/9"));
    }

    @Test
    void createWithoutStartDateIs400AndServiceIsNotCalled() throws Exception {
        mvc.perform(post("/api/schools/1/teacher-assignments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherProfileId\":2,\"subjectId\":3,\"classSectionId\":4}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("startDate"));
        verifyNoInteractions(service);
    }

    @Test
    void getByIdUnknownIs404() throws Exception {
        when(service.getAssignmentById(1L, 77L)).thenThrow(new ResourceNotFoundException("Teacher assignment not found with ID: 77"));

        mvc.perform(get("/api/schools/1/teacher-assignments/77")).andExpect(status().isNotFound());
    }

    @Test
    void sectionEndpointPassesAsOfAndSubjectFilter() throws Exception {
        when(service.getBySection(1L, 4L, 3L, LocalDate.of(2026, 7, 1))).thenReturn(List.of(response(1L)));

        mvc.perform(get("/api/schools/1/sections/4/teacher-assignments?subjectId=3&asOf=2026-07-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));
    }

    @Test
    void reassignReturns201WithLocationOfNewRow() throws Exception {
        when(service.reassign(eq(1L), eq(5L), any())).thenReturn(response(6L));

        mvc.perform(post("/api/schools/1/teacher-assignments/5/reassign").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teacherProfileId\":2,\"startDate\":\"2026-09-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/schools/1/teacher-assignments/6"));
    }
}
