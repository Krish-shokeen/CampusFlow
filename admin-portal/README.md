# CampusFlow Admin Portal

A multi-university SaaS administration portal built with **React, TypeScript, Vite, Tailwind CSS, Recharts, and Firebase** (`project_id: campusflow-c936d`), engineered to run **100% on the Firebase Spark (Free) Plan** with no paid Firebase Storage or Cloud Functions billing required.

## Architecture & Security Model (Spark-Plan Compatible)

- **Two Administrative Tiers**:
  - **Super Admin (`SUPER_ADMIN`)**: Platform-wide control — create, approve, reject, activate, or suspend universities; manage onboarding requests; view and suspend/reactivate administrators; inspect any university's data; configure platform-wide settings; review all audit logs.
  - **University Admin (`UNIVERSITY_ADMIN`)**: Strict single-tenant scope via Firebase Custom Claims (`universityId`) — verify or reject students, manage faculty, departments, courses, faculty/student course assignments, publish institutional resources/notices via URLs, view institution audit logs, and update university contact/verification policy settings.
- **Zero Client-Side Privilege Escalation**:
  - No public admin registration route exists.
  - Roles (`SUPER_ADMIN` / `UNIVERSITY_ADMIN`) and `universityId` are verified strictly via Firebase Auth ID Token Custom Claims (`request.auth.token.role`, `request.auth.token.universityId`) inside [firestore.rules](../Backend/firestore.rules).
  - Custom Claims are assigned strictly out-of-band using the Admin SDK script (`Backend/functions/scripts/set-admin-claim.mjs`) with a local service account JSON; the Admin Portal's Administrators page generates ready-to-copy CLI commands for provisioning new admins.
  - Every administrative write records an append-only entry in `auditLogs` (where `update` and `delete` are denied to everyone).
- **Zero Paid Storage Dependency**:
  - Institutional resources, timetables, announcements, and study materials are stored in Firestore and link directly to institutional portals, Google Drive, OneDrive, GitHub, or PDF URLs (no paid Firebase Storage bucket required).

## Modules & Routes

| Route | Roles | Description |
| --- | --- | --- |
| `/login` | Public (Admins only) | Custom-claim gated admin authentication with password reset |
| `/dashboard` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | KPI cards and Recharts analytics (distributions & status) |
| `/universities` | `SUPER_ADMIN` | University CRUD, status management, institution request review |
| `/admins` | `SUPER_ADMIN` | Directory, suspend/reactivate controls & CLI provisioning helper |
| `/verifications` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Approve or reject `PENDING` university student applications |
| `/students` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Directory of university students with detail inspection & suspension |
| `/faculty` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Faculty CRUD and assigned course/student workload inspection |
| `/departments` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Academic department CRUD scoped by university |
| `/courses` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Course CRUD and faculty/student course assignment modal |
| `/resources` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Notices, timetables & URL-backed study resources |
| `/audit-logs` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Append-only audit log stream with search & filters |
| `/settings` | `SUPER_ADMIN`, `UNIVERSITY_ADMIN` | Admin profile, password reset, university profile & global platform config |

## Local Setup

1. Copy the environment template and fill in your Firebase Web App values from Firebase Console (for project `campusflow-c936d`):
   ```bash
   cp .env.example .env
   ```
2. Install dependencies and start the development server:
   ```bash
   npm install
   npm run dev
   ```
3. Run type-checking, tests, and production build:
   ```bash
   npm run lint
   npm test
   npm run build
   ```
