import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  Activity,
  AlertCircle,
  BookOpen,
  Building2,
  Clock,
  GraduationCap,
  Plus,
  RefreshCw,
  ShieldCheck,
  UserCheck,
  Users,
} from "lucide-react";
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { StatCard } from "@/components/common/StatCard";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuth } from "@/context/AuthContext";
import { fetchDashboardPayload } from "@/services/dashboardService";
import type { DashboardPayload } from "@/types/dashboard";
import { formatRelativeTime } from "@/utils/cn";

export function DashboardPage() {
  const { session } = useAuth();
  const navigate = useNavigate();

  const [data, setData] = useState<DashboardPayload | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadDashboard = useCallback(async () => {
    if (!session) return;
    setLoading(true);
    setError(null);
    try {
      const payload = await fetchDashboardPayload(session);
      setData(payload);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load dashboard metrics.");
    } finally {
      setLoading(false);
    }
  }, [session]);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  if (!session) return null;

  const isSuperAdmin = session.role === "SUPER_ADMIN";

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-2xl font-bold tracking-tight text-foreground">
            {isSuperAdmin ? "Platform Overview" : "University Overview"}
          </h2>
          <p className="text-sm text-muted-foreground">
            {isSuperAdmin
              ? "Live telemetry across all participating institutions, student verifications, and faculty."
              : `Scoped live analytics for ${session.universityName || session.universityId}.`}
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={loadDashboard} disabled={loading}>
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
            <span>Refresh</span>
          </Button>
          {isSuperAdmin ? (
            <>
              <Button size="sm" onClick={() => navigate("/universities")}>
                <Plus className="h-4 w-4" />
                <span>Add University</span>
              </Button>
              <Button variant="secondary" size="sm" onClick={() => navigate("/verifications")}>
                <UserCheck className="h-4 w-4" />
                <span>Review Verifications</span>
              </Button>
            </>
          ) : (
            <Button size="sm" onClick={() => navigate("/verifications")}>
              <UserCheck className="h-4 w-4" />
              <span>Review Student Verifications</span>
            </Button>
          )}
        </div>
      </div>

      {/* Error State */}
      {error && (
        <div className="flex items-start justify-between gap-4 rounded-xl border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive">
          <div className="flex items-start gap-2.5">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <div>
              <p className="font-semibold">Unable to load live Firestore data</p>
              <p className="mt-0.5 text-xs">{error}</p>
            </div>
          </div>
          <Button variant="outline" size="sm" onClick={loadDashboard}>
            Retry
          </Button>
        </div>
      )}

      {/* KPI Cards */}
      {loading ? (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {Array.from({ length: 6 }).map((_, idx) => (
            <Card key={idx}>
              <CardContent className="p-5">
                <Skeleton className="h-4 w-28" />
                <Skeleton className="mt-3 h-8 w-16" />
                <Skeleton className="mt-2 h-3 w-36" />
              </CardContent>
            </Card>
          ))}
        </div>
      ) : data ? (
        <>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {isSuperAdmin ? (
              <>
                <StatCard
                  title="Total Universities"
                  value={data.stats.totalUniversities}
                  subtitle={`${data.stats.activeUniversities} active institutions`}
                  icon={Building2}
                  accent="primary"
                />
                <StatCard
                  title="Active Universities"
                  value={data.stats.activeUniversities}
                  subtitle="Approved in directory"
                  icon={ShieldCheck}
                  accent="success"
                />
                <StatCard
                  title="Pending Onboarding"
                  value={data.stats.pendingUniversityRequests}
                  subtitle="Institution requests awaiting review"
                  icon={Clock}
                  accent="warning"
                />
                <StatCard
                  title="University Students"
                  value={data.stats.totalStudents}
                  subtitle={`${data.stats.verifiedStudents} verified`}
                  icon={GraduationCap}
                  accent="secondary"
                />
                <StatCard
                  title="Pending Verifications"
                  value={data.stats.pendingStudentVerifications}
                  subtitle="Student applications in queue"
                  icon={UserCheck}
                  accent="warning"
                />
                <StatCard
                  title="Total Faculty"
                  value={data.stats.totalFaculty}
                  subtitle={`${data.stats.totalDepartments} departments · ${data.stats.totalCourses} courses`}
                  icon={Users}
                  accent="primary"
                />
              </>
            ) : (
              <>
                <StatCard
                  title="University Students"
                  value={data.stats.totalStudents}
                  subtitle="Linked to your university"
                  icon={GraduationCap}
                  accent="primary"
                />
                <StatCard
                  title="Verified Students"
                  value={data.stats.verifiedStudents}
                  subtitle="Approved memberships"
                  icon={ShieldCheck}
                  accent="success"
                />
                <StatCard
                  title="Pending Verifications"
                  value={data.stats.pendingStudentVerifications}
                  subtitle="Awaiting university review"
                  icon={UserCheck}
                  accent="warning"
                />
                <StatCard
                  title="Faculty Members"
                  value={data.stats.totalFaculty}
                  subtitle="Active teaching staff"
                  icon={Users}
                  accent="secondary"
                />
                <StatCard
                  title="Departments"
                  value={data.stats.totalDepartments}
                  subtitle="Academic units configured"
                  icon={Building2}
                  accent="primary"
                />
                <StatCard
                  title="Courses"
                  value={data.stats.totalCourses}
                  subtitle="Active degree & subject tracks"
                  icon={BookOpen}
                  accent="secondary"
                />
              </>
            )}
          </div>

          {/* Quick Actions */}
          <Card>
            <CardHeader className="pb-3">
              <CardTitle>Quick Actions</CardTitle>
              <CardDescription>
                Jump directly to high-priority administrative workflows
              </CardDescription>
            </CardHeader>
            <CardContent className="flex flex-wrap gap-2.5">
              {isSuperAdmin ? (
                <>
                  <Button variant="outline" size="sm" onClick={() => navigate("/universities")}>
                    <Building2 className="h-4 w-4 text-primary" />
                    <span>Manage Universities</span>
                  </Button>
                  <Button variant="outline" size="sm" onClick={() => navigate("/verifications")}>
                    <UserCheck className="h-4 w-4 text-secondary" />
                    <span>Review Student Verifications</span>
                  </Button>
                  <Button variant="outline" size="sm" onClick={() => navigate("/admins")}>
                    <ShieldCheck className="h-4 w-4 text-primary" />
                    <span>Manage Administrators</span>
                  </Button>
                  <Button variant="outline" size="sm" onClick={() => navigate("/audit-logs")}>
                    <Activity className="h-4 w-4 text-muted-foreground" />
                    <span>View Audit Logs</span>
                  </Button>
                </>
              ) : (
                <>
                  <Button variant="outline" size="sm" onClick={() => navigate("/verifications")}>
                    <UserCheck className="h-4 w-4 text-primary" />
                    <span>Review Student Applications</span>
                  </Button>
                  <Button variant="outline" size="sm" onClick={() => navigate("/students")}>
                    <GraduationCap className="h-4 w-4 text-secondary" />
                    <span>Manage Students</span>
                  </Button>
                  <Button variant="outline" size="sm" onClick={() => navigate("/departments")}>
                    <Building2 className="h-4 w-4 text-primary" />
                    <span>Departments &amp; Courses</span>
                  </Button>
                  <Button variant="outline" size="sm" onClick={() => navigate("/semesters")}>
                    <Clock className="h-4 w-4 text-primary" />
                    <span>Manage Semesters</span>
                  </Button>
                  <Button variant="outline" size="sm" onClick={() => navigate("/resources")}>
                    <BookOpen className="h-4 w-4 text-secondary" />
                    <span>Publish Resources</span>
                  </Button>
                </>
              )}
            </CardContent>
          </Card>

          {/* ERP Integration Status */}
          <Card>
            <CardHeader className="pb-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <CardTitle>ERP Integration Status</CardTitle>
                  <CardDescription>
                    Connected university ERP synchronization telemetry and imported record counts
                  </CardDescription>
                </div>
                <Badge
                  variant={
                    data.erpIntegration.latestSyncStatus === "SUCCESS"
                      ? "success"
                      : data.erpIntegration.latestSyncStatus === "FAILED"
                        ? "destructive"
                        : "outline"
                  }
                >
                  {data.erpIntegration.latestSyncStatus}
                </Badge>
              </div>
            </CardHeader>
            <CardContent className="space-y-3">
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
                <div>
                  <p className="text-xs text-muted-foreground">Source System</p>
                  <p className="text-sm font-semibold text-foreground">
                    {data.erpIntegration.connectedSourceSystem || "Not connected"}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-muted-foreground">Last Sync Time</p>
                  <p className="text-sm font-semibold text-foreground">
                    {data.erpIntegration.lastSyncedAtMillis > 0
                      ? formatRelativeTime(data.erpIntegration.lastSyncedAtMillis)
                      : "Never synced"}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-muted-foreground">Imported ERP Records</p>
                  <p className="text-sm font-semibold text-foreground">
                    {data.erpIntegration.importedRecordsCount}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-muted-foreground">Ownership Conflicts</p>
                  <p className="text-sm font-semibold text-foreground">
                    {data.erpIntegration.conflictCount}
                  </p>
                </div>
              </div>
              {data.erpIntegration.recentSyncErrors.length > 0 && (
                <div className="rounded-lg border border-destructive/30 bg-destructive/10 p-3 text-xs text-destructive">
                  <p className="font-semibold">Recent Sync Errors</p>
                  {data.erpIntegration.recentSyncErrors.map((errMsg, idx) => (
                    <p key={idx} className="mt-0.5">
                      • {errMsg}
                    </p>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>

          {/* Charts Grid */}
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <Card>
              <CardHeader>
                <CardTitle>
                  {isSuperAdmin ? "Platform Activity & Growth (6 Months)" : "Student Onboarding Trend"}
                </CardTitle>
                <CardDescription>
                  Computed live from Firestore creation &amp; verification timestamps
                </CardDescription>
              </CardHeader>
              <CardContent className="h-72">
                <ResponsiveContainer width="100%" height="100%">
                  <AreaChart data={data.monthlyTrends}>
                    <defs>
                      <linearGradient id="indigoFill" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="5%" stopColor="#4F46E5" stopOpacity={0.3} />
                        <stop offset="95%" stopColor="#4F46E5" stopOpacity={0} />
                      </linearGradient>
                      <linearGradient id="tealFill" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="5%" stopColor="#0D9488" stopOpacity={0.3} />
                        <stop offset="95%" stopColor="#0D9488" stopOpacity={0} />
                      </linearGradient>
                    </defs>
                    <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" opacity={0.4} />
                    <XAxis dataKey="month" fontSize={12} tickLine={false} axisLine={false} />
                    <YAxis fontSize={12} tickLine={false} axisLine={false} allowDecimals={false} />
                    <Tooltip />
                    <Area
                      type="monotone"
                      dataKey="students"
                      name="Students"
                      stroke="#4F46E5"
                      strokeWidth={2}
                      fill="url(#indigoFill)"
                    />
                    <Area
                      type="monotone"
                      dataKey="verifications"
                      name="Verified"
                      stroke="#0D9488"
                      strokeWidth={2}
                      fill="url(#tealFill)"
                    />
                  </AreaChart>
                </ResponsiveContainer>
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <CardTitle>
                  {isSuperAdmin ? "Students by University" : "Students by Program"}
                </CardTitle>
                <CardDescription>
                  Verified vs. pending distribution across active records
                </CardDescription>
              </CardHeader>
              <CardContent className="h-72">
                {data.universityDistribution.length === 0 ? (
                  <div className="flex h-full flex-col items-center justify-center text-center">
                    <GraduationCap className="h-9 w-9 text-muted-foreground/50" />
                    <p className="mt-2 text-sm font-medium text-foreground">No student data yet</p>
                    <p className="mt-1 text-xs text-muted-foreground">
                      Distribution will appear once university students register in CampusFlow.
                    </p>
                  </div>
                ) : (
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={data.universityDistribution}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" opacity={0.4} />
                      <XAxis dataKey="name" fontSize={11} tickLine={false} axisLine={false} />
                      <YAxis fontSize={12} tickLine={false} axisLine={false} allowDecimals={false} />
                      <Tooltip />
                      <Bar dataKey="verified" name="Verified" fill="#0D9488" radius={[4, 4, 0, 0]} />
                      <Bar dataKey="pending" name="Pending" fill="#4F46E5" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                )}
              </CardContent>
            </Card>
          </div>

          {/* Recent Activity Feed */}
          <Card>
            <CardHeader>
              <CardTitle>Recent Activity</CardTitle>
              <CardDescription>
                Latest onboarding requests, verification submissions, and audit events
              </CardDescription>
            </CardHeader>
            <CardContent>
              {data.recentActivity.length === 0 ? (
                <div className="flex flex-col items-center justify-center py-8 text-center">
                  <Activity className="h-8 w-8 text-muted-foreground/50" />
                  <p className="mt-2 text-sm font-medium text-foreground">No recent activity</p>
                  <p className="mt-1 text-xs text-muted-foreground">
                    Live events will populate automatically as institutions and students interact
                    with CampusFlow.
                  </p>
                </div>
              ) : (
                <div className="divide-y divide-border">
                  {data.recentActivity.map((item) => (
                    <div
                      key={item.id}
                      className="flex flex-col gap-1 py-3 sm:flex-row sm:items-center sm:justify-between"
                    >
                      <div className="min-w-0">
                        <div className="flex items-center gap-2">
                          <Badge
                            variant={
                              item.category === "VERIFICATION"
                                ? "warning"
                                : item.category === "UNIVERSITY"
                                  ? "default"
                                  : "secondary"
                            }
                          >
                            {item.category}
                          </Badge>
                          <p className="truncate text-sm font-medium text-foreground">
                            {item.title}
                          </p>
                        </div>
                        {item.description && (
                          <p className="mt-0.5 truncate text-xs text-muted-foreground">
                            {item.description}
                          </p>
                        )}
                      </div>
                      <span className="shrink-0 text-xs text-muted-foreground">
                        {formatRelativeTime(item.timestampMillis)}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>
        </>
      ) : null}
    </div>
  );
}
