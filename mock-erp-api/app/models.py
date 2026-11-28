from datetime import datetime, timezone

from sqlalchemy import Boolean, DateTime, Float, ForeignKey, Integer, String, Text
from sqlalchemy.orm import Mapped, mapped_column

from app.database import Base


def utcnow() -> datetime:
    return datetime.now(timezone.utc)


class SyncMetadataMixin:
    source: Mapped[str] = mapped_column(String(24), default="EXTERNAL", nullable=False)
    source_system: Mapped[str] = mapped_column(
        String(64), default="KRMU_MOCK_ERP", nullable=False
    )
    external_record_id: Mapped[str] = mapped_column(String(80), unique=True, nullable=False)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow, nullable=False)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow, nullable=False)


class Department(Base, SyncMetadataMixin):
    __tablename__ = "departments"

    department_id: Mapped[str] = mapped_column(String(40), primary_key=True)
    university_id: Mapped[str] = mapped_column(String(40), nullable=False, index=True)
    department_code: Mapped[str] = mapped_column(String(20), nullable=False, unique=True)
    department_name: Mapped[str] = mapped_column(String(120), nullable=False)
    description: Mapped[str] = mapped_column(Text, default="", nullable=False)
    is_active: Mapped[bool] = mapped_column(Boolean, default=True, nullable=False)


class Semester(Base, SyncMetadataMixin):
    __tablename__ = "semesters"

    semester_id: Mapped[str] = mapped_column(String(40), primary_key=True)
    university_id: Mapped[str] = mapped_column(String(40), nullable=False, index=True)
    name: Mapped[str] = mapped_column(String(80), nullable=False)
    academic_year: Mapped[str] = mapped_column(String(20), nullable=False)
    term_number: Mapped[int] = mapped_column(Integer, nullable=False)
    start_date: Mapped[str] = mapped_column(String(16), nullable=False)
    end_date: Mapped[str] = mapped_column(String(16), nullable=False)
    is_current: Mapped[bool] = mapped_column(Boolean, default=False, nullable=False)


class Course(Base, SyncMetadataMixin):
    __tablename__ = "courses"

    course_id: Mapped[str] = mapped_column(String(40), primary_key=True)
    university_id: Mapped[str] = mapped_column(String(40), nullable=False, index=True)
    department_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("departments.department_id"), nullable=False, index=True
    )
    semester_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("semesters.semester_id"), nullable=False, index=True
    )
    course_code: Mapped[str] = mapped_column(String(24), nullable=False, unique=True)
    course_name: Mapped[str] = mapped_column(String(160), nullable=False)
    credits: Mapped[int] = mapped_column(Integer, nullable=False, default=4)
    duration: Mapped[str] = mapped_column(String(40), nullable=False, default="16 Weeks")
    description: Mapped[str] = mapped_column(Text, default="", nullable=False)
    is_active: Mapped[bool] = mapped_column(Boolean, default=True, nullable=False)


class Faculty(Base, SyncMetadataMixin):
    __tablename__ = "faculty"

    faculty_id: Mapped[str] = mapped_column(String(40), primary_key=True)
    university_id: Mapped[str] = mapped_column(String(40), nullable=False, index=True)
    employee_id: Mapped[str] = mapped_column(String(40), nullable=False, unique=True, index=True)
    full_name: Mapped[str] = mapped_column(String(120), nullable=False)
    email: Mapped[str] = mapped_column(String(160), nullable=False, unique=True)
    department_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("departments.department_id"), nullable=False, index=True
    )
    designation: Mapped[str] = mapped_column(String(80), nullable=False)
    role: Mapped[str] = mapped_column(String(24), nullable=False, default="TEACHER")
    is_active: Mapped[bool] = mapped_column(Boolean, default=True, nullable=False)


class Student(Base, SyncMetadataMixin):
    __tablename__ = "students"

    student_id: Mapped[str] = mapped_column(String(40), primary_key=True)
    university_id: Mapped[str] = mapped_column(String(40), nullable=False, index=True)
    institutional_id: Mapped[str] = mapped_column(String(40), nullable=False, unique=True, index=True)
    full_name: Mapped[str] = mapped_column(String(120), nullable=False)
    email: Mapped[str] = mapped_column(String(160), nullable=False, unique=True)
    department_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("departments.department_id"), nullable=False, index=True
    )
    semester_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("semesters.semester_id"), nullable=False, index=True
    )
    semester_number: Mapped[int] = mapped_column(Integer, nullable=False)
    program: Mapped[str] = mapped_column(String(100), nullable=False)
    enrollment_year: Mapped[int] = mapped_column(Integer, nullable=False)
    status: Mapped[str] = mapped_column(String(24), nullable=False, default="ACTIVE")


class TeacherCourseAssignment(Base, SyncMetadataMixin):
    __tablename__ = "teacher_course_assignments"

    assignment_link_id: Mapped[str] = mapped_column(String(60), primary_key=True)
    university_id: Mapped[str] = mapped_column(String(40), nullable=False, index=True)
    course_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("courses.course_id"), nullable=False, index=True
    )
    faculty_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("faculty.faculty_id"), nullable=False, index=True
    )
    semester_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("semesters.semester_id"), nullable=False, index=True
    )
    section: Mapped[str] = mapped_column(String(16), nullable=False, default="A")
    is_primary: Mapped[bool] = mapped_column(Boolean, default=True, nullable=False)


