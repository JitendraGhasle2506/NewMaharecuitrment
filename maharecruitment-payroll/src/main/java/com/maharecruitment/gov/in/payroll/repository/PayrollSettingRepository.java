package com.maharecruitment.gov.in.payroll.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.PayrollSetting;

public interface PayrollSettingRepository extends JpaRepository<PayrollSetting, String> {
}
