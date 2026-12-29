package com.acadsight.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** One same-year section change. Rows are never updated or deleted. */
@Entity
@Table(name = "enrollment_section_transfers")
public class EnrollmentSectionTransfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enrollment_id", nullable = false)
    private StudentEnrollment enrollment;

    @Column(nullable = false)
    private Long academicYearId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "from_section_id", nullable = false)
    private ClassSection fromSection;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "to_section_id", nullable = false)
    private ClassSection toSection;

    @Column(nullable = false, length = 30)
    private String fromRollNumber;

    @Column(nullable = false, length = 30)
    private String toRollNumber;

    @Column(nullable = false)
    private LocalDate effectiveDate;

    private Long transferredByUserId;

    @Column(nullable = false)
    private LocalDateTime recordedAt;

    protected EnrollmentSectionTransfer() {
    }

    public EnrollmentSectionTransfer(StudentEnrollment enrollment, ClassSection toSection, String toRollNumber,
                                     LocalDate effectiveDate, Long transferredByUserId) {
        this.enrollment = enrollment;
        this.academicYearId = enrollment.getAcademicYear().getId();
        this.fromSection = enrollment.getClassSection();
        this.fromRollNumber = enrollment.getRollNumber();
        this.toSection = toSection;
        this.toRollNumber = toRollNumber;
        this.effectiveDate = effectiveDate;
        this.transferredByUserId = transferredByUserId;
        this.recordedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getAcademicYearId() { return academicYearId; }
    public ClassSection getFromSection() { return fromSection; }
    public ClassSection getToSection() { return toSection; }
    public String getFromRollNumber() { return fromRollNumber; }
    public String getToRollNumber() { return toRollNumber; }
    public LocalDate getEffectiveDate() { return effectiveDate; }
    public Long getTransferredByUserId() { return transferredByUserId; }
    public LocalDateTime getRecordedAt() { return recordedAt; }
}
