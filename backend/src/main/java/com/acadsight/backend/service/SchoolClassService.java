package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateSchoolClassRequest;
import com.acadsight.backend.dto.SchoolClassResponse;
import com.acadsight.backend.entity.School;
import com.acadsight.backend.entity.SchoolClass;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.SchoolClassRepository;
import com.acadsight.backend.repository.SchoolRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SchoolClassService {

    private final SchoolClassRepository schoolClassRepository;
    private final SchoolRepository schoolRepository;

    public SchoolClassService(
            SchoolClassRepository schoolClassRepository,
            SchoolRepository schoolRepository) {

        this.schoolClassRepository = schoolClassRepository;
        this.schoolRepository = schoolRepository;
    }

    // CREATE SCHOOL CLASS
    @Transactional
    public SchoolClassResponse createSchoolClass(
            Long schoolId,
            CreateSchoolClassRequest request) {

        School school = schoolRepository.findById(schoolId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "School not found with ID: " + schoolId
                        )
                );

        String className = request.getName().trim();

        boolean alreadyExists =
                schoolClassRepository.existsBySchool_IdAndName(
                        schoolId, className
                );

        if (alreadyExists) {
            throw new DuplicateResourceException(
                    "Class " + className + " already exists for this school."
            );
        }

        SchoolClass schoolClass = new SchoolClass();

        schoolClass.setSchool(school);
        schoolClass.setName(className);

        SchoolClass savedSchoolClass = schoolClassRepository.save(schoolClass);

        return convertToResponse(savedSchoolClass);
    }

    // GET ALL CLASSES OF A SCHOOL
    @Transactional(readOnly = true)
    public List<SchoolClassResponse> getClassesBySchool(Long schoolId) {

        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException(
                    "School not found with ID: " + schoolId
            );
        }

        return schoolClassRepository
                .findAllBySchool_IdOrderByNameAsc(schoolId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // GET CLASS BY ID
    @Transactional(readOnly = true)
    public SchoolClassResponse getSchoolClassById(
            Long schoolId,
            Long classId) {

        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException(
                    "School not found with ID: " + schoolId
            );
        }

        SchoolClass schoolClass = schoolClassRepository.findById(classId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Class not found with ID: " + classId
                        )
                );

        if (!schoolClass.getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException(
                    "Class not found for the specified school."
            );
        }

        return convertToResponse(schoolClass);
    }

    // ENTITY TO RESPONSE DTO
    private SchoolClassResponse convertToResponse(SchoolClass schoolClass) {

        SchoolClassResponse response = new SchoolClassResponse();

        response.setId(schoolClass.getId());
        response.setSchoolId(schoolClass.getSchool().getId());
        response.setName(schoolClass.getName());

        return response;
    }
}
