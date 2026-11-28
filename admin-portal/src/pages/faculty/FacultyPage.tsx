import React, { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  Ban,
  CheckCircle2,
  Edit3,
  Eye,
  Plus,
  RefreshCw,
  Users,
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
  fetchCourses,
  fetchDepartments,
  fetchFaculty,
  saveFacultyMember,
  toggleFacultyStatus,
} from "@/services/academicsService";
import { fetchUniversityStudents } from "@/services/studentService";
import { fetchUniversities } from "@/services/universityService";
import type { Course, Department, EntityStatus, FacultyMember } from "@/types/academics";
import type { UniversityStudent } from "@/types/student";
import type { University } from "@/types/university";

export function FacultyPage() {
  const { session } = useAuth();
  const { toast } = useToast();

  const [universities, setUniversities] = useState<University[]>([]);
  const [selectedUniId, setSelectedUniId] = useState<string>(session?.universityId || "");
  const [faculty, setFaculty] = useState<FacultyMember[]>([]);
  const [departments, setDepartments] = useState<Department[]>([]);
  const [courses, setCourses] = useState<Course[]>([]);
  const [students, setStudents] = useState<UniversityStudent[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [search, setSearch] = useState("");
  const [deptFilter, setDeptFilter] = useState("ALL");

  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | undefined>(undefined);
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [employeeId, setEmployeeId] = useState("");
  const [departmentId, setDepartmentId] = useState("");
  const [designation, setDesignation] = useState("Assistant Professor");
  const [status, setStatus] = useState<EntityStatus>("ACTIVE");
  const [saving, setSaving] = useState(false);

  const [viewTarget, setViewTarget] = useState<FacultyMember | null>(null);
  const [toggleTarget, setToggleTarget] = useState<FacultyMember | null>(null);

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
      setFaculty([]);
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [facRows, deptRows, courseRows, stuRows] = await Promise.all([
        fetchFaculty(selectedUniId),
        fetchDepartments(selectedUniId),
        fetchCourses(selectedUniId),
        fetchUniversityStudents(session),
      ]);
      setFaculty(facRows);
      setDepartments(deptRows);
      setCourses(courseRows);
      setStudents(stuRows.filter((s) => s.universityId === selectedUniId));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load faculty.");
    } finally {
      setLoading(false);
    }
  }, [session, selectedUniId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return faculty.filter((f) => {
      if (deptFilter !== "ALL" && f.departmentId !== deptFilter) return false;
      if (!q) return true;
      return (
        f.fullName.toLowerCase().includes(q) ||
        f.email.toLowerCase().includes(q) ||
        f.employeeId.toLowerCase().includes(q)
      );
    });
  }, [faculty, search, deptFilter]);

  const openCreate = () => {
    setEditingId(undefined);
    setFullName("");
    setEmail("");
    setEmployeeId("");
    setDepartmentId(departments[0]?.departmentId || "");
    setDesignation("Assistant Professor");
    setStatus("ACTIVE");
    setFormOpen(true);
  };

  const openEdit = (f: FacultyMember) => {
    setEditingId(f.facultyId);
    setFullName(f.fullName);
    setEmail(f.email);
    setEmployeeId(f.employeeId);
    setDepartmentId(f.departmentId);
    setDesignation(f.designation);
    setStatus(f.status);
    setFormOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedUniId || !departmentId) {
      toast({
        title: "Department required",
        description: "Create/select a department before adding faculty.",
        variant: "error",
      });
      return;
    }
    setSaving(true);
    try {
      await saveFacultyMember({
        universityId: selectedUniId,
        facultyId: editingId,
        fullName: fullName.trim(),
        email: email.trim(),
        employeeId: employeeId.trim(),
        departmentId,
        designation: designation.trim(),
        status,
      });
      toast({
        title: editingId ? "Faculty updated" : "Faculty added",
        description: fullName.trim(),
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

  const handleToggleStatus = async () => {
    if (!toggleTarget || !selectedUniId) return;
    const nextStatus: EntityStatus = toggleTarget.status === "ACTIVE" ? "INACTIVE" : "ACTIVE";
    try {
      await toggleFacultyStatus(selectedUniId, toggleTarget.facultyId, nextStatus);
      toast({
        title: `Faculty ${nextStatus === "ACTIVE" ? "activated" : "deactivated"}`,
        description: toggleTarget.fullName,
        variant: "success",
      });
      setToggleTarget(null);
      await loadData();
    } catch (err) {
      toast({
        title: "Update failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    }
  };

  const columns: DataTableColumn<FacultyMember>[] = [
    {
      key: "faculty",
      header: "Faculty Member",
      render: (f) => (
        <div>
          <p className="font-semibold text-foreground">{f.fullName}</p>
          <p className="text-xs text-muted-foreground">{f.email}</p>
        </div>
      ),
    },
    {
      key: "dept",
      header: "Employee ID & Department",
      render: (f) => (
        <div className="text-xs">
          <p className="font-mono font-medium text-foreground">{f.employeeId}</p>
          <p className="text-muted-foreground">
            {f.departmentName} · {f.designation}
          </p>
        </div>
      ),
    },
    {
      key: "courses",
      header: "Assigned Courses",
      render: (f) => (
        <span className="text-xs font-medium text-foreground">
          {f.assignedCourseIds.length} course(s)
        </span>
      ),
    },
    {
      key: "source",
      header: "Source",
      render: (f) => (
        <Badge variant={f.source === "EXTERNAL" ? "secondary" : "outline"}>
          {f.source === "EXTERNAL" ? f.sourceSystem || "EXTERNAL" : "CAMPUSFLOW"}
        </Badge>
      ),
    },
    {
      key: "status",
      header: "Status",
      render: (f) => (
        <Badge variant={f.status === "ACTIVE" ? "success" : "outline"}>{f.status}</Badge>
      ),
    },
    {
      key: "actions",
      header: "Actions",
      className: "text-right",
      render: (f) => (
        <div className="flex justify-end gap-1.5">
          <Button variant="ghost" size="sm" onClick={() => setViewTarget(f)}>
            <Eye className="h-3.5 w-3.5" />
            <span>Profile</span>
          </Button>
          <Button variant="outline" size="sm" onClick={() => openEdit(f)}>
            <Edit3 className="h-3.5 w-3.5" />
            <span>Edit</span>
          </Button>
          <Button variant="outline" size="sm" onClick={() => setToggleTarget(f)}>
            {f.status === "ACTIVE" ? (
              <>
                <Ban className="h-3.5 w-3.5 text-destructive" />
                <span>Deactivate</span>
              </>
            ) : (
              <>
                <CheckCircle2 className="h-3.5 w-3.5 text-emerald-600" />
                <span>Activate</span>
              </>
            )}
          </Button>
        </div>
      ),
    },
  ];

  const assignedCoursesForViewed = useMemo(() => {
    if (!viewTarget) return [];
    return courses.filter((c) => viewTarget.assignedCourseIds.includes(c.courseId));
  }, [viewTarget, courses]);

  const assignedStudentsForViewed = useMemo(() => {
    const uids = new Set(assignedCoursesForViewed.flatMap((c) => c.enrolledStudentUids));
    return students.filter((s) => uids.has(s.uid));
  }, [assignedCoursesForViewed, students]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-foreground">Faculty Management</h2>
          <p className="text-sm text-muted-foreground">
            Manage faculty members, department assignments, and course coverage.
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
            <span>Add Faculty</span>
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
          title="Total Faculty"
          value={faculty.length}
          subtitle={`${faculty.filter((f) => f.status === "ACTIVE").length} active`}
          icon={Users}
          accent="primary"
        />
        <StatCard
          title="Auth-Linked Faculty"
          value={faculty.filter((f) => Boolean(f.authUid)).length}
          subtitle="Provisioned with FACULTY claim"
          icon={CheckCircle2}
          accent="secondary"
        />
      </div>

      <DataTable
        data={filtered}
        columns={columns}
        keyExtractor={(f) => f.facultyId}
        loading={loading}
        searchPlaceholder="Search faculty by name, email, or employee ID…"
        searchValue={search}
        onSearchChange={setSearch}
        emptyTitle="No faculty members found"
        emptyDescription="Add faculty members and assign them to departments and courses."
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

      <Modal
        open={formOpen}
        title={editingId ? "Edit Faculty Member" : "Add Faculty Member"}
        onClose={() => setFormOpen(false)}
      >
        <form onSubmit={handleSave} className="space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="fac-name">Full Name *</Label>
              <Input
                id="fac-name"
                required
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="fac-email">Email *</Label>
              <Input
                id="fac-email"
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="fac-emp">Employee ID *</Label>
              <Input
                id="fac-emp"
                required
                value={employeeId}
                onChange={(e) => setEmployeeId(e.target.value)}
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="fac-dept">Department *</Label>
              <select
                id="fac-dept"
                required
                value={departmentId}
                onChange={(e) => setDepartmentId(e.target.value)}
                className="flex h-9 w-full rounded-md border border-input bg-card px-3 text-sm"
              >
                {departments.length === 0 && <option value="">No departments found</option>}
                {departments.map((d) => (
                  <option key={d.departmentId} value={d.departmentId}>
                    {d.departmentName}
                  </option>
                ))}
              </select>
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="fac-desig">Designation</Label>
              <Input
                id="fac-desig"
                value={designation}
                onChange={(e) => setDesignation(e.target.value)}
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="fac-status">Status</Label>
              <select
                id="fac-status"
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
              {saving ? "Saving…" : "Save Faculty"}
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(viewTarget)}
        title={viewTarget?.fullName || "Faculty Profile"}
        description={`${viewTarget?.designation || ""} · ${viewTarget?.departmentName || ""}`}
        onClose={() => setViewTarget(null)}
      >
        {viewTarget && (
          <div className="space-y-4 text-sm">
            <div className="grid grid-cols-2 gap-3 rounded-lg bg-muted/50 p-4">
              <div>
                <p className="text-xs text-muted-foreground">Email</p>
                <p className="font-medium">{viewTarget.email}</p>
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Employee ID</p>
                <p className="font-mono font-medium">{viewTarget.employeeId}</p>
              </div>
            </div>

            <div>
              <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                Assigned Courses ({assignedCoursesForViewed.length})
              </p>
              {assignedCoursesForViewed.length === 0 ? (
                <p className="mt-1 text-xs text-muted-foreground">
                  No courses assigned yet. Assign from the Courses page.
                </p>
              ) : (
                <div className="mt-2 flex flex-wrap gap-1.5">
                  {assignedCoursesForViewed.map((c) => (
                    <Badge key={c.courseId} variant="secondary">
                      {c.courseCode} · {c.courseName}
                    </Badge>
                  ))}
                </div>
              )}
            </div>

            <div>
              <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">
                Assigned Students ({assignedStudentsForViewed.length})
              </p>
              {assignedStudentsForViewed.length === 0 ? (
                <p className="mt-1 text-xs text-muted-foreground">No students enrolled yet.</p>
              ) : (
                <div className="mt-2 max-h-40 divide-y divide-border overflow-y-auto rounded-lg border border-border">
                  {assignedStudentsForViewed.map((s) => (
                    <div key={s.uid} className="flex items-center justify-between px-3 py-2 text-xs">
                      <span className="font-medium">{s.fullName}</span>
                      <span className="font-mono text-muted-foreground">{s.studentId}</span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        )}
      </Modal>

      <ConfirmDialog
        open={Boolean(toggleTarget)}
        title={toggleTarget?.status === "ACTIVE" ? "Deactivate Faculty" : "Activate Faculty"}
        description={`Change status for ${toggleTarget?.fullName} to ${
          toggleTarget?.status === "ACTIVE" ? "INACTIVE" : "ACTIVE"
        }?`}
        confirmLabel="Confirm"
        destructive={toggleTarget?.status === "ACTIVE"}
        onCancel={() => setToggleTarget(null)}
        onConfirm={handleToggleStatus}
      />
    </div>
  );
}
