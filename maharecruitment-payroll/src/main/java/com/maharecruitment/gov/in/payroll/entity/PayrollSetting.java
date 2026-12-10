package com.maharecruitment.gov.in.payroll.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "payroll_setting")
public class PayrollSetting extends PayrollBaseEntity {

    @Id
    @Column(name = "setting_key", length = 60)
    private String key;

    @Column(name = "setting_value", nullable = false, length = 200)
    private String value;

    @Column(name = "description", length = 500)
    private String description;

    /** Comma separated allowed values; empty means free text. */
    @Column(name = "allowed_values", length = 200)
    private String allowedValues;
}
