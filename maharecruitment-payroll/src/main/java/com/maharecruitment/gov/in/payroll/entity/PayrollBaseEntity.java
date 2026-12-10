package com.maharecruitment.gov.in.payroll.entity;

import java.time.LocalDateTime;

import com.maharecruitment.gov.in.common.entity.Auditable;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import lombok.Getter;
import lombok.Setter;

/** Common audit fields and active flag for every payroll master. */
@Getter
@Setter
@MappedSuperclass
public abstract class PayrollBaseEntity extends Auditable {

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (getCreatedDate() == null) {
            setCreatedDate(now);
        }
        setUpdatedDate(now);
    }

    @PreUpdate
    void onUpdate() {
        setUpdatedDate(LocalDateTime.now());
    }
}
