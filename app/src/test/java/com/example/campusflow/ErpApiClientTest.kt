package com.example.campusflow

import com.example.campusflow.data.preferences.ErpConnectionConfig
import com.example.campusflow.data.preferences.ErpPreferencesRepository
import com.example.campusflow.data.remote.erp.ErpApiException
import com.example.campusflow.data.remote.erp.ErpClientFactory
import com.example.campusflow.data.remote.erp.ErpUnauthorizedException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ErpApiClientTest {

    private lateinit var server: MockWebServer
    private lateinit var factory: ErpClientFactory

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        factory = ErpClientFactory()
        factory.updateToken("nsu-dev-erp-token-2026")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun baseUrlNormalization_appendsTrailingSlashAndDefaultScheme() {
        assertEquals(
            "http://10.0.2.2:8000/",
            ErpPreferencesRepository.normalizeBaseUrl("")
        )
        assertEquals(
            "http://192.168.1.50:8000/",
            ErpPreferencesRepository.normalizeBaseUrl("192.168.1.50:8000")
        )
        assertEquals(
            "https://erp.example.edu/",
            ErpPreferencesRepository.normalizeBaseUrl("https://erp.example.edu")
        )
        assertEquals(
            ErpConnectionConfig.DEFAULT_EMULATOR_BASE_URL,
            ErpPreferencesRepository.normalizeBaseUrl("http://10.0.2.2:8000/")
        )
    }

    @Test
    fun authInterceptor_attachesBearerTokenAndParsesUniversityAndCourses() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "university_id": "krm001",
                      "university_name": "K. R. MANGALAM UNIVERSITY",
                      "institution_code": "KRM001",
                      "source": "EXTERNAL",
                      "source_system": "KRMU_MOCK_ERP",
                      "counts": {
                        "departments": 3,
                        "semesters": 2,
                        "courses": 6,
                        "faculty": 10,
                        "students": 50,
                        "enrollments": 125
                      }
                    }
                    """.trimIndent()
                )
        )

        val api = factory.getService(server.url("/").toString())
        val response = api.getUniversityInfo()
        val recorded = server.takeRequest()

        assertEquals("Bearer nsu-dev-erp-token-2026", recorded.getHeader("Authorization"))
        assertEquals("K. R. MANGALAM UNIVERSITY", response.universityName)
        assertEquals(50, response.counts.students)
        assertEquals(10, response.counts.faculty)
        assertEquals(6, response.counts.courses)
    }

    @Test
    fun studentAttendanceAndResults_parseCorrectly() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "university_id": "krm001",
                      "university_name": "K. R. MANGALAM UNIVERSITY",
                      "page": 1,
                      "page_size": 100,
                      "total": 2,
                      "total_pages": 1,
                      "student_id": "NSU-STU-001",
                      "present_count": 2,
                      "absent_count": 0,
                      "late_count": 0,
                      "attendance_percentage": 100.0,
                      "items": [
                        {
                          "attendance_id": "ATT-1",
                          "university_id": "krm001",
                          "student_id": "NSU-STU-001",
                          "course_id": "NSU-CSE-101",
                          "semester_id": "NSU-SEM-2026-FALL",
                          "marked_by_faculty_id": "NSU-FAC-001",
                          "session_date": "2026-11-23",
                          "status": "PRESENT"
                        }
                      ]
                    }
                    """.trimIndent()
                )
        )

        val api = factory.getService(server.url("/").toString())
        val att = api.getStudentAttendance("NSU-STU-001")
        assertEquals(100.0, att.attendancePercentage, 0.01)
        assertEquals("NSU-STU-001", att.studentId)
        assertEquals(1, att.items.size)
        assertEquals("PRESENT", att.items.first().status)
    }

    @Test
    fun unauthorizedAndNotFoundResponses_mapToTypedErpExceptions() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"error":true,"status_code":401,"detail":"Invalid mock ERP bearer token."}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(404)
                .setBody("""{"error":true,"status_code":404,"detail":"Student 'UNKNOWN' not found."}""")
        )

        val api = factory.getService(server.url("/").toString())

        val unauthErr = runCatching { api.getStudents() }.exceptionOrNull()!!
        val mapped401 = factory.mapException(unauthErr)
        assertTrue(mapped401 is ErpUnauthorizedException)
        assertTrue(mapped401.message!!.contains("Invalid mock ERP bearer token"))

        val notFoundErr = runCatching { api.getStudentById("UNKNOWN") }.exceptionOrNull()!!
        val mapped404 = factory.mapException(notFoundErr)
        assertTrue(mapped404 is ErpApiException)
        assertEquals(404, (mapped404 as ErpApiException).statusCode)
    }
}
