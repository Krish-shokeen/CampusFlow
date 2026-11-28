import math
from typing import TypeVar

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy import or_
from sqlalchemy.orm import Query as SAQuery, Session

from app.auth import require_erp_token
from app.config import settings
from app.database import get_db
from app.models import (
    AcademicAssignment,
    Announcement,
    AttendanceRecord,
    Course,
    Department,
    Enrollment,
    ExamResult,
    Faculty,
    Semester,
    Student,
    TeacherCourseAssignment,
    TimetableSlot,
)
from app.schemas import (
    AnnouncementOut,
    AssignmentOut,
    AttendanceOut,
    CourseDetailOut,
    CourseOut,
    DepartmentOut,
    EnrollmentOut,
    FacultyOut,
    PaginatedResponse,
    ResultOut,
    SemesterOut,
    StudentAttendanceResponse,
    StudentOut,
    StudentResultsResponse,
    TeacherCourseAssignmentOut,
    TimetableOut,
)

router = APIRouter(
    prefix="/api/v1",
    dependencies=[Depends(require_erp_token)],
)

ModelT = TypeVar("ModelT")


def _paginate(
    query: SAQuery[ModelT],
    page: int,
    page_size: int,
) -> tuple[int, int, list[ModelT]]:
    total = query.count()
    total_pages = max(1, math.ceil(total / page_size))
    offset = (page - 1) * page_size
    items = query.offset(offset).limit(page_size).all()
    return total, total_pages, items


def _build_page(
    items: list,
    total: int,
    total_pages: int,
    page: int,
    page_size: int,
) -> dict:
    return {
        "university_id": settings.university_id,
        "university_name": settings.university_name,
        "page": page,
        "page_size": page_size,
        "total": total,
        "total_pages": total_pages,
        "items": items,
    }


@router.get("/university", tags=["Institution"])
def get_university_info(db: Session = Depends(get_db)):
    return {
        "university_id": settings.university_id,
        "university_name": settings.university_name,
        "institution_code": settings.institution_code,
        "source": "EXTERNAL",
        "source_system": settings.source_system,
        "counts": {
            "departments": db.query(Department).count(),
            "semesters": db.query(Semester).count(),
            "courses": db.query(Course).count(),
            "faculty": db.query(Faculty).count(),
            "students": db.query(Student).count(),
            "enrollments": db.query(Enrollment).count(),
        },
    }


@router.get("/departments", response_model=PaginatedResponse[DepartmentOut], tags=["Academics"])
def list_departments(
    page: int = Query(1, ge=1),
    page_size: int = Query(25, ge=1, le=100),
    db: Session = Depends(get_db),
):
    q = db.query(Department).order_by(Department.department_code)
    total, total_pages, items = _paginate(q, page, page_size)
    return _build_page(items, total, total_pages, page, page_size)


@router.get("/semesters", response_model=PaginatedResponse[SemesterOut], tags=["Academics"])
def list_semesters(
    page: int = Query(1, ge=1),
    page_size: int = Query(25, ge=1, le=100),
    db: Session = Depends(get_db),
):
    q = db.query(Semester).order_by(Semester.start_date)
    total, total_pages, items = _paginate(q, page, page_size)
    return _build_page(items, total, total_pages, page, page_size)


@router.get("/students", response_model=PaginatedResponse[StudentOut], tags=["Students"])
def list_students(
    department_id: str | None = None,
    semester_id: str | None = None,
    course_id: str | None = None,
    student_id: str | None = None,
    search: str | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(25, ge=1, le=100),
    db: Session = Depends(get_db),
):
    q = db.query(Student)
    if student_id:
        q = q.filter(Student.student_id == student_id)
    if department_id:
        q = q.filter(Student.department_id == department_id)
    if semester_id:
        q = q.filter(Student.semester_id == semester_id)
    if course_id:
        q = q.join(Enrollment, Enrollment.student_id == Student.student_id).filter(
            Enrollment.course_id == course_id
        )
    if search:
        like = f"%{search.strip()}%"
        q = q.filter(
            or_(
                Student.full_name.ilike(like),
                Student.student_id.ilike(like),
                Student.email.ilike(like),
            )
        )
    q = q.order_by(Student.student_id)
    total, total_pages, items = _paginate(q, page, page_size)
    return _build_page(items, total, total_pages, page, page_size)


@router.get("/students/{student_id}", response_model=StudentOut, tags=["Students"])
def get_student(student_id: str, db: Session = Depends(get_db)):
    student = db.query(Student).filter(Student.student_id == student_id).first()
    if not student:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Student '{student_id}' not found.",
        )
    return student


