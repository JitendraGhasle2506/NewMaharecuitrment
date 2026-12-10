## Chapter 3: Agency

**Workflow:** The agency receives a recruitment notification, reads it and responds, then submits candidates. After the department shortlists candidates, the agency schedules interviews. Candidates who are selected go through pre-onboarding. Once onboarded, the agency tracks employees, assessments, attendance, monthly bills and resignations.

**Who can use it:** Users with the Agency role (ROLE_AGENCY) open every `/agency/...` screen. The Agency Master screens in section 3.14 are opened by Admin and HR users, not by the agency. Menu names can differ slightly because menus are set up in the database.

---

### 3.1 Agency Dashboard
**Role:** Agency | **Menu path:** Dashboard | **URL:** /agency/dashboard
**Purpose:** Gives a one-page summary of the agency's work and quick links to the other screens.
**Steps:**
1. Log in with your agency user ID. The dashboard opens with "Welcome, <name>".
2. Read the counts for Notifications, Shortlisted Candidates, Selected Candidates, Internal Assessments and Track Onboarding.
3. In the recent requests list, click **View** to open a request, or **View all** to see the full list.
4. Click **Manage Profile** to see your agency details.

[Screenshot: 3.1 – Agency dashboard with summary cards and recent requests list]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Notifications / Shortlisted Candidates / Selected Candidates / Internal Assessments / Track Onboarding | Summary cards that open the matching screen. |
| Request ID, Project Name, Status, Action | Columns in the recent requests list. |
| View / View all | Opens the request, or the full notifications list. |
| Manage Profile | Opens the agency profile. |

**Expected result:** You see current counts and can jump to any agency screen. If your agency account is not active, you cannot reach the other screens.

---

### 3.2 Agency Profile
**Role:** Agency | **Menu path:** Manage Profile | **URL:** /agency/profile
**Purpose:** Shows the agency's registered details (view only).
**Steps:**
1. Click **Manage Profile** on the dashboard or in the menu.
2. Review the Agency Profile sections: agency, bank, contact person and user list.
3. To see a hidden value (marked Protected, such as PAN, GST, IFSC or account number), use the reveal option beside it.
4. To change any detail, ask Admin or HR, who edit it in Agency Master (section 3.14).

[Screenshot: 3.2 – Agency Profile page showing agency, bank and contact details]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Agency Name, Agency Type, Entity Type | Basic agency identity. |
| PAN Number, GST Number, Certificate of Incorporation Number, MSME Registered | Registration details (sensitive values are shown as Protected). |
| Official Address, Permanent Address, Official Email ID, Telephone Number | Contact details. |
| Contact Person Name, Contact Person Mobile, Designation, Company Email | Contact person details. |
| Bank Name, Branch, Account Type, Account Number, IFSC Code, Cancelled Cheque | Bank details. |
| Agency users table (Sr No, Name, Mobile, Level, Roles) | Users linked to your agency. |

**Expected result:** You can check the details held for your agency. Nothing is changed on this screen.

---

### 3.3 Recruitment Notifications (list)
**Role:** Agency | **Menu path:** Notifications | **URL:** /agency/recruitment-notifications
**Purpose:** Lists the recruitment requests sent to the agency.
**Steps:**
1. Open **Recruitment Notifications**.
2. Type a Request ID or project name in **Search** (placeholder "Request ID or project name") and click the search button.
3. Use **Page Size** (10, 25 or 50 per page) and **Previous / Next** to move through the list.
4. Check the Workflow (IN PROGRESS or RELEASED) and the Read / Responded / Visible markers.
5. Click the action button on a row to open the notification.

[Screenshot: 3.3 – Recruitment Notifications list with search box and workflow badges]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Search | Filters by Request ID or project name. |
| Page Size | Sets 10, 25 or 50 rows per page. |
| Request, Project, Application, Workflow, Notified At | Columns describing each notification. |
| Read / Responded / Visible | Shows whether you have read it, answered it, and whether it is open to you. |
| Action | Opens the notification detail. |

**Expected result:** You see your notifications. "No notifications available" is shown when there are none.

---

