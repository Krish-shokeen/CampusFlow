import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { ToastProvider } from "@/components/ui/toast";
import { AuthProvider } from "@/context/AuthContext";
import { ThemeProvider } from "@/context/ThemeContext";
import { LoginPage } from "@/pages/auth/LoginPage";
import { AdminsPage } from "@/pages/admins/AdminsPage";
import { CoursesPage } from "@/pages/courses/CoursesPage";
import { DashboardPage } from "@/pages/dashboard/DashboardPage";
import { DepartmentsPage } from "@/pages/departments/DepartmentsPage";
import { FacultyPage } from "@/pages/faculty/FacultyPage";
import { ResourcesPage } from "@/pages/resources/ResourcesPage";
import { SemestersPage } from "@/pages/semesters/SemestersPage";
import { AuditLogsPage } from "@/pages/settings/AuditLogsPage";
import { SettingsPage } from "@/pages/settings/SettingsPage";
import { StudentsPage } from "@/pages/students/StudentsPage";
import { VerificationsPage } from "@/pages/students/VerificationsPage";
import { UniversitiesPage } from "@/pages/universities/UniversitiesPage";
import { ProtectedRoute } from "@/routes/ProtectedRoute";

export function App() {
  return (
    <ThemeProvider>
      <ToastProvider>
        <AuthProvider>
          <BrowserRouter>
            <Routes>
              <Route path="/login" element={<LoginPage />} />

              <Route
                path="/dashboard"
                element={
                  <ProtectedRoute>
                    <DashboardPage />
                  </ProtectedRoute>
                }
              />

              {/* Phase 2: Super Admin Only */}
              <Route
                path="/universities"
                element={
                  <ProtectedRoute allowedRoles={["SUPER_ADMIN"]}>
                    <UniversitiesPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/admins"
                element={
                  <ProtectedRoute allowedRoles={["SUPER_ADMIN"]}>
                    <AdminsPage />
                  </ProtectedRoute>
                }
              />

              {/* Phase 3: Verification & Students */}
              <Route
                path="/verifications"
                element={
                  <ProtectedRoute>
                    <VerificationsPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/students"
                element={
                  <ProtectedRoute>
                    <StudentsPage />
                  </ProtectedRoute>
                }
              />

              {/* Phase 4: Faculty, Departments, Courses */}
              <Route
                path="/faculty"
                element={
                  <ProtectedRoute>
                    <FacultyPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/departments"
                element={
                  <ProtectedRoute>
                    <DepartmentsPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/courses"
                element={
                  <ProtectedRoute>
                    <CoursesPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/semesters"
                element={
                  <ProtectedRoute>
                    <SemestersPage />
                  </ProtectedRoute>
                }
              />

              {/* Phase 5: Resources & Notices */}
              <Route
                path="/resources"
                element={
                  <ProtectedRoute>
                    <ResourcesPage />
                  </ProtectedRoute>
                }
              />

              {/* Phase 6: Audit Logs & Settings */}
              <Route
                path="/audit-logs"
                element={
                  <ProtectedRoute>
                    <AuditLogsPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/settings"
                element={
                  <ProtectedRoute>
                    <SettingsPage />
                  </ProtectedRoute>
                }
              />

              <Route path="/" element={<Navigate to="/dashboard" replace />} />
              <Route path="*" element={<Navigate to="/dashboard" replace />} />
            </Routes>
          </BrowserRouter>
        </AuthProvider>
      </ToastProvider>
    </ThemeProvider>
  );
}

export default App;
