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
import com.acadsight.backend.util.NaturalOrderComparator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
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

        SchoolClass schoolClass = findClass(schoolId, classId);

        AcademicYear academicYear = findAcademicYear(schoolId, request.getAcademicYearId());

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

        SchoolClass schoolClass = findClass(schoolId, classId);

        findAcademicYear(schoolId, academicYearId);

        return classSectionRepository
                .findAllBySchoolClass_IdAndAcademicYear_Id(classId, academicYearId)
                .stream()
                .sorted(Comparator.comparing(ClassSection::getName, NaturalOrderComparator.INSTANCE))
                .map(this::convertToResponse)
                .toList();
    }

    // GET SECTION BY ID
    @Transactional(readOnly = true)
    public ClassSectionResponse getSectionById(Long schoolId, Long classId, Long sectionId) {

        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException("School not found with ID: " + schoolId);
        }

        ClassSection classSection = classSectionRepository
                .findByIdAndSchoolClass_School_Id(sectionId, schoolId)
                .filter(section -> section.getSchoolClass().getId().equals(classId))
                .orElseThrow(() -> new ResourceNotFoundException("Section not found with ID: " + sectionId));

        return convertToResponse(classSection);
    }

    private SchoolClass findClass(Long schoolId, Long classId) {
        return schoolClassRepository.findByIdAndSchool_Id(classId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found with ID: " + classId));
    }

    private AcademicYear findAcademicYear(Long schoolId, Long academicYearId) {
        return academicYearRepository.findByIdAndSchool_Id(academicYearId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Academic year not found with ID: " + academicYearId
                ));
    }

    // ENTITY TO RESPONSE DTO
    private ClassSectionResponse convertToResponse(ClassSection classSection) {
        ClassSectionResponse response = new ClassSectionResponse();
        response.setId(classSection.getId());
        response.setSchoolId(classSection.getSchoolClass().getSchool().getId());
        response.setSchoolClassId(classSection.getSchoolClass().getId());
        response.setSchoolClassName(classSection.getSchoolClass().getName());
        response.setAcademicYearId(classSection.getAcademicYear().getId());
        response.setName(classSection.getName());
        return response;
    }
}
