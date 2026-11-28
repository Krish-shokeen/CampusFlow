# CampusFlow — Student Productivity & Multi-University Academic Management Platform

![Android](https://img.shields.io/badge/Android-Min_SDK_26_%7C_Target_34-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-BOM_2024.06.00-4285F4?style=for-the-badge&logo=android&logoColor=white)
![React](https://img.shields.io/badge/Admin_Portal-React_18_%2B_Vite-61DAFB?style=for-the-badge&logo=react&logoColor=black)
![FastAPI](https://img.shields.io/badge/Mock_ERP_API-FastAPI_0.115-009688?style=for-the-badge&logo=fastapi&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-Spark_Free_Plan-FFCA28?style=for-the-badge&logo=firebase&logoColor=black)

---

## 1. Executive Summary & Problem Statement

**CampusFlow** is a full-stack multi-tenant academic management and student productivity platform connecting:
1. An **Android application** (`com.example.campusflow`) supporting three strictly isolated user experiences: **Personal Account**, **University Student**, and **University Teacher / Staff**.
2. A **Web SaaS Admin Portal** (`admin-portal/`, React + TypeScript + Tailwind CSS + Recharts) for **Super Admins** and **University Admins**.
3. A **Cloud Firestore & Firebase Auth backend** (`Backend/`, Firebase project `campusflow-c936d`) engineered to operate on the **Firebase Spark (Free) Plan** with Custom Claim RBAC, tenant isolation, append-only audit logs, and zero paid Cloud Functions or Firebase Storage requirements.
4. A **Mock University ERP REST Backend** (`mock-erp-api/`, Python + FastAPI + SQLite) paired with an Android **Retrofit + OkHttp ERP Client & Firestore Synchronization Engine** supporting dual-source provenance (`CAMPUSFLOW` native vs. `EXTERNAL` ERP-imported records).

### Key Engineering Goals Solved
- **Zero-Friction Personal Productivity + Multi-Tenant Institutional Scale**: Students can immediately use CampusFlow as an offline-capable personal planner, or connect to a participating university with verified institutional membership.
- **Role-Based Access & Strict Ownership Isolation**: Server-verified Firebase Custom Claims (`SUPER_ADMIN`, `UNIVERSITY_ADMIN`), trusted Firestore user role records (`STUDENT`, `TEACHER`, `STAFF`), assigned-course enforcement for teachers, and immutable protection of externally synchronized ERP records against client-side overwrites.
- **Controlled Dual-Source Data Architecture**: Both native CampusFlow records (`source = "CAMPUSFLOW"`) created in the Admin Portal or Teacher workflows and imported university ERP records (`source = "EXTERNAL"`, e.g. `KRMU_MOCK_ERP`) coexist inside unified academic views with explicit provenance badges and deterministic deduplication.

---

## 2. System Architecture

```mermaid
flowchart LR
    subgraph Mobile["Android App (Kotlin + Jetpack Compose + Room + DataStore)"]
        PA["Personal Account<br/>Tasks · Assignments · Attendance<br/>Quiz · Notes · Planner · Stats"]
        ST["University Student<br/>Courses · Read-Only Attendance<br/>Assignments · Results · Timetable<br/>Announcements · Resources · Personal Tools"]
        TC["University Teacher / Staff<br/>Assigned Courses & Rosters<br/>Attendance · Assignments · Results<br/>Course Quizzes · Notices"]
        SYNC["ERP Sync Engine<br/>ErpDataMapper · ErpOwnershipResolver<br/>ErpSyncRepository (Mutex + Batching)"]
        PA --- ROOM["Local Room DB (Offline Cache)"]
    end

    subgraph Web["Admin Portal (React + Vite + TypeScript)"]
        SA["Super Admin Console<br/>Universities · Onboarding Requests<br/>Admins · Platform Settings"]
        UA["University Admin Console<br/>Student Verification · Faculty<br/>Departments · Courses · Semesters<br/>Resources · ERP Sync Status"]
    end

    subgraph Firebase["Firebase Spark Backend (campusflow-c936d)"]
        AUTH["Firebase Authentication<br/>+ Custom Claims"]
        FS["Cloud Firestore<br/>Multi-Tenant Subcollections<br/>+ Security Rules + Indexes"]
    end

    subgraph ERP["Mock University ERP (FastAPI + SQLite)"]
        API["REST API (/api/v1/*)<br/>Bearer Auth · Pagination · Filters"]
        SQL["SQLite DB (krmu_mock_erp.db)<br/>Seeded Academic Records"]
        API --> SQL
    end

    Mobile <--> AUTH
    Mobile <--> FS
    Web <--> AUTH
    Web <--> FS
    SYNC -->|"HTTPS/HTTP Retrofit + OkHttp"| API
    ST -.->|"Live Fallback when Firestore Empty"| API
    TC -.->|"Live Fallback when Assigned Courses Empty"| API
```

---

## 3. Repository Structure

```text
CampusFlow/
├── app/                                  # Android application (Kotlin, Jetpack Compose, Material 3)
│   ├── build.gradle.kts                  # SDK 26..34, Compose, Room, Retrofit, Firebase BoM
│   ├── src/main/java/com/example/campusflow/
│   │   ├── di/                           # AppContainer manual dependency injection
│   │   ├── data/
│   │   │   ├── local/                    # Room Database, Entities, DAOs (Personal modules)
│   │   │   ├── model/                    # AccountModels, UniversityAcademicModels
│   │   │   ├── preferences/              # UserPreferencesRepository, ErpPreferencesRepository (DataStore)
│   │   │   ├── remote/erp/               # ErpApiService (Retrofit), ErpClientFactory (OkHttp), ErpDtos
│   │   │   ├── repository/               # Auth, User, University, Academic, Erp, ErpSync, Task/Quiz/Attendance repos
│   │   │   └── sync/                     # ErpDataMapper, ErpOwnershipResolver, ErpSyncModels
│   │   ├── notifications/                # CampusFlowMessagingService (FCM)
│   │   ├── ui/
│   │   │   ├── auth/                     # AccountTypeSelection, Personal Login/Register, Uni Student/Teacher Login, Uni Register, Verification Status
│   │   │   ├── navigation/               # Screen definitions & NavGraph with central auth + role isolation gates
│   │   │   ├── university/               # StudentAcademicScreens, TeacherAcademicScreens, ErpConnectionScreen, ErpSyncDashboardScreen
│   │   │   └── ...                       # Personal Dashboard, Tasks, Assignments, Attendance, Notes, Planner, Quiz, Statistics, Profile, Settings
│   │   └── viewmodel/                    # ViewModels + AppViewModelProvider
│   └── src/test/java/com/example/campusflow/  # JUnit4 unit tests (Auth, Domain Logic, Calculations, ERP Client, Sync Engine, Academic Rules)
│
├── admin-portal/                         # Web Admin Portal (React 18, TypeScript, Vite, Tailwind, Recharts)
│   ├── src/
│   │   ├── context/                      # AuthContext (Custom Claims guard), ThemeContext
│   │   ├── firebase/                     # Firebase Web SDK initialization
│   │   ├── layouts/                      # AdminLayout (role-aware navigation)
│   │   ├── pages/                        # Dashboard, Universities, Admins, Verifications, Students, Faculty, Departments, Courses, Semesters, Resources, AuditLogs, Settings
│   │   ├── routes/                       # ProtectedRoute RBAC guard
│   │   ├── services/                     # Firestore CRUD, audit helper, dashboard & ERP sync metrics
│   │   └── types/                        # Auth, University, Student, Academics, Dashboard interfaces
│   └── tests/                            # Vitest suite (securityRulesContract, authAndSecurity, protectedRoute)
│
├── Backend/                              # Firebase configuration, rules, indexes, and Admin SDK scripts
│   ├── firebase.json                     # Spark-plan deploy config (Firestore rules & indexes only)
│   ├── firestore.rules                   # Custom-claim RBAC, tenant isolation, and EXTERNAL ERP ownership rules
│   ├── firestore.indexes.json            # Composite query indexes
│   ├── storage.rules                     # Optional rules if upgrading to Firebase Blaze
│   └── functions/
│       ├── scripts/set-admin-claim.mjs   # Local Admin SDK CLI script to set SUPER_ADMIN / UNIVERSITY_ADMIN claims
│       └── src/index.ts                  # Optional Cloud Functions (requires Blaze plan if deployed)
│
├── mock-erp-api/                         # Local FastAPI + SQLite Mock University ERP server
│   ├── app/
│   │   ├── main.py, config.py, auth.py   # FastAPI entrypoint, KRMU config, dev Bearer token guard
│   │   ├── database.py, models.py        # SQLAlchemy ORM schema & SQLite setup
│   │   ├── schemas.py, routers/erp.py    # Paginated Pydantic schemas & 19 REST endpoints
│   │   └── seed.py                       # Idempotent seeder for K. R. MANGALAM UNIVERSITY (krm001)
│   └── tests/test_erp_api.py             # Pytest suite covering auth, counts, detail 404s, pagination & filtering
│
└── gradle/libs.versions.toml             # Centralized Android dependency version catalog
```

---

## 4. Technology Stack

| Layer | Technologies & Versions |
| --- | --- |
| **Android App** | Kotlin `2.0.20`, AGP `8.4.2`, Min SDK `26` / Target & Compile SDK `34`, Jetpack Compose BOM `2024.06.00`, Material 3, Navigation Compose `2.7.7`, Room `2.6.1` (KSP), DataStore Preferences `1.1.1`, Coil Compose `2.7.0`, Coroutines & `StateFlow`, Manual `AppContainer` DI |
| **Android Networking** | Retrofit `2.11.0`, Gson Converter `2.11.0`, OkHttp `4.12.0` + Logging Interceptor + `MockWebServer` (tests) |
| **Android Firebase SDK** | Firebase BoM `33.7.0` (Firebase Auth, Cloud Firestore, Firebase Cloud Messaging, Crashlytics `21.1.0`) |
| **Web Admin Portal** | React `18.3.1`, TypeScript `5.6.3`, Vite `5.4.11`, Tailwind CSS `3.4.15`, React Router `6.28.0`, Recharts `2.13.3`, Lucide React `0.460.0`, Firebase JS SDK `11.0.2` |
| **Mock ERP Backend** | Python `3.11`, FastAPI `0.115.6`, Uvicorn `0.32.1`, SQLAlchemy `2.0.36`, Pydantic `2.10.3`, HTTPX `0.28.1`, SQLite |
| **Testing Frameworks** | JUnit `4.13.2` + OkHttp MockWebServer (Android), Vitest `2.1.9` + React Testing Library `16.3.3` + jsdom `25.0.1` (Admin Portal), Pytest `8.3.4` (Mock ERP API) |

---

## 5. Account Architecture & Role Experiences

### 5.1 Entry & Role Resolution Flow
At launch, unauthenticated users land on `AccountTypeSelectionScreen`:
1. **Personal Account** (`LoginScreen` / `RegisterScreen`): Direct onboarding into private personal productivity modules.
2. **University Account**:
   - **Student Login** (`UniversityStudentLoginScreen`): Supports Email or institutional Student ID lookup (`directoryLookup/{lookupId}`), resolving membership against Firestore.
   - **Teacher / Staff Login** (`TeacherStaffLoginScreen`): Supports Email or Employee ID lookup.
   - **University Registration** (`UniversityRegisterScreen`): Searches active partner universities (`universities` where `isActive == true`) or submits a new institution onboarding request (`institutionRequests/{requestId}`).
   - **Verification Gate** (`UniversityVerificationScreen`): Pending, rejected, needs-review, or suspended institutional accounts are gated until approved by an administrator (`verificationStatus == "VERIFIED"` / `"NOT_REQUIRED"`).

> **Security Rule**: UI login mode selection never grants permissions. `CampusFlowNavGraph` evaluates trusted Firestore profile fields (`accountType`, `role`, `verificationStatus`, `universityAccessSuspended`) and enforces `studentOnlyRoutes` vs. `teacherOnlyRoutes` vs. Personal `Home`.

### 5.2 Personal Account Modules
- **Dashboard (`DashboardScreen`)**: Task summary, upcoming deadlines, attendance overview, and quick actions.
- **Task Manager (`TasksScreen`, `TaskEntryScreen`)**: Searchable, filterable CRUD tasks with priorities and Room persistence.
- **Assignment Tracker (`AssignmentsScreen`, `AssignmentEntryScreen`)**: Subject-linked assignment tracking, due-date warnings, and completion toggle.
- **Attendance Monitor (`AttendanceScreen`, `SubjectEntryScreen`, `MarkAttendanceScreen`, `AttendanceHistoryScreen`)**: Subject percentages, threshold monitoring, and attendance log history.
- **Notes (`NotesScreen`, `NoteEntryScreen`)**: Categorized, pinnable markdown/text notes.
- **Study Planner (`PlannerScreen`, `SessionEntryScreen`)**: Timed study sessions with target tracking.
- **Interactive Practice Quiz (`QuizHomeScreen`, `QuizSessionScreen`)** & **Statistics (`StatisticsScreen`)**: Category quizzes with countdown timer, scoring, and history charts.

### 5.3 University Student Experience ([StudentAcademicScreens.kt](file:///c:/Projects/CampusFlow/app/src/main/java/com/example/campusflow/ui/university/StudentAcademicScreens.kt))
- **Unified Dashboard (`StudentUniversityHomeScreen`)**: University name/logo, Student ID, department, semester, enrolled courses count, overall attendance percentage, exam average percentage, today's timetable, upcoming assignments, recent results, latest announcements, and quick access to personal tools.
- **My Courses (`StudentCoursesScreen`)**: Enrolled courses (both `CAMPUSFLOW` native and `EXTERNAL` ERP-imported) showing code, credits, section, department, semester, and assigned faculty.
- **Attendance (`StudentAttendanceScreen`)**: **Strictly read-only** overall & subject-wise percentages, present/late/absent counts, low-attendance indicators, and dated history.
- **Assignments (`StudentAssignmentsScreen`)**: Due dates, overdue indicators, faculty details, max marks, and external attachment link launcher.
- **Results (`StudentResultsScreen`)**: Course-wise exam results, marks, percentages, and letter grades.
- **Timetable (`StudentTimetableScreen`)**, **Announcements (`StudentAnnouncementsScreen`)**, **Academic Resources (`StudentResourcesScreen`)**, and **More (`StudentMoreScreen`)** linking back to personal Tasks, Notes, Study Planner, Practice Quizzes, Profile, Settings, and Debug Mock ERP Diagnostics.

### 5.4 University Teacher / Staff Experience ([TeacherAcademicScreens.kt](file:///c:/Projects/CampusFlow/app/src/main/java/com/example/campusflow/ui/university/TeacherAcademicScreens.kt))
- **Teacher Dashboard (`TeacherHomeScreen`)**: Institutional badge, employee ID, assigned course count, total unique enrolled students, quick actions, today's classes, and active assignments.
- **My Courses & Rosters (`TeacherCoursesScreen`)**: Displays only courses assigned to the teacher along with enrolled student lists.
- **Controlled Academic Publishing** (strictly scoped to assigned courses and always tagged `source = "CAMPUSFLOW"`, never overwriting `EXTERNAL` ERP records):
  - **Attendance (`TeacherAttendanceScreen`)**: Mark per-student `PRESENT`, `LATE`, or `ABSENT` by date.
  - **Assignments (`TeacherAssignmentsScreen`)**: Publish course assignments with due dates, descriptions, max marks, and optional URLs.
  - **Results (`TeacherResultsScreen`)**: Publish/record exam marks and letter grades for enrolled students.
  - **Course Quizzes (`TeacherQuizzesScreen`)**: Author multi-question MCQs per assigned course.
  - **Course Announcements (`TeacherAnnouncementsScreen`)**: Broadcast notices scoped to an assigned course.

---

## 6. Cloud Firestore Schema & Spark-Plan Security Model

All backend collections run on **Firebase Spark Plan** (`Backend/firebase.json` deploys only `firestore.rules` and `firestore.indexes.json`).

### 6.1 Primary Collections
| Collection Path | Purpose | Write Authority |
| --- | --- | --- |
| `universities/{universityId}` | Partner university metadata, domains, logo, verification settings, `erpSourceSystem`, `erpLastSyncedAt` | `SUPER_ADMIN` full write; `UNIVERSITY_ADMIN` contact/verification fields only |
| `universities/{universityId}/departments/{deptId}` | Academic departments (`CAMPUSFLOW` or `EXTERNAL`) | `SUPER_ADMIN` / tenant `UNIVERSITY_ADMIN` |
| `universities/{universityId}/semesters/{semId}` | Academic terms, start/end dates, `isCurrent` flag | `SUPER_ADMIN` / tenant `UNIVERSITY_ADMIN` |
| `universities/{universityId}/faculty/{facultyId}` | Faculty profiles & `assignedCourseIds` | `SUPER_ADMIN` / tenant `UNIVERSITY_ADMIN` |
| `universities/{universityId}/courses/{courseId}` | Courses, `assignedFacultyIds`, `enrolledStudentUids` | `SUPER_ADMIN` / tenant `UNIVERSITY_ADMIN` |
| `universities/{universityId}/importedStudents/{docId}` | ERP-imported student roster records | Admin write; staff & matching student read |
| `universities/{universityId}/enrollments/{docId}` | Student-course enrollment links & sections | Admin write; staff & matching student read |
| `universities/{universityId}/courseAssignments/{id}` | Teacher-course mappings | Admin write; assigned teacher & enrolled student read |
| `universities/{universityId}/attendanceRecords/{docId}` | Official class attendance (`CAMPUSFLOW` + `EXTERNAL`) | Admin OR assigned teacher (`source == 'CAMPUSFLOW'` only); Student read-only |
| `universities/{universityId}/academicAssignments/{docId}` | Official course assignments | Admin OR assigned teacher (`source == 'CAMPUSFLOW'` only); Member read |
| `universities/{universityId}/examResults/{docId}` | Official exam grades & scores | Admin OR assigned teacher (`source == 'CAMPUSFLOW'` only); Matching student read |
| `universities/{universityId}/courseQuizzes/{quizId}` | Teacher-authored course quizzes | Admin OR assigned teacher (`source == 'CAMPUSFLOW'` only); Member read |
| `universities/{universityId}/timetable/{slotId}` | Weekly schedule slots | Admin write; verified members & staff read |
| `universities/{universityId}/announcements/{id}` | University / department / course notices | Admin OR assigned teacher (`source == 'CAMPUSFLOW'` only) |
| `universities/{universityId}/resources/{resourceId}` | URL-backed PDFs, study guides, notices (`isPublished`) | Admin write; verified members & staff read published |
| `universities/{universityId}/directoryLookup/{lookupId}` | Exact-key Student ID / Employee ID lookup (`allow list: if false`) | Admin write; exact `get` lookup for sign-in |
| `universities/{universityId}/erpSyncLogs/{syncId}` | Sync run audit history & counts | Admin create/read; immutable (`allow update, delete: if false`) |
| `universities/{universityId}/erpSyncConflicts/{id}` | Records skipped when native `CAMPUSFLOW` owns a key | Admin read/write |
| `users/{uid}` & subcollections | User identity (`accountType`, `role`, `verificationStatus`) + UID-private Personal subcollections | Self create (`PERSONAL` / pending `UNIVERSITY`); protected fields immutable to client |
| `institutionRequests/{requestId}` | New institution onboarding requests | Signed-in user create; admin review |
| `adminProfiles/{uid}`, `auditLogs/{logId}`, `platformSettings/{id}` | Admin metadata mirror, append-only audit trail, platform switches | Strict `SUPER_ADMIN` / append-only `auditLogs` |

### 6.2 Security Guarantees Enforced in [firestore.rules](file:///c:/Projects/CampusFlow/Backend/firestore.rules)
- **Authoritative Custom Claims**: Admin permissions validate `request.auth.token.role` (`SUPER_ADMIN` or `UNIVERSITY_ADMIN`) and `request.auth.token.universityId`.
- **Client Privilege Escalation Prevention**: Users cannot self-modify `role`, `verificationStatus`, `universityId`, or `universityAccessSuspended`.
- **Teacher Course Isolation & ERP Ownership Guard**: `isAssignedTeacherForCourse(universityId, courseId)` verifies that the active teacher is mapped to the target course before allowing creates/updates, and requires both `resource.data.source == 'CAMPUSFLOW'` and `request.resource.data.source == 'CAMPUSFLOW'` so `EXTERNAL` ERP records cannot be overwritten by teachers.
- **No Paid Storage / Functions Required**: Attachments use validated external URLs, and admin custom claims are provisioned locally via [set-admin-claim.mjs](file:///c:/Projects/CampusFlow/Backend/functions/scripts/set-admin-claim.mjs).

---

## 7. ERP Integration & Controlled Synchronization System

### 7.1 Mock University ERP Backend (`mock-erp-api/`)
Seeded idempotently (`app/seed.py`) for **K. R. MANGALAM UNIVERSITY** (`university_id: krm001`, `institution_code: KRM001`, `source_system: KRMU_MOCK_ERP`) with:
- **3 Departments**: `NSU-DEPT-CSE`, `NSU-DEPT-ECE`, `NSU-DEPT-BBA`
- **2 Semesters**: `NSU-SEM-2026-SPR`, `NSU-SEM-2026-FALL`
- **6 Courses**, **10 Faculty** (`NSU-FAC-001`–`010`), **50 Students** (`NSU-STU-001`–`050`), **13 Teacher-Course Assignments**, **Enrollments**, **Attendance Records**, **Assignments**, **Exam Results**, **Timetable Slots**, and **Announcements**.
- Exposes `GET /health` and **18** authenticated `/api/v1/*` endpoints protected by development Bearer token (`MOCK_ERP_TOKEN`, default `nsu-dev-erp-token-2026`).

### 7.2 Android ERP Sync Engine & Ownership Rules
Implemented in [ErpDataMapper.kt](file:///c:/Projects/CampusFlow/app/src/main/java/com/example/campusflow/data/sync/ErpDataMapper.kt), [ErpOwnershipResolver.kt](file:///c:/Projects/CampusFlow/app/src/main/java/com/example/campusflow/data/sync/ErpOwnershipResolver.kt), and [ErpSyncRepository.kt](file:///c:/Projects/CampusFlow/app/src/main/java/com/example/campusflow/data/repository/ErpSyncRepository.kt):
1. Fetches paginated modules sequentially under a `Mutex` lock (`UNIVERSITY` → `DEPARTMENTS` → `SEMESTERS` → `FACULTY` → `COURSES` → `STUDENTS` → `ENROLLMENTS` → `COURSE_ASSIGNMENTS` → `ATTENDANCE` → `ASSIGNMENTS` → `RESULTS` → `TIMETABLE` → `ANNOUNCEMENTS`).
2. Computes SHA-256 content hashes (`externalContentHash`) and deterministic Firestore document IDs (`dept_...`, `crs_...`, etc.) to support idempotent re-syncs without duplicates.
3. Enforces source ownership:
   - Existing `EXTERNAL` record with unchanged hash → **SKIPPED**.
   - Existing `EXTERNAL` record with changed hash → **UPDATED**.
   - Existing native `CAMPUSFLOW` record matching natural key → **CONFLICT LOGGED** in `erpSyncConflicts` and preserved intact.
4. Supports **physical USB devices** (`http://127.0.0.1:8000/` with `adb reverse tcp:8000 tcp:8000`), **Wi-Fi LAN**, and **Android Emulator** (`http://10.0.2.2:8000/`), plus live fallback and 1-tap debug sample preview (`NSU-STU-001` / `NSU-FAC-001`) via [ErpConnectionScreen.kt](file:///c:/Projects/CampusFlow/app/src/main/java/com/example/campusflow/ui/university/ErpConnectionScreen.kt).

---

## 8. Web Admin Portal ([admin-portal/](file:///c:/Projects/CampusFlow/admin-portal/))

| Route | Allowed Roles | Capabilities |
| --- | --- | --- |
| `/login` | Public | Custom-claim gated Firebase login & password reset |
| `/dashboard` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | KPI cards, 6-month onboarding & program Recharts graphs, **ERP Integration Status** (source system, last sync, imported count, conflicts, errors) |
| `/universities` | `SUPER_ADMIN` | Partner university CRUD, status activation/suspension, onboarding request review |
| `/admins` | `SUPER_ADMIN` | Admin directory, suspend/reactivate controls, claim CLI generator |
| `/verifications` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Review, approve, reject, or flag `PENDING` student applications |
| `/students` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Student directory with `CAMPUSFLOW` vs. `EXTERNAL` source badges & access toggle |
| `/faculty` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Faculty CRUD, source badges, assigned course & student workload preview |
| `/departments` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Department CRUD & source badges |
| `/courses` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Course CRUD, faculty/student participant assignment, source badges |
| `/semesters` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Native & ERP-imported academic term management |
| `/resources` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Publish URL-backed study resources, notices, and timetables |
| `/audit-logs` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Searchable append-only audit stream |
| `/settings` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Admin profile, institutional verification policy, global platform switches |

---

## 9. Setup & Running Locally

### 9.1 Prerequisites
- Android Studio (Koala+ / AGP `8.4.2`), JDK `17`–`25`, Android SDK `34`
- Node.js `18+` & npm
- Python `3.11+`
- Firebase project (`campusflow-c936d`) with local `app/google-services.json` (git-ignored; see [app/google-services.json.example](file:///c:/Projects/CampusFlow/app/google-services.json.example))

### 9.2 Deploy Firebase Spark Rules & Set Initial Admin Claim
```powershell
cd Backend
npx firebase-tools login
npx firebase-tools deploy --only firestore:rules,firestore:indexes

cd functions
npm install
$env:GOOGLE_APPLICATION_CREDENTIALS="C:\path\to\service-account.json"
node scripts/set-admin-claim.mjs --email admin@example.com --role SUPER_ADMIN
```

### 9.3 Run the Mock ERP API (`port 8000`)
```powershell
cd mock-erp-api
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
```
- Verify health: `http://localhost:8000/health` | Swagger UI: `http://localhost:8000/docs`

### 9.4 Run the Web Admin Portal
```powershell
cd admin-portal
Copy-Item .env.example .env   # Fill Firebase Web SDK config keys
npm install
npm run dev
```

### 9.5 Build & Run the Android App
```powershell
# Run unit tests and install onto connected device/emulator
.\gradlew.bat testDebugUnitTest installDebug

# If testing Mock ERP on a physical Android phone over USB:
adb reverse tcp:8000 tcp:8000
```

---

## 10. Verification & Test Coverage

| Component | Test Suite | Scope Covered | Latest Observed Status |
| --- | --- | --- | --- |
| **Android App** | `.\gradlew.bat testDebugUnitTest installDebug` (`AuthValidatorTest` 11, `BackendDomainLogicTest` 7, `CalculationsTest` 5, `ErpApiClientTest` 4, `ErpSyncEngineTest` 5, `ExampleUnitTest` 1, `UniversityAcademicRulesTest` 3) | Auth validation, domain rules, attendance calculations, Retrofit/MockWebServer DTOs & 401 handling, hash/idempotent sync conflict logic, Phase 2D academic/source rules, APK compilation & device install | **Passed** (`BUILD SUCCESSFUL`; 36/36 unit tests passed) |
| **Admin Portal** | Vitest (`securityRulesContract.test.ts` 9, `authAndSecurity.test.ts` 8, `protectedRoute.test.tsx` 3) + TypeScript (`tsc -b`) + `vite build` | Custom claim enforcement, tenant isolation & `EXTERNAL` ERP ownership contract in `firestore.rules`, protected route redirects, production bundle | **Passed** (`tsc -b` passed after final cleanup; Vitest 20/20 & `vite build` passed prior to non-portal cleanup; post-cleanup Vitest hit Windows App Control `ERR_DLOPEN_FAILED` on `rollup.win32-x64-msvc.node`) |
| **Mock ERP API** | `pytest -v` (`mock-erp-api/tests/test_erp_api.py`, 5 tests) | `/health` & `/docs`, Bearer token 401 rejection, seeded counts (3 depts, 2 sems, 6 courses, 10 faculty, 50 students), detail 404s, pagination & query filtering | **Passed** (5/5 passed) |

---

## 11. Known Architectural Constraints & Trade-Offs (Firebase Spark Plan)
1. **Out-of-Band Custom Claim Provisioning**: Because Firebase Spark does not run server-side Cloud Functions, initial `SUPER_ADMIN` / `UNIVERSITY_ADMIN` custom claims are assigned via the local Admin SDK script ([set-admin-claim.mjs](file:///c:/Projects/CampusFlow/Backend/functions/scripts/set-admin-claim.mjs)).
2. **External URL Attachments**: Study resources, timetables, and assignment attachments reference external URLs rather than Firebase Cloud Storage buckets.
3. **Auth Provisioning for Bulk-Imported ERP Identities**: Syncing student/faculty records from an external ERP creates directory, enrollment, and academic records in Firestore, while Firebase Auth login accounts require user self-registration or Admin SDK batch provisioning.
4. **Development Mock ERP Auth**: `mock-erp-api` Bearer token authentication (`nsu-dev-erp-token-2026`) is strictly for local development and testing; all production authorization relies on Firebase Auth and Firestore Security Rules.
