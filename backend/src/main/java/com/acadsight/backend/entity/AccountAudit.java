package com.acadsight.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Append-only record of security-relevant account changes. */
@Entity
@Table(name = "account_audit")
public class AccountAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long schoolId;

    // null when the command-line operator made the change
    private Long actorUserId;

    @Column(nullable = false)
    private Long targetUserId;

    @Column(nullable = false, length = 40)
    private String action;

    @Column(nullable = false)
    private LocalDateTime occurredAt;

    protected AccountAudit() {
    }

    public AccountAudit(Long schoolId, Long actorUserId, Long targetUserId, String action) {
        this.schoolId = schoolId;
        this.actorUserId = actorUserId;
        this.targetUserId = targetUserId;
        this.action = action;
        this.occurredAt = LocalDateTime.now();
    }
}
