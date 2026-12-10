package com.acadsight.backend.service;

import com.acadsight.backend.dto.AcademicYearResponse;
import com.acadsight.backend.dto.CreateAcademicYearRequest;
import com.acadsight.backend.entity.AcademicYear;
import com.acadsight.backend.entity.School;
import com.acadsight.backend.exception.DuplicateResourceException;
import com.acadsight.backend.exception.InvalidRequestException;
import com.acadsight.backend.exception.ResourceNotFoundException;
import com.acadsight.backend.repository.AcademicYearRepository;
import com.acadsight.backend.repository.SchoolRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@Service
public class AcademicYearService {

    private final AcademicYearRepository academicYearRepository;
    private final SchoolRepository schoolRepository;

    public AcademicYearService(
            AcademicYearRepository academicYearRepository,
            SchoolRepository schoolRepository) {
        this.academicYearRepository = academicYearRepository;
        this.schoolRepository = schoolRepository;
    }

    // CREATE ACADEMIC YEAR

    @Transactional
    public AcademicYearResponse createAcademicYear(
            Long schoolId,
            CreateAcademicYearRequest request) {

        School school = schoolRepository.findById(schoolId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "School not found with ID: " + schoolId
                        )
                );

        Integer startYear = request.getStartYear();
        Integer endYear = request.getEndYear();
        LocalDate startDate = request.getStartDate();
        LocalDate endDate = request.getEndDate();

        validateAcademicYear(
                startYear, endYear, startDate, endDate
        );

        boolean alreadyExists =
                academicYearRepository
                        .existsBySchool_IdAndStartYearAndEndYear(
                                schoolId, startYear, endYear
                        );

        if (alreadyExists) {
            throw new DuplicateResourceException(
                    "Academic year " + startYear + "-" + endYear
                            + " already exists for this school."
            );
        }

        AcademicYear academicYear = new AcademicYear();

        academicYear.setSchool(school);
        academicYear.setStartYear(startYear);
        academicYear.setEndYear(endYear);
        academicYear.setStartDate(startDate);
        academicYear.setEndDate(endDate);

        AcademicYear savedAcademicYear =
                academicYearRepository.save(academicYear);

        // Automatically activate only the first academic year.
        if (school.getCurrentAcademicYear() == null) {
            school.setCurrentAcademicYear(savedAcademicYear);
            schoolRepository.save(school);
        }

        return convertToResponse(savedAcademicYear);
    }

    // GET ALL ACADEMIC YEARS OF A SCHOOL
    @Transactional(readOnly = true)
    public List<AcademicYearResponse> getAcademicYearsBySchool(
            Long schoolId) {

        if (!schoolRepository.existsById(schoolId)) {
            throw new ResourceNotFoundException(
                    "School not found with ID: " + schoolId
            );
        }

        return academicYearRepository
                .findAllBySchool_IdOrderByStartYearAsc(schoolId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // SET CURRENT ACADEMIC YEAR
    @Transactional
    public AcademicYearResponse setCurrentAcademicYear(
            Long schoolId, Long academicYearId) {

        School school = schoolRepository.findById(schoolId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "School not found with ID: " + schoolId
                        )
                );

        AcademicYear academicYear =
                academicYearRepository.findById(academicYearId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Academic year not found with ID: "
                                                + academicYearId
                                )
                        );

        if (!Objects.equals(
                academicYear.getSchool().getId(), schoolId)) {

            throw new InvalidRequestException(
                    "Academic year does not belong to the specified school."
            );
        }

        school.setCurrentAcademicYear(academicYear);
        schoolRepository.save(school);

        return convertToResponse(academicYear);
    }

    // GET CURRENT ACADEMIC YEAR
    @Transactional(readOnly = true)
    public AcademicYearResponse getCurrentAcademicYear(Long schoolId) {

        School school = schoolRepository.findById(schoolId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "School not found with ID: " + schoolId
                        )
                );

        AcademicYear currentAcademicYear =
                school.getCurrentAcademicYear();

        if (currentAcademicYear == null) {
            throw new ResourceNotFoundException(
                    "No current academic year configured for this school."
            );
        }

        return convertToResponse(currentAcademicYear);
    }

    // VALIDATE ACADEMIC YEAR DETAILS
    private void validateAcademicYear(
            Integer startYear,
            Integer endYear,
            LocalDate startDate,
            LocalDate endDate) {

        if (startYear == null || endYear == null
                || startDate == null || endDate == null) {
            throw new InvalidRequestException(
                    "Academic year details cannot contain null values."
            );
        }

        if (endYear != startYear + 1) {
            throw new InvalidRequestException(
                    "End year must be exactly one year after start year."
            );
        }

        if (!startDate.isBefore(endDate)) {
            throw new InvalidRequestException(
                    "Start date must be before end date."
            );
        }

        if (startDate.getYear() != startYear
                || endDate.getYear() != endYear) {
            throw new InvalidRequestException(
                    "Academic year dates must match the specified start and end years."
            );
        }
    }

    // ENTITY TO RESPONSE DTO
    private AcademicYearResponse convertToResponse(
            AcademicYear academicYear) {

        AcademicYearResponse response = new AcademicYearResponse();

        response.setId(academicYear.getId());
        response.setSchoolId(academicYear.getSchool().getId());
        response.setStartYear(academicYear.getStartYear());
        response.setEndYear(academicYear.getEndYear());
        response.setStartDate(academicYear.getStartDate());
        response.setEndDate(academicYear.getEndDate());
        response.setCreatedAt(academicYear.getCreatedAt());

        return response;
    }
}
