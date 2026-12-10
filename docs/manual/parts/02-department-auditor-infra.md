# Part 2 – Department, Auditor and Infra Users

## Chapter 1: Department User (ROLE_DEPARTMENT)

**Workflow summary:** A department first registers itself on the public registration page and receives login details by email and mobile. After login the department creates a manpower application (project, designations, levels, months), uploads its work order and submits it. HR and the Auditor review it; if it is sent back, the department corrects and resubmits. Once the request is approved, the department pays the advance against the tax invoice and uploads proof of payment. Agencies then submit candidates, which the department shortlists, interviews and finally selects.

**Who can use this:** Users with the Department role (department officers). Registration (1.1) needs no login. Menus are assigned by the administrator, so you may not see every screen listed below.

### 1.1 Department Registration
**Role:** Public (no login) | **Menu path:** Login page > Department registration link | **URL:** /register/department-registration
**Purpose:** Register a new department or sub-department so it can log in to the recruitment system.
**Steps:**
1. Open the registration page. Under Department Mapping choose **Department** (or select **Other / Not listed**).
2. Choose **Sub-department** (or **Other / Not listed**). If you chose Other, type **New Department Name** and/or **New Sub-department Name**.
3. Enter **Office Address**.
4. Under Primary Contact enter **Contact Name**, **Designation**, **Mobile Number** and **Email Address**. Click **Send OTP** next to the mobile and the email, enter the codes and click **Verify OTP** for each. (When OTP is switched off by the administrator these checks are skipped; the page shows a note.)
5. Fill the **Secondary Contact** block: **Contact Name**, **Designation**, **Mobile Number**, **Email Address**.
6. Under billing details enter **Department Name for Bill**, **GST Number**, **PAN Number**, **TAN Number** and **Billing Address**.
7. Upload **GST Document**, **PAN Document** and **TAN Document** (PDF only).
8. Read the declaration to the end, tick the acceptance box, then click **Submit Registration**.

[Screenshot: 1.1 – Completed registration form with the declaration box ticked]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Department / Sub-department | Picks the office; "Other / Not listed" lets you type a new name. |
| Send OTP / Verify OTP | Sends and checks a code for the mobile and email. |
| GST / PAN / TAN Number and Document | Billing identity and supporting PDF proof; all documents are required. |
| Submit Registration | Enabled only after the declaration is read and accepted. |
| Back to Login | Returns to the login page. |

**Expected result:** You are taken to the login page with the message "Department registration submitted successfully. Login credentials have been sent to your registered email and mobile number."

### 1.2 Department Dashboard
**Role:** Department | **Menu path:** Home / Dashboard | **URL:** /department/home (also /department/dashboard)
**Purpose:** Give an overview of the department's projects, employees and pending payments.
**Steps:**
1. Log in. You land on the dashboard.
2. Read the **Projects Registered** and **Employees Count** tiles. Click a tile to open the Project List (Request ID, Application Type) or Employee List (Employee Code, Name, Email).
3. In **Current Running Projects** check **Project Name**, **Start Date**, **Allocated Employees**, **Status**.
4. In the **Payment** column click **Pay Now** for a project with payment pending (opens 1.8). A "Paid" mark shows when no payment is pending.
5. Click **View Profile** to open the profile (1.3).

[Screenshot: 1.2 – Dashboard with tiles and the Current Running Projects table]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Projects Registered / Employees Count | Counts; click to show the project or employee list. |
| Pay Now | Opens the advance payment form for that project. |
| View Profile | Opens the department profile. |

**Expected result:** You see current counts and running projects; "No running projects" is shown when none exist.

### 1.3 Department Profile
**Role:** Department | **Menu path:** Dashboard > View Profile | **URL:** /department/profile
**Purpose:** View the registered details of your department.
**Steps:**
1. Open the profile page.
2. Review Department Details (Department Name, Sub-Department Name, Office Address), Login Account Details (User Name, Email, Mobile Number, Terms Accepted), Primary Contact, Secondary Contact, Billing and Compliance Details and Uploaded Registration Documents.
3. Click a document (**GST Document**, **PAN Document**, **TAN Document**) to open it.
4. Click **Update Profile** to edit, or **Back to Dashboard**.

