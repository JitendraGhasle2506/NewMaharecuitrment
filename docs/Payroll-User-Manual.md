# MahaIT Payroll Management: User Manual

Audience: HR, accounts and approving officers who run the monthly MAHAIT payroll.

> **Screenshots:** each section has a `[Screenshot: ...]` placeholder. Open the screen named in it, take a screenshot and paste it in. Screens are reached from the **MahaIT Payroll Management** menu; the numbered buttons at the top of every payroll screen are the steps below.

---

## 1. What the application does

Payroll is generated once a month for MAHAIT employees from their attendance, salary structure and extra components. A monthly bill moves through four statuses:

| Status | Meaning | Who moves it on |
|---|---|---|
| **DRAFT** | Generated, can be checked and regenerated | Verifier |
| **VERIFIED** | Checked against warnings and errors | Approver |
| **APPROVED** | Approved for payment | Locker |
| **LOCKED** | Final. Employees can now see their payslips | (end) |

A bill that is withdrawn after approval becomes **CANCELLED**.

### Who can do what (permissions)

What you see depends on your role. Buttons and tabs you do not have permission for are hidden.

| Permission | Allows |
|---|---|
| View payroll masters / Create and edit masters | Steps 1-7 |
| Create bill groups | Bill groups |
| Assign and revise employee salary | Assign components, Component grid |
| Enter and edit leave balances | Leave balances |
| Generate a payroll run | Generate / Regenerate |
| Verify / Approve / Lock a run | The matching button on the run page |
| Reopen a run | Reopen button |
| View every payslip and the register | Payroll runs, payslips |
| Export payroll register | Download CSV |
| Enter arrears / Approve arrears | Arrears screen |
| Delete a bill / Cancel a bill | Delete, Cancel |
| View salary change statement | Salary change |
| Manage roles and permissions | Roles & permissions |

`ROLE_ADMIN` and `ROLE_MAHAIT_ADMIN` always hold every permission.

---

## 2. Logging in and opening Payroll

1. Log in with your user ID and password.
2. In the left menu choose **MahaIT Payroll Management**.
3. The **Payroll runs** screen opens. The numbered step buttons at the top take you to every other screen.

`[Screenshot: payroll home with the step buttons]`

The steps are grouped as:
- **Step 1, Set up the rules (once):** Components, Structures, Structure rules, Slabs, Leave types, Leave policies, Pay rules.
- **Step 2, Set up the employees:** Bill groups, Assign components, Component grid, Leave balances.
- **Step 3, Every month:** Arrears, Payroll runs, Salary change.
- **Administration:** Roles & permissions.

---

## 3. One-time setup (Step 1)

Done by the payroll administrator, then rarely changed. Each screen is a list with an add/edit form; use **Save** to create or update, and the **toggle** button to activate or deactivate a record.

| # | Screen | What to enter |
|---|---|---|
| 1 | **Components** | Every pay item: Basic, DA, HRA, PF, Professional Tax, etc. Mark whether it is an earning, a deduction or an employer contribution. |
| 2 | **Structures** | A named salary structure (for example *MAHAIT Standard*) that groups components. |
| 3 | **Structure rules** | How each component in a structure is calculated (fixed amount, percentage of another component, balance of CTC). |
| 4 | **Slabs** | Amount ranges, used for items such as Professional Tax. |
| 5 | **Leave types** | Types of leave recognised by payroll. |
| 6 | **Leave policies** | How each leave type affects pay. |
| 7 | **Pay rules** | Global settings (see below). |

`[Screenshot: Components list and form]`

### Pay rules (Step 1, item 7)

| Setting | Effect |
|---|---|
| `DAYS_BASIS` | Whether the month is divided by calendar days or working days |
| `AMOUNT_DECIMALS` | Number of decimals amounts are rounded to |
| `AUTO_ADJUST_ABSENT` | Whether leave balance is used automatically to cover absent days |
| `LEAVE_FALLBACK` | Whether a leave policy falls back to another leave type |
| `REQUIRE_MONTH_END` | Whether payroll can be generated only after the month has ended |

The settings in force are printed on every run ("Rules used:").

`[Screenshot: Pay rules]`

---

## 4. Setting up employees (Step 2)

### 4.1 Bill groups
A bill group is a named set of employees billed together (Regular, Supplementary, Arrears or any group HR needs). Without any group, the Regular bill covers every MAHAIT employee.

1. Open **Bill groups**.
2. Enter **Name**, **Bill type** and optional **Description**, then click **Create group**.
3. Click **Employees** on the group to add or remove members. Use **Sync** to bring in employees automatically, and **Remove selected** to take several out.
4. Use **Edit** or **Deactivate** as needed.

`[Screenshot: Bill groups list]`  `[Screenshot: Bill group members]`

### 4.2 Assign components (one employee)
1. Open **Assign components**.
2. Pick the employee.
3. Tick the components that employee receives and enter an amount for each.
4. Click **Preview** to check, then **Save**.

Only that employee's run and payslip are affected. A component already calculated by the employee's salary structure is not paid twice.

`[Screenshot: Assign components]`

### 4.3 Component grid (many employees)
1. Open **Component grid**.
2. Choose the components and the period.
3. Enter an amount against each employee who should receive it. Employees left blank get nothing.
4. Click **Preview**, then **Save**.

