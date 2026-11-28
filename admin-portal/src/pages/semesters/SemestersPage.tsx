import React, { useCallback, useEffect, useMemo, useState } from "react";
import { AlertCircle, Calendar, CheckCircle2, Edit3, Plus, RefreshCw } from "lucide-react";
import { DataTable, type DataTableColumn } from "@/components/common/DataTable";
import { StatCard } from "@/components/common/StatCard";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input, Label } from "@/components/ui/input";
import { Modal } from "@/components/ui/modal";
import { useToast } from "@/components/ui/toast";
import { useAuth } from "@/context/AuthContext";
import { fetchSemesters, saveSemester } from "@/services/academicsService";
import { fetchUniversities } from "@/services/universityService";
import type { Semester } from "@/types/academics";
import type { University } from "@/types/university";

export function SemestersPage() {
  const { session } = useAuth();
  const { toast } = useToast();

  const [universities, setUniversities] = useState<University[]>([]);
  const [selectedUniId, setSelectedUniId] = useState<string>(session?.universityId || "");
  const [semesters, setSemesters] = useState<Semester[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");

  const [formOpen, setFormOpen] = useState(false);
  const [editingId, setEditingId] = useState<string | undefined>(undefined);
  const [name, setName] = useState("");
  const [academicYear, setAcademicYear] = useState("2026-27");
  const [termNumber, setTermNumber] = useState("1");
  const [startDate, setStartDate] = useState("");
  const [endDate, setEndDate] = useState("");
  const [isCurrent, setIsCurrent] = useState(true);
  const [isActive, setIsActive] = useState(true);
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

  const loadSemesters = useCallback(async () => {
    if (!selectedUniId) {
      setSemesters([]);
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const rows = await fetchSemesters(selectedUniId);
      setSemesters(rows);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load semesters.");
    } finally {
      setLoading(false);
    }
  }, [selectedUniId]);

  useEffect(() => {
    loadSemesters();
  }, [loadSemesters]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return semesters.filter(
      (s) =>
        !q ||
        s.name.toLowerCase().includes(q) ||
        s.academicYear.toLowerCase().includes(q)
    );
  }, [semesters, search]);

  const openCreate = () => {
    setEditingId(undefined);
    setName("");
    setAcademicYear("2026-27");
    setTermNumber("1");
    setStartDate("2026-08-01");
    setEndDate("2026-12-15");
    setIsCurrent(false);
    setIsActive(true);
    setFormOpen(true);
  };

  const openEdit = (sem: Semester) => {
    setEditingId(sem.semesterId);
    setName(sem.name);
    setAcademicYear(sem.academicYear);
    setTermNumber(String(sem.termNumber || 1));
    setStartDate(sem.startDate);
    setEndDate(sem.endDate);
    setIsCurrent(sem.isCurrent);
    setIsActive(sem.isActive);
    setFormOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedUniId) return;
    setSaving(true);
    try {
      await saveSemester({
        universityId: selectedUniId,
        semesterId: editingId,
        name: name.trim(),
        academicYear: academicYear.trim(),
        termNumber: Number(termNumber) || 1,
        startDate: startDate.trim(),
        endDate: endDate.trim(),
        isCurrent,
        isActive,
      });
      toast({
        title: editingId ? "Semester updated" : "Semester created",
        description: name.trim(),
        variant: "success",
      });
      setFormOpen(false);
      await loadSemesters();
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

  const columns: DataTableColumn<Semester>[] = [
    {
      key: "name",
      header: "Semester",
      render: (s) => (
        <div>
          <p className="font-semibold text-foreground">{s.name}</p>
          <p className="font-mono text-xs text-muted-foreground">
            Term {s.termNumber} · {s.academicYear}
          </p>
        </div>
      ),
    },
    {
      key: "dates",
      header: "Schedule Window",
      render: (s) => (
        <span className="text-xs text-muted-foreground">
          {s.startDate && s.endDate ? `${s.startDate} to ${s.endDate}` : "Dates not specified"}
        </span>
      ),
    },
    {
      key: "source",
      header: "Source",
      render: (s) => (
        <Badge variant={s.source === "EXTERNAL" ? "secondary" : "outline"}>
          {s.source === "EXTERNAL" ? s.sourceSystem || "EXTERNAL" : "CAMPUSFLOW"}
        </Badge>
      ),
    },
    {
      key: "status",
      header: "Status",
      render: (s) => (
        <div className="flex flex-wrap gap-1.5">
          {s.isCurrent && <Badge variant="success">CURRENT</Badge>}
          <Badge variant={s.isActive ? "default" : "outline"}>
            {s.isActive ? "ACTIVE" : "INACTIVE"}
          </Badge>
        </div>
      ),
    },
    {
      key: "actions",
      header: "Actions",
      className: "text-right",
      render: (s) => (
        <Button variant="outline" size="sm" onClick={() => openEdit(s)}>
          <Edit3 className="h-3.5 w-3.5" />
          <span>Edit</span>
        </Button>
      ),
    },
  ];

  const currentCount = semesters.filter((s) => s.isCurrent).length;
  const externalCount = semesters.filter((s) => s.source === "EXTERNAL").length;

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-foreground">Semesters</h2>
          <p className="text-sm text-muted-foreground">
            Manage native and ERP-imported academic terms, dates, and current semester flags.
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
          <Button variant="outline" size="sm" onClick={loadSemesters} disabled={loading}>
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
            <span>Refresh</span>
          </Button>
          <Button size="sm" onClick={openCreate} disabled={!selectedUniId}>
            <Plus className="h-4 w-4" />
            <span>Add Semester</span>
          </Button>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <StatCard
          title="Total Semesters"
          value={semesters.length}
          icon={Calendar}
          accent="primary"
        />
        <StatCard
          title="Current Term"
          value={currentCount}
          subtitle="Marked active in dashboards"
          icon={CheckCircle2}
          accent="success"
        />
        <StatCard
          title="ERP Imported"
          value={externalCount}
          subtitle="Synced from external ERP"
          icon={Calendar}
          accent="secondary"
        />
      </div>

      {error && (
        <div className="flex items-start gap-2.5 rounded-xl border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <DataTable
        columns={columns}
        data={filtered}
        keyExtractor={(s) => s.semesterId}
        loading={loading}
        searchValue={search}
        onSearchChange={setSearch}
        searchPlaceholder="Search semester name or academic year..."
        emptyTitle="No semesters configured"
        emptyDescription="Create an academic term or run an ERP sync from the institution panel."
      />

      <Modal
        open={formOpen}
        onClose={() => setFormOpen(false)}
        title={editingId ? "Edit Semester" : "Create Semester"}
        description="Configure academic term window and active flags."
      >
        <form onSubmit={handleSave} className="space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <Label>Semester Name *</Label>
              <Input
                value={name}
                onChange={(e) => setName(e.target.value)}
                required
                placeholder="Semester 5 (Fall 2026)"
              />
            </div>
            <div>
              <Label>Academic Year *</Label>
              <Input
                value={academicYear}
                onChange={(e) => setAcademicYear(e.target.value)}
                required
                placeholder="2026-27"
              />
            </div>
            <div>
              <Label>Term Number *</Label>
              <Input
                type="number"
                min={1}
                max={16}
                value={termNumber}
                onChange={(e) => setTermNumber(e.target.value)}
                required
              />
            </div>
            <div className="flex items-end gap-4 pb-2">
              <label className="flex items-center gap-2 text-sm text-foreground">
                <input
                  type="checkbox"
                  checked={isCurrent}
                  onChange={(e) => setIsCurrent(e.target.checked)}
                />
                <span>Current semester</span>
              </label>
              <label className="flex items-center gap-2 text-sm text-foreground">
                <input
                  type="checkbox"
                  checked={isActive}
                  onChange={(e) => setIsActive(e.target.checked)}
                />
                <span>Active</span>
              </label>
            </div>
            <div>
              <Label>Start Date</Label>
              <Input
                type="date"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
              />
            </div>
            <div>
              <Label>End Date</Label>
              <Input
                type="date"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
              />
            </div>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setFormOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? "Saving..." : editingId ? "Save Changes" : "Create Semester"}
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
