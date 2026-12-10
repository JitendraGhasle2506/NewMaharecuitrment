package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.PayComponent;

public interface PayComponentRepository extends JpaRepository<PayComponent, Long> {
    Optional<PayComponent> findByCodeIgnoreCase(String code);

    List<PayComponent> findAllByOrderByDisplayOrderAscIdAsc();
}