### 3.4 Recruitment Notification Detail – respond and submit candidates
**Role:** Agency | **Menu path:** Notifications > open a notification | **URL:** /agency/recruitment-notifications/{id}
**Purpose:** Read the request, accept or respond to it, submit candidates and arrange interviews.
**Steps:**
1. Open a notification and review the project, designation(s), vacancies and **Job Description**.
2. Click **Mark as Read** to confirm you have seen it.
3. Fill in the response and click **Submit Response**.
4. In the candidate section, choose the **Designation** (-- Select Designation --) and enter the candidate details: Candidate Name, Email, Mobile, Qualification, Total Exp, Relevant Exp, Current CTC (₹), and upload the **Resume** (PDF).
5. Under **Resigned?** choose **Yes** or **No**. If Yes, give the Resignation date, **Last Working Day** and notice period (15, 30, 45 or 60 Days, or Immediate), and **Tentative Joining Date** where asked.
6. Click **Submit Candidates**.
7. When a candidate is shown for interview, enter the Interview Details (Select Time Slot, interview link, Remarks) and click **Save Interview**. The "Join Link" is the interview link.
8. To remove a candidate, click **Withdraw** on that row.

[Screenshot: 3.4 – Notification detail showing designations, candidate submission form and candidate table]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Job Description | Opens the job description for the request. |
| Mark as Read | Marks the notification as read. |
| Submit Response | Sends the agency's response to the request. |
| Designation | Which post the candidate is for. |
| Candidate Name, Email, Mobile, Qualification, Total Exp, Relevant Exp, Current CTC (₹) | Candidate details. |
| Resume / Resume (PDF) | Upload and view the candidate's resume. |
| Resigned? (Yes/No), Last Working Day, Tentative Joining Date, 15/30/45/60 Days, Immediate | Notice period details if the candidate is working. |
| Submit Candidates | Sends the candidates for review. |
| Time Slot, Interview link (optional), Remarks (optional), Save Interview | Records the interview schedule. |
| Status (e.g. ASSESSMENT SUBMITTED, TIME CHANGE REQUESTED) | Current stage of each candidate. |
| Withdraw | Withdraws the candidate. |

**Expected result:** Candidates appear in the candidate table with a status, and the department can see them.

---

### 3.5 Shortlisted Candidates
**Role:** Agency | **Menu path:** Shortlisted Candidates | **URL:** /agency/shortlisted-candidates
**Purpose:** Shows candidates shortlisted by the department and lets the agency schedule their interviews.
**Steps:**
1. Open **Shortlisted Candidates**. Projects are listed with Request ID and Latest Shortlisted On.
2. Use **Search** (placeholder "Search candidates...") to find a candidate.
3. Open a project to see its shortlisted candidates (Candidate, Designation, Shortlisted On, Resume, Status).
4. Click **Schedule Interview** on a candidate.
5. Fill in Interview Date, **Time Slot** (for example 10:00 AM - 10:30 AM), the interview link (optional) and Remarks (optional).
6. Click **Save Interview**, or **Cancel** to close without saving.

[Screenshot: 3.5 – Shortlisted candidates project list with Schedule Interview dialog]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Search | Filters candidates. |
| Resume | Opens the candidate's resume. |
| Schedule Interview | Opens the interview form. |
| Interview Date, Time Slot, Interview Link, Remarks | Interview details. |
| Save Interview / Cancel | Saves or discards the schedule. |
| Assessment, Status | Shows assessment progress and current status. |

**Expected result:** The interview is saved and the candidate row shows the interview date and join link.

---

### 3.6 Selected Candidates
**Role:** Agency | **Menu path:** Selected Candidates | **URL:** /agency/selected-candidates
**Purpose:** Lists candidates who have been selected, so the agency can start pre-onboarding.
**Steps:**
1. Open **Selected Candidates**. Projects are shown with Request ID and Latest Decision Date.
2. Click the action button on a project.
3. Use **Search** (by name, email or designation) and **Previous / Next** as needed.
4. Check Candidate, Designation, Experience, Interview, Join Link, Joining Time and Decision Date.
5. Click **Pre-Onboarding** on a candidate to fill the onboarding form (section 3.7).
6. If a selected candidate drops out, click the withdraw button on the row.

[Screenshot: 3.6 – Selected candidates list with Pre-Onboarding button]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Search | Filters by name, email or designation. |
| Resume | Opens the resume. |
| Pre-Onboarding | Opens the pre-onboarding form. |
| Withdraw | Withdraws the selected candidate. |

**Expected result:** You can reach the pre-onboarding form for each selected candidate.

---

