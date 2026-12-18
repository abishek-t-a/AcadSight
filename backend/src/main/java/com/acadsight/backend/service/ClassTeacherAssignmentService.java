package com.acadsight.backend.service;

import com.acadsight.backend.dto.ClassTeacherAssignmentResponse;
import com.acadsight.backend.dto.CreateClassTeacherAssignmentRequest;
import com.acadsight.backend.entity.ClassSection;
import com.acadsight.backend.entity.ClassTeacherAssignment;
import com.acadsight.backend.entity.TeacherProfile;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.ClassSectionRepository;
import com.acadsight.backend.repository.ClassTeacherAssignmentRepository;
import com.acadsight.backend.repository.SchoolRepository;
import com.acadsight.backend.repository.TeacherProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClassTeacherAssignmentService {

    private final ClassTeacherAssignmentRepository assignmentRepository;
    private final TeacherProfileRepository teacherProfileRepository;
    private final ClassSectionRepository classSectionRepository;
    private final SchoolRepository schoolRepository;

    public ClassTeacherAssignmentService(
            ClassTeacherAssignmentRepository assignmentRepository,
            TeacherProfileRepository teacherProfileRepository,
            ClassSectionRepository classSectionRepository,
            SchoolRepository schoolRepository) {

        this.assignmentRepository = assignmentRepository;
        this.teacherProfileRepository = teacherProfileRepository;
        this.classSectionRepository = classSectionRepository;
        this.schoolRepository = schoolRepository;
    }

    // ASSIGN OR REPLACE CLASS TEACHER
    @Transactional
    public ClassTeacherAssignmentResponse assignClassTeacher(
            Long schoolId, CreateClassTeacherAssignmentRequest request) {

        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException("School not found with ID: " + schoolId);
        }

        TeacherProfile teacher = teacherProfileRepository.findById(request.getTeacherProfileId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Teacher profile not found with ID: " + request.getTeacherProfileId()
                ));

        if (!teacher.getUser().getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException("Teacher not found for the specified school.");
        }

        ClassSection classSection = classSectionRepository.findById(request.getClassSectionId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Class section not found with ID: " + request.getClassSectionId()
                ));

        if (!classSection.getSchoolClass().getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException("Class section not found for the specified school.");
        }

        ClassTeacherAssignment assignment = assignmentRepository
                .findByClassSection_Id(classSection.getId())
                .orElseGet(ClassTeacherAssignment::new);

        assignment.setTeacher(teacher);
        assignment.setClassSection(classSection);

        ClassTeacherAssignment savedAssignment = assignmentRepository.save(assignment);

        return convertToResponse(savedAssignment);
    }

    // GET CLASS TEACHER BY SECTION
    @Transactional(readOnly = true)
    public ClassTeacherAssignmentResponse getClassTeacherBySection(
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

        ClassTeacherAssignment assignment = assignmentRepository
                .findByClassSection_Id(classSectionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No class teacher assigned to section ID: " + classSectionId
                ));

        return convertToResponse(assignment);
    }

    // ENTITY TO RESPONSE DTO
    private ClassTeacherAssignmentResponse convertToResponse(ClassTeacherAssignment assignment) {
        ClassTeacherAssignmentResponse response = new ClassTeacherAssignmentResponse();
        response.setId(assignment.getId());
        response.setSchoolId(assignment.getTeacher().getUser().getSchool().getId());
        response.setTeacherProfileId(assignment.getTeacher().getId());
        response.setClassSectionId(assignment.getClassSection().getId());
        return response;
    }
}
