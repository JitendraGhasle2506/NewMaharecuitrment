package com.maharecruitment.gov.in.payroll.entity;

public enum CalcMethod {
    /** A fixed amount (the rule value). */
    FIXED,
    /** Percent (rule value) of the sum of the base components, INPUT or CTC. */
    PERCENT_OF_COMPONENTS,
    /** CTC minus all other earnings and employer contributions. */
    BALANCING,
    /** Slab lookup on the sum of the base components. */
    SLAB,
    /** Entered per employee as an override; the rule value is the default. */
    INPUT_MONTHLY,
    /** Safe arithmetic expression, for example MIN(0.12*(BASIC+DA),3000). */
    FORMULA
}