@router.get("/faculty", response_model=PaginatedResponse[FacultyOut], tags=["Faculty"])
def list_faculty(
    department_id: str | None = None,
    course_id: str | None = None,
    search: str | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(25, ge=1, le=100),
    db: Session = Depends(get_db),
):
    q = db.query(Faculty)
    if department_id:
        q = q.filter(Faculty.department_id == department_id)
    if course_id:
        q = q.join(
            TeacherCourseAssignment, TeacherCourseAssignment.faculty_id == Faculty.faculty_id
        ).filter(TeacherCourseAssignment.course_id == course_id).distinct()
    if search:
        like = f"%{search.strip()}%"
        q = q.filter(
            or_(
                Faculty.full_name.ilike(like),
                Faculty.employee_id.ilike(like),
                Faculty.email.ilike(like),
            )
        )
    q = q.order_by(Faculty.faculty_id)
    total, total_pages, items = _paginate(q, page, page_size)
    return _build_page(items, total, total_pages, page, page_size)


@router.get("/faculty/{faculty_id}", response_model=FacultyOut, tags=["Faculty"])
def get_faculty(faculty_id: str, db: Session = Depends(get_db)):
    member = db.query(Faculty).filter(Faculty.faculty_id == faculty_id).first()
    if not member:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Faculty member '{faculty_id}' not found.",
        )
    return member


@router.get("/courses", response_model=PaginatedResponse[CourseOut], tags=["Courses"])
def list_courses(
    department_id: str | None = None,
    semester_id: str | None = None,
    teacher_id: str | None = None,
    search: str | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(25, ge=1, le=100),
    db: Session = Depends(get_db),
):
    q = db.query(Course)
    if department_id:
        q = q.filter(Course.department_id == department_id)
    if semester_id:
        q = q.filter(Course.semester_id == semester_id)
    if teacher_id:
        q = q.join(
            TeacherCourseAssignment, TeacherCourseAssignment.course_id == Course.course_id
        ).filter(TeacherCourseAssignment.faculty_id == teacher_id).distinct()
    if search:
        like = f"%{search.strip()}%"
        q = q.filter(or_(Course.course_name.ilike(like), Course.course_code.ilike(like)))
    q = q.order_by(Course.course_code)
    total, total_pages, items = _paginate(q, page, page_size)
    return _build_page(items, total, total_pages, page, page_size)


@router.get("/courses/{course_id}", response_model=CourseDetailOut, tags=["Courses"])
def get_course(course_id: str, db: Session = Depends(get_db)):
    course = db.query(Course).filter(Course.course_id == course_id).first()
    if not course:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Course '{course_id}' not found.",
        )
    teachers = (
        db.query(Faculty)
        .join(TeacherCourseAssignment, TeacherCourseAssignment.faculty_id == Faculty.faculty_id)
        .filter(TeacherCourseAssignment.course_id == course_id)
        .distinct()
        .all()
    )
    enrolled_count = db.query(Enrollment).filter(Enrollment.course_id == course_id).count()
    return CourseDetailOut(
        course_id=course.course_id,
        university_id=course.university_id,
        department_id=course.department_id,
        semester_id=course.semester_id,
        course_code=course.course_code,
        course_name=course.course_name,
        credits=course.credits,
        duration=course.duration,
        description=course.description,
        is_active=course.is_active,
        source=course.source,
        source_system=course.source_system,
        external_record_id=course.external_record_id,
        created_at=course.created_at,
        updated_at=course.updated_at,
        assigned_teachers=[FacultyOut.model_validate(t) for t in teachers],
        enrolled_student_count=enrolled_count,
    )


@router.get("/enrollments", response_model=PaginatedResponse[EnrollmentOut], tags=["Enrollments"])
def list_enrollments(
    student_id: str | None = None,
    course_id: str | None = None,
    semester_id: str | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(50, ge=1, le=200),
    db: Session = Depends(get_db),
):
    q = db.query(Enrollment)
    if student_id:
        q = q.filter(Enrollment.student_id == student_id)
    if course_id:
        q = q.filter(Enrollment.course_id == course_id)
    if semester_id:
        q = q.filter(Enrollment.semester_id == semester_id)
    q = q.order_by(Enrollment.enrollment_id)
    total, total_pages, items = _paginate(q, page, page_size)
    return _build_page(items, total, total_pages, page, page_size)