class Enrollment(Base, SyncMetadataMixin):
    __tablename__ = "enrollments"

    enrollment_id: Mapped[str] = mapped_column(String(60), primary_key=True)
    university_id: Mapped[str] = mapped_column(String(40), nullable=False, index=True)
    student_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("students.student_id"), nullable=False, index=True
    )
    course_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("courses.course_id"), nullable=False, index=True
    )
    semester_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("semesters.semester_id"), nullable=False, index=True
    )
    section: Mapped[str] = mapped_column(String(16), nullable=False, default="A")
    status: Mapped[str] = mapped_column(String(24), nullable=False, default="ENROLLED")


class AttendanceRecord(Base, SyncMetadataMixin):
    __tablename__ = "attendance_records"

    attendance_id: Mapped[str] = mapped_column(String(80), primary_key=True)
    university_id: Mapped[str] = mapped_column(String(40), nullable=False, index=True)
    student_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("students.student_id"), nullable=False, index=True
    )
    course_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("courses.course_id"), nullable=False, index=True
    )
    semester_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("semesters.semester_id"), nullable=False, index=True
    )
    marked_by_faculty_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("faculty.faculty_id"), nullable=False
    )
    session_date: Mapped[str] = mapped_column(String(16), nullable=False, index=True)
    status: Mapped[str] = mapped_column(String(16), nullable=False)  # PRESENT | ABSENT | LATE


class AcademicAssignment(Base, SyncMetadataMixin):
    __tablename__ = "academic_assignments"

    assignment_id: Mapped[str] = mapped_column(String(60), primary_key=True)
    university_id: Mapped[str] = mapped_column(String(40), nullable=False, index=True)
    course_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("courses.course_id"), nullable=False, index=True
    )
    semester_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("semesters.semester_id"), nullable=False, index=True
    )
    faculty_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("faculty.faculty_id"), nullable=False, index=True
    )
    title: Mapped[str] = mapped_column(String(200), nullable=False)
    description: Mapped[str] = mapped_column(Text, default="", nullable=False)
    due_date: Mapped[str] = mapped_column(String(32), nullable=False, index=True)
    max_marks: Mapped[int] = mapped_column(Integer, nullable=False, default=100)
    attachment_url: Mapped[str] = mapped_column(String(500), default="", nullable=False)


class ExamResult(Base, SyncMetadataMixin):
    __tablename__ = "exam_results"

    result_id: Mapped[str] = mapped_column(String(60), primary_key=True)
    university_id: Mapped[str] = mapped_column(String(40), nullable=False, index=True)
    student_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("students.student_id"), nullable=False, index=True
    )
    course_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("courses.course_id"), nullable=False, index=True
    )
    semester_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("semesters.semester_id"), nullable=False, index=True
    )
    exam_type: Mapped[str] = mapped_column(String(32), nullable=False)  # MIDTERM | QUIZ | FINAL
    marks_obtained: Mapped[float] = mapped_column(Float, nullable=False)
    max_marks: Mapped[float] = mapped_column(Float, nullable=False)
    grade: Mapped[str] = mapped_column(String(8), nullable=False)
    published_at: Mapped[str] = mapped_column(String(32), nullable=False)


class TimetableSlot(Base, SyncMetadataMixin):
    __tablename__ = "timetable_slots"

    slot_id: Mapped[str] = mapped_column(String(60), primary_key=True)
    university_id: Mapped[str] = mapped_column(String(40), nullable=False, index=True)
    course_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("courses.course_id"), nullable=False, index=True
    )
    semester_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("semesters.semester_id"), nullable=False, index=True
    )
    faculty_id: Mapped[str] = mapped_column(
        String(40), ForeignKey("faculty.faculty_id"), nullable=False, index=True
    )
    day_of_week: Mapped[str] = mapped_column(String(16), nullable=False, index=True)
    start_time: Mapped[str] = mapped_column(String(16), nullable=False)
    end_time: Mapped[str] = mapped_column(String(16), nullable=False)
    room: Mapped[str] = mapped_column(String(64), nullable=False)
    section: Mapped[str] = mapped_column(String(16), nullable=False, default="A")


class Announcement(Base, SyncMetadataMixin):
    __tablename__ = "announcements"

    announcement_id: Mapped[str] = mapped_column(String(60), primary_key=True)
    university_id: Mapped[str] = mapped_column(String(40), nullable=False, index=True)
    title: Mapped[str] = mapped_column(String(200), nullable=False)
    body: Mapped[str] = mapped_column(Text, nullable=False)
    category: Mapped[str] = mapped_column(String(32), nullable=False, default="NOTICE")
    department_id: Mapped[str | None] = mapped_column(String(40), nullable=True, index=True)
    course_id: Mapped[str | None] = mapped_column(String(40), nullable=True, index=True)
    semester_id: Mapped[str | None] = mapped_column(String(40), nullable=True, index=True)
    author_faculty_id: Mapped[str | None] = mapped_column(String(40), nullable=True)
    attachment_url: Mapped[str] = mapped_column(String(500), default="", nullable=False)
    published_at: Mapped[str] = mapped_column(String(32), nullable=False, index=True)
