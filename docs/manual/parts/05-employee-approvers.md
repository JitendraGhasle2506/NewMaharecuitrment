## 5. Employee Self-Service (ROLE_EMPLOYEE)

**Workflow summary:** An employee signs in and lands on the Employee Dashboard. From there the employee keeps the profile up to date, checks the monthly attendance register, applies for leave or tour, logs daily tasks, views payslips, and can submit a resignation. Leave, tour and task entries go to the reporting manager or HOD for approval (see chapters 6 and 7).
**Who can use it:** Every user with the Employee role. Managers (PM, STM, HOD, COO, CTO, CFO, MD) also hold this role when they are internal employees, so these screens appear in their menu as well.
**Note:** Menus are controlled by role mapping, so a screen may be missing from your sidebar until Admin maps it. Marking daily attendance (check-in and check-out) is done in the MahaIT mobile app, not on the web. The web register is read-only.

### 5.1 Employee Dashboard
**Role:** Employee | **Menu path:** Employee > Employee Dashboard | **URL:** /employee/dashboard
**Purpose:** Gives you a one-page view of your profile status, celebrations, announcements, holidays and festivals.
**Steps:**
1. Sign in. The dashboard opens with "Welcome back, <your name>".
2. Check the "Profile Completion" percentage. If it is below 100%, click "Update profile".
3. Review "Today's celebrations", "Announcements" and "Upcoming holidays" for the next 30 days.
4. Use "Festivals" under "Organization Calendar" to browse festival images.
5. If you hold extra duties, read the "Your additional charges" panel. Use "View my team and subordinates" or "Leave & tour approvals" from it.

