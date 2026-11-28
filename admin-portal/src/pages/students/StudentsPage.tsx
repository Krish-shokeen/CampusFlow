import React, { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  Ban,
  BookOpen,
  CheckCircle2,
  Eye,
  GraduationCap,
  RefreshCw,
  ShieldCheck,
  UserCheck,
} from "lucide-react";
import { ConfirmDialog } from "@/components/common/ConfirmDialog";
import { DataTable, type DataTableColumn } from "@/components/common/DataTable";
import { StatCard } from "@/components/common/StatCard";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input, Label } from "@/components/ui/input";
import { Modal } from "@/components/ui/modal";
import { useToast } from "@/components/ui/toast";
import { useAuth } from "@/context/AuthContext";
import {
  fetchUniversityStudents,
  setStudentUniversityAccess,
  updateStudentAcademicInfo,
} from "@/services/studentService";
import { fetchUniversities } from "@/services/universityService";
import type { UniversityStudent, VerificationStatus } from "@/types/student";
import type { University } from "@/types/university";
import { formatRelativeTime } from "@/utils/cn";

function statusVariant(status: VerificationStatus) {
  switch (status) {
    case "VERIFIED":
      return "success" as const;
    case "PENDING":
    case "NEEDS_REVIEW":
      return "warning" as const;
    case "REJECTED":
      return "destructive" as const;
    default:
      return "outline" as const;
  }
}