### 3.7 Pre-Onboarding Form
**Role:** Agency | **Menu path:** Selected Candidates > Pre-Onboarding | **URL:** /agency/onboarding/pre/{candidate id}
**Purpose:** Collects the selected candidate's personal, KYC and previous-employment details for HR verification.
**Steps:**
1. Check the pre-filled Job Details (Agency Name, Request ID, Project, Department, Sub Department, Designation, Level Code).
2. Enter Personal Details: Full Name, Email, Mobile Number (10 digits), Alternate Mobile Number, Date of Birth, Gender (Male, Female, Other), Blood Group, Address.
3. Enter KYC Details: Aadhaar Number (12 digits), PAN Number (for example ABCDE1234F), and upload the Aadhaar and PAN documents.
4. Enter Emergency Contact Details: Contact Name, Relation, Mobile.
5. Enter Previous Employment Details: Company Name, Start Date, End Date, experience in Years and Months. Upload Experience / Relieving Documents and Company Payroll Proof.
6. Enter Joining Date, Onboarding Date and Onboarding Location.
7. Tick the items in the Document Checklist and submit the form.

[Screenshot: 3.7 – Pre-onboarding form with personal, KYC and previous employment sections]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Mobile and Email | Checked on the spot for duplicates. |
| Upload Aadhaar Document / Upload PAN Document | Attach KYC documents. |
| Experience / Relieving Documents, Company Payroll Proof | Attach previous employment proof. |
| Document Checklist | Confirms which documents were collected. |
| Submit | Sends the form for HR Onboarding Verification. |

**Expected result:** The candidate moves to HR verification and then appears under Track Onboarding.

---

### 3.8 Track Onboarding
**Role:** Agency | **Menu path:** Track Onboarding | **URL:** /agency/onboarding
**Purpose:** Shows onboarded employees and lets the agency mark an employee as resigned.
**Steps:**
1. Open **Track Onboarding**.
2. Use **Search** (placeholder "Search employees...") to find an employee.
3. Review Employee, Employee Code, Project, Department, Designation, Joining Date and MahaIT Onboarding Date. Status shows Onboarded.
4. To record a resignation, click **Mark Employee Resigned** on the row. Enter the **Resignation Date** and click **Confirm Resignation** (or **Cancel**).
5. Resigned employees can be viewed at /agency/onboarding/resigned.

[Screenshot: 3.8 – Track Onboarding list with the resignation dialog]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Search | Filters employees. |
| Mark Employee Resigned | Opens the resignation dialog. |
| Resignation Date | Date the employee resigned. |
| Confirm Resignation / Cancel | Saves or closes the dialog. |

**Expected result:** The employee is marked resigned and appears in the Employee Relieving Report.

---

### 3.9 Internal Assessments
**Role:** Agency | **Menu path:** Internal Assessments | **URL:** /agency/internal-assessments
**Purpose:** Lets the agency handle Level 2 interviews and assessments for candidates, request by request.
**Steps:**
1. Open **Internal Assessments** (Internal Assessment Workbench). Requests are listed with Request ID, Project, and counts of Assessment Submitted candidates.
2. Click **View** on a request to see its candidates (Candidate, Designation, Level 2 Status, L2 Qualification, Assessment).
3. Click **View** on a candidate to open the assessment detail.
4. Read the Level 1 Interview Snapshot, Panel Feedback Details and Assessment Feedback (scores such as Technical, Comm., Leader., Exp., Total).
5. Under Level 2 Workflow enter Interview Date *, Time Slot * (for example 10:00 AM - 10:30 AM), Meeting Link * and optional Level 2 Remarks.
6. After the interview, enter Final Assessment Remarks and the L2 Qualification result, then save.

[Screenshot: 3.9 – Internal assessment detail with Level 2 Workflow form]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| View | Opens a request or a candidate's assessment. |
| Interview Date *, Time Slot *, Meeting Link * | Required Level 2 interview details. |
| Level 2 Remarks / Final Assessment Remarks | Notes recorded on the candidate. |
| Level 2 Status / L2 Qualification | Shows whether the candidate qualified. |

**Expected result:** The Level 2 interview schedule and outcome are saved against the candidate.

---

### 3.10 Employee Attendance Report
**Role:** Agency | **Menu path:** Attendance Report | **URL:** /agency/attendance-report
**Purpose:** Shows month-wise attendance of the agency's employees, with export.
**Steps:**
1. Open **Attendance Report**.
2. Pick the Month and Year, and the employee Type if needed.
3. Type in the search box (placeholder "Employee, code, designation") to narrow the list; the list filters as you type.
4. Click **Reset** to clear the filters.
5. Click **Export CSV** or **Export PDF** to download the report.

[Screenshot: 3.10 – Employee Attendance Report with filters and Export buttons]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Month, Year, Type, Search | Filter the report. |
| Present, Leave, Holiday, Week Off, Tour, Comp Off, Absent + Leave, Payable | Day counts per employee. |
| Reset | Clears filters. |
| Export CSV / Export PDF | Downloads the report. |

