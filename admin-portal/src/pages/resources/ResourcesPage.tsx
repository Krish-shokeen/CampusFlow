import React, { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertCircle,
  Edit3,
  ExternalLink,
  FileText,
  Plus,
  RefreshCw,
  Trash2,
  Upload,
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
import { fetchCourses, fetchDepartments } from "@/services/academicsService";
import {
  fetchUniversityResources,
  removeUniversityResource,
  saveUniversityResource,
} from "@/services/resourceService";
import { fetchUniversities } from "@/services/universityService";
import type { Course, Department, ResourceType, UniversityResource } from "@/types/academics";
import type { University } from "@/types/university";
import { formatRelativeTime } from "@/utils/cn";

const RESOURCE_TYPES: ResourceType[] = [
  "NOTICE",
  "ANNOUNCEMENT",
  "STUDY_MATERIAL",
  "PDF",
  "DOCUMENT",
  "LINK",
  "TIMETABLE",
];

export function ResourcesPage() {
  const { session } = useAuth();
  const { toast } = useToast();

  const [universities, setUniversities] = useState<University[]>([]);
  const [selectedUniId, setSelectedUniId] = useState<string>(session?.universityId || "");
  const [resources, setResources] = useState<UniversityResource[]>([]);
  const [courses, setCourses] = useState<Course[]>([]);
  const [departments, setDepartments] = useState<Department[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [search, setSearch] = useState("");
  const [typeFilter, setTypeFilter] = useState<"ALL" | ResourceType>("ALL");

  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | undefined>(undefined);
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [resourceType, setResourceType] = useState<ResourceType>("NOTICE");
  const [fileUrl, setFileUrl] = useState("");
  const [storagePath, setStoragePath] = useState("");
  const [targetCourseIds, setTargetCourseIds] = useState<string[]>([]);
  const [targetDepartmentIds, setTargetDepartmentIds] = useState<string[]>([]);
  const [isPublished, setIsPublished] = useState(true);
  const [saving, setSaving] = useState(false);

  const [deleteTarget, setDeleteTarget] = useState<UniversityResource | null>(null);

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
    if (!selectedUniId) {
      setResources([]);
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [resRows, courseRows, deptRows] = await Promise.all([
        fetchUniversityResources(selectedUniId),
        fetchCourses(selectedUniId),
        fetchDepartments(selectedUniId),
      ]);
      setResources(resRows);
      setCourses(courseRows);
      setDepartments(deptRows);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load resources.");
    } finally {
      setLoading(false);
    }
  }, [selectedUniId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return resources.filter((r) => {
      if (typeFilter !== "ALL" && r.resourceType !== typeFilter) return false;
      if (!q) return true;
      return (
        r.title.toLowerCase().includes(q) ||
        r.description.toLowerCase().includes(q)
      );
    });
  }, [resources, search, typeFilter]);

  const openCreate = () => {
    setEditingId(undefined);
    setTitle("");
    setDescription("");
    setResourceType("NOTICE");
    setFileUrl("");
    setStoragePath("");
    setTargetCourseIds([]);
    setTargetDepartmentIds([]);
    setIsPublished(true);
    setFormOpen(true);
  };

  const openEdit = (r: UniversityResource) => {
    setEditingId(r.resourceId);
    setTitle(r.title);
    setDescription(r.description);
    setResourceType(r.resourceType);
    setFileUrl(r.fileUrl);
    setStoragePath(r.storagePath);
    setTargetCourseIds(r.targetCourseIds);
    setTargetDepartmentIds(r.targetDepartmentIds);
    setIsPublished(r.isPublished);
    setFormOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedUniId) return;
    setSaving(true);
    try {
      await saveUniversityResource({
        universityId: selectedUniId,
        resourceId: editingId,
        title: title.trim(),
        description: description.trim(),
        resourceType,
        fileUrl: fileUrl.trim(),
        storagePath,
        targetCourseIds,
        targetDepartmentIds,
        isPublished,
      });

      toast({
        title: editingId ? "Resource updated" : "Resource saved",
        description: isPublished ? "Published to verified university students." : "Saved as draft.",
        variant: "success",
      });
      setFormOpen(false);
      await loadData();
    } catch (err) {
      toast({
        title: "Failed to save resource",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    } finally {
      setSaving(false);
    }
  };

  const handleTogglePublish = async (r: UniversityResource) => {
    try {
      await saveUniversityResource({
        universityId: r.universityId,
        resourceId: r.resourceId,
        title: r.title,
        description: r.description,
        resourceType: r.resourceType,
        fileUrl: r.fileUrl,
        storagePath: r.storagePath,
        targetCourseIds: r.targetCourseIds,
        targetDepartmentIds: r.targetDepartmentIds,
        isPublished: !r.isPublished,
      });
      toast({
        title: !r.isPublished ? "Resource published" : "Resource unpublished",
        description: r.title,
        variant: "success",
      });
      await loadData();
    } catch (err) {
      toast({
        title: "Action failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    try {
      await removeUniversityResource(deleteTarget.universityId, deleteTarget.resourceId);
      toast({
        title: "Resource deleted",
        description: deleteTarget.title,
        variant: "success",
      });
      setDeleteTarget(null);
      await loadData();
    } catch (err) {
      toast({
        title: "Delete failed",
        description: err instanceof Error ? err.message : undefined,
        variant: "error",
      });
    }
  };

  const toggleSelection = (list: string[], id: string) =>
    list.includes(id) ? list.filter((x) => x !== id) : [...list, id];

  const columns: DataTableColumn<UniversityResource>[] = [
    {
      key: "title",
      header: "Resource",
      render: (r) => (
        <div>
          <p className="font-semibold text-foreground">{r.title}</p>
          <p className="max-w-xs truncate text-xs text-muted-foreground">
            {r.description || "No description"}
          </p>
        </div>
      ),
    },
    {
      key: "type",
      header: "Type & Audience",
      render: (r) => (
        <div className="space-y-1">
          <Badge variant="outline">{r.resourceType.replace("_", " ")}</Badge>
          <p className="text-[11px] text-muted-foreground">
            {r.targetCourseIds.length === 0 && r.targetDepartmentIds.length === 0
              ? "All verified students"
              : `${r.targetDepartmentIds.length} dept · ${r.targetCourseIds.length} course`}
          </p>
        </div>
      ),
    },
    {
      key: "status",
      header: "Visibility",
      render: (r) => (
        <div>
          <Badge variant={r.isPublished ? "success" : "warning"}>
            {r.isPublished ? "PUBLISHED" : "DRAFT"}
          </Badge>
          <p className="mt-0.5 text-[11px] text-muted-foreground">
            {formatRelativeTime(r.createdAtMillis)}
          </p>
        </div>
      ),
    },
    {
      key: "actions",
      header: "Actions",
      className: "text-right",
      render: (r) => (
        <div className="flex flex-wrap justify-end gap-1.5">
          {r.fileUrl && (
            <a
              href={r.fileUrl}
              target="_blank"
              rel="noreferrer"
              className="inline-flex h-8 items-center gap-1 rounded-md border border-border px-2.5 text-xs font-medium hover:bg-muted"
            >
              <ExternalLink className="h-3.5 w-3.5" />
              <span>Open</span>
            </a>
          )}
          <Button variant="outline" size="sm" onClick={() => handleTogglePublish(r)}>
            {r.isPublished ? "Unpublish" : "Publish"}
          </Button>
          <Button variant="outline" size="sm" onClick={() => openEdit(r)}>
            <Edit3 className="h-3.5 w-3.5" />
          </Button>
          <Button variant="destructive" size="sm" onClick={() => setDeleteTarget(r)}>
            <Trash2 className="h-3.5 w-3.5" />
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
            Resources &amp; Notices
          </h2>
          <p className="text-sm text-muted-foreground">
            Publish notices, study material, timetables, and documents exclusively to verified
            students.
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
            <span>Publish Resource</span>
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
          title="Published Resources"
          value={resources.filter((r) => r.isPublished).length}
          subtitle="Visible to verified students"
          icon={FileText}
          accent="success"
        />
        <StatCard
          title="Drafts"
          value={resources.filter((r) => !r.isPublished).length}
          subtitle="Hidden until published"
          icon={Upload}
          accent="warning"
        />
      </div>

      <DataTable
        data={filtered}
        columns={columns}
        keyExtractor={(r) => r.resourceId}
        loading={loading}
        searchPlaceholder="Search notices, PDFs, or study material…"
        searchValue={search}
        onSearchChange={setSearch}
        emptyTitle="No resources published yet"
        emptyDescription="Publish notices, PDFs, timetables, or important links for your students."
        toolbarExtra={
          <select
            value={typeFilter}
            onChange={(e) => setTypeFilter(e.target.value as "ALL" | ResourceType)}
            className="h-8 rounded-md border border-input bg-card px-2.5 text-xs"
          >
            <option value="ALL">All Types</option>
            {RESOURCE_TYPES.map((t) => (
              <option key={t} value={t}>
                {t.replace("_", " ")}
              </option>
            ))}
          </select>
        }
      />

      <Modal
        open={formOpen}
        title={editingId ? "Edit Resource" : "Publish University Resource"}
        description="Publish notices, announcements, or study material links (Google Drive, OneDrive, GitHub, institutional URLs) on the free Spark tier."
        onClose={() => setFormOpen(false)}
      >
        <form onSubmit={handleSave} className="space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div className="space-y-1.5">
              <Label htmlFor="res-title">Title *</Label>
              <Input
                id="res-title"
                required
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="e.g., Fall Semester Academic Calendar"
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="res-type">Resource Type *</Label>
              <select
                id="res-type"
                value={resourceType}
                onChange={(e) => setResourceType(e.target.value as ResourceType)}
                className="flex h-9 w-full rounded-md border border-input bg-card px-3 text-sm"
              >
                {RESOURCE_TYPES.map((t) => (
                  <option key={t} value={t}>
                    {t.replace("_", " ")}
                  </option>
                ))}
              </select>
            </div>
            <div className="space-y-1.5 sm:col-span-2">
              <Label htmlFor="res-desc">Description</Label>
              <Input
                id="res-desc"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Details or instructions for students"
              />
            </div>
            <div className="space-y-1.5 sm:col-span-2">
              <Label htmlFor="res-url">Resource Link / Document URL (optional for text notices)</Label>
              <Input
                id="res-url"
                type="url"
                value={fileUrl}
                onChange={(e) => setFileUrl(e.target.value)}
                placeholder="https://drive.google.com/… or https://university.edu/syllabus.pdf"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <Label>Target Departments (empty = all)</Label>
              <div className="mt-1.5 max-h-32 space-y-1 overflow-y-auto rounded-lg border border-border p-2.5">
                {departments.length === 0 ? (
                  <p className="text-xs text-muted-foreground">No departments</p>
                ) : (
                  departments.map((d) => (
                    <label key={d.departmentId} className="flex items-center gap-2 text-xs">
                      <input
                        type="checkbox"
                        checked={targetDepartmentIds.includes(d.departmentId)}
                        onChange={() =>
                          setTargetDepartmentIds((prev) => toggleSelection(prev, d.departmentId))
                        }
                      />
                      <span>{d.departmentName}</span>
                    </label>
                  ))
                )}
              </div>
            </div>
            <div>
              <Label>Target Courses (empty = all)</Label>
              <div className="mt-1.5 max-h-32 space-y-1 overflow-y-auto rounded-lg border border-border p-2.5">
                {courses.length === 0 ? (
                  <p className="text-xs text-muted-foreground">No courses</p>
                ) : (
                  courses.map((c) => (
                    <label key={c.courseId} className="flex items-center gap-2 text-xs">
                      <input
                        type="checkbox"
                        checked={targetCourseIds.includes(c.courseId)}
                        onChange={() =>
                          setTargetCourseIds((prev) => toggleSelection(prev, c.courseId))
                        }
                      />
                      <span>{c.courseName}</span>
                    </label>
                  ))
                )}
              </div>
            </div>
          </div>

          <label className="flex items-center gap-2 text-sm">
            <input
              type="checkbox"
              checked={isPublished}
              onChange={(e) => setIsPublished(e.target.checked)}
            />
            <span>Publish immediately to verified university students</span>
          </label>

          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setFormOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? "Uploading & Saving…" : "Save Resource"}
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete Resource"
        description={`Permanently delete "${deleteTarget?.title}" and its attached file?`}
        confirmLabel="Delete"
        destructive
        onCancel={() => setDeleteTarget(null)}
        onConfirm={handleDelete}
      />
    </div>
  );
}
