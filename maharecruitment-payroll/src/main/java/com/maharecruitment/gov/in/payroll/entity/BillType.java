package com.maharecruitment.gov.in.payroll.entity;

/** Kind of payroll bill. Each kind is generated, approved and paid independently of the others. */
public enum BillType {
    REGULAR("Regular", "REG"),
    SUPPLEMENTARY("Supplementary", "SUP"),
    ARREARS("Arrears", "ARR");

    private final String label;
    private final String prefix;

    BillType(String label, String prefix) {
        this.label = label;
        this.prefix = prefix;
    }

    public String label() {
        return label;
    }

    public String prefix() {
        return prefix;
    }
}
