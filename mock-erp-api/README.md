# K. R. MANGALAM UNIVERSITY Mock ERP API (`mock-erp-api`)

A standalone **Python + FastAPI + SQLite** mock university ERP backend for testing CampusFlow's external ERP synchronization and academic views.

> **Important Security Notice:** Bearer authentication in this service (`MOCK_ERP_TOKEN`) is **strictly for local development and integration testing**. It is not production authentication. Real role authorization in CampusFlow is enforced by Firebase Auth + Firestore Security Rules.

## Seeded Mock University (`K. R. MANGALAM UNIVERSITY` / `krm001`)

On startup, `app/seed.py` initializes `krmu_mock_erp.db` idempotently with consistent fictional test records:
- **3 Departments:** `NSU-DEPT-CSE`, `NSU-DEPT-ECE`, `NSU-DEPT-BBA`
- **2 Semesters:** `NSU-SEM-2026-SPR`, `NSU-SEM-2026-FALL`
- **6 Courses:** `NSU-CSE-101`, `NSU-CSE-204`, `NSU-ECE-102`, `NSU-ECE-205`, `NSU-BBA-103`, `NSU-BBA-206`
- **10 Teachers:** `NSU-FAC-001` .. `NSU-FAC-010` (multi-course & multi-teacher assignments)
- **50 Students:** `NSU-STU-001` .. `NSU-STU-050` (multi-course enrollments, attendance, results)
- **Assignments, Timetable Slots & Announcements** with `source="EXTERNAL"`, `source_system="KRMU_MOCK_ERP"`, and stable `external_record_id` keys.

## Local Setup & Run

```powershell
cd C:\Projects\CampusFlow\mock-erp-api
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
```

- **Swagger UI:** `http://localhost:8000/docs`
- **Android Emulator URL:** `http://10.0.2.2:8000/`
- **Default Dev Bearer Token:** `nsu-dev-erp-token-2026` (override via `MOCK_ERP_TOKEN` environment variable)

## Testing

```powershell
pytest -v
```

## API Endpoints (`/api/v1`)

All `/api/v1/*` endpoints require `Authorization: Bearer <MOCK_ERP_TOKEN>` and support `page` & `page_size` pagination:

- `GET /health` (unauthenticated health check)
- `GET /api/v1/university`
- `GET /api/v1/departments`
- `GET /api/v1/semesters`
- `GET /api/v1/students` (`department_id`, `semester_id`, `course_id`, `student_id`, `search`)
- `GET /api/v1/students/{student_id}`
- `GET /api/v1/faculty` (`department_id`, `course_id`, `search`)
- `GET /api/v1/faculty/{faculty_id}`
- `GET /api/v1/courses` (`department_id`, `semester_id`, `teacher_id`, `search`)
- `GET /api/v1/courses/{course_id}`
- `GET /api/v1/enrollments` (`student_id`, `course_id`, `semester_id`)
- `GET /api/v1/course-assignments` (`course_id`, `faculty_id`, `semester_id`)
- `GET /api/v1/attendance` (`student_id`, `course_id`, `semester_id`, `date_from`, `date_to`, `status`)
- `GET /api/v1/attendance/{student_id}`
- `GET /api/v1/assignments` (`course_id`, `semester_id`, `teacher_id`, `due_after`, `due_before`)
- `GET /api/v1/results` (`student_id`, `course_id`, `semester_id`, `exam_type`)
- `GET /api/v1/results/{student_id}`
- `GET /api/v1/timetable` (`course_id`, `semester_id`, `teacher_id`, `day_of_week`)
- `GET /api/v1/announcements` (`course_id`, `department_id`, `semester_id`, `date_from`, `date_to`)
