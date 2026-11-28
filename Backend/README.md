# CampusFlow Firebase Backend

This directory contains the Firebase backend configuration, Firestore security rules, and composite indexes for **CampusFlow** (`project_id: campusflow-c936d`), configured to run **100% on the Firebase Spark (Free) Plan** (no Firebase Storage bucket or paid Blaze plan required).

## Directory Structure

```text
Backend/
├── .firebaserc                   # Default Firebase project alias (campusflow-c936d)
├── firebase.json                 # Spark-plan Firebase config (Firestore rules & indexes)
├── firestore.rules               # Tenant-isolated & custom-claim enforced Firestore rules
├── firestore.indexes.json        # Composite indexes for multi-university & audit queries
├── storage.rules                 # Optional Storage rules (only needed if upgrading to Blaze)
├── functions/
│   ├── scripts/
│   │   └── set-admin-claim.mjs   # Local Admin SDK CLI helper to assign admin custom claims
│   └── src/index.ts              # Optional Cloud Functions (requires Firebase Blaze if deployed)
└── README.md                     # Setup & deployment guide
```

## Multi-University & Admin Data Model

```text
universities/{universityId}/
  name, universityName, institutionCode, officialEmailDomains, logoUrl,
  website, country, state, city, address, contactEmail, contactPhone,
  isActive, status (PENDING|ACTIVE|REJECTED|SUSPENDED), verificationEnabled
  departments/{departmentId}      # departmentName, departmentCode, description, status
  courses/{courseId}              # courseName, courseCode, departmentId, assignedFacultyIds, enrolledStudentUids
  faculty/{facultyId}             # fullName, email, employeeId, departmentId, designation, status
  resources/{resourceId}          # title, resourceType, fileUrl (external/PDF URL), targetCourseIds, isPublished
  studentMemberships/{uid}        # verificationStatus, studentId, course, semester, verifiedByUid
  academicSettings/{settingId}

institutionRequests/{requestId}   # Student-submitted onboarding requests (PENDING_REVIEW)
adminProfiles/{uid}               # Metadata mirror for admin directory (claims remain authoritative)
auditLogs/{logId}                 # Append-only audit logs (update & delete blocked in rules)
platformSettings/global           # Global platform switches & support metadata

users/{uid}/                      # Android student profile + UID-isolated productivity subcollections
  tasks, assignments, subjects, attendance, quizResults, notes, studySessions, settings, fcmTokens
```

## Security Guarantees (Spark Plan)

- **Authoritative Custom Claims**: Every administrative rule validates `request.auth.token.role` (`SUPER_ADMIN` or `UNIVERSITY_ADMIN`) and `request.auth.token.universityId`. Clients cannot self-verify or alter their own claims, `verificationStatus`, or `universityId`.
- **Strict Tenant Isolation**: `UNIVERSITY_ADMIN` reads and writes on `faculty`, `departments`, `courses`, `resources`, `studentMemberships`, and `auditLogs` are strictly scoped to `request.auth.token.universityId`. University Admins can only update institutional contact/verification settings on their own university (`affectedKeys().hasOnly(...)`) and cannot alter `status` or `isActive`.
- **Append-Only Audit Logs**: `auditLogs` allows `create` only when `actorUid == request.auth.uid` by a verified admin and blocks `update` and `delete` (`allow update, delete: if false;`).
- **Verified Resource Access**: Institutional `resources` require `isPublished == true` and a verified, active, non-suspended student profile matching `universityId`.

## Free Spark-Plan Deployment Instructions

1. From `Backend/`, log in and deploy Firestore rules and indexes (no Blaze billing required):
   ```powershell
   cd C:\Projects\CampusFlow\Backend
   npx firebase-tools login
   npx firebase-tools deploy --only firestore:rules,firestore:indexes
   ```
2. Provision `SUPER_ADMIN` or `UNIVERSITY_ADMIN` Custom Claims locally (never commit the service account JSON):
   ```powershell
   cd C:\Projects\CampusFlow\Backend\functions
   $env:GOOGLE_APPLICATION_CREDENTIALS="C:\path\to\service-account.json"
   node scripts/set-admin-claim.mjs --email admin@example.com --role SUPER_ADMIN
   ```
   For a University Admin:
   ```powershell
   node scripts/set-admin-claim.mjs --email registrar@university.edu --role UNIVERSITY_ADMIN --universityId uni-id
   ```
   Sign out and sign back in on the Admin Portal after assigning claims so the refreshed ID token includes them.