[Screenshot: 5.1 – Employee Dashboard showing Profile Completion, Today's celebrations and Announcements]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Profile Completion | Shows how complete your profile is. |
| Update profile | Opens the profile edit form. |
| Today's celebrations | Lists colleague birthdays and similar events. |
| Your additional charges | Shows extra responsibilities, period and scope (only if assigned). |
| View my team and subordinates | Opens your team hierarchy. |

**Expected result:** You see your current status at a glance. Nothing is changed by viewing the dashboard.

### 5.2 Update Profile
**Role:** Employee | **Menu path:** Employee > Dashboard > Update profile | **URL:** /employee/profile/update
**Purpose:** Lets you complete or correct your personal details and photo.
**Steps:**
1. Open the dashboard and click "Update profile".
2. Fill or correct "Full Name", "Email", "Date of Joining (MAHAIT)", "Date of Birth", "Gender", "Mobile Number" and "Alternate Mobile".
3. Enter "PAN Number" only if you want to change it (leave blank to keep the current value). Aadhaar shows only the last four digits.
4. Fill "Marital Status", "Spouse / Partner Name", "Marriage Date" and "Blood Group" as applicable.
5. Fill "Emergency Contact Name", "Emergency Contact Number", "Current Address" and "Permanent Address".
6. Click "Save Profile".
7. To change your photo, choose a file under "Profile Photo" (JPG, JPEG or PNG, up to 2 MB) and click "Save Photo".

[Screenshot: 5.2 – Update Profile form with Profile Photo panel]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Date of Joining (MAHAIT) | Your MAHAIT joining date; blank keeps the current date. |
| PAN Number | Stored securely; blank keeps the existing PAN. |
| Save Profile | Saves the personal details. |
| Save Photo | Uploads the selected photo. |
| Cancel | Leaves without saving. |

**Expected result:** The profile is saved and Profile Completion goes up.

### 5.3 My Attendance Register
**Role:** Employee | **Menu path:** Employee Corner > View Attendance Register | **URL:** /employee/intAttendance
**Purpose:** Shows your day-wise attendance, in and out times, and the status of your leave, tour and manual attendance requests for a month.
**Steps:**
1. Open "View Attendance Register".
2. Check the "Today's Attendance" box (In Time, Hours Completed, Out Time, Status).
3. Use the month picker to choose another month.
4. On the "Attendance Register" tab, read the status letters per day (Present, Absent, Week Off, Holiday, Leave, CO, Tour, Pending).
5. Open "Attendance In/Out" to see daily punch times.
6. Open "Pending Requests", "Approved Requests" or "Rejected/History" to follow your Leave, Tour and Manual Attendance requests.
7. Click the calendar icon to see the "Attendance Calendar".

[Screenshot: 5.3 – Attendance Register tab with monthly totals and day-wise status]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Month selector | Reloads the register for the chosen month. |
| Attendance Register | Day-wise status grid and monthly totals (Present, Absent, Leave, Payable). |
| Attendance In/Out | Daily in time, out time and total time. |
| Pending Requests / Approved Requests / Rejected/History | Lists your requests by outcome. |
| Mapped Work Locations | Shows your primary and secondary office locations. |

**Expected result:** You can confirm that your attendance and approved leave or tour are reflected. Missing days can be raised as manual attendance requests; the reporting manager approves them (see 6.3).

### 5.4 Attendance Calendar
**Role:** Employee | **Menu path:** Employee Corner > Attendance Calendar | **URL:** /employee/attendance-calendar
**Purpose:** Shows a month calendar of working days, holidays and week offs.
**Steps:**
1. Open "Attendance Calendar".
2. In "Month", enter the month as MM-YYYY.
3. Read the colours: Working Day, Holiday, WO (Week Off), Current Date. A holiday remark is shown on holiday dates.

[Screenshot: 5.4 – Attendance Calendar for a month]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Month | Chooses the month to display. |

**Expected result:** You see which days are working days or holidays. This screen is view only.

### 5.5 Mobile Attendance (check-in, check-out, history)
**Role:** Employee | **Menu path:** MahaIT mobile app (not a web menu) | **URL:** /api/mobile/attendance (used by the app)
**Purpose:** Lets you mark attendance and apply for leave from the mobile app.
**Steps:**
1. Sign in to the mobile app with your portal credentials.
2. Use the check-in option when you start work and the check-out option when you finish.
3. Use the history option to review past attendance.
4. Use the leave option to apply for, validate or cancel leave from the app.

[Screenshot: 5.5 – Mobile app attendance screen]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Check-in / Check-out | Records your in and out time. |
| History | Lists your earlier attendance. |
| Leave | Applies for or cancels leave. |

**Expected result:** Your in and out times show on the web register (5.3). Exact screen wording in the app is not available in this repository.

### 5.6 Apply for Leave
**Role:** Employee | **Menu path:** Employee Corner > Apply Leave | **URL:** /employee/applyLeave
**Purpose:** Lets you request leave of any allowed type, including comp-off.
**Steps:**
1. Open "Apply for Leave".
2. Choose "Leave Type" (for example CL or EL).
3. Choose "Leave Category" (Full Day, or half day when offered).
4. Enter "Start Date" and "End Date" as DD-MM-YYYY.
5. For comp-off, enter "Worked Date for Comp-Off" (the earlier extra-work date).
6. Write "Reason / Description".
7. Click "Send Leave Application".

[Screenshot: 5.6 – Apply for Leave form filled in]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Leave Type | Selects the kind of leave. |
| Leave Category | Full day or half day. |
| Start Date / End Date | Period of leave. |
| Worked Date for Comp-Off | Date of extra work, for comp-off only. |
| Reason / Description | Why you need leave. |
| Send Leave Application | Submits the request. |
| Back | Returns to the previous page. |

**Expected result:** The request is saved as Pending and goes to your reporting manager or HOD. Approved leave is added to your attendance register automatically.

### 5.7 My Leave Applications (leave register)
**Role:** Employee | **Menu path:** Employee Corner > View Leave | **URL:** /employee/viewLeave
**Purpose:** Shows all your leave applications and their status, and lets you cancel one.
**Steps:**
1. Open "My Leave Applications".
2. Read the table: Leave Category, Leave Type, Dates (From - To), Comp-Off Worked Date, Description, Approved / Rejected By, Status.
3. To withdraw a request, click "Cancel" in its Action column.

[Screenshot: 5.7 – My Leave Applications table with Status column]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Status | Pending, Approved, Rejected or Cancelled. |
| Approved / Rejected By | Shows the approver, or "Awaiting approval". |
| Cancel | Cancels the leave application. |

**Expected result:** A cancelled request shows status Cancelled. Leave balance details are not shown on this page.

### 5.8 Apply for Tour
**Role:** Employee | **Menu path:** Employee Corner > Apply Tour | **URL:** /employee/applyTour
**Purpose:** Lets you request an official tour. Apply at least 2 days in advance; HOD approval is required.
**Steps:**
1. Open "Apply for Tour".
2. Choose "Tour Category" (Full Day or Half Day).
3. For a half day, choose "Time Period" (Forenoon or Afternoon).
4. Check "Application Date", then set "Start Date" and "End Date".
5. Write "Description / Purpose".
6. Click "Submit Tour Application".

[Screenshot: 5.8 – Apply for Tour form]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Tour Category | Full day or half day. |
| Time Period | Forenoon or Afternoon (half day). |
| Start Date / End Date | Tour period. |
| Description / Purpose | Reason for the tour. |
| Tour History | Opens your tour list. |

**Expected result:** The tour is saved as Pending and goes to your Reporting Manager and Reporting HOD.

### 5.9 My Tour History
**Role:** Employee | **Menu path:** Employee Corner > Tour History | **URL:** /employee/viewTour
**Purpose:** Tracks the approval progress of your tours.
**Steps:**
1. Open "Tour History" (or click it from "Apply for Tour").
2. Read Tour Category, Dates (From - To), Description, Approval Progress (Reporting Manager, Reporting HOD) and Status.
3. Click "Back to Apply" to submit another tour.

[Screenshot: 5.9 – My Tour Applications with Approval Progress]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Approval Progress | Shows which approver has acted. |
| Status | Pending, Approved or Rejected. |
| Back to Apply | Returns to the tour form. |

**Expected result:** You can see where each tour is in the approval chain.

### 5.10 My Tasks (Task Tracker)
**Role:** Employee | **Menu path:** Employee > My Tasks | **URL:** /employee/tasks
**Purpose:** Lets you log daily or weekly work with hours for your manager to approve.
**Steps:**
1. Open "My Tasks".
2. Under "Select Month & Year" choose "Month" and "Year" and click "Apply".
3. Under "Enter Tasks" choose a project (or "Other" and type the project name).
4. Set "Task From Date" and "Task To Date" (same date for one day) and click "Generate Rows".
5. In each row fill Task, Description, Date, Start Time (HH:MM), End Time and Payable Status (Payable or Non-Payable). Use "Add Row" for more rows.
6. Click "Submit Tasks".
7. Under "Recent Tasks" use the month and year filters and "Filter" to review; click "Edit" on a task that needs correction.

[Screenshot: 5.10 – Task entry grid and Recent Tasks table]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Generate Rows | Creates one row per date in the range. |
| Add Row | Adds an extra task row. |
| Payable Status | Marks the work as Payable or Non-Payable. |
| Submit Tasks | Sends the tasks for approval. |
| Cancel Edit | Stops editing an existing task. |
| Status / Remarks | Shows Pending, Approved or Rejected and the manager's remark. |

**Expected result:** Tasks show as Pending until your manager approves or rejects them (see 6.6). Rejected tasks can be edited and resubmitted.

### 5.11 Birthday Wishes
**Role:** Employee | **Menu path:** Employee Dashboard > Today's celebrations | **URL:** /employee/birthday-wishes
**Purpose:** Lets you send a birthday message to a colleague and reply to wishes you receive.
**Steps:**
1. On the Employee Dashboard, find the colleague under "Today's celebrations".
2. Click "Wish". A dialog titled "Wish <name>" opens.
3. Edit the "Birthday message" (up to 300 characters).
4. Click "Send Wish".
5. If it is your birthday, open the wish you received and write a reply.

[Screenshot: 5.11 – Birthday wish dialog]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Wish | Opens the message dialog. |
| Birthday message | The text sent to the colleague. |
| Send Wish | Sends the message. |

**Expected result:** A success message appears ("Birthday wish sent successfully."). The colleague can reply and the reply is saved.

### 5.12 Resignation
**Role:** Employee | **Menu path:** Employee > Resignation | **URL:** /employee/resignation
**Purpose:** Lets you submit your resignation to HR and management.
**Steps:**
1. Open "Submit Resignation".
2. Set the resignation date and "Requested Last Working Date" (subject to HR and Management approval).
3. Choose a reason, for example "Better Opportunity / Career Growth", "Relocation", "Higher Education", "Health Reasons", "Personal / Family Reasons", "Dissatisfaction with Role / Salary" or "Other".
4. Describe current work in "Active projects handover".
5. Optionally fill "Personal Email", "Alternate Mobile" (10 digits), "Forwarding Address", "Exit Feedback" and "Remarks".
6. Click the submit button and confirm the prompt.

[Screenshot: 5.12 – Submit Resignation form]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Requested Last Working Date | The date you propose to leave. |
| Active projects handover | Notes on who takes over your work. |
| Forwarding Address | Where documents such as Form 16 should be sent. |
| Submit | Sends the resignation after confirmation. |

**Expected result:** The resignation goes to HR for processing (HR relieving). A success or error message is shown on the page.

### 5.13 My Payslips
**Role:** Employee | **Menu path:** Payroll > My Payslips | **URL:** /payroll/my-payslips
**Purpose:** Lets you view your monthly payslip after payroll is locked.
**Steps:**
1. Open "My payslips".
2. In "Select month" choose the month.
3. Check the summary (Net payable, Gross, Deductions, Paid days).
4. Click "View payslip" to open the full payslip.

[Screenshot: 5.13 – My payslips with month selector and summary]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Select month | Chooses the payslip month. |
| View payslip | Opens the detailed payslip. |

**Expected result:** The payslip is shown. If you see "No payslip yet", payroll for that month is not locked. If you see "No MAHAIT employee profile is linked to your login", ask HR to link your profile.

### 5.14 My Team Hierarchy
**Role:** Employee | **Menu path:** Employee Dashboard > View my team and subordinates | **URL:** /employee/employee-hierarchy
**Purpose:** Shows your reporting chain (managers above you) and, if you manage people, your team.
**Steps:**
1. Open "My Team Hierarchy".
2. Read "My reporting chain".
3. If it fails to load, click "Retry".
4. If you manage people, click "Manage Resources" (see 6.9).

[Screenshot: 5.14 – My reporting chain]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Retry | Reloads the chain. |
| Manage Resources | Opens resource management. |
| Back to Dashboard | Returns to the dashboard. |

**Expected result:** You can see who you report to.

**Not available to Employee:** E-Service Book (/eservicebook) is restricted to the Admin role in the security rules, so employees cannot open it. PIP is a manager-side screen (6.7); employees do not have a PIP screen of their own.

---

## 6. Reporting Manager, Project Manager, STM and HOD (ROLE_PM, ROLE_STM, ROLE_HOD)

**Workflow summary:** Managers review requests raised by their team: leave and tour, manual attendance and daily tasks. They also watch team attendance and manage who reports to them. HODs can also open internal vacancies and review candidates. Decisions move the request to Approved or Rejected and update the employee's record.
**Who can use it:** PM sees /pm/dashboard. STM and HOD use the HOD dashboard (/hod1 and /stm). HOD also has /hod2. The shared approval screens below sit under /hod1 and are open to any signed-in manager with a mapped team. Menu entries depend on Admin's role-menu mapping.

### 6.1 Manager Dashboard
**Role:** PM (Role Dashboard); STM and HOD (Team Dashboard) | **Menu path:** Dashboard | **URL:** /pm/dashboard, /hod2/dashboard, /hod1/dashboard, /stm/dashboard
**Purpose:** Gives a summary of your team, cells, projects and today's attendance.
**Steps:**
1. Sign in. STM and HOD see "My Team Overview"; PM and HOD2 see the "Role Dashboard".
2. Click a summary card: "Total Employees", "Cells in Scope", "Projects in Scope", "Team Hierarchy", "Present Today" or "Absent Today".
3. Read the table that opens under the cards.
4. In the present-employees list, use "Search name or designation".
5. On the Role Dashboard, click "Open Team Attendance" to go to 6.4.

[Screenshot: 6.1 – Team Dashboard with summary cards]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Total Employees | Lists employees in your hierarchy (Name, Designation). |
| Cells in Scope | Lists cells with wing, employees and projects. |
| Projects in Scope | Lists project, code, cell and mapped employees. |
| Present Today / Absent Today | Lists today's attendance with in and out time. |
| Open Team Attendance | Opens the team attendance screen. |

**Expected result:** You see your scope at a glance. The PM Role Dashboard shows summary tiles (Active Projects, New Onboarding, Pending Approvals and similar) with sample content in this build.

### 6.2 Leave and Tour Approvals
**Role:** PM, STM, HOD (any manager with a mapped team) | **Menu path:** Attendance > Leave Approvals | **URL:** /hod1/leaveApprovals
**Purpose:** Lets you approve or reject your team's leave and tour requests.
**Steps:**
1. Open "Pending Approvals".
2. Use the "Leave Requests" or "Tour Requests" tab.
3. Optionally search by "Employee Name, Code or Designation" and "Leave / Tour Date", then click "Search" (or "Clear").
4. Read the request (dates, reason, comp-off worked date if any).
5. Type "Enter remarks..." if needed.
6. Click "Approve" or "Reject".
7. Open "Approval History" to see processed requests.

[Screenshot: 6.2 – Leave Requests tab with Approve and Reject buttons]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Leave Requests / Tour Requests | Switches between request types. |
| Remarks | Your note to the employee. |
| Approve / Reject | Decides the request. |
| Approval History | Shows past decisions with status and remarks. |
| View only | Shown when you cannot act on that row. |

**Expected result:** The request becomes Approved or Rejected. The employee sees the status on their leave or tour page, and approved leave appears in the attendance register. Tours may need both the Reporting Manager and the Reporting HOD.

### 6.3 Manual Attendance Approvals
**Role:** PM, STM, HOD | **Menu path:** Attendance > Manual Approvals | **URL:** /hod1/manual-attendance
**Purpose:** Lets you approve or reject attendance entries that employees raised manually.
**Steps:**
1. Open "Manual Attendance Approvals".
2. Choose the month and year if needed.
3. Find the employee in the table (Emp ID, Employee Name, Project Name, Pending Requests).
4. Click "View Attendance for Approval".
5. On "Employee Approval Details", read each row (Date, In Time, Out Time, Reason, Manager).
6. Approve a row, or click reject, enter "Reason for Rejection" and click "Reject".
7. To act on many rows, tick them and click "Bulk Approve" or "Bulk Reject".

[Screenshot: 6.3 – Manual attendance details with Bulk Approve]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| View Attendance for Approval | Opens the employee's pending requests. |
| Reason for Rejection | Required explanation when rejecting. |
| Bulk Approve / Bulk Reject | Decides all ticked rows at once. |
| Back to Summary | Returns to the employee list. |

**Expected result:** Approved days count as present in the employee's register. Rejected days appear under Rejected/History with your reason.

### 6.4 Team Attendance
**Role:** PM, STM, HOD (and COO, CTO, CFO, MD with a mapped team) | **Menu path:** Attendance > Team Attendance | **URL:** /reporting-manager/attendance (also /hod1/team-attendance)
**Purpose:** Shows the attendance of employees under your authority.
**Steps:**
1. Open "Team Attendance".
2. Pick the month and year under "Attendance period" and click "Apply period".
3. Read the totals (Team members, Present today, Absent today, On leave today).
4. Use "Search name or designation" to find someone.
5. Click an employee to open the "Employee Attendance Register".
6. To see punch times, open "Team In and Out Times", pick "Attendance date" and click "Apply". Click "View Month" for one person.

[Screenshot: 6.4 – Team Attendance list with status column]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Attendance period | Month and year to view. |
| Apply period | Reloads the list. |
| Attendance date | Day for the in and out time view. |
| View Month | Opens that employee's monthly register. |

**Expected result:** You can check status, check-in, check-out and total hours. A register opens only while the employee reports to you.

### 6.5 Team Hierarchy
**Role:** HOD, STM (and any manager) | **Menu path:** Dashboard > Team Hierarchy card | **URL:** /hod1/api/employee-hierarchy, /employee/employee-hierarchy
**Purpose:** Shows the chart of people under you.
**Steps:**
1. On the Team Dashboard click the "Team Hierarchy" card.
2. Browse the subordinate chart and search by name or code.

[Screenshot: 6.5 – Team hierarchy chart]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Search | Finds an employee in your tree. |

**Expected result:** You see all direct and indirect reports.

### 6.6 Task Approvals
**Role:** PM, STM, HOD, and any manager with reportees | **Menu path:** Tasks > Task Approvals | **URL:** /manager/tasks/approvals
**Purpose:** Lets you approve or reject the tasks your team logged.
**Steps:**
1. Open "Task Approvals".
2. Under "Pending Tasks" read Employee Name, Date, Project & Task, Description and Hours.
3. Click the approve button to accept a task.
4. To reject, click the reject button, optionally fill "Reason for rejection (Optional)" and click "Confirm Reject".

[Screenshot: 6.6 – Pending Tasks table with reject dialog]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Approve | Accepts the task entry. |
| Reason for rejection (Optional) | Remark shown to the employee. |
| Confirm Reject | Rejects the task. |

**Expected result:** The task status changes to Approved or Rejected on the employee's My Tasks page. With nothing pending you see "No pending tasks require your approval."

### 6.7 Performance Reviews and PIP
**Role:** HOD (also COO, CTO, CFO, MD) | **Menu path:** Performance > Team Performance Reviews | **URL:** /reporting-manager/pip
**Purpose:** Lets you start a performance improvement plan (PIP), record reviews and record the final outcome for a team member.
**Steps:**
1. Open "Team Performance Reviews".
2. Under "Start an improvement plan" choose "Employee", "Start date" and "Review period" (1 month or 2 months).
3. Fill "Reason for PIP" and "Improvement objectives" (up to 2,000 characters each).
4. Click "Start PIP review".
5. Under "Team review history" use "Search" by name or code, then "View reviews & feedback".
6. To add feedback choose "Review date" and "Performance rating" (1 Poor to 5 Excellent), write "Performance & feedback" and click "Save review".
7. At the end, under "Record the final outcome" choose "Outcome" (Satisfactory, or Unsatisfactory to record an exit), set "Last working date" if exiting, fill "Decision feedback", tick "I confirm the feedback and selected outcome are correct." and click "Save final outcome".

[Screenshot: 6.7 – PIP detail with review form and final outcome]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Start PIP review | Begins the plan; the employee stays active. |
| Save review | Adds dated feedback; earlier reviews are kept. |
| Outcome | Satisfactory continues employment; Unsatisfactory records exit. |
| Save final outcome | Closes the PIP. An exit disables the employee's login at once. |

**Expected result:** The plan moves through review to a final outcome. HR can view the record in read-only mode. This screen is not open to PM or STM by the security rules.

### 6.8 Manage Resources
**Role:** PM, STM, HOD, COO, CTO, CFO, MD (and Employee with menu mapping) | **Menu path:** Manage Resources | **URL:** /reporting-manager/resources
**Purpose:** Lets you build your team by mapping free resources to yourself or a subordinate.
**Steps:**
1. Open "Manage resources".
2. Read the cards "Mapped resources", "Direct reports" and "Free resources".
3. Choose the "Mapped resources" or "Free resources" tab. Click "Refresh" if needed.
4. Use "Search resources" and "Employee type" (Internal + MAHAIT, Internal, MAHAIT, External, All) to filter.
5. On a row click the action to map or change the reporting manager.
6. In "Map resource" choose "Reporting manager" (yourself or a subordinate) and click "Map resource".

[Screenshot: 6.8 – Manage resources list with Map resource dialog]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Find free resources | Jumps to employees with no reporting mapping. |
| Employee type | Filters the list. |
| Reporting manager | Person the resource will report to. |
| Map resource | Saves the assignment. |

**Expected result:** The resource now reports to the selected manager and appears in that manager's team, leave and attendance lists. Releasing a manager keeps that manager's own team intact.

### 6.9 Internal Vacancy Opening (Resource Requirements)
**Role:** HOD | **Menu path:** Recruitment > Internal Resource Requirements | **URL:** /hod1/internal-vacancies
**Purpose:** Lets a HOD raise an internal hiring request and review candidates sent by agencies.
**Steps:**
1. Open "Resource Requirement Requests" and check the counts (Total, Drafts, Pending HR, Active, Rejected).
2. Click "Raise New Requirement".
3. Choose "Cell or Project".
4. Choose "Hiring Request Type": "New Candidate" or "Employee Replacement". For replacement, pick the employees under "Employees to be Replaced".
5. Upload the "E-office Approval Document" (one PDF, up to 2 MB). Optionally upload a "Job Description Document" (PDF up to 2 MB or Word up to 5 MB).
6. Fill "Remarks / Justification".
7. Under "Designation Requirements" choose "Designation" and "Level", click "Add Row", and enter "Vacancies Required".
8. Click "Save Draft" to keep it, or "Submit to HR".
9. Later use "View Request", "Edit" (drafts) or "View Applications" on the list.

[Screenshot: 6.9 – Internal Resource Requirement Request form]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Hiring Request Type | New candidate or replacement. |
| E-office Approval Document | Mandatory approval PDF. |
| Add Row / Remove | Adds or removes a designation and level line. |
| Save Draft | Keeps the request editable. |
| Submit to HR | Sends the request to HR for approval. |

**Expected result:** The request goes from Draft to Pending HR and then Active or Rejected.

### 6.10 Candidate Applications for a Request
**Role:** HOD | **Menu path:** Internal Resource Requirements > View Applications | **URL:** /hod1/internal-vacancies/request/{id}/applications
**Purpose:** Lets the HOD who raised the request shortlist or reject candidates submitted by agencies.
**Steps:**
1. On the request list click "View Applications".
2. Review "Submitted Request Details" and the candidate table.
3. Filter with "Search candidate applications" and "Status" (Submitted, Shortlisted, Interview scheduled, Selected, Rejected).
4. Click "View" to open the resume.
5. Enter "Review remarks" (required to reject) and click "Shortlist" or "Reject".

[Screenshot: 6.10 – Submitted Candidate Applications with Shortlist and Reject]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Status filter | Narrows candidates by stage. |
| Shortlist / Reject | Records your decision. Locked after the interview stage. |
| Back to Requests | Returns to the list. |

**Expected result:** Shortlisted candidates move on to interview scheduling by the agency.

### 6.11 Interview Authority: Shortlisting and Feedback
**Role:** HOD, PM, STM, Employee (when named as interview authority) | **Menu path:** Interview Shortlisting | **URL:** /interview-authority/internal-vacancies
**Purpose:** Lets assigned authorities review candidates and submit interview feedback.
**Steps:**
1. Open "Interview Shortlisting" and read the request table (Total, Pending, Shortlisted, Rejected, Feedback Pending, My Feedback).
2. Open a request to see candidates. Use the filter buttons "All", "Pending", "Shortlisted", "Rejected", "Feedback Pending", "My Feedback".
3. If you raised the request, use "Shortlist" or "Reject" (add remarks; mandatory for reject). Others see "Only the user who raised this request can shortlist or reject candidates."
4. Click "Join" or "Copy" to use the interview link on the day.
5. Click "Fill Interview Feedback".
6. Set "Interview Date Time" and mark "Communication Skills", "Technical Skills", "Leadership Quality" and "Relevant Experience" from 0 to 5.
7. Write "Assessment Remarks" and "Final Remarks" and click "Submit Feedback".

[Screenshot: 6.11 – Interview Feedback Sheet with marking table]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Fill Interview Feedback | Opens the scoring sheet. |
| Marks (0 to 5) | Score for each criterion. |
| Submit Feedback | Saves your feedback. Locked after the final decision. |

**Expected result:** Your scores join the "Consolidated Panel Feedback" and "Average Panel Score" used for the decision.

### 6.12 Internal Vacancy Level-Two (Round L2) Panel
**Role:** COO, HOD, STM, PM, Employee, HR (when assigned by HR to the L2 panel) | **Menu path:** Panel > Round L2 Candidates | **URL:** /panel/internal-vacancies/level-two
**Purpose:** Lets assigned panel members give feedback in the second interview round.
**Steps:**
1. Open "Round L2 Candidates". Use "Search" and "Page Size" if needed, then "Search" or "Reset".
2. Click "Submit Feedback" on a candidate (Schedule, Feedback and L2 Status are shown).
3. Read the schedule and click "Open Interview Link" at interview time. Use "View Resume" if needed.
4. Mark "Communication Skills", "Technical Skills", "Leadership Quality" and "Relevant Experience".
5. Write "Assessment Remarks" and "Final Remarks" and click "Submit Feedback".

[Screenshot: 6.12 – Round L2 Feedback form]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Open Interview Link | Joins the scheduled meeting. |
| Level 1 Assessment Snapshot | Shows the earlier internal assessment. |
| Submit Feedback | Sends feedback to HR. Locked once HR finalises. |

**Expected result:** HR receives your feedback and shares the L2 outcome with the agency.

### 6.13 External Panel Interviews
**Role:** COO, HOD, STM, PM, Employee, HR (when assigned as panel member) | **Menu path:** Panel > External Panel Interviews | **URL:** /panel/external-interviews
**Purpose:** Lets assigned panel members assess external candidates.
**Steps:**
1. Open "External Panel Interviews".
2. Find the candidate (Project / Request, Candidate Name, Designation / Lvl, Interview Schedule, Feedback Status).
3. Click "Join Interview" at the scheduled time, then "Assess Candidate".
4. Rate "Communication Skills", "Technical Skills" and "Project Experience" from 0 to 5.
5. Fill "Remarks", choose "Grade" and "Recommendation Status" (Recommended or Not Recommended), and write "Final Remarks".
6. Click "Submit Assessment".

[Screenshot: 6.13 – External Candidate Assessment sheet]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Assess Candidate | Opens the assessment sheet. |
| Recommendation Status | Your recommendation for the approval flow. |
| Submit Assessment | Saves it. You may update it until the department decision. |

**Expected result:** Feedback Status changes from Pending to Submitted.

---

## 7. COO, CTO and CFO (ROLE_COO, ROLE_CTO, ROLE_CFO)

**Workflow summary:** Senior officers monitor the organisation on an executive dashboard, look at the employee hierarchy and approve or monitor their own team using the same manager screens as chapter 6.
**Who can use it:** COO, CTO and CFO share the /coo screens. The /cto/dashboard and /cfo/dashboard addresses simply open the COO dashboard. COO also joins interview panels (6.12, 6.13). Performance reviews (6.7) and Manage Resources (6.8) are open to all three.

### 7.1 Executive Dashboard
**Role:** COO, CTO, CFO | **Menu path:** Dashboard | **URL:** /coo/dashboard (also /cto/dashboard, /cfo/dashboard)
**Purpose:** Shows organisation-wide workforce figures.
**Steps:**
1. Sign in. The "Executive Overview" opens.
2. Read "Organization statistics": Total Employees, Internal Employees, MahaIT Employees, External Employees, Total Projects, Total Cells.
3. Click "View Employee Hierarchy" for the structure.

[Screenshot: 7.1 – Executive Dashboard with Organization statistics]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| View Employee Hierarchy | Opens the hierarchy (7.2). |

**Expected result:** You get the current totals. The screen is view only.

### 7.2 Employee Hierarchy
**Role:** COO, CTO, CFO | **Menu path:** Dashboard > View Employee Hierarchy | **URL:** /coo/employee-hierarchy
**Purpose:** Lets you browse the full reporting structure.
**Steps:**
1. Click "View Employee Hierarchy" on the dashboard.
2. Expand a person to see who reports to them and search by name or code.

[Screenshot: 7.2 – Employee hierarchy tree]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Search | Finds an employee in the tree. |

**Expected result:** You can trace any employee's reporting line.

### 7.3 Approvals, Attendance, PIP and Resources
**Role:** COO, CTO, CFO | **Menu path:** As mapped by Admin | **URL:** /hod1/leaveApprovals, /hod1/manual-attendance, /reporting-manager/attendance, /manager/tasks/approvals, /reporting-manager/pip, /reporting-manager/resources
**Purpose:** Use the manager screens for your own direct reports.
**Steps:**
1. Open the screen from your menu and follow the steps in 6.2 (leave and tour), 6.3 (manual attendance), 6.4 (team attendance), 6.6 (tasks), 6.7 (PIP) and 6.8 (resources).

[Screenshot: 7.3 – Leave approvals as seen by a COO]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Same as chapter 6 | Fields and buttons are identical. |

**Expected result:** Decisions work as described in chapter 6.

---

## 8. Managing Director (ROLE_MD)

**Workflow summary:** The MD opens a one-page workforce dashboard, then explores the organisation map and the wing, cell and employee report. The MD can also use the manager screens (team attendance, PIP, resources) for direct reports.
**Who can use it:** Only users with the MD role can open /md pages.

### 8.1 MD Dashboard
**Role:** MD | **Menu path:** Dashboard | **URL:** /md/dashboard
**Purpose:** Shows employees, projects, attendance, openings and pending approvals on one page.
**Steps:**
1. Sign in. "Executive Workforce Dashboard" opens.
2. Read the headline tiles: Total Employees, Internal Employees, External Employees, Present Today, Total Projects, Internal Projects, External Projects, Pending Approvals.
3. Click a tab in "Executive Visual Explorer": "Employees", "Projects", "Attendance" or "Workload".
4. In "Cell Wise Project Workforce Snapshot" pick a cell, type in "Search cell", and use "All", "Internal" or "External".

[Screenshot: 8.1 – MD Dashboard with Executive Visual Explorer]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Employees / Projects / Attendance / Workload | Switches the chart view. |
| Search cell | Filters the cell table. |
| All / Internal / External | Filters by workforce type. |

**Expected result:** You see current figures, including Open Positions, Onboarding This Month and Pending Approvals. View only.

### 8.2 Organogram
**Role:** MD | **Menu path:** Organogram | **URL:** /md/organogram
**Purpose:** Shows the organisation map from MD to wings, cells and projects.
**Steps:**
1. Open "Organogram".
2. Read the counts: Wings, Cells, Projects, Levels.
3. Type in "Search wing, cell or project".
4. Click "Show All", "Compact" or "Dense" to change the layout.
5. Click a wing, cell or project to see its "Details" panel.

[Screenshot: 8.2 – Organogram with details panel]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Search | Finds a wing, cell or project. |
| Show All / Compact / Dense | Changes how much is shown. |

**Expected result:** You can see how wings, cells and projects connect. View only.

### 8.3 Wing, Cell and Employee Report
**Role:** MD | **Menu path:** Reports > Wing Cell Employee Report | **URL:** /md/reports/wing-cell-employees
**Purpose:** Shows which employees are mapped under each wing and cell.
**Steps:**
1. Open "Wing Cell Employee Report".
2. Type in "Search wing, cell, employee, code, designation".
3. Click "Expand All" or "Collapse All", or open a wing.
4. Select a cell to list its mapped employees on the right.

[Screenshot: 8.3 – Wing, Cell and Employee hierarchy view]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Search | Filters wings, cells and employees. |
| Expand All / Collapse All | Opens or closes the whole tree. |

**Expected result:** You see each cell's employees with code, designation and level. View only.

### 8.4 Manager Screens for the MD
**Role:** MD | **Menu path:** As mapped by Admin | **URL:** /reporting-manager/attendance, /reporting-manager/pip, /reporting-manager/resources
**Purpose:** Use team attendance, PIP and resource screens for your direct reports.
**Steps:**
1. Open the screen and follow 6.4 (team attendance), 6.7 (PIP) or 6.8 (resources).

[Screenshot: 8.4 – Team Attendance as seen by the MD]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Same as chapter 6 | Fields and buttons are identical. |

**Expected result:** Works as in chapter 6.
