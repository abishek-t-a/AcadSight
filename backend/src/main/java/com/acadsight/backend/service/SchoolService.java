package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateSchoolRequest;
import com.acadsight.backend.dto.UpdateSchoolRequest;
import com.acadsight.backend.dto.SchoolResponse;
import com.acadsight.backend.entity.School;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.SchoolRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class SchoolService {

    private final SchoolRepository schoolRepository;

    public SchoolService(SchoolRepository schoolRepository) {
        this.schoolRepository = schoolRepository;
    }

    // CREATE
    public SchoolResponse createSchool(CreateSchoolRequest request) {
        School school = new School();

        school.setName(request.getName());
        school.setAddress(request.getAddress());
        school.setContactEmail(request.getContactEmail());
        school.setPhone(request.getPhone());

        School savedSchool = schoolRepository.save(school);

        return convertToResponse(savedSchool);
    }

    // READ ALL
    @Transactional(readOnly = true)
    public List<SchoolResponse> getAllSchools() {

        return schoolRepository.findAll()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // READ BY ID
    @Transactional(readOnly = true)
    public SchoolResponse getSchoolById(Long id) {
        School school = schoolRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("School not found with ID: " + id)
                );

        return convertToResponse(school);
    }

    // UPDATE
    public SchoolResponse updateSchool(Long id, UpdateSchoolRequest request) {
        School school = schoolRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("School not found with ID: " + id)
                );

        school.setName(request.getName());
        school.setAddress(request.getAddress());
        school.setContactEmail(request.getContactEmail());
        school.setPhone(request.getPhone());

        School updatedSchool = schoolRepository.save(school);

        return convertToResponse(updatedSchool);
    }

    // ENTITY TO RESPONSE DTO
    private SchoolResponse convertToResponse(School school) {
        SchoolResponse response = new SchoolResponse();

        response.setId(school.getId());
        response.setName(school.getName());
        response.setAddress(school.getAddress());
        response.setContactEmail(school.getContactEmail());
        response.setPhone(school.getPhone());
        response.setCreatedAt(school.getCreatedAt());

        return response;
    }
}
