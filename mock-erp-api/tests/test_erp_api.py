import os
import tempfile

import pytest
from fastapi.testclient import TestClient

# Use an isolated temp SQLite DB during tests
_tmp_db = tempfile.NamedTemporaryFile(suffix=".db", delete=False)
_tmp_db.close()
os.environ["MOCK_ERP_DB_PATH"] = _tmp_db.name
os.environ["MOCK_ERP_TOKEN"] = "nsu-dev-erp-token-2026"

from app.database import engine  # noqa: E402
from app.main import app  # noqa: E402

AUTH_HEADER = {"Authorization": "Bearer nsu-dev-erp-token-2026"}


@pytest.fixture(scope="module")
def client():
    with TestClient(app) as c:
        yield c
    engine.dispose()
    if os.path.exists(_tmp_db.name):
        os.remove(_tmp_db.name)


def test_health_and_swagger_available(client: TestClient):
    health = client.get("/health")
    assert health.status_code == 200
    assert health.json()["university_name"] == "K. R. MANGALAM UNIVERSITY"

    docs = client.get("/docs")
    assert docs.status_code == 200


def test_authentication_enforcement(client: TestClient):
    res_missing = client.get("/api/v1/students")
    assert res_missing.status_code == 401
    assert res_missing.json()["error"] is True

    res_wrong = client.get("/api/v1/students", headers={"Authorization": "Bearer wrong-token"})
    assert res_wrong.status_code == 401


def test_seeded_entity_counts_and_sync_metadata(client: TestClient):
    depts = client.get("/api/v1/departments", headers=AUTH_HEADER).json()
    courses = client.get("/api/v1/courses", headers=AUTH_HEADER).json()
    faculty = client.get("/api/v1/faculty", headers=AUTH_HEADER).json()
    students = client.get("/api/v1/students?page=1&page_size=100", headers=AUTH_HEADER).json()
    semesters = client.get("/api/v1/semesters", headers=AUTH_HEADER).json()

    assert depts["total"] == 3
    assert courses["total"] == 6
    assert faculty["total"] == 10
    assert students["total"] == 50
    assert semesters["total"] == 2

    sample_student = students["items"][0]
    assert sample_student["source"] == "EXTERNAL"
    assert sample_student["source_system"] == "KRMU_MOCK_ERP"
    assert sample_student["external_record_id"]


def test_detail_endpoints_and_404s(client: TestClient):
    stu = client.get("/api/v1/students/NSU-STU-001", headers=AUTH_HEADER)
    assert stu.status_code == 200
    assert stu.json()["student_id"] == "NSU-STU-001"

    stu_missing = client.get("/api/v1/students/UNKNOWN-999", headers=AUTH_HEADER)
    assert stu_missing.status_code == 404

    fac = client.get("/api/v1/faculty/NSU-FAC-001", headers=AUTH_HEADER)
    assert fac.status_code == 200

    fac_missing = client.get("/api/v1/faculty/UNKNOWN-FAC", headers=AUTH_HEADER)
    assert fac_missing.status_code == 404

    course_detail = client.get("/api/v1/courses/NSU-CSE-101", headers=AUTH_HEADER)
    assert course_detail.status_code == 200
    body = course_detail.json()
    assert len(body["assigned_teachers"]) >= 2
    assert body["enrolled_student_count"] > 0


def test_filtering_pagination_and_academic_endpoints(client: TestClient):
    # Pagination check
    p1 = client.get("/api/v1/students?page=1&page_size=15", headers=AUTH_HEADER).json()
    assert len(p1["items"]) == 15
    assert p1["total_pages"] == 4

    # Enrollments & student-scoped endpoints
    enr = client.get("/api/v1/enrollments?student_id=NSU-STU-001", headers=AUTH_HEADER).json()
    assert enr["total"] >= 2

    att = client.get("/api/v1/attendance/NSU-STU-001", headers=AUTH_HEADER).json()
    assert att["total"] > 0
    assert 0 <= att["attendance_percentage"] <= 100

    att_filtered = client.get(
        "/api/v1/attendance?student_id=NSU-STU-001&date_from=2026-11-18&date_to=2026-11-23",
        headers=AUTH_HEADER,
    ).json()
    assert all("2026-11-18" <= r["session_date"] <= "2026-11-23" for r in att_filtered["items"])

    asg = client.get("/api/v1/assignments?course_id=NSU-CSE-101", headers=AUTH_HEADER).json()
    assert asg["total"] >= 2

    res = client.get("/api/v1/results/NSU-STU-001", headers=AUTH_HEADER).json()
    assert res["total"] >= 4
    assert res["average_percentage"] > 0

    tt = client.get("/api/v1/timetable?semester_id=NSU-SEM-2026-FALL", headers=AUTH_HEADER).json()
    assert tt["total"] >= 4

    ann = client.get("/api/v1/announcements?course_id=NSU-CSE-101", headers=AUTH_HEADER).json()
    assert ann["total"] >= 2
