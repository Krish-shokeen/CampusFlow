import React, { useCallback, useEffect, useMemo, useState } from "react";
import { AlertCircle, Building2, Edit3, Plus, RefreshCw } from "lucide-react";
import { DataTable, type DataTableColumn } from "@/components/common/DataTable";
import { StatCard } from "@/components/common/StatCard";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input, Label } from "@/components/ui/input";
import { Modal } from "@/components/ui/modal";
import { useToast } from "@/components/ui/toast";
import { useAuth } from "@/context/AuthContext";
import { fetchDepartments, saveDepartment } from "@/services/academicsService";
import { fetchUniversities } from "@/services/universityService";
import type { Department, EntityStatus } from "@/types/academics";
import type { University } from "@/types/university";

export function DepartmentsPage() {
  const { session } = useAuth();
  const { toast } = useToast();

  const [universities, setUniversities] = useState<University[]>([]);
  const [selectedUniId, setSelectedUniId] = useState<string>(session?.universityId || "");
  const [departments, setDepartments] = useState<Department[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");

  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | undefined>(undefined);
  const [departmentName, setDepartmentName] = useState("");
  const [departmentCode, setDepartmentCode] = useState("");
  const [description, setDescription] = useState("");
  const [status, setStatus] = useState<EntityStatus>("ACTIVE");
  const [saving, setSaving] = useState(false);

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

  const loadDepartments = useCallback(async () => {
    if (!selectedUniId) {
      setDepartments([]);
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const rows = await fetchDepartments(selectedUniId);
      setDepartments(rows);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load departments.");
    } finally {
      setLoading(false);
    }
  }, [selectedUniId]);

  useEffect(() => {
    loadDepartments();
  }, [loadDepartments]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return departments.filter(
      (d) =>
        !q ||
        d.departmentName.toLowerCase().includes(q) ||
        d.departmentCode.toLowerCase().includes(q)
    );
  }, [departments, search]);

  const openCreate = () => {
    setEditingId(undefined);
    setDepartmentName("");
    setDepartmentCode("");
    setDescription("");
    setStatus("ACTIVE");
    setFormOpen(true);
  };

  const openEdit = (d: Department) => {
    setEditingId(d.departmentId);
    setDepartmentName(d.departmentName);
    setDepartmentCode(d.departmentCode);
    setDescription(d.description);
    setStatus(d.status);
    setFormOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedUniId) return;
    setSaving(true);
    try {
      await saveDepartment({
        universityId: selectedUniId,
        departmentId: editingId,
        departmentName: departmentName.trim(),
        departmentCode: departmentCode.trim().toUpperCase(),
        description: description.trim(),
        status,
      });
      toast({
        title: editingId ? "Department updated" : "Department created",
        description: departmentName.trim(),
        variant: "success",
      });
      setFormOpen(false);
      await loadDepartments();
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

  const columns: DataTableColumn<Department>[] = [
    {
      key: "name",
      header: "Department",
      render: (d) => (
        <div>
          <p className="font-semibold text-foreground">{d.departmentName}</p>
          <p className="font-mono text-xs text-muted-foreground">{d.departmentCode}</p>
        </div>
      ),
    },
    {
      key: "desc",
      header: "Description",
      render: (d) => (
        <span className="text-xs text-muted-foreground">{d.description || "—"}</span>
      ),
    },
    {
      key: "source",
      header: "Source",
      render: (d) => (
        <Badge variant={d.source === "EXTERNAL" ? "secondary" : "outline"}>
          {d.source === "EXTERNAL" ? d.sourceSystem || "EXTERNAL" : "CAMPUSFLOW"}
        </Badge>
      ),
    },
    {
      key: "status",
      header: "Status",
      render: (d) => (
        <Badge variant={d.status === "ACTIVE" ? "success" : "outline"}>{d.status}</Badge>
      ),
    },
    {
      key: "actions",
      header: "Actions",
      className: "text-right",
      render: (d) => (
        <Button variant="outline" size="sm" onClick={() => openEdit(d)}>
          <Edit3 className="h-3.5 w-3.5" />
          <span>Edit</span>
        </Button>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-foreground">Departments</h2>
          <p className="text-sm text-muted-foreground">
            Organize academic departments within your institution.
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
          <Button variant="outline" size="sm" onClick={loadDepartments} disabled={loading}>
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
            <span>Refresh</span>
          </Button>
          <Button size="sm" onClick={openCreate} disabled={!selectedUniId}>
            <Plus className="h-4 w-4" />
            <span>Add Department</span>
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
          title="Total Departments"
          value={departments.length}
          subtitle={`${departments.filter((d) => d.status === "ACTIVE").length} active`}
          icon={Building2}
          accent="primary"
        />
        <StatCard
          title="Inactive Departments"
          value={departments.filter((d) => d.status === "INACTIVE").length}
          subtitle="Archived units"
          icon={Building2}
          accent="warning"
        />
      </div>

      <DataTable
        data={filtered}
        columns={columns}
        keyExtractor={(d) => d.departmentId}
        loading={loading}
        searchPlaceholder="Search departments by name or code…"
        searchValue={search}
        onSearchChange={setSearch}
        emptyTitle="No departments configured"
        emptyDescription="Create your first academic department to organize courses and faculty."
      />

      <Modal
        open={formOpen}
        title={editingId ? "Edit Department" : "Create Department"}
        maxWidth="max-w-md"
        onClose={() => setFormOpen(false)}
      >
        <form onSubmit={handleSave} className="space-y-4">
          <div className="space-y-1.5">
            <Label htmlFor="dept-name">Department Name *</Label>
            <Input
              id="dept-name"
              required
              value={departmentName}
              onChange={(e) => setDepartmentName(e.target.value)}
              placeholder="e.g., Computer Science & Engineering"
            />
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="dept-code">Department Code *</Label>
            <Input
              id="dept-code"
              required
              value={departmentCode}
              onChange={(e) => setDepartmentCode(e.target.value.toUpperCase())}
              placeholder="e.g., CSE"
            />
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="dept-desc">Description</Label>
            <Input
              id="dept-desc"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Optional summary"
            />
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="dept-status">Status</Label>
            <select
              id="dept-status"
              value={status}
              onChange={(e) => setStatus(e.target.value as EntityStatus)}
              className="flex h-9 w-full rounded-md border border-input bg-card px-3 text-sm"
            >
              <option value="ACTIVE">ACTIVE</option>
              <option value="INACTIVE">INACTIVE</option>
            </select>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setFormOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? "Saving…" : "Save Department"}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
