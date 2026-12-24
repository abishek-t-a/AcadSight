package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateSubjectRequest;
import com.acadsight.backend.dto.SubjectResponse;
import com.acadsight.backend.entity.School;
import com.acadsight.backend.entity.Subject;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.SchoolRepository;
import com.acadsight.backend.repository.SubjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SubjectService {

    private final SubjectRepository subjectRepository;
    private final SchoolRepository schoolRepository;

    public SubjectService(SubjectRepository subjectRepository, SchoolRepository schoolRepository) {
        this.subjectRepository = subjectRepository;
        this.schoolRepository = schoolRepository;
    }

    // CREATE SUBJECT
    @Transactional
    public SubjectResponse createSubject(Long schoolId, CreateSubjectRequest request) {

        School school = schoolRepository.findById(schoolId)
                .orElseThrow(() -> new ResourceNotFoundException("School not found with ID: " + schoolId));

        String subjectName = request.getName().trim();

        boolean alreadyExists = subjectRepository.existsBySchool_IdAndName(schoolId, subjectName);

        if (alreadyExists) {
            throw new DuplicateResourceException(
                    "Subject " + subjectName + " already exists for this school."
            );
        }

        Subject subject = new Subject();
        subject.setSchool(school);
        subject.setName(subjectName);

        Subject savedSubject = subjectRepository.save(subject);

        return convertToResponse(savedSubject);
    }

    // GET ALL SUBJECTS OF A SCHOOL
    @Transactional(readOnly = true)
    public List<SubjectResponse> getSubjectsBySchool(Long schoolId) {

        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException("School not found with ID: " + schoolId);
        }

        return subjectRepository.findAllBySchool_IdOrderByNameAsc(schoolId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // GET SUBJECT BY ID
    @Transactional(readOnly = true)
    public SubjectResponse getSubjectById(Long schoolId, Long subjectId) {

        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException("School not found with ID: " + schoolId);
        }

        Subject subject = subjectRepository.findByIdAndSchool_Id(subjectId, schoolId)
                .orElseThrow(() -> new ResourceNotFoundException("Subject not found with ID: " + subjectId));

        return convertToResponse(subject);
    }

    // ENTITY TO RESPONSE DTO
    private SubjectResponse convertToResponse(Subject subject) {
        SubjectResponse response = new SubjectResponse();
        response.setId(subject.getId());
        response.setSchoolId(subject.getSchool().getId());
        response.setName(subject.getName());
        return response;
    }
}
