package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateStudentEnrollmentRequest;
import com.acadsight.backend.dto.StudentEnrollmentResponse;
import com.acadsight.backend.entity.AcademicYear;
import com.acadsight.backend.entity.ClassSection;
import com.acadsight.backend.entity.StudentEnrollment;
import com.acadsight.backend.entity.StudentProfile;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.AcademicYearRepository;
import com.acadsight.backend.repository.ClassSectionRepository;
import com.acadsight.backend.repository.SchoolRepository;
import com.acadsight.backend.repository.StudentEnrollmentRepository;
import com.acadsight.backend.repository.StudentProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StudentEnrollmentService {

    private final StudentEnrollmentRepository enrollmentRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final ClassSectionRepository classSectionRepository;
    private final AcademicYearRepository academicYearRepository;
    private final SchoolRepository schoolRepository;

    public StudentEnrollmentService(
            StudentEnrollmentRepository enrollmentRepository,
            StudentProfileRepository studentProfileRepository,
            ClassSectionRepository classSectionRepository,
            AcademicYearRepository academicYearRepository,
            SchoolRepository schoolRepository) {

        this.enrollmentRepository = enrollmentRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.classSectionRepository = classSectionRepository;
        this.academicYearRepository = academicYearRepository;
        this.schoolRepository = schoolRepository;
    }

    // CREATE STUDENT ENROLLMENT
    @Transactional
    public StudentEnrollmentResponse createEnrollment(
            Long schoolId, CreateStudentEnrollmentRequest request) {

        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException("School not found with ID: " + schoolId);
        }

        StudentProfile student = studentProfileRepository.findById(request.getStudentProfileId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Student profile not found with ID: " + request.getStudentProfileId()
                ));

        if (!student.getUser().getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException("Student not found for the specified school.");
        }

        ClassSection classSection = classSectionRepository.findById(request.getClassSectionId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Class section not found with ID: " + request.getClassSectionId()
                ));

        if (!classSection.getSchoolClass().getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException("Class section not found for the specified school.");
        }

        AcademicYear academicYear = academicYearRepository.findById(request.getAcademicYearId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Academic year not found with ID: " + request.getAcademicYearId()
                ));

        if (!academicYear.getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException("Academic year not found for the specified school.");
        }

        if (!classSection.getAcademicYear().getId().equals(academicYear.getId())) {
            throw new IllegalArgumentException(
                    "Academic year does not match the class section's academic year."
            );
        }

        boolean alreadyEnrolled = enrollmentRepository
                .existsByStudent_IdAndAcademicYear_Id(student.getId(), academicYear.getId());

        if (alreadyEnrolled) {
            throw new DuplicateResourceException(
                    "Student already has an enrollment for this academic year."
            );
        }

        String rollNumber = request.getRollNumber().trim();

        boolean rollNumberExists = enrollmentRepository
                .existsByClassSection_IdAndRollNumber(classSection.getId(), rollNumber);

        if (rollNumberExists) {
            throw new DuplicateResourceException(
                    "Roll number " + rollNumber + " is already assigned in this section."
            );
        }

        StudentEnrollment enrollment = new StudentEnrollment();
        enrollment.setStudent(student);
        enrollment.setClassSection(classSection);
        enrollment.setAcademicYear(academicYear);
        enrollment.setRollNumber(rollNumber);

        StudentEnrollment savedEnrollment = enrollmentRepository.save(enrollment);

        return convertToResponse(savedEnrollment);
    }

    // GET STUDENTS BY CLASS SECTION
    @Transactional(readOnly = true)
    public List<StudentEnrollmentResponse> getEnrollmentsBySection(
            Long schoolId, Long classSectionId) {

        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException("School not found with ID: " + schoolId);
        }

        ClassSection classSection = classSectionRepository.findById(classSectionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Class section not found with ID: " + classSectionId
                ));

        if (!classSection.getSchoolClass().getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException("Class section not found for the specified school.");
        }

        return enrollmentRepository.findAllByClassSection_IdOrderByRollNumberAsc(classSectionId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // ENTITY TO RESPONSE DTO
    private StudentEnrollmentResponse convertToResponse(StudentEnrollment enrollment) {
        StudentEnrollmentResponse response = new StudentEnrollmentResponse();
        response.setId(enrollment.getId());
        response.setStudentProfileId(enrollment.getStudent().getId());
        response.setSchoolId(enrollment.getStudent().getUser().getSchool().getId());
        response.setClassSectionId(enrollment.getClassSection().getId());
        response.setAcademicYearId(enrollment.getAcademicYear().getId());
        response.setRollNumber(enrollment.getRollNumber());
        response.setStatus(enrollment.getStatus());
        response.setEnrolledAt(enrollment.getEnrolledAt());
        return response;
    }
}
