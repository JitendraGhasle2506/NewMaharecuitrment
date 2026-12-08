package com.maharecruitment.gov.in.payroll.web;

import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;

/** Gives every payroll page the permissions of the signed-in user so the tab bar can hide what they cannot open. */
@ControllerAdvice(basePackageClasses = PayrollNavigationAdvice.class)
public class PayrollNavigationAdvice {

    private final PayrollAccessService access;

    public PayrollNavigationAdvice(PayrollAccessService access) {
        this.access = access;
    }

    @ModelAttribute("payrollPerms")
    public Set<String> payrollPerms(Authentication authentication) {
        return access.permissionsOf(authentication).stream().map(PayrollPermission::name).collect(Collectors.toSet());
    }
}
