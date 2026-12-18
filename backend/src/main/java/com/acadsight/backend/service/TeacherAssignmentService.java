package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateTeacherAssignmentRequest;
import com.acadsight.backend.dto.TeacherAssignmentResponse;
import com.acadsight.backend.entity.ClassSection;
import com.acadsight.backend.entity.Subject;
import com.acadsight.backend.entity.TeacherAssignment;
import com.acadsight.backend.entity.TeacherProfile;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.ClassSectionRepository;
import com.acadsight.backend.repository.SchoolRepository;
import com.acadsight.backend.repository.SubjectRepository;
import com.acadsight.backend.repository.TeacherAssignmentRepository;
import com.acadsight.backend.repository.TeacherProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TeacherAssignmentService {

    private final TeacherAssignmentRepository assignmentRepository;
    private final TeacherProfileRepository teacherProfileRepository;
    private final SubjectRepository subjectRepository;
    private final ClassSectionRepository classSectionRepository;
    private final SchoolRepository schoolRepository;

    public TeacherAssignmentService(
            TeacherAssignmentRepository assignmentRepository,
            TeacherProfileRepository teacherProfileRepository,
            SubjectRepository subjectRepository,
            ClassSectionRepository classSectionRepository,
            SchoolRepository schoolRepository) {

        this.assignmentRepository = assignmentRepository;
        this.teacherProfileRepository = teacherProfileRepository;
        this.subjectRepository = subjectRepository;
        this.classSectionRepository = classSectionRepository;
        this.schoolRepository = schoolRepository;
    }

    // CREATE TEACHER ASSIGNMENT
    @Transactional
    public TeacherAssignmentResponse createAssignment(
            Long schoolId, CreateTeacherAssignmentRequest request) {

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

        Subject subject = subjectRepository.findById(request.getSubjectId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Subject not found with ID: " + request.getSubjectId()
                ));

        if (!subject.getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException("Subject not found for the specified school.");
        }

        ClassSection classSection = classSectionRepository.findById(request.getClassSectionId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Class section not found with ID: " + request.getClassSectionId()
                ));

        if (!classSection.getSchoolClass().getSchool().getId().equals(schoolId)) {
            throw new ResourceNotFoundException("Class section not found for the specified school.");
        }

        if (assignmentRepository.existsBySubject_IdAndClassSection_Id(
                subject.getId(), classSection.getId())) {
            throw new DuplicateResourceException(
                    "A teacher is already assigned to this subject and section."
            );
        }

        TeacherAssignment assignment = new TeacherAssignment();
        assignment.setTeacher(teacher);
        assignment.setSubject(subject);
        assignment.setClassSection(classSection);

        TeacherAssignment savedAssignment = assignmentRepository.save(assignment);

        return convertToResponse(savedAssignment);
    }

    // GET TEACHER ASSIGNMENTS BY SECTION
    @Transactional(readOnly = true)
    public List<TeacherAssignmentResponse> getAssignmentsBySection(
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

        return assignmentRepository.findAllByClassSection_Id(classSectionId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // ENTITY TO RESPONSE DTO
    private TeacherAssignmentResponse convertToResponse(TeacherAssignment assignment) {
        TeacherAssignmentResponse response = new TeacherAssignmentResponse();
        response.setId(assignment.getId());
        response.setSchoolId(assignment.getTeacher().getUser().getSchool().getId());
        response.setTeacherProfileId(assignment.getTeacher().getId());
        response.setSubjectId(assignment.getSubject().getId());
        response.setClassSectionId(assignment.getClassSection().getId());
        return response;
    }
}