`[Screenshot: Employee component grid]`

### 4.4 Leave balances
Open **Leave balances** to enter or edit each employee's leave balance per leave type.

---

## 5. Every month (Step 3)

### 5.1 Arrears (only when something is owed for earlier months)
1. Open **Arrears**.
2. Select the **Employee** and **Salary component**.
3. Enter **From month** and **To month**.
4. Enter the **Monthly difference** (amount is months x difference), or a **Total amount** to override.
5. Enter a **Reason** and click **Add arrears**.
6. The approving officer clicks **Approve** (or **Reject**) on each entry. Only approved entries are paid, once each.
7. To pay them, generate an Arrears bill (section 5.2) using a bill group of type Arrears.

`[Screenshot: Arrears]`

### 5.2 Generate the payroll run
1. Open **Payroll runs**.
2. Choose the **Month** and **Year**.
3. Choose the **Bill group** (if groups exist). The note under it tells you how many employees will be included.
4. Click **Generate / regenerate**.

Regenerating replaces the draft of that bill. An approved or locked bill must be reopened or cancelled first. A component already paid to an employee for that month by another bill is never paid again.

`[Screenshot: Payroll runs with the generate form]`

### 5.3 Check the run
Click **Open** on the run.

- The summary shows **Employees**, **Errors**, **Gross earned** and **Net payable**.
- Each employee row shows attendance (Present, W/O, Hol, Tour, CO, Leave adj, Absent, LOP, Paid), every earning and deduction, Gross, Net and a **Status**.
- Use **Rows per page** (10, 25, 50, All) and **Previous / Next** to move through the list.
- Hover the status badge of a row to read its warning message. Warning rows are shaded yellow.
- A red **ERROR** row has no payslip. Fix the cause (for example missing salary structure or attendance), then **Regenerate**.
- Click **Payslip** on a row to see that employee's payslip.

`[Screenshot: Run detail]`

### 5.4 Verify, approve and lock
These are done by different people, each needing their own permission. Buttons appear only in the right status.

| Step | Button | Shown when status is | Result |
|---|---|---|---|
| 1 | **Verify** | DRAFT | Status becomes VERIFIED |
| 2 | **Approve** | VERIFIED | Status becomes APPROVED |
| 3 | **Lock** | APPROVED | Status becomes LOCKED. Employees can see their payslips |

- **Lock** asks for confirmation.
- **Reopen** (with permission) sends a verified, approved or locked run back to DRAFT so it can be corrected and regenerated.
- If an expected button is missing, either the run is not in the right status or your role lacks the permission (ask an administrator to tick it in Roles & permissions).

`[Screenshot: Run header with Verify / Approve / Lock]`

### 5.5 Print, PDF and CSV
- **Print** and **Download PDF** open the browser print dialog with the full register on landscape pages (all rows, not only the current page). For a PDF, choose **Save as PDF** as the printer.
- **Download CSV** saves the register for Excel.
- **Salary change statement** opens the comparison for the same month.

### 5.6 Delete or cancel a bill
- **Delete** is for DRAFT, VERIFIED or CANCELLED bills.
- **Cancel** is for APPROVED or LOCKED bills.
- Both ask for a **reason** and are recorded in the *Deleted and cancelled bills* list at the bottom of the runs screen.

### 5.7 Salary change statement
Open **Salary change** and pick the month and year. It lists, by component, what changed for each employee compared with the previous month. Use the export button for an Excel file.

`[Screenshot: Salary change statement]`

---

## 6. Payslips

### For HR / accounts
Open the run and click **Payslip** on an employee row. The payslip shows days in the month, present / week off / holiday, paid days and LOP, earnings (full and earned), deductions, gross and net payable. Use the browser's Print for a copy.

### For employees
1. Open **My payslips** after payroll for the month is **locked**.
2. Click the month to view the payslip.

Before the run is locked, no payslip is visible to the employee.

`[Screenshot: Payslip]`  `[Screenshot: My payslips]`

---

## 7. Administration: roles and permissions

1. Open **Roles & permissions** (needs the manage-permissions right).
2. For each role, tick what it may do in payroll (for example one role gets Verify, another Approve, another Lock).
3. Click **Save**. Users get the change at their next page load.

Keeping Verify, Approve and Lock with different roles gives separation of duties.

`[Screenshot: Roles & permissions]`

---

## 8. Monthly checklist

1. Attendance for the month is complete and synced.
2. Salary changes, extra components and leave balances are updated (Step 2).
3. Arrears entered and approved, if any.
4. Generate the run and clear all **ERROR** rows.
5. Review warnings, **Verify**.
6. Approver reviews totals, **Approve**.
7. Locker clicks **Lock**. Payslips are now visible to employees.
8. Download the PDF and CSV for records.

## 9. Troubleshooting

| Problem | Likely cause and fix |
|---|---|
| Approve or Lock button not visible | Run is not in the previous status, or the role lacks the permission |
| Employee has an ERROR row | No salary structure or attendance. Fix and regenerate |
| Cannot regenerate | Run is approved or locked. Reopen or cancel first |
| Component paid in an earlier bill is missing | A component already paid for the month is never paid twice |
| Employee cannot see payslip | The run is not locked yet |
| Printed PDF is cut off | Use landscape, **Save as PDF**, scale **Fit to page** |