export function StudentsPage() {
  const { session } = useAuth();
  const { toast } = useToast();

  const [students, setStudents] = useState<UniversityStudent[]>([]);
  const [universities, setUniversities] = useState<University[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [search, setSearch] = useState("");
  const [universityFilter, setUniversityFilter] = useState("ALL");
  const [courseFilter, setCourseFilter] = useState("ALL");
  const [semesterFilter, setSemesterFilter] = useState("ALL");
  const [statusFilter, setStatusFilter] = useState<"ALL" | VerificationStatus>("ALL");

  const [selectedStudent, setSelectedStudent] = useState<UniversityStudent | null>(null);
  const [academicTarget, setAcademicTarget] = useState<UniversityStudent | null>(null);
  const [courseInput, setCourseInput] = useState("");
  const [semesterInput, setSemesterInput] = useState("");
  const [savingAcademic, setSavingAcademic] = useState(false);

  const [accessTarget, setAccessTarget] = useState<UniversityStudent | null>(null);

  const loadData = useCallback(async () => {
    if (!session) return;
    setLoading(true);
    setError(null);
    try {
      const [studentRows, uniRows] = await Promise.all([
        fetchUniversityStudents(session),
        session.role === "SUPER_ADMIN" ? fetchUniversities() : Promise.resolve([]),
      ]);
      setStudents(studentRows);
      setUniversities(uniRows);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load university students.");
    } finally {
      setLoading(false);
    }
  }, [session]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const distinctCourses = useMemo(
    () => Array.from(new Set(students.map((s) => s.course).filter(Boolean) as string[])).sort(),
    [students]
  );

  const distinctSemesters = useMemo(
    () => Array.from(new Set(students.map((s) => s.semester).filter(Boolean) as string[])).sort(),
    [students]
  );

  const filteredStudents = useMemo(() => {
    const q = search.trim().toLowerCase();
    return students.filter((s) => {
      if (universityFilter !== "ALL" && s.universityId !== universityFilter) return false;
      if (courseFilter !== "ALL" && (s.course || "") !== courseFilter) return false;
      if (semesterFilter !== "ALL" && (s.semester || "") !== semesterFilter) return false;
      if (statusFilter !== "ALL" && s.verificationStatus !== statusFilter) return false;
      if (!q) return true;
      return (
        s.fullName.toLowerCase().includes(q) ||
        s.email.toLowerCase().includes(q) ||
        s.studentId.toLowerCase().includes(q)
      );
    });
  }, [students, search, universityFilter, courseFilter, semesterFilter, statusFilter]);

  const openAcademicModal = (student: UniversityStudent) => {
    setAcademicTarget(student);
    setCourseInput(student.course || "");
    setSemesterInput(student.semester || "");
  };

  const handleSaveAcademic = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!academicTarget) return;
    setSavingAcademic(true);
    try {
      await updateStudentAcademicInfo({
        studentUid: academicTarget.uid,
        course: courseInput.trim() || null,
        semester: semesterInput.trim() || null,
      });
      toast({
        title: "Academic details updated",
        description: `${academicTarget.fullName} updated successfully.`,
        variant: "success",
      });
      setAcademicTarget(null);
      await loadData();
    } catch (err) {
      toast({
        title: "Update failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    } finally {
      setSavingAcademic(false);
    }
  };

  const handleToggleAccess = async () => {
    if (!accessTarget) return;
    const nextSuspended = !accessTarget.universityAccessSuspended;
    try {
      await setStudentUniversityAccess({
        studentUid: accessTarget.uid,
        suspended: nextSuspended,
        reason: nextSuspended ? "Institutional access suspended by administrator." : undefined,
      });
      toast({
        title: nextSuspended ? "University access suspended" : "University access restored",
        description: accessTarget.fullName,
        variant: "success",
      });
      setAccessTarget(null);
      await loadData();
    } catch (err) {
      toast({
        title: "Action failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    }
  };

  const columns: DataTableColumn<UniversityStudent>[] = [
    {
      key: "student",
      header: "Student",
      render: (s) => (
        <div>
          <p className="font-semibold text-foreground">{s.fullName}</p>
          <p className="text-xs text-muted-foreground">{s.email}</p>
        </div>
      ),
    },
    {
      key: "id",
      header: "University & ID",
      render: (s) => (
        <div>
          <p className="text-sm font-medium text-foreground">{s.universityName || s.universityId}</p>
          <p className="font-mono text-xs text-muted-foreground">ID: {s.studentId || "—"}</p>
        </div>
      ),
    },
    {
      key: "academic",
      header: "Course & Semester",
      render: (s) => (
        <div className="text-xs">
          <p className="font-medium text-foreground">{s.course || "Unassigned"}</p>
          <p className="text-muted-foreground">
            {[s.semester, s.enrollmentYear ? `Year ${s.enrollmentYear}` : null]
              .filter(Boolean)
              .join(" · ") || "No semester assigned"}
          </p>
        </div>
      ),
    },
    {
      key: "status",
      header: "Verification & Access",
      render: (s) => (
        <div className="flex flex-col gap-1">
          <Badge variant={statusVariant(s.verificationStatus)}>
            {s.verificationStatus.replace("_", " ")}
          </Badge>
          <Badge variant={s.source === "EXTERNAL" ? "secondary" : "outline"}>
            {s.source === "EXTERNAL" ? s.sourceSystem || "EXTERNAL" : "CAMPUSFLOW"}
          </Badge>
          {s.universityAccessSuspended && (
            <Badge variant="destructive">ACCESS SUSPENDED</Badge>
          )}
        </div>
      ),
    },
    {
      key: "actions",
      header: "Actions",
      className: "text-right",
      render: (s) => (
        <div className="flex flex-wrap justify-end gap-1.5">
          <Button variant="ghost" size="sm" onClick={() => setSelectedStudent(s)}>
            <Eye className="h-3.5 w-3.5" />
            <span>Profile</span>
          </Button>
          <Button variant="outline" size="sm" onClick={() => openAcademicModal(s)}>
            <BookOpen className="h-3.5 w-3.5" />
            <span>Assign</span>
          </Button>
          <Button variant="outline" size="sm" onClick={() => setAccessTarget(s)}>
            {s.universityAccessSuspended ? (
              <>
                <CheckCircle2 className="h-3.5 w-3.5 text-emerald-600" />
                <span>Restore</span>
              </>
            ) : (
              <>
                <Ban className="h-3.5 w-3.5 text-destructive" />
                <span>Suspend</span>
              </>
            )}
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-foreground">
            Student Management
          </h2>
          <p className="text-sm text-muted-foreground">
            {session?.role === "SUPER_ADMIN"
              ? "University-affiliated students across the platform (Personal accounts are excluded)."
              : `Students affiliated with ${session?.universityName || session?.universityId} (Personal accounts excluded).`}
          </p>
        </div>
        <Button variant="outline" size="sm" onClick={loadData} disabled={loading}>
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          <span>Refresh</span>
        </Button>
      </div>

      {error && (
        <div className="flex items-start gap-2.5 rounded-xl border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <StatCard
          title="University Students"
          value={students.length}
          subtitle="Institution-linked accounts only"
          icon={GraduationCap}
          accent="primary"
        />
        <StatCard
          title="Verified Members"
          value={students.filter((s) => s.verificationStatus === "VERIFIED").length}
          subtitle="Active institutional access"
          icon={ShieldCheck}
          accent="success"
        />
        <StatCard
          title="Pending / Restricted"
          value={
            students.filter(
              (s) => s.verificationStatus !== "VERIFIED" || s.universityAccessSuspended
            ).length
          }
          subtitle="Pending review or suspended"
          icon={UserCheck}
          accent="warning"
        />
      </div>

      <DataTable
        data={filteredStudents}
        columns={columns}
        keyExtractor={(s) => s.uid}
        loading={loading}
        searchPlaceholder="Search students by name, email, or student ID…"
        searchValue={search}
        onSearchChange={setSearch}
        emptyTitle="No university students found"
        emptyDescription="Only students who registered under University Use appear here."
        toolbarExtra={
          <div className="flex flex-wrap items-center gap-2">
            {session?.role === "SUPER_ADMIN" && universities.length > 0 && (
              <select
                value={universityFilter}
                onChange={(e) => setUniversityFilter(e.target.value)}
                className="h-8 rounded-md border border-input bg-card px-2.5 text-xs"
              >
                <option value="ALL">All Universities</option>
                {universities.map((u) => (
                  <option key={u.universityId} value={u.universityId}>
                    {u.universityName}
                  </option>
                ))}
              </select>
            )}
            <select
              value={courseFilter}
              onChange={(e) => setCourseFilter(e.target.value)}
              className="h-8 rounded-md border border-input bg-card px-2.5 text-xs"
            >
              <option value="ALL">All Courses</option>
              {distinctCourses.map((c) => (
                <option key={c} value={c}>
                  {c}
                </option>
              ))}
            </select>
            <select
              value={semesterFilter}
              onChange={(e) => setSemesterFilter(e.target.value)}
              className="h-8 rounded-md border border-input bg-card px-2.5 text-xs"
            >
              <option value="ALL">All Semesters</option>
              {distinctSemesters.map((sem) => (
                <option key={sem} value={sem}>
                  {sem}
                </option>
              ))}
            </select>
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as "ALL" | VerificationStatus)}
              className="h-8 rounded-md border border-input bg-card px-2.5 text-xs"
            >
              <option value="ALL">All Statuses</option>
              <option value="VERIFIED">VERIFIED</option>
              <option value="PENDING">PENDING</option>
              <option value="NEEDS_REVIEW">NEEDS_REVIEW</option>
              <option value="REJECTED">REJECTED</option>
            </select>
          </div>
        }
      />

      {/* View Student Profile Modal */}
      <Modal
        open={Boolean(selectedStudent)}
        title={selectedStudent?.fullName || "Student Profile"}
        description={selectedStudent?.email || ""}
        onClose={() => setSelectedStudent(null)}
      >
        {selectedStudent && (
          <div className="space-y-4 text-sm">
            <div className="grid grid-cols-1 gap-3 rounded-lg bg-muted/50 p-4 sm:grid-cols-2">
              <div>
                <p className="text-xs text-muted-foreground">University</p>
                <p className="font-medium">{selectedStudent.universityName}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Student ID</p>
                <p className="font-mono font-medium">{selectedStudent.studentId || "—"}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Course</p>
                <p className="font-medium">{selectedStudent.course || "Unassigned"}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Semester</p>
                <p className="font-medium">{selectedStudent.semester || "Not set"}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Verification Status</p>
                <Badge variant={statusVariant(selectedStudent.verificationStatus)}>
                  {selectedStudent.verificationStatus}
                </Badge>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Registered</p>
                <p className="font-medium">{formatRelativeTime(selectedStudent.createdAtMillis)}</p>
              </div>
            </div>
            <div className="flex justify-end gap-2">
              <Button
                variant="outline"
                onClick={() => {
                  const target = selectedStudent;
                  setSelectedStudent(null);
                  openAcademicModal(target);
                }}
              >
                Assign Course / Semester
              </Button>
              <Button onClick={() => setSelectedStudent(null)}>Close</Button>
            </div>
          </div>
        )}
      </Modal>

      {/* Assign Course & Update Semester Modal */}
      <Modal
        open={Boolean(academicTarget)}
        title="Assign Course & Semester"
        description={`Updating academic record for ${academicTarget?.fullName || ""}`}
        maxWidth="max-w-md"
        onClose={() => setAcademicTarget(null)}
      >
        <form onSubmit={handleSaveAcademic} className="space-y-4">
          <div className="space-y-1.5">
            <Label htmlFor="student-course">Course / Program</Label>
            <Input
              id="student-course"
              value={courseInput}
              onChange={(e) => setCourseInput(e.target.value)}
              placeholder="e.g., B.S. Computer Science"
            />
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="student-semester">Semester / Term</Label>
            <Input
              id="student-semester"
              value={semesterInput}
              onChange={(e) => setSemesterInput(e.target.value)}
              placeholder="e.g., Semester 4"
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setAcademicTarget(null)}>
              Cancel
            </Button>
            <Button type="submit" disabled={savingAcademic}>
              {savingAcademic ? "Saving…" : "Save Academic Info"}
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={Boolean(accessTarget)}
        title={
          accessTarget?.universityAccessSuspended
            ? "Restore University Access"
            : "Suspend University Access"
        }
        description={
          accessTarget?.universityAccessSuspended
            ? `Restore institutional access for ${accessTarget.fullName}?`
            : `Suspend university resources access for ${accessTarget?.fullName}? Their personal productivity workspace will not be deleted.`
        }
        confirmLabel={accessTarget?.universityAccessSuspended ? "Restore Access" : "Suspend Access"}
        destructive={!accessTarget?.universityAccessSuspended}
        onCancel={() => setAccessTarget(null)}
        onConfirm={handleToggleAccess}
      />
    </div>
  );
}
