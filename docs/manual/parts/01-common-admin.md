# Part 1 – Common Screens, Administrator, MahaIT Admin and User

## Chapter 1. Common Screens (all signed-in users)

**Who can use this**

| Screen | Who can open it |
|---|---|
| 1.1 Login page | Everyone (no sign-in needed) |
| 1.2 Forgot / reset password | Everyone (no sign-in needed) |
| 1.3 First-time password change | Any user on first login |
| 1.4 Role landing page / dashboard | Every signed-in user (page depends on role) |
| 1.5 My Profile | Every signed-in user |
| 1.6 Notifications | Every signed-in user |
| 1.7 Privacy Policy | Everyone (no sign-in needed) |
| 1.8 Logout | Every signed-in user |
| 1.9 Holiday, Festival, Event and Working Day Calendar | Admin and HR |
| 1.10 MahaIT Profile (company and bank details) | Admin and HR |

### 1.1 Login page
**Role:** Everyone | **Menu path:** Opens first (no menu) | **URL:** /login (also / and /index)
**Purpose:** Sign in to the MahaIT Recruitment portal with a one-time password (OTP) or with a password.
**Steps:**
1. Open the portal address. The "Sign In" page appears with two options: "OTP Login" and "Password Login".
2. To sign in with OTP: choose "OTP Login". Type your registered email or mobile number in "Email / Mobile".
3. Under "Security check", type the 6 characters shown in the picture (use the refresh button next to the picture if it is unreadable).
4. Click "Send OTP". If both email and SMS are enabled you are asked how to receive the OTP ("OTP Delivery").
5. Type the 6-digit code in "OTP" and click "Login with OTP". (The page may also show a "Captcha" box; fill it if shown.)
6. To sign in with a password: choose "Password Login". Type "Email / Mobile" and "Password" (the eye button shows or hides the password), complete the "Security check" and click "Login".
7. If you cannot remember your password, click "Forgot password?".
8. Departments that are not yet registered can click "Department Registration".

[Screenshot: 1.1 – Sign In page showing OTP Login and Password Login options]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| OTP Login / Password Login | Switches between the two sign-in methods |
| Email / Mobile | Your registered email or mobile number |
| Security check | Picture code (6 characters) you must type to prove you are a person |
| Send OTP | Sends a one-time password to you |
| OTP | The 6-digit code you received |
| Login with OTP / Login | Signs you in |
| Password | Your account password |
| Forgot password? | Opens the forgot-password page |
| Department Registration | Opens the department registration form |
| Privacy policy link | Opens the privacy policy in a new tab |

**Expected result:** You are taken to your role's landing page (see 1.4). If this is your first login, or a password change is required, you are taken to My Profile to change your password first (see 1.3).

### 1.2 Forgot password and reset password
**Role:** Everyone | **Menu path:** Login page > Forgot password? | **URL:** /forgot-password
**Purpose:** Set a new password when you cannot sign in.
**Steps:**
1. On the login page click "Forgot password?".
2. On "Forgot Password", type your "Username / Email / Mobile / Employee Code" and click "Send OTP".
3. On "Verify OTP", type the six-digit code sent to your registered contact details and click "Verify OTP". If it did not arrive, click "Resend OTP".
4. On "Reset Password", type "New Password" and "Confirm Password". The password must have at least 8 characters with an uppercase letter, a lowercase letter, a number and a special character. Click "Reset Password".
5. On "Password Reset Successful", click "Return to Login".

[Screenshot: 1.2 – Reset Password page with New Password and Confirm Password]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Username / Email / Mobile / Employee Code | Identifies your account |
| Send OTP | Sends the OTP |
| OTP | Six-digit code to verify |
| Verify OTP / Resend OTP | Checks the code, or asks for a new one |
| New Password, Confirm Password | The new password, typed twice (eye button shows or hides it) |
| Reset Password | Saves the new password |
| Back to Login / Return to Login | Returns to the sign-in page |

**Expected result:** The "Password Reset Successful" page appears and you can sign in with the new password.

### 1.3 First-time password change
**Role:** Any user | **Menu path:** Automatic after first login | **URL:** /common/profile?passwordChangeRequired=true#security
**Purpose:** Force a new user to replace the starting password before using the portal.
**Steps:**
1. Sign in for the first time. The portal opens "My Profile" at the "Change Password" section.
2. Type "Current Password", "New Password" and "Confirm Password" (8+ characters with uppercase, lowercase, number and special character).
3. Click "Update Password".

[Screenshot: 1.3 – Change Password section shown after first login]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Current Password | The password you were given |
| New Password / Confirm Password | Your new password, typed twice |
| Update Password | Saves it |

