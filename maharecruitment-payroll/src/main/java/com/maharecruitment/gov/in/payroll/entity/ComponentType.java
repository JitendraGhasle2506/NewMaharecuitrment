package com.maharecruitment.gov.in.payroll.entity;

public enum ComponentType {
    /** Paid to the employee and part of gross. */
    EARNING,
    /** Reduces net pay. */
    DEDUCTION,
    /** Part of CTC but not paid in hand, for example employer PF. */
    EMPLOYER_CONTRIBUTION
}