@router.get(
    "/course-assignments",
    response_model=PaginatedResponse[TeacherCourseAssignmentOut],
    tags=["Courses"],
)
def list_course_assignments(
    course_id: str | None = None,
    faculty_id: str | None = None,
    semester_id: str | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(50, ge=1, le=200),
    db: Session = Depends(get_db),
):
    q = db.query(TeacherCourseAssignment)
    if course_id:
        q = q.filter(TeacherCourseAssignment.course_id == course_id)
    if faculty_id:
        q = q.filter(TeacherCourseAssignment.faculty_id == faculty_id)
    if semester_id:
        q = q.filter(TeacherCourseAssignment.semester_id == semester_id)
    q = q.order_by(TeacherCourseAssignment.assignment_link_id)
    total, total_pages, items = _paginate(q, page, page_size)
    return _build_page(items, total, total_pages, page, page_size)


@router.get("/attendance", response_model=PaginatedResponse[AttendanceOut], tags=["Attendance"])
def list_attendance(
    student_id: str | None = None,
    course_id: str | None = None,
    semester_id: str | None = None,
    date_from: str | None = None,
    date_to: str | None = None,
    attendance_status: str | None = Query(None, alias="status"),
    page: int = Query(1, ge=1),
    page_size: int = Query(50, ge=1, le=200),
    db: Session = Depends(get_db),
):
    q = db.query(AttendanceRecord)
    if student_id:
        q = q.filter(AttendanceRecord.student_id == student_id)
    if course_id:
        q = q.filter(AttendanceRecord.course_id == course_id)
    if semester_id:
        q = q.filter(AttendanceRecord.semester_id == semester_id)
    if date_from:
        q = q.filter(AttendanceRecord.session_date >= date_from)
    if date_to:
        q = q.filter(AttendanceRecord.session_date <= date_to)
    if attendance_status:
        q = q.filter(AttendanceRecord.status == attendance_status.upper())
    q = q.order_by(AttendanceRecord.session_date.desc(), AttendanceRecord.attendance_id)
    total, total_pages, items = _paginate(q, page, page_size)
    return _build_page(items, total, total_pages, page, page_size)


@router.get(
    "/attendance/{student_id}",
    response_model=StudentAttendanceResponse,
    tags=["Attendance"],
)
def get_student_attendance(
    student_id: str,
    course_id: str | None = None,
    semester_id: str | None = None,
    date_from: str | None = None,
    date_to: str | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(50, ge=1, le=200),
    db: Session = Depends(get_db),
):
    student = db.query(Student).filter(Student.student_id == student_id).first()
    if not student:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Student '{student_id}' not found.",
        )

    q = db.query(AttendanceRecord).filter(AttendanceRecord.student_id == student_id)
    if course_id:
        q = q.filter(AttendanceRecord.course_id == course_id)
    if semester_id:
        q = q.filter(AttendanceRecord.semester_id == semester_id)
    if date_from:
        q = q.filter(AttendanceRecord.session_date >= date_from)
    if date_to:
        q = q.filter(AttendanceRecord.session_date <= date_to)

    all_matching = q.all()
    present_count = sum(1 for r in all_matching if r.status == "PRESENT")
    absent_count = sum(1 for r in all_matching if r.status == "ABSENT")
    late_count = sum(1 for r in all_matching if r.status == "LATE")
    total_sessions = len(all_matching)
    pct = round(((present_count + late_count) / total_sessions) * 100.0, 2) if total_sessions else 0.0

    total, total_pages, items = _paginate(
        q.order_by(AttendanceRecord.session_date.desc(), AttendanceRecord.attendance_id),
        page,
        page_size,
    )
    payload = _build_page(items, total, total_pages, page, page_size)
    payload.update(
        {
            "student_id": student_id,
            "present_count": present_count,
            "absent_count": absent_count,
            "late_count": late_count,
            "attendance_percentage": pct,
        }
    )
    return payload


@router.get("/assignments", response_model=PaginatedResponse[AssignmentOut], tags=["Assignments"])
def list_assignments(
    course_id: str | None = None,
    semester_id: str | None = None,
    teacher_id: str | None = None,
    due_after: str | None = None,
    due_before: str | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(25, ge=1, le=100),
    db: Session = Depends(get_db),
):
    q = db.query(AcademicAssignment)
    if course_id:
        q = q.filter(AcademicAssignment.course_id == course_id)
    if semester_id:
        q = q.filter(AcademicAssignment.semester_id == semester_id)
    if teacher_id:
        q = q.filter(AcademicAssignment.faculty_id == teacher_id)
    if due_after:
        q = q.filter(AcademicAssignment.due_date >= due_after)
    if due_before:
        q = q.filter(AcademicAssignment.due_date <= due_before)
    q = q.order_by(AcademicAssignment.due_date)
    total, total_pages, items = _paginate(q, page, page_size)
    return _build_page(items, total, total_pages, page, page_size)