**Expected result:** You are returned to the login page with a "password changed" notice; sign in again with the new password.

### 1.4 Role landing page / dashboard
**Role:** All signed-in users | **Menu path:** Home (first page after login) | **URL:** depends on role
**Purpose:** Land on the home page that belongs to your role.
**Steps:**
1. Sign in. The portal opens the page for your role: Admin /admin/dashboard, User /user/dashboard, MahaIT Admin /mahait-admin/dashboard, HR /hr/dashboard, Agency /agency/dashboard, Employee /employee/dashboard, MD /md/dashboard, COO/CTO/CFO /coo/dashboard, Department /department/home, Auditor /auditor/department-requests, and so on.
2. If you have more than one role, the page of the first matching role is used.
3. Use the left-hand menu to open other screens. The menu shows only what the Administrator has given your role.
4. Click the Home link, or open /home, at any time to return to your landing page.

[Screenshot: 1.4 – Landing page with left menu]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Left menu | Lists screens allowed for your role (set by Admin, see 2.5 to 2.7) |
| Dashboard tiles | Show counts such as Active Projects, New Onboarding, Internal Employees, External Employees, Pending Approvals, Alerts (the Admin and User pages show sample figures, marked "Dummy Data") |

**Expected result:** Your role's dashboard is displayed.

### 1.5 My Profile
**Role:** All signed-in users | **Menu path:** Profile (top bar) | **URL:** /common/profile
**Purpose:** View your details, update contact information and change your password.
**Steps:**
1. Open "My Profile". Your name, role(s) and department are shown at the top.
2. In "Profile Details" edit "Name", "Email", "Mobile Number" or "Date of Birth" ("Department" is display only). Click "Update Profile".
3. To change the password, use "Change Password": enter "Current Password", "New Password", "Confirm Password" and click "Update Password".

[Screenshot: 1.5 – My Profile with Profile Details and Change Password]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Name, Email, Mobile Number, Date of Birth | Editable personal details |
| Department | Shown for information only |
| Update Profile | Saves the details |
| Current / New / Confirm Password | Password change fields |
| Update Password | Saves the new password |

**Expected result:** Changing your email or password returns you to the login page; other changes are saved on the page.

### 1.6 Notifications
**Role:** All signed-in users | **Menu path:** Notification > All Notifications (bell icon) | **URL:** /notifications
**Purpose:** Read portal messages sent to you.
**Steps:**
1. Open the bell icon or the "All Notifications" menu.
2. Check the counters "Unread", "Unseen" and "Total" at the top.
3. Click a notification to read it; it is then marked as read.
4. Click "Back" to return to your home page.

[Screenshot: 1.6 – Portal Notifications page with counters]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Unread / Unseen / Total badges | Number of notifications in each state |
| Notification list | Your messages |
| Back | Returns to your home page |

**Expected result:** Opened notifications are marked read and the Unread count goes down.

### 1.7 Privacy Policy
**Role:** Everyone | **Menu path:** Link on login page | **URL:** /privacy-policy
**Purpose:** Explain what data the MahaIT Face Attendance application collects and how it is protected.
**Steps:**
1. Click the privacy-policy link on the login page. It opens in a new tab.
2. Scroll through the numbered sections (information collected, device permissions, use, storage, sharing, retention, employee rights, contact).

[Screenshot: 1.7 – Privacy Policy page]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Contact links | Email and website addresses listed in section 9 |

**Expected result:** The policy is displayed; nothing is saved.

### 1.8 Logout
**Role:** All signed-in users | **Menu path:** Profile menu (top bar) > Logout | **URL:** /logout
**Purpose:** End your session safely.
**Steps:**
1. Click your name or profile icon in the top bar.
2. Click "Logout".

[Screenshot: 1.8 – Top bar profile menu with Logout]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Logout | Ends the session and clears it |

**Expected result:** You return to the login page and must sign in again to open any screen.

### 1.9 Holiday, Festival, Event and Working Day Calendar
**Role:** Admin, HR | **Menu path:** Attendance > Holidays (menu names are set by Admin) | **URL:** /common/holidays
**Purpose:** Maintain holidays, festivals, events and weekend working days shown on the calendar and used for attendance.
**Steps:**
1. Open the calendar. Use the previous/next month arrows to move between months.
2. To add an entry, under "Add calendar entry" choose "Entry type" (Holiday, Festival or Event).
3. Choose "Date selection": "Single date" or "From date to date" (then fill "To date").
4. Fill "Title", optionally "Description" and "Photos", then click "Save entry".
5. To make a Saturday or Sunday a working day, use "Add weekend working day": pick "Working day date", attach "Office order PDF", click "Add working day".
6. To remove an entry, open it and archive it.

