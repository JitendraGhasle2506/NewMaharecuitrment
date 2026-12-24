package com.maharecruitment.gov.in.payroll.service;

/** Permission codes granted to roles from the Payroll > Roles &amp; Permissions screen. */
public enum PayrollPermission {
    MASTER_VIEW("View payroll masters"),
    MASTER_MANAGE("Create and edit payroll masters (components, structures, rules, leave types, slabs, settings)"),
    SALARY_ASSIGN("Assign and revise employee salary"),
    LEAVE_BALANCE_MANAGE("Enter and edit leave balances"),
    RUN_CREATE("Generate and regenerate a payroll run"),
    RUN_VERIFY("Verify a payroll run"),
    RUN_APPROVE("Approve a payroll run"),
    RUN_LOCK("Lock a payroll run"),
    RUN_REOPEN("Reopen a verified, approved or locked run"),
    PAYSLIP_VIEW_ALL("View every employee's payslip and the register"),
    PAYSLIP_VIEW_SELF("View own payslip after the run is locked"),
    REPORT_EXPORT("Export payroll register"),
    BILL_GROUP_MANAGE("Create bill groups and add or remove their employees"),
    ARREARS_MANAGE("Enter arrears for employees"),
    ARREARS_APPROVE("Approve or reject arrears"),
    BILL_DELETE("Delete a draft or generated bill (with a reason)"),
    BILL_CANCEL("Cancel an approved or locked bill (with a reason)"),
    STATEMENT_VIEW("View the monthly salary change statement"),
    TAX_CONFIG_MANAGE("Set up income tax: financial years, slabs, rebate, surcharge and cess"),
    TAX_DECLARATION_MANAGE("Enter and submit employee income tax declarations"),
    TAX_VIEW("View income tax calculations and the income tax dashboard"),
    FORM16_MANAGE("Enter TDS challans and return receipts, and view or print Form 16 of any employee"),
    FORM16_VIEW_SELF("View and print own Form 16"),
    PERMISSION_MANAGE("Manage roles and permissions of payroll");

    private final String description;

    PayrollPermission(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}
