from datetime import datetime
from typing import Generic, TypeVar

from pydantic import BaseModel, ConfigDict

T = TypeVar("T")


class SyncMetadataOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    source: str
    source_system: str
    external_record_id: str
    created_at: datetime
    updated_at: datetime


class PaginatedResponse(BaseModel, Generic[T]):
    university_id: str
    university_name: str
    page: int
    page_size: int
    total: int
    total_pages: int
    items: list[T]


class DepartmentOut(SyncMetadataOut):
    department_id: str
    university_id: str
    department_code: str
    department_name: str
    description: str
    is_active: bool


class SemesterOut(SyncMetadataOut):
    semester_id: str
    university_id: str
    name: str
    academic_year: str
    term_number: int
    start_date: str
    end_date: str
    is_current: bool


class FacultyOut(SyncMetadataOut):
    faculty_id: str
    university_id: str
    employee_id: str
    full_name: str
    email: str
    department_id: str
    designation: str
    role: str
    is_active: bool


class CourseOut(SyncMetadataOut):
    course_id: str
    university_id: str
    department_id: str
    semester_id: str
    course_code: str
    course_name: str
    credits: int
    duration: str
    description: str
    is_active: bool


class CourseDetailOut(CourseOut):
    assigned_teachers: list[FacultyOut]
    enrolled_student_count: int


class StudentOut(SyncMetadataOut):
    student_id: str
    university_id: str
    institutional_id: str
    full_name: str
    email: str
    department_id: str
    semester_id: str
    semester_number: int
    program: str
    enrollment_year: int
    status: str


class TeacherCourseAssignmentOut(SyncMetadataOut):
    assignment_link_id: str
    university_id: str
    course_id: str
    faculty_id: str
    semester_id: str
    section: str
    is_primary: bool


class EnrollmentOut(SyncMetadataOut):
    enrollment_id: str
    university_id: str
    student_id: str
    course_id: str
    semester_id: str
    section: str
    status: str


class AttendanceOut(SyncMetadataOut):
    attendance_id: str
    university_id: str
    student_id: str
    course_id: str
    semester_id: str
    marked_by_faculty_id: str
    session_date: str
    status: str


class StudentAttendanceResponse(PaginatedResponse[AttendanceOut]):
    student_id: str
    present_count: int
    absent_count: int
    late_count: int
    attendance_percentage: float


class AssignmentOut(SyncMetadataOut):
    assignment_id: str
    university_id: str
    course_id: str
    semester_id: str
    faculty_id: str
    title: str
    description: str
    due_date: str
    max_marks: int
    attachment_url: str


class ResultOut(SyncMetadataOut):
    result_id: str
    university_id: str
    student_id: str
    course_id: str
    semester_id: str
    exam_type: str
    marks_obtained: float
    max_marks: float
    grade: str
    published_at: str


class StudentResultsResponse(PaginatedResponse[ResultOut]):
    student_id: str
    average_percentage: float


class TimetableOut(SyncMetadataOut):
    slot_id: str
    university_id: str
    course_id: str
    semester_id: str
    faculty_id: str
    day_of_week: str
    start_time: str
    end_time: str
    room: str
    section: str


class AnnouncementOut(SyncMetadataOut):
    announcement_id: str
    university_id: str
    title: str
    body: str
    category: str
    department_id: str | None
    course_id: str | None
    semester_id: str | None
    author_faculty_id: str | None
    attachment_url: str
    published_at: str