**Expected result:** The report lists each employee with attendance counts. "No attendance records found" shows if nothing matches.

---

### 3.11 Monthly Bill (Invoice) – list
**Role:** Agency (view only) | **Menu path:** Monthly Bills | **URL:** /agency/monthly-bills
**Purpose:** Lists the monthly bills generated for the agency.
**Steps:**
1. Open **Monthly Bills** (Agency Monthly Bills).
2. Review Bill ID, Month, Type, Employees, Attendance Amount, Agency Margin and Total.
3. Use **Previous / Next** to change pages.
4. Click a bill to open it.

[Screenshot: 3.11 – Agency Monthly Bills list]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Bill row / Action | Opens the bill. |
| Previous / Next | Changes page. |

**Expected result:** You see all bills raised for your agency. Bills are generated by HR (Generate Bill); the agency cannot create them.

---

### 3.12 Monthly Bill – detail and download
**Role:** Agency | **Menu path:** Monthly Bills > open a bill | **URL:** /agency/monthly-bills/{bill id}
**Purpose:** Shows the full bill statement and lets the agency print or download it.
**Steps:**
1. Open a bill from the list.
2. Review Bill Particulars (Bill Number, Bill Period, Agency Name, Generated Date), Amount Summary, Attendance Code Legend and Annexure I - Employee-Wise Bill Calculation.
3. Check the Grand Total and Total Bill Amount.
4. Click **Print** to print, or use the PDF download to save the bill.

[Screenshot: 3.12 – Monthly bill detail with Annexure I table]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Print | Prints the bill. |
| Download PDF | Saves the bill as a PDF (/agency/monthly-bills/{id}/download/pdf). |
| Annexure I table (Employee Details, Designation / Level, Monthly Rate, Payable Days, Amount) | Per-employee bill calculation. |

**Expected result:** You get a printable or downloadable bill. The amount is payable subject to audit and approval.

---

### 3.13 Employee Relieving Report
**Role:** Agency | **Menu path:** Reports > Relieving Report | **URL:** /agency/reports/relieving
**Purpose:** Lists employees who have resigned or been relieved, with export.
**Steps:**
1. Open **Employee Relieving Report**.
2. Review Employee ID, Employee Name, Resignation Date, Exit Date and Current Status.
3. Use **Previous / Next** to move through pages.
4. Use the Excel or PDF export button to download the list.

[Screenshot: 3.13 – Employee Relieving Report table]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Export Excel | Downloads the list as Excel (/agency/reports/relieving/export/excel). |
| Export PDF | Downloads the list as PDF (/agency/reports/relieving/export/pdf). |
| Previous / Next | Changes page. |

**Expected result:** You see all relieved employees and can download the report.

---

### 3.14 Agency Master (used by Admin and HR)
**Role:** Admin / HR (not Agency) | **Menu path:** Master > Agency Master Entry | **URL:** /master/agencies
**Purpose:** Admin or HR creates and maintains agencies and their login users.
**Steps:**
1. Open **Agency Master Entry**. Use the search box ("Search by name, type or status") and **Previous / Next**.
2. To add an agency, click the add button to open the form (/master/agencies/new). To change one, click edit on its row.
3. Fill in Agency Name, Agency Type, Entity Type, PAN Number, GST Number (with GST certificate), Certificate of Incorporation No. (with certificate), MSME Registered (Yes/No), Official Address, Permanent Address (use "Same as" to copy), Official Email ID, Telephone Number.
4. Fill in Contact Person Name, Contact Person Mobile, Designation, Company Email.
5. Fill in bank details: Bank Name, Branch, Account Type, Account Number, IFSC Code, and upload the Cancelled Cheque. Uploads are PDF or image, max 5MB.
6. Save the agency. When editing, leave PAN, GST, IFSC, account number or certificate number blank to keep the existing value.
7. In the **Agency Users** section, click **Add User**: enter Name, Email, Mobile Number and Level (L1, L2 or L3), then save. Use deactivate on a user row to stop their access.
8. Use the status action on the list row to activate or deactivate the agency.

[Screenshot: 3.14 – Agency Master Entry form and Agency Users table]

**Fields & buttons:**
| Field/Button | What it does |
|---|---|
| Agency Master Entry | Opens the agency list and form. |
| Status | Shows and changes whether the agency is active. |
| Add User | Creates an agency login user (Admin or HR only). |
| Cancel | Leaves the form without saving. |

**Expected result:** The agency and its users are saved. Active agency users can then log in and use chapter 3 screens.