[Screenshot: 1.3 – Department profile page]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Update Profile | Opens the edit page (1.4). |
| Back to Dashboard | Returns to the dashboard. |

**Expected result:** Your registration details are shown read-only.

### 1.4 Edit Department Profile
**Role:** Department | **Menu path:** Profile > Update Profile | **URL:** /department/profile/edit
**Purpose:** Correct contact, billing or document details.
**Steps:**
1. Change **Office Address** if needed.
2. Update Primary Contact (**Contact Name**, **Designation**, **Mobile Number**; the Primary Email is the login user name) and Secondary Contact (**Email Address**).
3. Update Billing and Compliance: **Department Name for Bill**, **GST Number**, **PAN Number**, **TAN Number** (leave blank to keep the existing number), **Billing Address**.
4. Optionally replace **GST Document**, **PAN Document**, **TAN Document** (PDF, PNG, JPG or JPEG, max 5 MB).
5. Click **Update Profile**, or **Cancel** / **Back to Profile** to leave without saving.

[Screenshot: 1.4 – Edit Department Profile form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Update Profile | Saves the changes. |
| Cancel | Discards changes. |

**Expected result:** You return to the profile page showing the updated details.

### 1.5 Department Manpower Applications (list)
**Role:** Department | **Menu path:** Manpower Applications | **URL:** /department/manpower/list
**Purpose:** See all manpower applications raised by your department and their status.
**Steps:**
1. Open the list. Use the **Search applications...** box to filter.
2. Check **Request ID**, **Project Name**, **Application Type**, **Status**, **Total Estimated Cost**, **Last Updated**.
3. Click **New Application** to start a request, or **View / Edit** to open an existing one.

[Screenshot: 1.5 – Manpower Applications list with status badges]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| New Application | Opens a blank application form (1.6). |
| View / Edit | Opens the saved application. |
| Status | Draft, Save and Forward to HR, Sent Back by HR, Corrected by Department, Review then Forward to Audit, Rejected by HR, Auditor Review, Sent Back by Auditor, Review and Approved, Completed. |

**Expected result:** A paged list of your applications, newest changes shown in Last Updated.

### 1.6 New / Edit Manpower Application (requisition)
**Role:** Department | **Menu path:** Manpower Applications > New Application (or View / Edit) | **URL:** /department/manpower/apply and /department/manpower/{id}/edit
**Purpose:** Request manpower for a project, with designations, levels, months and the work order.
**Steps:**
1. Enter **Project Name** and choose **Application Type**.
2. Choose **Designation** and **Level**, then click **Add**. The row shows Monthly Rate, **Number of Manpower** and **Months**; the Total Cost is calculated.
3. Repeat step 2 for every designation. Use the row's Action button to remove a row.
4. Check **Total Manpower Value (Excl. Commissions & Taxes)**, **Total Tax (INR)** and **Total Estimated Cost (INR, Including Taxes)**.
5. Enter the **Work Order Number** and upload the **Work Order Document / Demand / Requisition Letter**. Click **View Selected** to check the file (when editing, the saved file can be opened).
6. Click **Save as Draft** to keep working later, or **Preview & Submit**. In the preview (project, type, work order number, rate/month, totals, Grand Total) click **Edit** to go back or **Confirm & Submit**.
7. If HR or the Auditor sent the request back, open it with View / Edit, read the **Application Activity Timeline** (Timestamp, Activity, Status Change, Actor, Remarks), correct and submit again.

[Screenshot: 1.6 – Application form with designation rows and totals]
[Screenshot: 1.6 – Preview Department Manpower Application dialog]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Add | Adds the selected designation and level to the table. |
| Save as Draft | Saves without sending for review. |
| Preview & Submit / Confirm & Submit | Shows a summary, then sends the application forward. |
| View Selected | Opens the chosen work order file. |
| Back to List | Returns to the list. |

**Expected result:** Message "Application saved successfully. Request ID: ..." and the application appears in the list with its new status.

### 1.7 Work Order View
**Role:** Department (also HR and Auditor on their screens) | **Menu path:** Manpower Applications > View / Edit | **URL:** /department/manpower/download-work-order/{applicationId}
**Purpose:** Open or download the work order document uploaded with an application.
**Steps:**
1. Open the application with **View / Edit**.
2. In the Work Order Document field click the link / **View Selected**.

[Screenshot: 1.7 – Work order file link on the application form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Work Order link | Downloads the uploaded work order file. |

**Expected result:** The work order file opens or downloads.

### 1.8 Advance Payment List
**Role:** Department | **Menu path:** Payment List > Advance Payment List | **URL:** /department/payment/list
**Purpose:** Start new advance payments and track existing ones.
**Steps:**
1. Under **Initiate New Advance Payment** find the project (Request ID, Project Name, Total Estimated Cost) and click **Initiate Payment**.
2. Under **Existing Advance Payment Records** check **Receipt No**, **Amount (INR)**, **Status**, **Last Updated**.
3. Click **Edit** (visible for Draft, Sent Back by HR or Sent Back by Auditor) or **View** (visible once Review and Approved).
4. Use the search box (**Search payment records...**) to filter.

[Screenshot: 1.8 – Advance Payment List with eligible projects and existing records]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Initiate Payment | Opens the payment form for that project. |
| Edit / View | Opens an existing payment record. |

**Expected result:** Only projects whose manpower phase is complete are offered for payment; records show their current status.

### 1.9 Advance Payment Detail (pay and upload receipt)
**Role:** Department | **Menu path:** Advance Payment List > Initiate Payment / Edit (or dashboard Pay Now) | **URL:** /department/payment/apply/{applicationId} and /department/payment/{paymentId}/edit
**Purpose:** Record the payment made against the tax invoice and upload proof.
**Steps:**
1. Review the read-only header: Request ID, Project Name, Project Code, Current Status, TI Number, Tax Invoice Amount, Partially Paid, Balance Amount.
2. Check **Tax Invoice** (selected automatically).
3. Enter **UTR / Transaction ID**.
4. Choose **Mode of Payment** (RTGS, NEFT or Cheque). For Cheque enter **Cheque No**.
5. Enter **Amount to Pay (INR)** (it cannot exceed the balance amount).
6. Upload **Proof of Payment (Receipt Copy)** (required for a new payment; when editing, **View** opens the current file).
7. Add **Remarks** if needed.
8. Click **Save as Draft** or **Submit for Verification**.

[Screenshot: 1.9 – Advance Payment Detail form filled in]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Save as Draft | Saves the payment record without sending it. |
| Submit for Verification | Sends the payment to the Auditor. |
| View (next to Current) | Opens the uploaded receipt. |

**Expected result:** Message "Payment record processed successfully." and you return to the Advance Payment List.

### 1.10 Advance Payment Review and Receipt
**Role:** Department | **Menu path:** Advance Payment List > View | **URL:** /department/payment/{paymentId}/view and /department/payment/{paymentId}/receipt
**Purpose:** Follow a payment to approval and open the receipt.
**Steps:**
1. Click **View** on an approved record.
2. Read the details and the activity table (Timestamp, Activity, Status Change, Actor, Remarks).
3. Open the receipt file from the page.

[Screenshot: 1.10 – Payment review page with activity history]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Receipt link | Opens the uploaded proof of payment. |

**Expected result:** The page is for tracking only; the review decision is made by the Auditor.

### 1.11 Tax Invoice
**Role:** Department (also HR, Admin, Auditor) | **Menu path:** Opened from the payment and application screens | **URL:** /invoice/tax-invoices/application/{applicationId}
**Purpose:** View the tax invoice generated for an approved application.
**Steps:**
1. Open the invoice link from the application or payment record.
2. Review the invoice.
3. Use the print button to print or save it.

[Screenshot: 1.11 – Tax invoice page]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Print | Prints the invoice. |

**Expected result:** The invoice is shown in a printable layout.

### 1.12 Candidate Shortlisting – Projects
**Role:** Department | **Menu path:** Candidate Shortlisting | **URL:** /department/candidate-shortlisting/projects
**Purpose:** See, per project, how many candidates agencies have submitted and where they stand.
**Steps:**
1. Open the page and read the summary tiles (**Shortlisted**, **Available For Interview**, **Pending Final Decision**, **Selected Candidates**).
2. In the table check **Request ID**, **Project Name**, **Candidates**, **Pending For Review**, **Shortlisted**, **Rejected**, **Available For Interview**, **Pending Final Decision**, **Selected**, **Last Submitted At**.
3. Click a project (or a count) to open its candidate list (1.13). Click the **Available For Interview** or **Selected Candidates** tile for 1.15 / 1.16.

[Screenshot: 1.12 – Candidate Shortlisting project list]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Count links | Open the candidate list for that project. |
| Back to Home | Returns to the dashboard. |

**Expected result:** One row per project with live counts.

### 1.13 Candidate List and Shortlisting
**Role:** Department | **Menu path:** Candidate Shortlisting > project | **URL:** /department/candidate-shortlisting/projects/{id}/candidates
**Purpose:** Shortlist or reject candidates submitted by agencies.
**Steps:**
1. Search by candidate, agency, email or mobile, or filter by status (Pending Review, Shortlisted For Action, Submitted By Agency, Shortlisted By Department, Rejected By Department, Interview Scheduled By Agency). Click the clear button to reset.
2. Review each row: **Agency**, **Candidate**, **Designation**, **Experience**, **Joining Time**, **Tentative Joining Date**, **Status**, **Resume**.
3. Open the **Resume**.
4. In the Shortlisting Action cell pick **Select Interview Authority** (DEPARTMENT or MAHAIT_HR) and type **Remarks** (mandatory for reject).
5. Click **SHORTLIST** or **REJECT**.
6. For shortlisted candidates click **Open Interview Workflow** (1.14).

[Screenshot: 1.13 – Candidate list with Shortlist and Reject buttons]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Interview Authority | Decides who conducts the interview. |
| Remarks | Reason for the decision; required when rejecting. |
| Shortlist / Reject | Saves your decision. |
| Open Interview Workflow | Opens the interview screen. |

**Expected result:** Message "Candidate review decision saved successfully." and the candidate status updates.

### 1.14 Interview Review and Final Decision
**Role:** Department | **Menu path:** Candidate list > Open Interview Workflow | **URL:** /department/candidate-shortlisting/projects/{id}/candidates/{interviewId}/interview-review
**Purpose:** Handle interview timing, record the assessment and decide whether to select the candidate.
**Steps:**
1. Check the interview details: Agency, Designation, Status, Interview Date Time, Time Slot, Interview Link, Interview Remarks.
2. To ask for another time, enter **Change Request Reason** and click **Send Time Change Request**.
3. When the interview authority is Department, fill the **Interview Assessment Sheet**: candidate details, marks (0 to 5) and **Remarks** per criterion, **Grade**, **Recommendation Status** (Recommended / Not Recommended), **Final Remarks**, and **Panel Member Name** and **Panel Member Designation** (first two required).
4. Click **Submit Assessment** (shows **Update Assessment** if already submitted).
5. Review the Submitted Assessment Snapshot and panel feedback.
6. Under **Final Selection Decision** choose **Decision** (Select or Reject), add **Decision Remarks** (optional) and click **Save Final Decision**. The assessment (or panel feedback) must be submitted first.

[Screenshot: 1.14 – Interview assessment sheet]
[Screenshot: 1.14 – Final Selection Decision section]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Send Time Change Request | Asks the agency to reschedule. |
| Submit Assessment / Update Assessment | Saves the scoring sheet. |
| Save Final Decision | Selects or rejects the candidate. |

**Expected result:** The final decision is shown on the page and selected candidates appear in the Selected Candidates list.

### 1.15 Available For Interview Schedule
**Role:** Department | **Menu path:** Candidate Shortlisting > Available For Interview tile | **URL:** /department/candidate-shortlisting/interview-schedule-candidates
**Purpose:** List shortlisted candidates whose interview is scheduled.
**Steps:**
1. Open the list: **Request ID**, **Project**, **Agency**, **Candidate**, **Designation**, **Experience**, **Interview Date & Time**.
2. Use the meeting link button to join the interview (shows "Meeting Link Disabled" when no link is available).
3. Click **Open Interview Workflow**.

[Screenshot: 1.15 – Interview schedule list]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Meeting link | Opens the online interview. |
| Open Interview Workflow | Opens screen 1.14. |

**Expected result:** You can reach each interview and its assessment from one list.

### 1.16 Selected Candidates
**Role:** Department | **Menu path:** Candidate Shortlisting > Selected Candidates tile | **URL:** /department/candidate-shortlisting/selected-candidates
**Purpose:** See candidates finally selected by the department.
**Steps:**
1. Open the list: **Request ID**, **Project**, **Agency**, **Candidate**, **Designation**, **Experience**, **Selected At**.
2. Click **Open Workflow** for details.

[Screenshot: 1.16 – Selected Candidates list]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Open Workflow | Opens the interview record. |

**Expected result:** Selected candidates are listed; once onboarded they show on 1.17.

### 1.17 Department Onboarded Employees
**Role:** Department | **Menu path:** Onboarded Employees | **URL:** /department/onboarded
**Purpose:** See employees onboarded for your department.
**Steps:**
1. Open the page and read the table: **Employee Code**, **Request ID**, **Email**, **Level**, **Employee**, **Designation**, **Joining Date**, **MahaIT Onboarding Date**, **Status**.

[Screenshot: 1.17 – Onboarded employees list]

**Fields & buttons:** No actions; read-only list.

**Expected result:** Your department's onboarded employees are displayed.

### 1.18 Employee Relieving Report
**Role:** Department (HOD) | **Menu path:** Reports > Relieving | **URL:** /department/reports/relieving
**Purpose:** Track employees who have resigned or are being relieved.
**Steps:**
1. Open the report and read: **Employee ID**, **Employee Name**, **Resignation Date**, **Exit Date**, **Current Status**.

[Screenshot: 1.18 – Relieving report]

**Fields & buttons:** No actions; read-only.

**Expected result:** A list of resigning employees with their current status.

---

## Chapter 2: Auditor (ROLE_AUDITOR)

**Workflow summary:** The Auditor logs in and lands on the Department Audit Queue. They pick a department, then a sub-department, then a request, check the registration documents, costs and work order, and either approve (final; the proforma invoice is generated) or send the request back. The Auditor also reviews advance payments submitted by departments and can view all generated tax invoices.

**Who can use this:** Users with the Auditor role only. Approved requests cannot be changed again.

### 2.1 Department Audit Queue
**Role:** Auditor | **Menu path:** Department Requests | **URL:** /auditor/department-requests
**Purpose:** List departments that have requests waiting for audit.
**Steps:**
1. Log in; this is your landing page.
2. Use **Search by department or sub-department name...** to filter.
3. Open a department card.

[Screenshot: 2.1 – Department Audit Queue]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Search box | Filters departments and sub-departments. |

**Expected result:** The sub-department list for the chosen department opens. "No Departments Found" is shown when the queue is empty.

### 2.2 Sub-Department Audit Queue
**Role:** Auditor | **Menu path:** Department Requests > department | **URL:** /auditor/department-requests/{departmentId}/subdepartments
**Purpose:** Choose the sub-department whose applications you will audit.
**Steps:**
1. Read **Sub-Department** and **Queue Applications** (count).
2. Click **Open Queue** (only available when the count is above zero).

[Screenshot: 2.2 – Sub-Department Audit Queue]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Open Queue | Opens the applications for that sub-department. |

**Expected result:** The applications list (2.3) opens.

### 2.3 Queue Applications
**Role:** Auditor | **Menu path:** Department Requests > department > sub-department | **URL:** /auditor/department-requests/{departmentId}/subdepartments/{subDepartmentId}/applications
**Purpose:** List applications in the auditor queue.
**Steps:**
1. Read **Request ID**, **Project Name**, **Application Type**, **Status**, **Estimated Cost**, **Last Updated**.
2. Click **Audit Review** on a row.

[Screenshot: 2.3 – Queue Applications list]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Audit Review | Opens the application audit screen. |

**Expected result:** The Application Audit page opens. "No auditor queue applications found." shows when empty.

### 2.4 Application Audit (approve or send back)
**Role:** Auditor | **Menu path:** Queue Applications > Audit Review | **URL:** /auditor/department-requests/{departmentId}/subdepartments/{subDepartmentId}/applications/{applicationId}
**Purpose:** Verify an application and approve it or return it to the department.
**Steps:**
1. Under **Verification Documents** open the GST, PAN and TAN documents.
2. Check the designation table (**Designation**, **Level**, **Rate**, **Qty**, **Months**, **Cost**, **Agency Comm.**, **MahaIT Comm.**, **GST(18%)**, **Grand Total**) and the tax component table (Rate %, Tax Amount).
3. Open the work order file if shown.
4. Click **Preview Proforma Invoice** to see the invoice (opens in a new tab).
5. Enter **Review Remarks** (mandatory for Send Back).
6. Click **Approve Request** or **Send Back to Sub-Dept**.
7. Use **Timeline** to see earlier activity.

[Screenshot: 2.4 – Application Audit page with costs and decision buttons]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Preview Proforma Invoice | Shows the invoice before approval. |
| Review Remarks | Your comments to the department. |
| Approve Request | Final approval; cannot be changed afterwards. |
| Send Back to Sub-Dept | Returns the request to the department for correction. |

**Expected result:** Approval shows "Application approved and completed. This approval is final and cannot be changed. Proforma invoice generated." Send back shows "Application sent back successfully."

### 2.5 Department Advance Payment Review (list)
**Role:** Auditor | **Menu path:** Department Payments | **URL:** /auditor/department/payment/list
**Purpose:** List advance payments submitted by departments awaiting review.
**Steps:**
1. Use the **Filter payments...** box if needed.
2. Read **Request ID**, **Project Name**, **Receipt Number**, **Amount (INR)**, **Status**, **Last Updated**.
3. Click **Review**.

[Screenshot: 2.5 – Department Advance Payment Review list]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Review | Opens the payment for decision. |

**Expected result:** The payment review page (2.6) opens.

### 2.6 Payment Review
**Role:** Auditor | **Menu path:** Department Payments > Review | **URL:** /auditor/department/payment/{paymentId}
**Purpose:** Approve a payment or send it back to the department.
**Steps:**
1. Check the payment details and open the receipt copy.
2. Choose **Auditor Decision** (APPROVE or SEND_BACK).
3. Enter **Review Remarks**.
4. Click the submit button.
5. Read the activity table (Timestamp, Activity, Status Change, Actor, Remarks) for history.

[Screenshot: 2.6 – Payment review with decision dropdown]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Auditor Decision | Approve, or send back for correction. |
| Review Remarks | Comment recorded in the history. |

**Expected result:** The payment status changes; an approved payment can then be viewed by the department.

### 2.7 Generated Department Tax Invoices
**Role:** Auditor | **Menu path:** Department Tax Invoices | **URL:** /auditor/department-tax-invoices
**Purpose:** Review all tax invoices generated for departments.
**Steps:**
1. Read **Request ID** (with the TI number), **Project Name**, **Generated On**.
2. Click **View Invoice** to open the invoice (print from there; **Back** returns to the list).
3. Click **View Audit Details** to see who generated or updated it, with Action, User Name, User Id, Login Id, Action Time and Details.

[Screenshot: 2.7 – Generated Department Tax Invoices list]
[Screenshot: 2.7 – Invoice Audit Details]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| View Invoice | Opens the tax invoice. |
| View Audit Details | Opens the invoice activity history. |

**Expected result:** The invoice or its audit trail is displayed.

---

## Chapter 3: Infra User (ROLE_INFRA)

**Workflow summary:** The Infra user logs in to the IT Infrastructure and Asset Utilities page. They add asset categories, register assets (owned or rented), then allocate available assets to employees. Allocated assets can be replaced or returned. The Asset List shows the full inventory.

**Who can use this:** Users with the Infra role. The page address is /infra/utilities/assets, which is the Infra landing page.

### 3.1 IT Infrastructure and Asset Utilities
**Role:** Infra | **Menu path:** Asset Utilities | **URL:** /infra/utilities/assets
**Purpose:** Summary of assets, plus adding categories and assets.
**Steps:**
1. Read the tiles: **Total Assets**, **Allocated Assets**, **Available Assets**, **Damaged/Lost**.
2. To add a category click **Add Category**, enter **Category Name** (for example Laptop, Mobile) and **Description**, then **Save Category** (or **Cancel**).
3. To register an asset click **Add Asset** and fill **Category**, **Asset Code / Serial No**, **Asset Name**, **Make / Model**, **Ownership** (Owned or Rented), **Purchase Date**, **Warranty Expiry**, and for rented assets **Rent Start Date** and **Rent End Date**, plus **Notes**.
4. Click **Save Asset**.
5. Use **Asset List** or **Allocated Assets** to open the other screens.

[Screenshot: 3.1 – Asset Utilities page with tiles]
[Screenshot: 3.1 – Add Asset form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Add Category / Save Category | Creates an asset category. |
| Add Asset / Save Asset | Registers a new asset in the inventory. |
| Asset List | Opens the inventory (3.2). |
| Allocated Assets | Opens the allocations screen (3.3). |

**Expected result:** Messages "Asset category added successfully." or "Asset added successfully."; a new asset starts as available.

### 3.2 Asset Inventory
**Role:** Infra | **Menu path:** Asset Utilities > Asset List | **URL:** /infra/utilities/assets/inventory
**Purpose:** View the master list of owned and rented assets.
**Steps:**
1. Choose **Rows** per page and click **Apply**.
2. Read **Asset Code**, **Name**, **Make / Model**, **Category**, **Ownership**, **Rental Period**, **Purchase Date**, **Warranty Expiry**, **Status**.
3. Use **Previous** / **Next** to page.

[Screenshot: 3.2 – Asset Inventory table]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Rows / Apply | Sets page size. |
| Previous / Next | Moves between pages. |

**Expected result:** A read-only inventory list.

### 3.3 Allocated Assets (allocate, replace, return)
**Role:** Infra | **Menu path:** Asset Utilities > Allocated Assets | **URL:** /infra/utilities/assets/allocations
**Purpose:** Assign assets to employees and manage current assignments.
**Steps:**
1. To allocate, pick **Employee**, **Available Asset**, **Allocation Date**, optional **Remarks**, then click **Allocate Asset**.
2. To find an assignment type in **Search allocated assets** (serial no., make/model, employee or category), choose **Rows** and click **Search** (**Clear** resets).
3. Read **Employee**, **Asset**, **Ownership**, **Category**, **Allocated Date**, **Status**.
4. To swap an asset click **Replace**, choose **New asset** (available asset), enter **Reason for replacement** and confirm (**Cancel** closes).
5. To take an asset back click **Return**, enter **Return condition** and confirm.

[Screenshot: 3.3 – Allocation form and allocations table]
[Screenshot: 3.3 – Replace Allocated Asset dialog]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Allocate Asset | Assigns the asset to the employee. |
| Replace | Swaps the allocated asset for another available one. |
| Return | Marks the asset as returned with its condition. |

**Expected result:** Messages "Asset allocated successfully.", "Asset replaced successfully." or "Asset returned successfully."; the table updates.
