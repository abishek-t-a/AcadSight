package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateClassSectionRequest;
import com.acadsight.backend.dto.ClassSectionResponse;
import com.acadsight.backend.entity.AcademicYear;
import com.acadsight.backend.entity.ClassSection;
import com.acadsight.backend.entity.SchoolClass;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.AcademicYearRepository;
import com.acadsight.backend.repository.ClassSectionRepository;
import com.acadsight.backend.repository.SchoolClassRepository;
import com.acadsight.backend.repository.SchoolRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClassSectionService {

    private final ClassSectionRepository classSectionRepository;
    private final SchoolRepository schoolRepository;
    private final SchoolClassRepository schoolClassRepository;
    private final AcademicYearRepository academicYearRepository;

    public ClassSectionService(
            ClassSectionRepository classSectionRepository,
            SchoolRepository schoolRepository,
            SchoolClassRepository schoolClassRepository,
            AcademicYearRepository academicYearRepository) {

        this.classSectionRepository = classSectionRepository;
        this.schoolRepository = schoolRepository;
        this.schoolClassRepository = schoolClassRepository;
        this.academicYearRepository = academicYearRepository;
    }

    // CREATE CLASS SECTION
    @Transactional
    public ClassSectionResponse createClassSection(
            Long schoolId, Long classId, CreateClassSectionRequest request) {

        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException("School not found with ID: " + schoolId);
        }

        SchoolClass schoolClass = schoolClassRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found with ID: " + classId));

        if (!schoolClass.getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException("Class not found for the specified school.");
        }

        AcademicYear academicYear = academicYearRepository.findById(request.getAcademicYearId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Academic year not found with ID: " + request.getAcademicYearId()
                ));

        if (!academicYear.getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException("Academic year not found for the specified school.");
        }

        String sectionName = request.getName().trim();

        boolean alreadyExists = classSectionRepository
                .existsBySchoolClass_IdAndAcademicYear_IdAndName(
                        classId, academicYear.getId(), sectionName
                );

        if (alreadyExists) {
            throw new DuplicateResourceException(
                    "Section " + sectionName + " already exists for this class and academic year."
            );
        }

        ClassSection classSection = new ClassSection();
        classSection.setSchoolClass(schoolClass);
        classSection.setAcademicYear(academicYear);
        classSection.setName(sectionName);

        ClassSection savedSection = classSectionRepository.save(classSection);

        return convertToResponse(savedSection);
    }

    // GET SECTIONS BY CLASS AND ACADEMIC YEAR
    @Transactional(readOnly = true)
    public List<ClassSectionResponse> getSectionsByClass(
            Long schoolId, Long classId, Long academicYearId) {

        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException("School not found with ID: " + schoolId);
        }

        SchoolClass schoolClass = schoolClassRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found with ID: " + classId));

        if (!schoolClass.getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException("Class not found for the specified school.");
        }

        AcademicYear academicYear = academicYearRepository.findById(academicYearId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Academic year not found with ID: " + academicYearId
                ));

        if (!academicYear.getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException("Academic year not found for the specified school.");
        }

        return classSectionRepository
                .findAllBySchoolClass_IdAndAcademicYear_IdOrderByNameAsc(classId, academicYearId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // ENTITY TO RESPONSE DTO
    private ClassSectionResponse convertToResponse(ClassSection classSection) {
        ClassSectionResponse response = new ClassSectionResponse();
        response.setId(classSection.getId());
        response.setSchoolId(classSection.getSchoolClass().getSchool().getId());
        response.setSchoolClassId(classSection.getSchoolClass().getId());
        response.setAcademicYearId(classSection.getAcademicYear().getId());
        response.setName(classSection.getName());
        return response;
    }
}
