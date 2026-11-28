from sqlalchemy.orm import Session

from app.config import settings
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

FIRST_NAMES = [
    "Aarav", "Ananya", "Vivaan", "Diya", "Aditya",
    "Ishaan", "Kavya", "Rohan", "Meera", "Arjun",
    "Neha", "Siddharth", "Pooja", "Karan", "Sanya",
    "Rahul", "Tanvi", "Nikhil", "Riya", "Varun",
    "Shruti", "Pranav", "Aditi", "Manav", "Nandini",
]

LAST_NAMES = [
    "Sharma", "Verma", "Patel", "Nair", "Iyer",
    "Kulkarni", "Mehta", "Kapoor", "Bhat", "Rao",
    "Gupta", "Malhotra", "Sinha", "Desai", "Menon",
    "Joshi", "Bose", "Saxena", "Chauhan", "Khanna",
]


def _compute_grade(pct: float) -> str:
    if pct >= 90:
        return "A+"
    if pct >= 80:
        return "A"
    if pct >= 70:
        return "B+"
    if pct >= 60:
        return "B"
    if pct >= 50:
        return "C"
    return "D"


def seed_if_empty(db: Session) -> None:
    if db.query(Department).count() > 0:
        return

    uni_id = settings.university_id

    # 1. 3 Departments
    departments = [
        Department(
            department_id="NSU-DEPT-CSE",
            university_id=uni_id,
            department_code="CSE",
            department_name="Computer Science & Engineering",
            description="Software systems, algorithms, databases, and applied computing.",
            external_record_id="ext_dept_nsu_cse",
        ),
        Department(
            department_id="NSU-DEPT-ECE",
            university_id=uni_id,
            department_code="ECE",
            department_name="Electronics & Communication Engineering",
            description="Digital logic, embedded systems, and communication networks.",
            external_record_id="ext_dept_nsu_ece",
        ),
        Department(
            department_id="NSU-DEPT-BBA",
            university_id=uni_id,
            department_code="BBA",
            department_name="School of Business & Management",
            description="Accounting, organizational leadership, and business analytics.",
            external_record_id="ext_dept_nsu_bba",
        ),
    ]
    db.add_all(departments)

    # 2. 2 Semesters
    semesters = [
        Semester(
            semester_id="NSU-SEM-2026-SPR",
            university_id=uni_id,
            name="Spring 2026",
            academic_year="2025-2026",
            term_number=1,
            start_date="2026-01-12",
            end_date="2026-05-20",
            is_current=False,
            external_record_id="ext_sem_2026_spr",
        ),
        Semester(
            semester_id="NSU-SEM-2026-FALL",
            university_id=uni_id,
            name="Fall 2026",
            academic_year="2026-2027",
            term_number=2,
            start_date="2026-08-10",
            end_date="2026-12-18",
            is_current=True,
            external_record_id="ext_sem_2026_fall",
        ),
    ]
    db.add_all(semesters)

    # 3. 6 Courses (2 per department)
    courses = [
        Course(
            course_id="NSU-CSE-101",
            university_id=uni_id,
            department_id="NSU-DEPT-CSE",
            semester_id="NSU-SEM-2026-FALL",
            course_code="CS101",
            course_name="Data Structures & Algorithms",
            credits=4,
            duration="16 Weeks",
            description="Asymptotic analysis, trees, graphs, and dynamic programming.",
            external_record_id="ext_course_cs101",
        ),
        Course(
            course_id="NSU-CSE-204",
            university_id=uni_id,
            department_id="NSU-DEPT-CSE",
            semester_id="NSU-SEM-2026-FALL",
            course_code="CS204",
            course_name="Database Management Systems",
            credits=4,
            duration="16 Weeks",
            description="Relational algebra, SQL optimization, transactions, and indexing.",
            external_record_id="ext_course_cs204",
        ),
        Course(
            course_id="NSU-ECE-102",
            university_id=uni_id,
            department_id="NSU-DEPT-ECE",
            semester_id="NSU-SEM-2026-FALL",
            course_code="EC102",
            course_name="Digital Logic Design",
            credits=4,
            duration="16 Weeks",
            description="Boolean algebra, combinational circuits, flip-flops, and FSMs.",
            external_record_id="ext_course_ec102",
        ),
        Course(
            course_id="NSU-ECE-205",
            university_id=uni_id,
            department_id="NSU-DEPT-ECE",
            semester_id="NSU-SEM-2026-SPR",
            course_code="EC205",
            course_name="Embedded Systems Architecture",
            credits=3,
            duration="16 Weeks",
            description="Microcontrollers, RTOS fundamentals, and hardware interfacing.",
            external_record_id="ext_course_ec205",
        ),
        Course(
            course_id="NSU-BBA-103",
            university_id=uni_id,
            department_id="NSU-DEPT-BBA",
            semester_id="NSU-SEM-2026-FALL",
            course_code="BA103",
            course_name="Financial Accounting",
            credits=3,
            duration="16 Weeks",
            description="Balance sheets, income statements, and corporate reporting.",
            external_record_id="ext_course_ba103",
        ),
        Course(
            course_id="NSU-BBA-206",
            university_id=uni_id,
            department_id="NSU-DEPT-BBA",
            semester_id="NSU-SEM-2026-SPR",
            course_code="BA206",
            course_name="Business Analytics",
            credits=3,
            duration="16 Weeks",
            description="Statistical forecasting, KPI modeling, and decision analysis.",
            external_record_id="ext_course_ba206",
        ),
    ]
    db.add_all(courses)

    # 4. 10 Teachers across 3 departments
    teacher_specs = [
        ("NSU-FAC-001", "EMP-1001", "Dr. Kavita Iyer", "k.iyer@northstar.edu.example", "NSU-DEPT-CSE", "Professor"),
        ("NSU-FAC-002", "EMP-1002", "Prof. Rajesh Kulkarni", "r.kulkarni@northstar.edu.example", "NSU-DEPT-CSE", "Associate Professor"),
        ("NSU-FAC-003", "EMP-1003", "Dr. Sonia Malhotra", "s.malhotra@northstar.edu.example", "NSU-DEPT-CSE", "Assistant Professor"),
        ("NSU-FAC-004", "EMP-1004", "Prof. Arvind Menon", "a.menon@northstar.edu.example", "NSU-DEPT-CSE", "Assistant Professor"),
        ("NSU-FAC-005", "EMP-1005", "Dr. Prakash Nair", "p.nair@northstar.edu.example", "NSU-DEPT-ECE", "Professor"),
        ("NSU-FAC-006", "EMP-1006", "Prof. Deepika Joshi", "d.joshi@northstar.edu.example", "NSU-DEPT-ECE", "Associate Professor"),
        ("NSU-FAC-007", "EMP-1007", "Dr. Harish Verma", "h.verma@northstar.edu.example", "NSU-DEPT-ECE", "Assistant Professor"),
        ("NSU-FAC-008", "EMP-1008", "Dr. Nandita Bose", "n.bose@northstar.edu.example", "NSU-DEPT-BBA", "Professor"),
        ("NSU-FAC-009", "EMP-1009", "Prof. Vikram Desai", "v.desai@northstar.edu.example", "NSU-DEPT-BBA", "Associate Professor"),
        ("NSU-FAC-010", "EMP-1010", "Prof. Shalini Saxena", "s.saxena@northstar.edu.example", "NSU-DEPT-BBA", "Assistant Professor"),
    ]
    faculty_rows = [
        Faculty(
            faculty_id=fid,
            university_id=uni_id,
            employee_id=emp_id,
            full_name=name,
            email=email,
            department_id=dept_id,
            designation=designation,
            role="TEACHER",
            external_record_id=f"ext_fac_{fid.lower()}",
        )
        for fid, emp_id, name, email, dept_id, designation in teacher_specs
    ]
    db.add_all(faculty_rows)

    # 5. Teacher-Course Assignments (N:M: multiple courses per teacher + multiple teachers per course)
    assignment_specs = [
        ("TCA-001", "NSU-CSE-101", "NSU-FAC-001", "NSU-SEM-2026-FALL", "A", True),
        ("TCA-002", "NSU-CSE-101", "NSU-FAC-003", "NSU-SEM-2026-FALL", "B", False),
        ("TCA-003", "NSU-CSE-204", "NSU-FAC-002", "NSU-SEM-2026-FALL", "A", True),
        ("TCA-004", "NSU-CSE-204", "NSU-FAC-004", "NSU-SEM-2026-FALL", "B", False),
        ("TCA-005", "NSU-CSE-101", "NSU-FAC-002", "NSU-SEM-2026-FALL", "C", False),
        ("TCA-006", "NSU-ECE-102", "NSU-FAC-005", "NSU-SEM-2026-FALL", "A", True),
        ("TCA-007", "NSU-ECE-102", "NSU-FAC-006", "NSU-SEM-2026-FALL", "B", False),
        ("TCA-008", "NSU-ECE-205", "NSU-FAC-006", "NSU-SEM-2026-SPR", "A", True),
        ("TCA-009", "NSU-ECE-205", "NSU-FAC-007", "NSU-SEM-2026-SPR", "B", False),
        ("TCA-010", "NSU-BBA-103", "NSU-FAC-008", "NSU-SEM-2026-FALL", "A", True),
        ("TCA-011", "NSU-BBA-103", "NSU-FAC-009", "NSU-SEM-2026-FALL", "B", False),
        ("TCA-012", "NSU-BBA-206", "NSU-FAC-010", "NSU-SEM-2026-SPR", "A", True),
        ("TCA-013", "NSU-BBA-206", "NSU-FAC-009", "NSU-SEM-2026-SPR", "B", False),
    ]
    db.add_all([
        TeacherCourseAssignment(
            assignment_link_id=link_id,
            university_id=uni_id,
            course_id=c_id,
            faculty_id=f_id,
            semester_id=s_id,
            section=sec,
            is_primary=primary,
            external_record_id=f"ext_tca_{link_id.lower()}",
        )
        for link_id, c_id, f_id, s_id, sec, primary in assignment_specs
    ])

    course_primary_faculty = {
        "NSU-CSE-101": ("NSU-FAC-001", "NSU-SEM-2026-FALL"),
        "NSU-CSE-204": ("NSU-FAC-002", "NSU-SEM-2026-FALL"),
        "NSU-ECE-102": ("NSU-FAC-005", "NSU-SEM-2026-FALL"),
        "NSU-ECE-205": ("NSU-FAC-006", "NSU-SEM-2026-SPR"),
        "NSU-BBA-103": ("NSU-FAC-008", "NSU-SEM-2026-FALL"),
        "NSU-BBA-206": ("NSU-FAC-010", "NSU-SEM-2026-SPR"),
    }

    dept_course_tracks = {
        "NSU-DEPT-CSE": (["NSU-CSE-101", "NSU-CSE-204", "NSU-ECE-102"], "B.Tech CSE", "NSU-SEM-2026-FALL", 3),
        "NSU-DEPT-ECE": (["NSU-ECE-102", "NSU-ECE-205", "NSU-CSE-101"], "B.Tech ECE", "NSU-SEM-2026-FALL", 3),
        "NSU-DEPT-BBA": (["NSU-BBA-103", "NSU-BBA-206", "NSU-CSE-204"], "BBA Honours", "NSU-SEM-2026-SPR", 2),
    }
    dept_rotation = ["NSU-DEPT-CSE", "NSU-DEPT-CSE", "NSU-DEPT-ECE", "NSU-DEPT-BBA"]

    students: list[Student] = []
    enrollments: list[Enrollment] = []
    attendance_rows: list[AttendanceRecord] = []
    result_rows: list[ExamResult] = []

    sample_dates = ["2026-11-16", "2026-11-18", "2026-11-20", "2026-11-23"]

    # 6. 50 Students + multi-course Enrollments + Attendance + Results
    for idx in range(1, 51):
        stu_id = f"NSU-STU-{idx:03d}"
        first = FIRST_NAMES[(idx * 3) % len(FIRST_NAMES)]
        last = LAST_NAMES[(idx * 5) % len(LAST_NAMES)]
        dept_id = dept_rotation[(idx - 1) % len(dept_rotation)]
        track_courses, program, default_sem, sem_num = dept_course_tracks[dept_id]
        email = f"{first.lower()}.{last.lower()}.{idx:03d}@northstar.edu.example"

        students.append(
            Student(
                student_id=stu_id,
                university_id=uni_id,
                institutional_id=stu_id,
                full_name=f"{first} {last}",
                email=email,
                department_id=dept_id,
                semester_id=default_sem,
                semester_number=sem_num,
                program=program,
                enrollment_year=2024 if sem_num >= 3 else 2025,
                status="ACTIVE" if idx != 49 else "INACTIVE",
                external_record_id=f"ext_stu_{idx:03d}",
            )
        )

        # Every student gets enrolled in 2 or 3 courses
        enrolled_courses = track_courses if idx % 2 == 1 else track_courses[:2]
        section = "A" if idx % 2 == 1 else "B"

        for c_pos, course_id in enumerate(enrolled_courses):
            fac_id, course_sem = course_primary_faculty[course_id]
            enroll_id = f"ENR-{idx:03d}-{course_id}"
            enrollments.append(
                Enrollment(
                    enrollment_id=enroll_id,
                    university_id=uni_id,
                    student_id=stu_id,
                    course_id=course_id,
                    semester_id=course_sem,
                    section=section,
                    status="ENROLLED",
                    external_record_id=f"ext_enr_{idx:03d}_{course_id.lower()}",
                )
            )

            # Attendance (4 sessions per enrolled course for first 25 students, 2 for remaining)
            date_slice = sample_dates if idx <= 25 else sample_dates[:2]
            for d_idx, dt in enumerate(date_slice):
                mod = (idx + c_pos + d_idx) % 7
                att_status = "ABSENT" if mod == 0 else ("LATE" if mod == 1 else "PRESENT")
                att_id = f"ATT-{idx:03d}-{course_id}-{dt}"
                attendance_rows.append(
                    AttendanceRecord(
                        attendance_id=att_id,
                        university_id=uni_id,
                        student_id=stu_id,
                        course_id=course_id,
                        semester_id=course_sem,
                        marked_by_faculty_id=fac_id,
                        session_date=dt,
                        status=att_status,
                        external_record_id=f"ext_att_{idx:03d}_{course_id.lower()}_{dt}",
                    )
                )

            # Exam Results (Midterm + Quiz per enrolled course)
            midterm_score = float(58 + ((idx * 7 + c_pos * 11) % 39))
            quiz_score = float(12 + ((idx * 3 + c_pos * 5) % 9))
            result_rows.append(
                ExamResult(
                    result_id=f"RES-{idx:03d}-{course_id}-MID",
                    university_id=uni_id,
                    student_id=stu_id,
                    course_id=course_id,
                    semester_id=course_sem,
                    exam_type="MIDTERM",
                    marks_obtained=midterm_score,
                    max_marks=100.0,
                    grade=_compute_grade(midterm_score),
                    published_at="2026-10-28T10:00:00Z",
                    external_record_id=f"ext_res_{idx:03d}_{course_id.lower()}_mid",
                )
            )
            result_rows.append(
                ExamResult(
                    result_id=f"RES-{idx:03d}-{course_id}-QZ1",
                    university_id=uni_id,
                    student_id=stu_id,
                    course_id=course_id,
                    semester_id=course_sem,
                    exam_type="QUIZ",
                    marks_obtained=quiz_score,
                    max_marks=20.0,
                    grade=_compute_grade((quiz_score / 20.0) * 100.0),
                    published_at="2026-11-10T14:30:00Z",
                    external_record_id=f"ext_res_{idx:03d}_{course_id.lower()}_qz1",
                )
            )

    db.add_all(students)
    db.add_all(enrollments)
    db.add_all(attendance_rows)
    db.add_all(result_rows)

    # 7. Academic Assignments (2 per course = 12)
    assignments = [
        AcademicAssignment(
            assignment_id="NSU-ASG-001",
            university_id=uni_id,
            course_id="NSU-CSE-101",
            semester_id="NSU-SEM-2026-FALL",
            faculty_id="NSU-FAC-001",
            title="Balanced Binary Search Trees Lab",
            description="Implement AVL rotations and benchmark height vs standard BST.",
            due_date="2026-12-05T23:59:00Z",
            max_marks=100,
            attachment_url="https://northstar.edu.example/docs/cs101-avl-lab.pdf",
            external_record_id="ext_asg_001",
        ),
        AcademicAssignment(
            assignment_id="NSU-ASG-002",
            university_id=uni_id,
            course_id="NSU-CSE-101",
            semester_id="NSU-SEM-2026-FALL",
            faculty_id="NSU-FAC-003",
            title="Graph Shortest Paths Problem Set",
            description="Dijkstra and Bellman-Ford complexity proofs and trace examples.",
            due_date="2026-12-12T23:59:00Z",
            max_marks=50,
            attachment_url="https://northstar.edu.example/docs/cs101-graphs.pdf",
            external_record_id="ext_asg_002",
        ),
        AcademicAssignment(
            assignment_id="NSU-ASG-003",
            university_id=uni_id,
            course_id="NSU-CSE-204",
            semester_id="NSU-SEM-2026-FALL",
            faculty_id="NSU-FAC-002",
            title="ER Normalization to BCNF",
            description="Normalize university library schema and write indexed SQL views.",
            due_date="2026-12-07T23:59:00Z",
            max_marks=100,
            attachment_url="https://northstar.edu.example/docs/cs204-bcnf.pdf",
            external_record_id="ext_asg_003",
        ),
        AcademicAssignment(
            assignment_id="NSU-ASG-004",
            university_id=uni_id,
            course_id="NSU-CSE-204",
            semester_id="NSU-SEM-2026-FALL",
            faculty_id="NSU-FAC-004",
            title="Transaction Isolation & Locks Report",
            description="Compare serializable vs snapshot isolation anomalies.",
            due_date="2026-12-14T23:59:00Z",
            max_marks=50,
            attachment_url="",
            external_record_id="ext_asg_004",
        ),
        AcademicAssignment(
            assignment_id="NSU-ASG-005",
            university_id=uni_id,
            course_id="NSU-ECE-102",
            semester_id="NSU-SEM-2026-FALL",
            faculty_id="NSU-FAC-005",
            title="4-Bit ALU Verilog Simulation",
            description="Design and simulate arithmetic logic unit testbenches.",
            due_date="2026-12-06T23:59:00Z",
            max_marks=100,
            attachment_url="https://northstar.edu.example/docs/ec102-alu.pdf",
            external_record_id="ext_asg_005",
        ),
        AcademicAssignment(
            assignment_id="NSU-ASG-006",
            university_id=uni_id,
            course_id="NSU-ECE-205",
            semester_id="NSU-SEM-2026-SPR",
            faculty_id="NSU-FAC-006",
            title="Interrupt-Driven UART Driver",
            description="Implement circular buffer ISR handling for microcontroller UART.",
            due_date="2026-04-28T23:59:00Z",
            max_marks=100,
            attachment_url="",
            external_record_id="ext_asg_006",
        ),
        AcademicAssignment(
            assignment_id="NSU-ASG-007",
            university_id=uni_id,
            course_id="NSU-BBA-103",
            semester_id="NSU-SEM-2026-FALL",
            faculty_id="NSU-FAC-008",
            title="Quarterly Cash Flow Case Study",
            description="Prepare GAAP cash-flow reconciliation for fictional retail firm.",
            due_date="2026-12-09T23:59:00Z",
            max_marks=100,
            attachment_url="https://northstar.edu.example/docs/ba103-case.pdf",
            external_record_id="ext_asg_007",
        ),
        AcademicAssignment(
            assignment_id="NSU-ASG-008",
            university_id=uni_id,
            course_id="NSU-BBA-206",
            semester_id="NSU-SEM-2026-SPR",
            faculty_id="NSU-FAC-010",
            title="Time-Series Demand Forecast",
            description="Build seasonal ARIMA baseline and evaluate MAPE.",
            due_date="2026-05-02T23:59:00Z",
            max_marks=100,
            attachment_url="",
            external_record_id="ext_asg_008",
        ),
    ]
    db.add_all(assignments)

    # 8. Timetable Slots
    timetable = [
        TimetableSlot(
            slot_id="TT-CSE101-MON",
            university_id=uni_id,
            course_id="NSU-CSE-101",
            semester_id="NSU-SEM-2026-FALL",
            faculty_id="NSU-FAC-001",
            day_of_week="MONDAY",
            start_time="09:00",
            end_time="10:00",
            room="Block-A 201",
            section="A",
            external_record_id="ext_tt_cse101_mon",
        ),
        TimetableSlot(
            slot_id="TT-CSE101-WED",
            university_id=uni_id,
            course_id="NSU-CSE-101",
            semester_id="NSU-SEM-2026-FALL",
            faculty_id="NSU-FAC-003",
            day_of_week="WEDNESDAY",
            start_time="09:00",
            end_time="10:00",
            room="Block-A 204",
            section="B",
            external_record_id="ext_tt_cse101_wed",
        ),
        TimetableSlot(
            slot_id="TT-CSE204-TUE",
            university_id=uni_id,
            course_id="NSU-CSE-204",
            semester_id="NSU-SEM-2026-FALL",
            faculty_id="NSU-FAC-002",
            day_of_week="TUESDAY",
            start_time="10:30",
            end_time="11:30",
            room="Lab-CS 02",
            section="A",
            external_record_id="ext_tt_cse204_tue",
        ),
        TimetableSlot(
            slot_id="TT-CSE204-THU",
            university_id=uni_id,
            course_id="NSU-CSE-204",
            semester_id="NSU-SEM-2026-FALL",
            faculty_id="NSU-FAC-004",
            day_of_week="THURSDAY",
            start_time="11:30",
            end_time="12:30",
            room="Block-A 105",
            section="B",
            external_record_id="ext_tt_cse204_thu",
        ),
        TimetableSlot(
            slot_id="TT-ECE102-MON",
            university_id=uni_id,
            course_id="NSU-ECE-102",
            semester_id="NSU-SEM-2026-FALL",
            faculty_id="NSU-FAC-005",
            day_of_week="MONDAY",
            start_time="11:00",
            end_time="12:00",
            room="ECE-Wing 301",
            section="A",
            external_record_id="ext_tt_ece102_mon",
        ),
        TimetableSlot(
            slot_id="TT-ECE205-FRI",
            university_id=uni_id,
            course_id="NSU-ECE-205",
            semester_id="NSU-SEM-2026-SPR",
            faculty_id="NSU-FAC-006",
            day_of_week="FRIDAY",
            start_time="14:00",
            end_time="15:30",
            room="Embedded Lab 1",
            section="A",
            external_record_id="ext_tt_ece205_fri",
        ),
        TimetableSlot(
            slot_id="TT-BBA103-TUE",
            university_id=uni_id,
            course_id="NSU-BBA-103",
            semester_id="NSU-SEM-2026-FALL",
            faculty_id="NSU-FAC-008",
            day_of_week="TUESDAY",
            start_time="09:30",
            end_time="10:30",
            room="Mgmt-Hall 12",
            section="A",
            external_record_id="ext_tt_bba103_tue",
        ),
        TimetableSlot(
            slot_id="TT-BBA206-THU",
            university_id=uni_id,
            course_id="NSU-BBA-206",
            semester_id="NSU-SEM-2026-SPR",
            faculty_id="NSU-FAC-010",
            day_of_week="THURSDAY",
            start_time="14:00",
            end_time="15:00",
            room="Mgmt-Lab 04",
            section="A",
            external_record_id="ext_tt_bba206_thu",
        ),
    ]
    db.add_all(timetable)

    # 9. Announcements
    announcements = [
        Announcement(
            announcement_id="NSU-ANN-001",
            university_id=uni_id,
            title="Fall 2026 End-Semester Examination Schedule Published",
            body="Final examinations begin December 14, 2026. Check individual course room allocations.",
            category="EXAM",
            department_id=None,
            course_id=None,
            semester_id="NSU-SEM-2026-FALL",
            author_faculty_id="NSU-FAC-001",
            attachment_url="https://northstar.edu.example/notices/fall-2026-exam-schedule.pdf",
            published_at="2026-11-20T09:00:00Z",
            external_record_id="ext_ann_001",
        ),
        Announcement(
            announcement_id="NSU-ANN-002",
            university_id=uni_id,
            title="CS101 Extra Graph Algorithms Clinic",
            body="Optional problem-solving session this Friday at 4 PM in Block-A 201.",
            category="COURSE_NOTICE",
            department_id="NSU-DEPT-CSE",
            course_id="NSU-CSE-101",
            semester_id="NSU-SEM-2026-FALL",
            author_faculty_id="NSU-FAC-003",
            attachment_url="",
            published_at="2026-11-24T11:30:00Z",
            external_record_id="ext_ann_002",
        ),
        Announcement(
            announcement_id="NSU-ANN-003",
            university_id=uni_id,
            title="Digital Logic Lab Safety & Kit Return",
            body="Submit FPGA development boards to ECE-Wing Lab 2 before December 10.",
            category="DEPARTMENT_NOTICE",
            department_id="NSU-DEPT-ECE",
            course_id="NSU-ECE-102",
            semester_id="NSU-SEM-2026-FALL",
            author_faculty_id="NSU-FAC-005",
            attachment_url="",
            published_at="2026-11-25T15:00:00Z",
            external_record_id="ext_ann_003",
        ),
        Announcement(
            announcement_id="NSU-ANN-004",
            university_id=uni_id,
            title="Annual Winter Innovation Symposium Registration Open",
            body="K. R. MANGALAM UNIVERSITY welcomes interdisciplinary student team submissions across CSE, ECE, and BBA.",
            category="EVENT",
            department_id=None,
            course_id=None,
            semester_id=None,
            author_faculty_id="NSU-FAC-008",
            attachment_url="https://northstar.edu.example/events/symposium",
            published_at="2026-11-26T08:15:00Z",
            external_record_id="ext_ann_004",
        ),
    ]
    db.add_all(announcements)

    db.commit()