[Screenshot: 1.9 – Monthly calendar with Add calendar entry panel]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Entry type | Holiday, Festival or Event |
| Single date / From date to date | One day or a range |
| Title / Description / Photos | Entry details (festival and event details are shown with the entry) |
| Save entry | Saves the entry |
| Working day date / Office order PDF | Weekend working day and its approval order |
| Add working day | Saves the working day |
| Clear | Empties the form |

**Expected result:** The entry shows on the calendar for that month. A simple holiday form (Holiday Date, Holiday Name, "Save Holiday") is also available at /common/holidays/add.

### 1.10 MahaIT Profile (company and bank details)
**Role:** Admin, HR | **Menu path:** Common > MahaIT Profile | **URL:** /common/mahait-profile
**Purpose:** Keep the MahaIT company and bank details that appear on invoices and payment documents.
**Steps:**
1. Open "MahaIT Profile Master" and click "Add Profile" (or "Edit" on a row).
2. Fill "Profile Name", "Company Name", "CIN Number", "PAN Number", "GST Number", "Company Address", "Bank Name", "Branch Name", "Account Holder Name", "Account Number", "IFSC Code". Tick "Active" if this profile should be used.
3. Click "Save Profile".

[Screenshot: 1.10 – MahaIT Profile form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Profile Name to IFSC Code | Company and bank details; when editing, leave the sensitive boxes blank to keep the stored value |
| Active | Marks the profile in use |
| Save Profile | Saves |
| Search box (list) | Finds profiles by name, company, CIN, PAN, GST or bank |

**Expected result:** The profile appears in the list with status and last-updated information; a history of changes (Action, Actor, Timestamp, Details) is shown on the edit page.

---

## Chapter 2. Administrator (ROLE_ADMIN)

**Who can use this**

| Screen | Who can open it |
|---|---|
| 2.1 Users | Admin |
| 2.2 Roles | Admin |
| 2.3 Designation role assignment | Admin |
| 2.4 Internal approver roles | Admin, HR |
| 2.5 Menus | Admin |
| 2.6 Submenus | Admin |
| 2.7 Role menu mapping | Admin |
| 2.8 Holiday calendar (admin view) | Admin |
| 2.9 Internal attendance sync | Admin |
| 2.10 Approved payment reports | Admin |
| Master data screens (Chapter 5) | Opened from menus; see Chapter 5 |

The Admin landing page is /admin/dashboard (see 1.4). All /admin/ screens are locked to the Admin role except 2.4, which HR can also open.

### 2.1 Users
**Role:** Admin | **Menu path:** Admin > Users | **URL:** /admin/users
**Purpose:** Create user accounts, assign roles and organisations, and deactivate accounts.
**Steps:**
1. Open "User management". Use "Search users" and the page-size list (10, 25, 50, 100), then click the search button; "Clear search" resets.
2. Click "Add user".
3. Under "Account details" fill "Full name", "Email address", "Mobile number" (optional) and "Password" (optional; it is encrypted before it is sent).
4. Under "Access and assignment" pick a role from "Select a role to add" in "User roles"; repeat for more roles. Untick a role or use its remove button to revoke it.
5. If you chose a Department role or an Agency role, pick "Department" or "Agency" under "Organisation assignment".
6. Click "Create user".
7. To change a user, click the edit icon in "Actions". To switch off access, click "Deactivate".

[Screenshot: 2.1 – User form with roles and organisation selected]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Search users | Finds users |
| Add user | Opens the new-user form |
| Full name / Email address / Mobile number / Password | Account details |
| User roles | One or more roles for the user |
| Department / Agency | Organisation the user belongs to (shown only for roles that need it) |
| Create user | Saves the account |
| Deactivate | Turns the account off |
| Cancel | Returns to the list |

**Expected result:** The user appears in the list with contact, roles and department. The user must change the password at first login (see 1.3).

### 2.2 Roles
**Role:** Admin | **Menu path:** Admin > Roles | **URL:** /admin/roles
**Purpose:** Add system roles that can be given to users.
**Steps:**
1. Open "Role management" and click "Add role".
2. In "Role name" choose one of the available system role names.
3. Click "Create role".
4. To change a role use the edit icon; to remove one use the delete button. Roles marked "Protected" cannot be deleted.

[Screenshot: 2.2 – Role management list]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Search roles / page size | Filters the list |
| Add role | Opens the form |
| Role name | Pick from the system role list |
| Create role | Saves |
| Delete | Removes an unprotected role |

**Expected result:** "Role created: <name>" is shown and the role is listed. Next, map menus to it (2.7).

### 2.3 Designation role assignment
**Role:** Admin | **Menu path:** Admin > Designation role assignment | **URL:** /admin/designation-role-assignments
**Purpose:** Choose one workforce role per designation and add it to every active employee user with that designation.
**Steps:**
1. Open "Designation role assignment". Use "Search designation or employee" to narrow the list.
2. In "Assign role by designation", pick "Select designation" and "Select role", then click the assign button.
3. Alternatively, in the "Designation access rules" table choose a role in that row and save it.
4. To apply all saved designation rules at once, click "Assign all configured roles".

[Screenshot: 2.3 – Designation access rules table]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Select designation / Select role | The pair to configure |
| Assign all configured roles | Applies every configured rule |
| Designation, Configured role, Assignment progress | Show what is set and how many users are done |

**Expected result:** The role is added to linked users; their existing roles are kept. Employees without a user account show "Not linked".

### 2.4 Internal approver roles
**Role:** Admin, HR | **Menu path:** Admin > Internal approver roles | **URL:** /admin/internal-approver-roles
**Purpose:** Decide which roles can approve or reject leave and tour requests of INTERNAL employees.
**Steps:**
1. Open "Internal approver roles". Read "Approver roles", "Can approve now" and "Applies to".
2. Under "Roles that can approve or reject" tick at least one role.
3. Optionally type "Reason for change" (kept in the log).
4. Click the save button.

[Screenshot: 2.4 – Role checklist for approvers]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Role checkboxes | Roles allowed to approve or reject |
| Reason for change | Optional note saved in the log |

**Expected result:** A success message is shown; if nothing changed it says "No changes to save. The approver roles are the same as before."

### 2.5 Menus
**Role:** Admin | **Menu path:** Admin > Menus | **URL:** /admin/menus
**Purpose:** Create and edit the main menu items that appear in the left menu.
**Steps:**
1. Open "Menu Management". Search by menu name, URL, role, type or status and click "Search" ("Clear" resets).
2. Click "Add Menu".
3. Fill "Menu Name (English)" and "Menu Name (Marathi)".
4. Pick "Menu Type": "Parent Menu (has submenus)" or "Direct Link".
5. Fill "Icon" (for example fa fa-layer-group), "Status" (Active or Inactive) and, for a direct link, "URL".
6. In "Mapped Roles" hold Ctrl to select the roles that will see this menu, then save.
7. To change use "Edit"; to remove use "Delete".

[Screenshot: 2.5 – Menu form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Menu Name (English/Marathi) | Names shown in the menu |
| Menu Type | Parent with submenus, or a direct link |
| Icon | Icon class |
| Status | Active or Inactive |
| URL | Page to open (required for Direct Link) |
| Mapped Roles | Roles that see the menu |
| Edit / Delete | Change or remove an item |

**Expected result:** "Menu created: <name>" (or "Menu updated", "Menu deleted successfully") is shown and the menu appears for the mapped roles.

### 2.6 Submenus
**Role:** Admin | **Menu path:** Admin > Submenus | **URL:** /admin/submenus
**Purpose:** Create and edit the screens listed under a parent menu.
**Steps:**
1. Open "Submenu Management" and click "Add Submenu".
2. Choose "Parent Menu".
3. Fill "Submenu Name (English)", "Submenu Name (Marathi)", "Controller Name", "URL", "Icon" and "Status".
4. In "Mapped Roles" hold Ctrl to select roles (they are also mapped to the parent menu automatically), then save.
5. Use "Edit" or "Delete" on a row to change or remove.

[Screenshot: 2.6 – Submenu form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Parent Menu | The menu this item sits under |
| Submenu Name, Controller Name, URL, Icon | Details of the link |
| Status | Active or Inactive |
| Mapped Roles | Roles that see it |

**Expected result:** "Submenu created: <name>" is shown and it appears under its parent for those roles.

### 2.7 Role menu mapping
**Role:** Admin | **Menu path:** Admin > Role Menu Mapping | **URL:** /admin/role-menu-mappings
**Purpose:** Decide which menus each role sees.
**Steps:**
1. Open "Role Menu Mapping". The list shows "Role ID", "Role Name" and "Mapped Menus".
2. Click "Manage" on a role (or "Add Mapping" and choose the role under "Role").
3. Tick the menus the role should see under "Menus".
4. Click the save button.
5. To remove all menus from a role, click "Clear".

[Screenshot: 2.7 – Menu checklist for a role]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Role | The role being set up |
| Menus (checkboxes) | Menus allowed for the role |
| Manage | Opens the role's mapping |
| Clear | Removes all mappings for the role |

**Expected result:** "Role-menu mapping saved successfully" (or "updated" / "cleared"). Users with that role see the menus on their next page load.

### 2.8 Holiday calendar (admin view)
**Role:** Admin | **Menu path:** Admin > Holiday Calendar | **URL:** /admin/attendance/holidays
**Purpose:** Add holidays and weekend working days that affect attendance, one month at a time.
**Steps:**
1. Pick a month in the month box and click "Load".
2. Click "Add Holiday": enter "Holiday Date" and "Holiday Name", then click "Add Holiday".
3. To add a weekend working day, click "Add Working Day": enter "Working Day Date", attach the "Office Order" file, then click "Add Working Day". Use "View Current Office Order" to open a saved file.
4. To remove an entry click "Manage" on it, then "Archive".
5. "Reset" clears the form. "Internal Attendance Sync" opens 2.9.

[Screenshot: 2.8 – Monthly holiday calendar with Add Holiday panel]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Month / Load | Chooses the month shown |
| Holiday Date, Holiday Name | New holiday |
| Working Day Date, Office Order | New weekend working day and its order |
| Archive | Removes the entry from the calendar |
| Reset | Clears the form |

**Expected result:** The calendar marks the holiday name or "Weekend working day" on the date. Messages: "Holiday archived successfully." or "Working-day override archived successfully." A change log (When, Action, Actor, Summary) is listed.

### 2.9 Internal attendance sync
**Role:** Admin | **Menu path:** Admin > Internal Attendance Sync | **URL:** /admin/attendance/internal-sync
**Purpose:** Pull internal employees' attendance from the MahaIT attendance system for a date range.
**Steps:**
1. Open "Internal Attendance Sync" (the status badge shows "Enabled" when available).
2. Choose "Start Date" and "End Date".
3. Click "Run Internal Attendance Sync".
4. Read the summary table.

[Screenshot: 2.9 – Sync form and result summary]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Start Date / End Date | Range to fetch |
| Run Internal Attendance Sync | Starts the fetch |
| Attempted, Synced, Inserted, Updated, Skipped, Failed, Duplicate, Rows Upserted, API Time, Total Time | Outcome of the last run |
| Back to Admin Dashboard | Returns to the dashboard |

**Expected result:** A success message and summary counts are shown. If the source is down the page shows "Upstream API unavailable."

### 2.10 Approved payment reports
**Role:** Admin | **Menu path:** Admin > Payment Reports | **URL:** /admin/reports/payments
**Purpose:** View, export and print department payments that the auditor has approved.
**Steps:**
1. Open "Approved Payment Reports" ("Approved Payment Register").
2. Choose "Department", "Financial Year", "Approved From", "Approved To" and optionally type in "Search" (request ID, project, receipt, invoice).
3. Click "Apply Filters". Click "Clear" to reset.
4. Click "Generate CSV" or "Download PDF" to export, or "Print Report" to print.

[Screenshot: 2.10 – Approved Payment Register with filters]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Department / Financial Year | Filters |
| Approved From / Approved To | Date range of approval |
| Search | Request ID, project, receipt, invoice |
| Apply Filters | Refreshes the table |
| Generate CSV / Download PDF / Print Report | Export or print |
| Table columns | Request / Payment, Department / Project, Receipt Number, Payment Mode, Approved Amount, Approved On, Approved By |

**Expected result:** The table lists only auditor-approved payments; exports contain the same filtered data.

---

## Chapter 3. MahaIT Admin (ROLE_MAHAIT_ADMIN)

**Who can use this**

| Screen | Who can open it |
|---|---|
| 3.1 Dashboard | MahaIT Admin |
| 3.2 Add MahaIT Employee | MahaIT Admin |
| 3.3 Internal employee attendance report | MahaIT Admin, HR |

### 3.1 MahaIT Attendance Dashboard
**Role:** MahaIT Admin | **Menu path:** Home / Dashboard | **URL:** /mahait-admin/dashboard
**Purpose:** See today's attendance snapshot of all MahaIT employees.
**Steps:**
1. Sign in as MahaIT Admin; the dashboard opens.
2. Read the tiles "Total employees", "Present" and "Absent".
3. Use the two buttons to add an employee (3.2) or open the attendance report (3.3).

[Screenshot: 3.1 – MahaIT Attendance Dashboard tiles]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Total employees / Present / Absent | Today's counts |
| Add employee button | Opens 3.2 |
| Attendance report button | Opens 3.3 for the current month |

**Expected result:** Today's counts are shown.

### 3.2 Add MahaIT Employee (onboarding)
**Role:** MahaIT Admin | **Menu path:** Dashboard > Add employee | **URL:** /mahait-admin/employees/new
**Purpose:** Create an active MahaIT employee record and a login for the employee.
**Steps:**
1. Open "Add MahaIT Employee".
2. "Personal details": "Full name", "Email", "Mobile number", "Date of birth", "Gender", "Blood group", "Residential address".
3. "Emergency contact": "Contact name", "Relationship", "Contact mobile number", "Alternate mobile number (optional)".
4. "Identity details": "Aadhaar number", "PAN".
5. "Joining details": "Employee code (optional)" (generated if blank), "Joining date", "MahaIT onboarding date", "MahaIT On Roll designation".
6. "Previous designation (optional)": "Year" and "Designation held".
7. "Project and reporting": optionally choose "Project (optional)", "Reporting authority (optional)", "Reporting manager (optional)".
8. Click "Onboard Employee".

[Screenshot: 3.2 – Add MahaIT Employee form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Personal, emergency and identity fields | Basic employee record (Aadhaar and PAN are encrypted on submit) |
| Employee code (optional) | Leave blank for an automatic code |
| MahaIT On Roll designation | Designation from the Designation Master (5.4) |
| Project / Reporting authority / Reporting manager | Optional reporting set-up |
| Onboard Employee | Saves |
| Cancel | Back to the dashboard |

**Expected result:** The "Employee onboarded" page is shown, stating the employee must change the password at first sign-in. Use "Add Another Employee" or "Back to Dashboard".

### 3.3 Internal employee attendance report
**Role:** MahaIT Admin, HR | **Menu path:** Dashboard > Attendance report | **URL:** /mahait-admin/attendance-report
**Purpose:** View the monthly attendance matrix of internal employees.
**Steps:**
1. Open the report.
2. Choose "Month", "Year", "Agency" and optionally type in "Search" (employee name), then click "Apply". "Clear" resets.
3. Read the columns: Employee, Agency, P, A, L, CO, T, H, WO, Payable.
4. Click "Download Time CSV" or the PDF download to export.

[Screenshot: 3.3 – Monthly attendance matrix]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Month / Year / Agency / Search | Filters |
| Apply / Clear | Refresh or reset |
| P, A, L, CO, T, H, WO | Present, Absent, Leave, Comp Off, Tour, Holiday, Week Off |
| PDF download / Download Time CSV | Exports |

**Expected result:** The matrix lists employees with day counts and payable days.

---

## Chapter 4. User (ROLE_USER)

**Who can use this**

| Screen | Who can open it |
|---|---|
| 4.1 User dashboard | User |
| Common screens (1.4 to 1.8) | User |

### 4.1 User dashboard
**Role:** User | **Menu path:** Home | **URL:** /user/dashboard
**Purpose:** Landing page for the basic User role.
**Steps:**
1. Sign in; the "User Dashboard" opens.
2. Read the tiles: Active Projects, New Onboarding, Internal Employees, External Employees, Pending Approvals, Alerts.
3. Use the left menu for other screens the Administrator has mapped to this role (2.7).

[Screenshot: 4.1 – User Dashboard]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Dashboard tiles | Show summary counts (sample figures, marked "Dummy Data") |
| Left menu | Only screens mapped to the role |

**Expected result:** The dashboard is displayed. The system has no other screens under /user/.

---

## Chapter 5. Master Data Screens

**Who can use this**

The screens below are opened from the left menu. The system does not lock the /master/ addresses to one role: any signed-in user who has the menu (assigned in 2.7) can use them. Give these menus to the Admin role only. User management on the Agency screen (5.9) is limited to Admin and HR.

| Screen | URL | Intended role |
|---|---|---|
| 5.1 Wing Master | /master/wings | Admin (by menu mapping) |
| 5.2 Cell Master | /master/cell | Admin (by menu mapping) |
| 5.3 Location Master | /master/locations | Admin (by menu mapping) |
| 5.4 Designation Master | /master/designations | Admin (by menu mapping) |
| 5.5 Resource Level Master | /master/resource-levels | Admin (by menu mapping) |
| 5.6 Designation Rate Master | /master/designation-rates | Admin (by menu mapping) |
| 5.7 Commission Rate Master | /master/commission-rates | Admin (by menu mapping) |
| 5.8 Project Master | /master/projects | Admin (by menu mapping) |
| 5.9 Agency Master | /master/agencies | Admin (by menu mapping); agency users: Admin, HR |
| 5.10 Cell and Team Mapping | /master/team-management | Admin (by menu mapping) |

Department and sub-department have no separate master screen; they come from department registration and appear as drop-downs (for example in Project Master). Holidays are maintained in 1.9 and 2.8.

On the master list screens: tick "Include inactive" and click "Apply" to show inactive rows; "Clear" resets; "Edit" opens a row; a status button (Deactivate/Restore, Delete/Restore or Activate) switches a record off or on without losing it.

### 5.1 Wing Master
**Role:** Admin (menu-based) | **Menu path:** Master > Wing Master | **URL:** /master/wings
**Purpose:** Maintain the list of wings.
**Steps:**
1. Open "Wing Master". Optionally type "Search Wing Name", tick "Include inactive" and click "Apply".
2. Click "Add Wing".
3. Type "Wing Name" and choose "Status" (Active or Inactive).
4. Click the save button ("Reset" clears, "Back" returns).
5. Use "Edit", "Deactivate" or "Restore" on a row.

[Screenshot: 5.1 – Wing Master form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Wing Name | Name of the wing |
| Status | Active or Inactive |
| Deactivate / Restore | Turns a wing off or on |

**Expected result:** The wing appears in the list and in the Wing drop-down of the Cell Master.

### 5.2 Cell Master
**Role:** Admin (menu-based) | **Menu path:** Master > Cell Master | **URL:** /master/cell
**Purpose:** Maintain cells that belong to a wing.
**Steps:**
1. Open "Cell Master". Use "Search Cell Name", "Filter by Wing", "Include inactive", then "Apply".
2. Click "Add New Cell".
3. Choose "Wing", type "Cell Name", choose "Status", save.
4. Use "Edit" or the status link on a row to change or switch off.

[Screenshot: 5.2 – Cell Master form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Wing | Parent wing |
| Cell Name | Name of the cell |
| Status | Active or Inactive |

**Expected result:** The cell is listed under its wing and can be chosen in projects and team mapping.

### 5.3 Location Master
**Role:** Admin (menu-based) | **Menu path:** Master > Location Master | **URL:** /master/locations
**Purpose:** Maintain office locations (map position and area radius).
**Steps:**
1. Open "Location Master"; filter with "Search Department / Address / Office", tick "Include inactive", "Apply".
2. Click "Add Location".
3. Fill "Department Name", "Office Name", "Address" (the button beside it helps fill the position), "Latitude", "Longitude", "Area Radius (Meters)", "Status".
4. Save. Use "Edit", "Deactivate" or "Activate" later.

[Screenshot: 5.3 – Location Master form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Department Name / Office Name / Address | Describe the office |
| Latitude / Longitude / Area Radius (Meters) | Map position and radius of the office |
| Status | Active or Inactive |

**Expected result:** The location appears in the list with its radius.

### 5.4 Designation Master
**Role:** Admin (menu-based) | **Menu path:** Master > Designations | **URL:** /master/designations
**Purpose:** Maintain manpower designations.
**Steps:**
1. Open "Manpower Designation Master"; search, tick "Include inactive", "Apply".
2. Click "Add Designation".
3. Choose "Category"; type "Designation Name" and "Role Name"; choose "Designation Type" ("O - Other" or "M - MAHAIT On Roll") and "Status".
4. Fill "Educational Qualification" and "Certification".
5. In "Applicable Levels" hold Ctrl to select resource levels (use "Create Resource Level" if one is missing). Save.
6. Use "Edit", "Delete" or "Restore" on a row.

[Screenshot: 5.4 – Designation form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Category, Designation Name, Role Name | Identify the designation |
| Designation Type | Other or MahaIT On Roll |
| Educational Qualification / Certification | Requirements text |
| Applicable Levels | Resource levels allowed for it |

**Expected result:** The designation is listed and appears in rates (5.6), onboarding (3.2) and designation role assignment (2.3).

### 5.5 Resource Level Master
**Role:** Admin (menu-based) | **Menu path:** Master > Resource Levels | **URL:** /master/resource-levels
**Purpose:** Define experience levels.
**Steps:**
1. Open "Resource Level Experience Master" and click "Add Resource Level".
2. Fill "Level Code", "Level Name", "Min Experience", "Max Experience", "Status".
3. Save. Use "Edit", "Delete" or "Restore" later.

[Screenshot: 5.5 – Resource Level form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Level Code / Level Name | Identify the level |
| Min Experience / Max Experience | Experience range |

**Expected result:** The level is listed and can be linked to designations.

### 5.6 Designation Rate Master
**Role:** Admin (menu-based) | **Menu path:** Master > Designation Rates | **URL:** /master/designation-rates
**Purpose:** Set monthly CTC by designation and level for a period.
**Steps:**
1. Open "Designation Rate Master"; filter by "Designation", tick "Include inactive rates", then apply.
2. Click "Add Designation Rate".
3. Choose "Designation" and "Level Code"; enter "Gross Monthly CTC", "Effective From", "Effective To" (leave blank for ongoing) and "Status".
4. Save. Use the row buttons to edit, deactivate or restore.

[Screenshot: 5.6 – Designation Rate form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Designation / Level Code | Which rate this is |
| Gross Monthly CTC | Monthly amount |
| Effective From / Effective To | Validity period |
| Commission Rates link | Opens 5.7 |

**Expected result:** The rate appears in the "Rate schedule" with its period ("Ongoing" if no end date).

### 5.7 Commission Rate Master
**Role:** Admin (menu-based) | **Menu path:** Master > Commission Rates | **URL:** /master/commission-rates
**Purpose:** Maintain commission percentages by code.
**Steps:**
1. Open "Commission Rate Master"; filter by commission code, tick "Include inactive", "Apply".
2. Click "Add Commission Rate".
3. Choose "Commission Code", enter "Commission Percentage" and "Effective Date", choose "Status". Save.
4. Use "Edit", "Deactivate", "Restore", or "Logs" to see the change history.

[Screenshot: 5.7 – Commission Rate form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Commission Code | Type of commission |
| Commission Percentage / Effective Date | Rate and start date |
| Logs | Shows Action, Actor, Date Time, Details |

**Expected result:** The rate is listed; every change is recorded in Logs.

### 5.8 Project Master
**Role:** Admin (menu-based) | **Menu path:** Master > Projects | **URL:** /master/projects
**Purpose:** Maintain internal and external projects.
**Steps:**
1. Open "Project Master"; use "Filter by Cell", "Include inactive", "Apply".
2. Click "Add Project".
3. Fill "Project Name"; "Project Code" is generated automatically; choose "Project Scope".
4. Choose "Department" and "Sub Department" (optional for internal projects) and "Cell" (optional for external projects).
5. Write "Project Description" and save.
6. Use "Edit", "Deactivate" or "Restore" on a row. "Team Management" opens 5.10.

[Screenshot: 5.8 – Project form]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Project Name / Project Code | Name and automatic code |
| Project Scope | Internal or external |
| Department / Sub Department / Cell | Where the project sits |

**Expected result:** The project appears in the list with its wing and cell.

### 5.9 Agency Master
**Role:** Admin (menu-based); agency users: Admin, HR | **Menu path:** Master > Agency Master Entry | **URL:** /master/agencies
**Purpose:** Register recruitment agencies and manage their login users.
**Steps:**
1. Open "Agency Master Entry"; search by name, type or status.
2. Click the add button.
3. Fill "Agency Name", "Official Email ID", "Telephone Number", "Agency Type", "Entity Type", "MSME Registered", "Official Address", "Permanent Address" (tick "Same as Official Address" to copy).
4. Fill "Contact Person Name" and "Contact Person Mobile".
5. Fill "PAN Number" (format ABCDE1234F) and upload "PAN copy"; "GST Number" (15 characters) and "GST certificate"; "Certificate of Incorporation No." and "Certificate" (PDF or image, max 5 MB each).
6. Save. When editing, leave the PAN, GST and certificate-number boxes blank to keep the existing values.
7. To add an agency login, in "Agency Users" enter "Name", "Email", "Mobile Number" and click "Add User". Use "Deactivate" to switch one off.
8. On the list use "Deactivate" or "Activate" for the agency.

[Screenshot: 5.9 – Agency Master form with Agency Users]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Agency details and contact fields | Basic agency record |
| PAN / GST / Certificate fields and files | Registration proof |
| Add User | Creates a login for the agency |
| Deactivate / Activate | Switches agency or user on or off |

**Expected result:** The agency appears in the list; new agency users follow the first-time password flow (1.3).

### 5.10 Cell and Team Mapping
**Role:** Admin (menu-based) | **Menu path:** Master > Team Management | **URL:** /master/team-management
**Purpose:** Place employees into teams within a cell.
**Steps:**
1. Open "Cell and Team Mapping".
2. In the "Wing / Cell" tree choose a cell; its "Teams" and "Mapped Employees" load.
3. Under "Map Employee" choose "Employee" and "Team" and click the map button.
4. Use the search box to find employees, teams or cells; use "Action" on a mapped row to change it.

[Screenshot: 5.10 – Cell and Team Mapping screen]

**Fields & buttons:**

| Field/Button | What it does |
|---|---|
| Wing / Cell tree | Select the cell to work on |
| Employee / Team | The pair to map |
| Mapped Employees table | Employee, Designation, Team, Status, Action |

**Expected result:** The employee shows in the Mapped Employees list under the chosen team.
