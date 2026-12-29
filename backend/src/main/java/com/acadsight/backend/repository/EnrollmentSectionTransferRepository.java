package com.acadsight.backend.repository;

import com.acadsight.backend.entity.EnrollmentSectionTransfer;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnrollmentSectionTransferRepository extends JpaRepository<EnrollmentSectionTransfer, Long> {

    @EntityGraph(attributePaths = {"fromSection", "toSection"})
    List<EnrollmentSectionTransfer> findAllByEnrollment_IdOrderByEffectiveDateAscIdAsc(Long enrollmentId);

    Optional<EnrollmentSectionTransfer> findFirstByEnrollment_IdOrderByEffectiveDateDescIdDesc(Long enrollmentId);
}