@router.get("/results", response_model=PaginatedResponse[ResultOut], tags=["Results"])
def list_results(
    student_id: str | None = None,
    course_id: str | None = None,
    semester_id: str | None = None,
    exam_type: str | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(50, ge=1, le=200),
    db: Session = Depends(get_db),
):
    q = db.query(ExamResult)
    if student_id:
        q = q.filter(ExamResult.student_id == student_id)
    if course_id:
        q = q.filter(ExamResult.course_id == course_id)
    if semester_id:
        q = q.filter(ExamResult.semester_id == semester_id)
    if exam_type:
        q = q.filter(ExamResult.exam_type == exam_type.upper())
    q = q.order_by(ExamResult.published_at.desc(), ExamResult.result_id)
    total, total_pages, items = _paginate(q, page, page_size)
    return _build_page(items, total, total_pages, page, page_size)


@router.get("/results/{student_id}", response_model=StudentResultsResponse, tags=["Results"])
def get_student_results(
    student_id: str,
    course_id: str | None = None,
    semester_id: str | None = None,
    exam_type: str | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(50, ge=1, le=200),
    db: Session = Depends(get_db),
):
    student = db.query(Student).filter(Student.student_id == student_id).first()
    if not student:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Student '{student_id}' not found.",
        )

    q = db.query(ExamResult).filter(ExamResult.student_id == student_id)
    if course_id:
        q = q.filter(ExamResult.course_id == course_id)
    if semester_id:
        q = q.filter(ExamResult.semester_id == semester_id)
    if exam_type:
        q = q.filter(ExamResult.exam_type == exam_type.upper())

    all_matching = q.all()
    if all_matching:
        total_obtained = sum(r.marks_obtained for r in all_matching)
        total_max = sum(r.max_marks for r in all_matching)
        avg_pct = round((total_obtained / total_max) * 100.0, 2) if total_max > 0 else 0.0
    else:
        avg_pct = 0.0

    total, total_pages, items = _paginate(
        q.order_by(ExamResult.published_at.desc(), ExamResult.result_id),
        page,
        page_size,
    )
    payload = _build_page(items, total, total_pages, page, page_size)
    payload.update({"student_id": student_id, "average_percentage": avg_pct})
    return payload


@router.get("/timetable", response_model=PaginatedResponse[TimetableOut], tags=["Timetable"])
def list_timetable(
    course_id: str | None = None,
    semester_id: str | None = None,
    teacher_id: str | None = None,
    day_of_week: str | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(50, ge=1, le=200),
    db: Session = Depends(get_db),
):
    q = db.query(TimetableSlot)
    if course_id:
        q = q.filter(TimetableSlot.course_id == course_id)
    if semester_id:
        q = q.filter(TimetableSlot.semester_id == semester_id)
    if teacher_id:
        q = q.filter(TimetableSlot.faculty_id == teacher_id)
    if day_of_week:
        q = q.filter(TimetableSlot.day_of_week == day_of_week.upper())
    q = q.order_by(TimetableSlot.day_of_week, TimetableSlot.start_time)
    total, total_pages, items = _paginate(q, page, page_size)
    return _build_page(items, total, total_pages, page, page_size)


@router.get("/announcements", response_model=PaginatedResponse[AnnouncementOut], tags=["Announcements"])
def list_announcements(
    course_id: str | None = None,
    department_id: str | None = None,
    semester_id: str | None = None,
    date_from: str | None = None,
    date_to: str | None = None,
    page: int = Query(1, ge=1),
    page_size: int = Query(25, ge=1, le=100),
    db: Session = Depends(get_db),
):
    q = db.query(Announcement)
    if course_id:
        q = q.filter(or_(Announcement.course_id == course_id, Announcement.course_id.is_(None)))
    if department_id:
        q = q.filter(
            or_(Announcement.department_id == department_id, Announcement.department_id.is_(None))
        )
    if semester_id:
        q = q.filter(or_(Announcement.semester_id == semester_id, Announcement.semester_id.is_(None)))
    if date_from:
        q = q.filter(Announcement.published_at >= date_from)
    if date_to:
        q = q.filter(Announcement.published_at <= date_to)
    q = q.order_by(Announcement.published_at.desc())
    total, total_pages, items = _paginate(q, page, page_size)
    return _build_page(items, total, total_pages, page, page_size)
