import React, { useCallback, useEffect, useMemo, useState } from "react";
import { AlertCircle, BookOpen, Edit3, Plus, RefreshCw, Users } from "lucide-react";
import { DataTable, type DataTableColumn } from "@/components/common/DataTable";
import { StatCard } from "@/components/common/StatCard";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input, Label } from "@/components/ui/input";
import { Modal } from "@/components/ui/modal";
import { useToast } from "@/components/ui/toast";
import { useAuth } from "@/context/AuthContext";
import {
  assignCourseParticipants,
  fetchCourses,
  fetchDepartments,
  fetchFaculty,
  saveCourse,
} from "@/services/academicsService";
import { fetchUniversityStudents } from "@/services/studentService";
import { fetchUniversities } from "@/services/universityService";
import type { Course, Department, EntityStatus, FacultyMember } from "@/types/academics";
import type { UniversityStudent } from "@/types/student";
import type { University } from "@/types/university";

export function CoursesPage() {
  const { session } = useAuth();
  const { toast } = useToast();

  const [universities, setUniversities] = useState<University[]>([]);
  const [selectedUniId, setSelectedUniId] = useState<string>(session?.universityId || "");
  const [courses, setCourses] = useState<Course[]>([]);
  const [departments, setDepartments] = useState<Department[]>([]);
  const [faculty, setFaculty] = useState<FacultyMember[]>([]);
  const [students, setStudents] = useState<UniversityStudent[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [deptFilter, setDeptFilter] = useState("ALL");

  // Create / Edit Course Modal
  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | undefined>(undefined);
  const [departmentId, setDepartmentId] = useState("");
  const [courseName, setCourseName] = useState("");
  const [courseCode, setCourseCode] = useState("");
  const [duration, setDuration] = useState("4 Years");
  const [semesterCount, setSemesterCount] = useState("8");
  const [description, setDescription] = useState("");
  const [status, setStatus] = useState<EntityStatus>("ACTIVE");
  const [saving, setSaving] = useState(false);

  // Assign Faculty / Students Modal
  const [assignTarget, setAssignTarget] = useState<Course | null>(null);
  const [selectedFacultyIds, setSelectedFacultyIds] = useState<string[]>([]);
  const [selectedStudentUids, setSelectedStudentUids] = useState<string[]>([]);
  const [assignBusy, setAssignBusy] = useState(false);

  useEffect(() => {
    if (session?.role === "SUPER_ADMIN") {
      fetchUniversities()
        .then((list) => {
          setUniversities(list);
          if (!selectedUniId && list.length > 0) {
            setSelectedUniId(list[0].universityId);
          }
        })
        .catch(() => null);
    } else if (session?.universityId) {
      setSelectedUniId(session.universityId);
    }
  }, [session, selectedUniId]);

  const loadData = useCallback(async () => {
    if (!session || !selectedUniId) {
      setCourses([]);
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [courseRows, deptRows, facRows, stuRows] = await Promise.all([
        fetchCourses(selectedUniId),
        fetchDepartments(selectedUniId),
        fetchFaculty(selectedUniId),
        fetchUniversityStudents(session),
      ]);
      setCourses(courseRows);
      setDepartments(deptRows);
      setFaculty(facRows);
      setStudents(stuRows.filter((s) => s.universityId === selectedUniId));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load courses.");
    } finally {
      setLoading(false);
    }
  }, [session, selectedUniId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return courses.filter((c) => {
      if (deptFilter !== "ALL" && c.departmentId !== deptFilter) return false;
      if (!q) return true;
      return (
        c.courseName.toLowerCase().includes(q) ||
        c.courseCode.toLowerCase().includes(q) ||
        c.departmentName.toLowerCase().includes(q)
      );
    });
  }, [courses, search, deptFilter]);

  const openCreate = () => {
    setEditingId(undefined);
    setDepartmentId(departments[0]?.departmentId || "");
    setCourseName("");
    setCourseCode("");
    setDuration("4 Years");
    setSemesterCount("8");
    setDescription("");
    setStatus("ACTIVE");
    setFormOpen(true);
  };

  const openEdit = (c: Course) => {
    setEditingId(c.courseId);
    setDepartmentId(c.departmentId);
    setCourseName(c.courseName);
    setCourseCode(c.courseCode);
    setDuration(c.duration);
    setSemesterCount(String(c.semesterCount));
    setDescription(c.description);
    setStatus(c.status);
    setFormOpen(true);
  };

  const openAssignModal = (c: Course) => {
    setAssignTarget(c);
    setSelectedFacultyIds(c.assignedFacultyIds);
    setSelectedStudentUids(c.enrolledStudentUids);
  };

  const handleSaveCourse = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedUniId || !departmentId) {
      toast({
        title: "Department required",
        description: "Create/select a department before adding a course.",
        variant: "error",
      });
      return;
    }
    setSaving(true);
    try {
      await saveCourse({
        universityId: selectedUniId,
        courseId: editingId,
        departmentId,
        courseName: courseName.trim(),
        courseCode: courseCode.trim().toUpperCase(),
        duration: duration.trim(),
        semesterCount: Number(semesterCount) || 8,
        description: description.trim(),
        status,
      });
      toast({
        title: editingId ? "Course updated" : "Course created",
        description: courseName.trim(),
        variant: "success",
      });
      setFormOpen(false);
      await loadData();
    } catch (err) {
      toast({
        title: "Save failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    } finally {
      setSaving(false);
    }
  };

  const handleSaveAssignments = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!assignTarget || !selectedUniId) return;
    setAssignBusy(true);
    try {
      await assignCourseParticipants({
        universityId: selectedUniId,
        courseId: assignTarget.courseId,
        facultyIds: selectedFacultyIds,
        studentUids: selectedStudentUids,
      });
      toast({
        title: "Course assignments saved",
        description: `${selectedFacultyIds.length} faculty & ${selectedStudentUids.length} students assigned.`,
        variant: "success",
      });
      setAssignTarget(null);
      await loadData();
    } catch (err) {
      toast({
        title: "Assignment failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    } finally {
      setAssignBusy(false);
    }
  };

  const toggleItem = (list: string[], id: string) =>
    list.includes(id) ? list.filter((x) => x !== id) : [...list, id];

  const columns: DataTableColumn<Course>[] = [
    {
      key: "course",
      header: "Course",
      render: (c) => (
        <div>
          <p className="font-semibold text-foreground">{c.courseName}</p>
          <p className="font-mono text-xs text-muted-foreground">
            {c.courseCode} · {c.departmentName}
          </p>
        </div>
      ),
    },
    {
      key: "structure",
      header: "Duration & Semesters",
      render: (c) => (
        <span className="text-xs text-muted-foreground">
          {c.duration || "—"} · {c.semesterCount} semesters
        </span>
      ),
    },
    {
      key: "enrollment",
      header: "Faculty & Enrollment",
      render: (c) => (
        <div className="text-xs">
          <p className="font-medium text-foreground">
            {c.assignedFacultyIds.length} Faculty · {c.enrolledStudentUids.length} Students
          </p>
        </div>
      ),
    },
    {
      key: "source",
      header: "Source",
      render: (c) => (
        <Badge variant={c.source === "EXTERNAL" ? "secondary" : "outline"}>
          {c.source === "EXTERNAL" ? c.sourceSystem || "EXTERNAL" : "CAMPUSFLOW"}
        </Badge>
      ),
    },
    {
      key: "status",
      header: "Status",
      render: (c) => (
        <Badge variant={c.status === "ACTIVE" ? "success" : "outline"}>{c.status}</Badge>
      ),
    },
    {
      key: "actions",
      header: "Actions",
      className: "text-right",
      render: (c) => (
        <div className="flex justify-end gap-1.5">
          <Button variant="outline" size="sm" onClick={() => openAssignModal(c)}>
            <Users className="h-3.5 w-3.5" />
            <span>Assign</span>
          </Button>
          <Button variant="outline" size="sm" onClick={() => openEdit(c)}>
            <Edit3 className="h-3.5 w-3.5" />
            <span>Edit</span>
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-foreground">Courses</h2>
          <p className="text-sm text-muted-foreground">
            Manage degree programs, semesters, faculty assignments, and student enrollment.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {session?.role === "SUPER_ADMIN" && (
            <select
              value={selectedUniId}
              onChange={(e) => setSelectedUniId(e.target.value)}
              className="h-9 rounded-md border border-input bg-card px-3 text-sm"
            >
              {universities.map((u) => (
                <option key={u.universityId} value={u.universityId}>
                  {u.universityName}
                </option>
              ))}
            </select>
          )}
          <Button variant="outline" size="sm" onClick={loadData} disabled={loading}>
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
            <span>Refresh</span>
          </Button>
          <Button size="sm" onClick={openCreate} disabled={!selectedUniId}>
            <Plus className="h-4 w-4" />
            <span>Add Course</span>
          </Button>
        </div>
      </div>

      {error && (
        <div className="flex items-start gap-2.5 rounded-xl border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <StatCard
          title="Total Courses"
          value={courses.length}
          subtitle={`${courses.filter((c) => c.status === "ACTIVE").length} active`}
          icon={BookOpen}
          accent="primary"
        />
        <StatCard
          title="Total Enrollments"
          value={courses.reduce((acc, c) => acc + c.enrolledStudentUids.length, 0)}
          subtitle="Course-student mappings"
          icon={Users}
          accent="secondary"
        />
      </div>

      <DataTable
        data={filtered}
        columns={columns}
        keyExtractor={(c) => c.courseId}
        loading={loading}
        searchPlaceholder="Search courses by name, code, or department…"
        searchValue={search}
        onSearchChange={setSearch}
        emptyTitle="No courses configured"
        emptyDescription="Create a department first, then add courses for your institution."
        toolbarExtra={
          <select
            value={deptFilter}
            onChange={(e) => setDeptFilter(e.target.value)}
            className="h-8 rounded-md border border-input bg-card px-2.5 text-xs"
          >
            <option value="ALL">All Departments</option>
            {departments.map((d) => (
              <option key={d.departmentId} value={d.departmentId}>
                {d.departmentName}
              </option>
            ))}
          </select>
        }
      />

      {/* Add / Edit Course Modal */}
      <Modal
        open={formOpen}
        title={editingId ? "Edit Course" : "Create Course"}
        onClose={() => setFormOpen(false)}
      >
        <form onSubmit={handleSaveCourse} className="space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div className="space-y-1.5 sm:col-span-2">
              <Label htmlFor="course-dept">Department *</Label>
              <select
                id="course-dept"
                required
                value={departmentId}
                onChange={(e) => setDepartmentId(e.target.value)}
                className="flex h-9 w-full rounded-md border border-input bg-card px-3 text-sm"
              >
                {departments.length === 0 && <option value="">No departments found</option>}
                {departments.map((d) => (
                  <option key={d.departmentId} value={d.departmentId}>
                    {d.departmentName} ({d.departmentCode})
                  </option>
                ))}
              </select>
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="course-name">Course Name *</Label>
              <Input
                id="course-name"
                required
                value={courseName}
                onChange={(e) => setCourseName(e.target.value)}
                placeholder="e.g., B.S. Computer Science"
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="course-code">Course Code *</Label>
              <Input
                id="course-code"
                required
                value={courseCode}
                onChange={(e) => setCourseCode(e.target.value.toUpperCase())}
                placeholder="e.g., BSCS"
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="course-duration">Duration</Label>
              <Input
                id="course-duration"
                value={duration}
                onChange={(e) => setDuration(e.target.value)}
                placeholder="e.g., 4 Years"
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="course-sems">Semester Count</Label>
              <Input
                id="course-sems"
                type="number"
                min={1}
                max={16}
                value={semesterCount}
                onChange={(e) => setSemesterCount(e.target.value)}
              />
            </div>
            <div className="space-y-1.5 sm:col-span-2">
              <Label htmlFor="course-desc">Description</Label>
              <Input
                id="course-desc"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="course-status">Status</Label>
              <select
                id="course-status"
                value={status}
                onChange={(e) => setStatus(e.target.value as EntityStatus)}
                className="flex h-9 w-full rounded-md border border-input bg-card px-3 text-sm"
              >
                <option value="ACTIVE">ACTIVE</option>
                <option value="INACTIVE">INACTIVE</option>
              </select>
            </div>
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setFormOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? "Saving…" : "Save Course"}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Assign Faculty & Students Modal */}
      <Modal
        open={Boolean(assignTarget)}
        title={`Assign Participants · ${assignTarget?.courseName || ""}`}
        description="Only faculty and verified/affiliated students from this university can be assigned."
        onClose={() => setAssignTarget(null)}
      >
        <form onSubmit={handleSaveAssignments} className="space-y-5">
          <div>
            <Label>Assigned Faculty ({selectedFacultyIds.length})</Label>
            <div className="mt-2 max-h-40 space-y-1.5 overflow-y-auto rounded-lg border border-border p-3">
              {faculty.length === 0 ? (
                <p className="text-xs text-muted-foreground">No faculty members added yet.</p>
              ) : (
                faculty.map((f) => (
                  <label key={f.facultyId} className="flex items-center gap-2 text-sm">
                    <input
                      type="checkbox"
                      checked={selectedFacultyIds.includes(f.facultyId)}
                      onChange={() =>
                        setSelectedFacultyIds((prev) => toggleItem(prev, f.facultyId))
                      }
                    />
                    <span>
                      {f.fullName} <span className="text-xs text-muted-foreground">({f.employeeId})</span>
                    </span>
                  </label>
                ))
              )}
            </div>
          </div>

          <div>
            <Label>Enrolled Students ({selectedStudentUids.length})</Label>
            <div className="mt-2 max-h-48 space-y-1.5 overflow-y-auto rounded-lg border border-border p-3">
              {students.length === 0 ? (
                <p className="text-xs text-muted-foreground">
                  No university-affiliated students found for this institution.
                </p>
              ) : (
                students.map((s) => (
                  <label key={s.uid} className="flex items-center gap-2 text-sm">
                    <input
                      type="checkbox"
                      checked={selectedStudentUids.includes(s.uid)}
                      onChange={() =>
                        setSelectedStudentUids((prev) => toggleItem(prev, s.uid))
                      }
                    />
                    <span>
                      {s.fullName}{" "}
                      <span className="text-xs text-muted-foreground">
                        ({s.studentId} · {s.verificationStatus})
                      </span>
                    </span>
                  </label>
                ))
              )}
            </div>
          </div>

          <div className="flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={() => setAssignTarget(null)}>
              Cancel
            </Button>
            <Button type="submit" disabled={assignBusy}>
              {assignBusy ? "Saving…" : "Save Assignments"}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
