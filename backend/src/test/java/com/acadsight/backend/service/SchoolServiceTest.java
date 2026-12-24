package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateSchoolRequest;
import com.acadsight.backend.dto.SchoolResponse;
import com.acadsight.backend.dto.UpdateSchoolRequest;
import com.acadsight.backend.entity.School;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.SchoolRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SchoolServiceTest {

    @Mock
    private SchoolRepository schoolRepository;

    @InjectMocks
    private SchoolService schoolService;

    @Test
    void shouldCreateSchool() {

        CreateSchoolRequest request = new CreateSchoolRequest();
        request.setName("ABC School");
        request.setAddress("Madurai");
        request.setContactEmail("abc@gmail.com");
        request.setPhone("9876543210");

        when(schoolRepository.save(any(School.class)))
                .thenAnswer(invocation -> {
                    School school = invocation.getArgument(0);
                    ReflectionTestUtils.setField(school, "id", 1L);
                    return school;
                });

        SchoolResponse response = schoolService.createSchool(request);

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getName()).isEqualTo("ABC School");
        assertThat(response.getAddress()).isEqualTo("Madurai");

        verify(schoolRepository, times(1)).save(any(School.class));
    }

    @Test
    void shouldGetSchoolById() {

        School school = new School();
        ReflectionTestUtils.setField(school, "id", 1L);
        school.setName("ABC School");
        school.setAddress("Madurai");

        when(schoolRepository.findById(1L))
                .thenReturn(java.util.Optional.of(school));

        SchoolResponse response = schoolService.getSchoolById(1L);

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getName()).isEqualTo("ABC School");

        verify(schoolRepository).findById(1L);
    }

    @Test
    void shouldThrowExceptionWhenSchoolDoesNotExist() {

        when(schoolRepository.findById(999L))
                .thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> schoolService.getSchoolById(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("School not found with ID: 999");

        verify(schoolRepository).findById(999L);
    }

    @Test
    void shouldUpdateSchoolById() {
        School school = new School();
        ReflectionTestUtils.setField(school, "id", 1L);
        school.setName("ABCD School");
        school.setAddress("Chennai");

        UpdateSchoolRequest request = new UpdateSchoolRequest();
        request.setName("XYZ School");
        request.setAddress("Madurai");
        request.setContactEmail("xyz@gmail.com");
        request.setPhone("9876543210");

        // A fixed, known value so the assertion below compares against something real.
        LocalDateTime originalCreatedAt = LocalDateTime.of(2026, 1, 15, 9, 30);
        ReflectionTestUtils.setField(school, "createdAt", originalCreatedAt);

        when(schoolRepository.findById(1L))
                .thenReturn(java.util.Optional.of(school));

        when(schoolRepository.save(any(School.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SchoolResponse response = schoolService.updateSchool(1L, request);

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getName()).isEqualTo("XYZ School");
        assertThat(response.getAddress()).isEqualTo("Madurai");
        assertThat(response.getContactEmail()).isEqualTo("xyz@gmail.com");
        assertThat(response.getCreatedAt()).isEqualTo(originalCreatedAt);
        assertThat(school.getName()).isEqualTo("XYZ School");
        assertThat(school.getCreatedAt()).isEqualTo(originalCreatedAt);

        verify(schoolRepository).findById(1L);
        verify(schoolRepository).save(school);
    }

    @Test
    void shouldGetAllSchools() {

        School first = new School();
        ReflectionTestUtils.setField(first, "id", 1L);
        first.setName("ABC School");
        first.setAddress("Madurai");

        School second = new School();
        ReflectionTestUtils.setField(second, "id", 2L);
        second.setName("XYZ School");
        second.setAddress("Chennai");

        when(schoolRepository.findAll())
                .thenReturn(List.of(first, second));

        List<SchoolResponse> responses = schoolService.getAllSchools();

        assertThat(responses).hasSize(2);

        assertThat(responses)
                .extracting(SchoolResponse::getId, SchoolResponse::getName)
                .containsExactly(tuple(1L, "ABC School"), tuple(2L, "XYZ School"));

        verify(schoolRepository).findAll();
    }
}