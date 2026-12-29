package com.acadsight.backend.service;

import com.acadsight.backend.dto.CreateStudentEnrollmentRequest;
import com.acadsight.backend.dto.PromoteStudentsRequest;
import com.acadsight.backend.dto.StudentEnrollmentResponse;
import com.acadsight.backend.entity.ClassSection;
import com.acadsight.backend.entity.EnrollmentStatus;
import com.acadsight.backend.entity.StudentEnrollment;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.InvalidRequestException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.ClassSectionRepository;
import com.acadsight.backend.repository.StudentEnrollmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Promotion (and repeating a class) is a NEW enrollment in the next academic year.
 * The old row is only marked COMPLETED.
 */
@Service
public class PromotionService {

    private final StudentEnrollmentRepository enrollmentRepository;
    private final ClassSectionRepository classSectionRepository;
    private final StudentEnrollmentService enrollmentService;

    public PromotionService(StudentEnrollmentRepository enrollmentRepository,
                            ClassSectionRepository classSectionRepository,
                            StudentEnrollmentService enrollmentService) {
        this.enrollmentRepository = enrollmentRepository;
        this.classSectionRepository = classSectionRepository;
        this.enrollmentService = enrollmentService;
    }

    @Transactional
    public List<StudentEnrollmentResponse> promote(Long schoolId, PromoteStudentsRequest request) {
        List<StudentEnrollmentResponse> created = new ArrayList<>();
        int number = 0;
        for (PromoteStudentsRequest.Item item : request.getItems()) {
            number++;
            try {
                created.add(promoteOne(schoolId, item));
            } catch (InvalidRequestException e) {
                throw new InvalidRequestException("Item " + number + ": " + e.getMessage());
            } catch (DuplicateResourceException e) {
                throw new DuplicateResourceException("Item " + number + ": " + e.getMessage());
            }
        }
        return created;
    }

    private StudentEnrollmentResponse promoteOne(Long schoolId, PromoteStudentsRequest.Item item) {
        StudentEnrollment source = enrollmentRepository
                .findByIdAndClassSection_SchoolClass_School_Id(item.getEnrollmentId(), schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Enrollment not found with ID: " + item.getEnrollmentId()));
        ClassSection target = classSectionRepository
                .findByIdAndSchoolClass_School_Id(item.getClassSectionId(), schoolId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Class section not found with ID: " + item.getClassSectionId()));

        if (source.getStatus() == EnrollmentStatus.WITHDRAWN) {
            throw new InvalidRequestException("A withdrawn enrollment cannot be promoted.");
        }
        if (target.getAcademicYear().getStartYear() != source.getAcademicYear().getStartYear() + 1) {
            throw new InvalidRequestException("The target section must be in the next academic year.");
        }
        source.setStatus(EnrollmentStatus.COMPLETED);

        CreateStudentEnrollmentRequest next = new CreateStudentEnrollmentRequest();
        next.setStudentProfileId(source.getStudent().getId());
        next.setClassSectionId(target.getId());
        next.setAcademicYearId(target.getAcademicYear().getId());
        next.setRollNumber(item.getRollNumber());
        return enrollmentService.createEnrollment(schoolId, next);
    }
}
