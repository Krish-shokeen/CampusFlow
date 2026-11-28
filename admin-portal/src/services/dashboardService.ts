import {
  collection,
  getDocs,
  limit,
  orderBy,
  query,
  where,
  type Timestamp,
} from "firebase/firestore";
import { db, isFirebaseConfigured } from "@/firebase/config";
import type { AdminSession } from "@/types/auth";
import type {
  ActivityFeedItem,
  DashboardPayload,
  ErpIntegrationSummary,
  MonthlyActivityPoint,
  UniversityDistributionPoint,
  VerificationBreakdownPoint,
} from "@/types/dashboard";
import { mapFirebaseError } from "@/utils/errors";

function toMillis(value: unknown): number {
  if (typeof value === "number") return value;
  if (value && typeof value === "object" && "toMillis" in value) {
    return (value as Timestamp).toMillis();
  }
  return 0;
}

function getLastSixMonths(): { key: string; label: string }[] {
  const result: { key: string; label: string }[] = [];
  const now = new Date();
  for (let i = 5; i >= 0; i -= 1) {
    const d = new Date(now.getFullYear(), now.getMonth() - i, 1);
    const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
    const label = d.toLocaleDateString("en-US", { month: "short" });
    result.push({ key, label });
  }
  return result;
}

export async function fetchDashboardPayload(session: AdminSession): Promise<DashboardPayload> {
  if (!isFirebaseConfigured || !db) {
    throw new Error("Firestore is not initialized.");
  }

  try {
    if (session.role === "SUPER_ADMIN") {
      return await fetchSuperAdminDashboard();
    }
    if (!session.universityId) {
      throw new Error("University Admin session is missing an assigned universityId.");
    }
    return await fetchUniversityAdminDashboard(session.universityId);
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

async function fetchSuperAdminDashboard(): Promise<DashboardPayload> {
  if (!db) throw new Error("Firestore is unavailable.");

  const [universitiesSnap, requestsSnap, uniStudentsSnap, auditSnap] = await Promise.all([
    getDocs(collection(db, "universities")),
    getDocs(collection(db, "institutionRequests")),
    getDocs(query(collection(db, "users"), where("accountType", "==", "UNIVERSITY"))),
    getDocs(query(collection(db, "auditLogs"), orderBy("createdAt", "desc"), limit(8))).catch(
      () => null
    ),
  ]);

  let activeUniversities = 0;
  const universityNames = new Map<string, string>();
  const months = getLastSixMonths();
  const monthlyMap = new Map<string, MonthlyActivityPoint>(
    months.map((m) => [
      m.key,
      { month: m.label, students: 0, universities: 0, verifications: 0 },
    ])
  );

  let totalFaculty = 0;
  let totalDepartments = 0;
  let totalCourses = 0;
  let erpSourceSystem: string | null = null;
  let erpLastSyncedAt = 0;
  let importedRecordsCount = 0;
  let totalConflicts = 0;
  let latestSyncStatus = "NOT_SYNCED";
  const recentSyncErrors: string[] = [];

  for (const uniDoc of universitiesSnap.docs) {
    const data = uniDoc.data();
    const name = String(data.name || data.universityName || uniDoc.id);
    universityNames.set(uniDoc.id, name);

    if (data.erpSourceSystem && !erpSourceSystem) {
      erpSourceSystem = String(data.erpSourceSystem);
    }
    const uniSyncMs = toMillis(data.erpLastSyncedAt);
    if (uniSyncMs > erpLastSyncedAt) {
      erpLastSyncedAt = uniSyncMs;
    }

    const status = String(data.status || (data.isActive ? "ACTIVE" : "SUSPENDED"));
    if (status === "ACTIVE" || data.isActive === true) {
      activeUniversities += 1;
    }

    const createdMs = toMillis(data.createdAt);
    if (createdMs) {
      const d = new Date(createdMs);
      const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
      const bucket = monthlyMap.get(key);
      if (bucket) bucket.universities += 1;
    }

    // Aggregate scoped subcollection counts when available
    const [facSnap, deptSnap, courseSnap, importedStuSnap, syncLogsSnap, conflictsSnap] =
      await Promise.all([
        getDocs(collection(db, "universities", uniDoc.id, "faculty")).catch(() => null),
        getDocs(collection(db, "universities", uniDoc.id, "departments")).catch(() => null),
        getDocs(collection(db, "universities", uniDoc.id, "courses")).catch(() => null),
        getDocs(collection(db, "universities", uniDoc.id, "importedStudents")).catch(() => null),
        getDocs(
          query(
            collection(db, "universities", uniDoc.id, "erpSyncLogs"),
            orderBy("startedAtMillis", "desc"),
            limit(5)
          )
        ).catch(() => null),
        getDocs(collection(db, "universities", uniDoc.id, "erpSyncConflicts")).catch(() => null),
      ]);
    totalFaculty += facSnap?.size ?? 0;
    totalDepartments += deptSnap?.size ?? 0;
    totalCourses += courseSnap?.size ?? 0;

    importedRecordsCount +=
      (deptSnap?.docs.filter((d) => d.get("source") === "EXTERNAL").length ?? 0) +
      (facSnap?.docs.filter((d) => d.get("source") === "EXTERNAL").length ?? 0) +
      (courseSnap?.docs.filter((d) => d.get("source") === "EXTERNAL").length ?? 0) +
      (importedStuSnap?.size ?? 0);
    totalConflicts += conflictsSnap?.size ?? 0;

    if (syncLogsSnap && syncLogsSnap.docs.length > 0) {
      const latestLog = syncLogsSnap.docs[0].data();
      if (!erpSourceSystem && latestLog.sourceSystem) {
        erpSourceSystem = String(latestLog.sourceSystem);
      }
      const logCompleted = Number(latestLog.completedAtMillis || latestLog.startedAtMillis || 0);
      if (logCompleted > erpLastSyncedAt) {
        erpLastSyncedAt = logCompleted;
      }
      if (latestSyncStatus === "NOT_SYNCED") {
        latestSyncStatus = String(latestLog.status || "SUCCESS");
      }
      for (const lDoc of syncLogsSnap.docs) {
        const err = lDoc.get("errorDetails");
        if (err && recentSyncErrors.length < 3) {
          recentSyncErrors.push(`${name}: ${String(err)}`);
        }
      }
    }
  }

  let pendingRequests = 0;
  const recentActivity: ActivityFeedItem[] = [];

  for (const reqDoc of requestsSnap.docs) {
    const data = reqDoc.data();
    if (data.status === "PENDING_REVIEW" || data.status === "PENDING") {
      pendingRequests += 1;
    }
    const ts = toMillis(data.createdAt);
    recentActivity.push({
      id: `req-${reqDoc.id}`,
      title: `Onboarding request: ${String(data.universityName || "Institution")}`,
      description: `Status: ${String(data.status || "PENDING_REVIEW")}`,
      category: "UNIVERSITY",
      timestampMillis: ts,
    });
  }

  let verifiedStudents = 0;
  let pendingVerifications = 0;
  const distMap = new Map<string, UniversityDistributionPoint>();
  const statusCounts = new Map<string, number>();

  for (const studentDoc of uniStudentsSnap.docs) {
    const data = studentDoc.data();
    const uniId = String(data.universityId || "unassigned");
    const uniLabel =
      String(data.universityName || universityNames.get(uniId) || uniId);
    const vStatus = String(data.verificationStatus || "PENDING");

    statusCounts.set(vStatus, (statusCounts.get(vStatus) ?? 0) + 1);
    if (vStatus === "VERIFIED") verifiedStudents += 1;
    if (vStatus === "PENDING" || vStatus === "NEEDS_REVIEW") pendingVerifications += 1;

    const existing = distMap.get(uniId) ?? {
      name: uniLabel.length > 18 ? `${uniLabel.slice(0, 16)}…` : uniLabel,
      students: 0,
      verified: 0,
      pending: 0,
    };
    existing.students += 1;
    if (vStatus === "VERIFIED") existing.verified += 1;
    if (vStatus === "PENDING" || vStatus === "NEEDS_REVIEW") existing.pending += 1;
    distMap.set(uniId, existing);

    const createdMs = toMillis(data.createdAt);
    if (createdMs) {
      const d = new Date(createdMs);
      const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
      const bucket = monthlyMap.get(key);
      if (bucket) {
        bucket.students += 1;
        if (vStatus === "VERIFIED") bucket.verifications += 1;
      }
    }

    if (vStatus === "PENDING") {
      recentActivity.push({
        id: `stu-${studentDoc.id}`,
        title: `Verification submitted by ${String(data.fullName || "Student")}`,
        description: `${uniLabel} · ID pending review`,
        category: "VERIFICATION",
        timestampMillis: createdMs,
      });
    }
  }

  if (auditSnap) {
    for (const logDoc of auditSnap.docs) {
      const data = logDoc.data();
      recentActivity.push({
        id: `audit-${logDoc.id}`,
        title: String(data.action || "Platform Activity"),
        description: String(data.summary || data.actorEmail || ""),
        category: "ADMIN",
        timestampMillis: toMillis(data.createdAt),
      });
    }
  }

  recentActivity.sort((a, b) => b.timestampMillis - a.timestampMillis);

  const verificationBreakdown: VerificationBreakdownPoint[] = Array.from(statusCounts.entries()).map(
    ([status, count]) => ({ status, count })
  );

  return {
    stats: {
      totalUniversities: universitiesSnap.size,
      activeUniversities,
      pendingUniversityRequests: pendingRequests,
      totalStudents: uniStudentsSnap.size,
      verifiedStudents,
      pendingStudentVerifications: pendingVerifications,
      totalFaculty,
      totalDepartments,
      totalCourses,
    },
    universityDistribution: Array.from(distMap.values()).slice(0, 8),
    monthlyTrends: Array.from(monthlyMap.values()),
    verificationBreakdown,
    recentActivity: recentActivity.slice(0, 8),
    erpIntegration: {
      connectedSourceSystem: erpSourceSystem,
      lastSyncedAtMillis: erpLastSyncedAt,
      latestSyncStatus,
      importedRecordsCount,
      conflictCount: totalConflicts,
      recentSyncErrors,
    },
  };
}

async function fetchUniversityAdminDashboard(universityId: string): Promise<DashboardPayload> {
  if (!db) throw new Error("Firestore is unavailable.");

  const [
    studentsSnap,
    facultySnap,
    deptSnap,
    courseSnap,
    importedStudentsSnap,
    syncLogsSnap,
    conflictsSnap,
    auditSnap,
  ] = await Promise.all([
    getDocs(
      query(
        collection(db, "users"),
        where("accountType", "==", "UNIVERSITY"),
        where("universityId", "==", universityId)
      )
    ),
    getDocs(collection(db, "universities", universityId, "faculty")).catch(() => null),
    getDocs(collection(db, "universities", universityId, "departments")).catch(() => null),
    getDocs(collection(db, "universities", universityId, "courses")).catch(() => null),
    getDocs(collection(db, "universities", universityId, "importedStudents")).catch(() => null),
    getDocs(
      query(
        collection(db, "universities", universityId, "erpSyncLogs"),
        orderBy("startedAtMillis", "desc"),
        limit(5)
      )
    ).catch(() => null),
    getDocs(collection(db, "universities", universityId, "erpSyncConflicts")).catch(() => null),
    getDocs(
      query(
        collection(db, "auditLogs"),
        where("universityId", "==", universityId),
        orderBy("createdAt", "desc"),
        limit(8)
      )
    ).catch(() => null),
  ]);

  const months = getLastSixMonths();
  const monthlyMap = new Map<string, MonthlyActivityPoint>(
    months.map((m) => [
      m.key,
      { month: m.label, students: 0, universities: 0, verifications: 0 },
    ])
  );

  let verifiedStudents = 0;
  let pendingVerifications = 0;
  const statusCounts = new Map<string, number>();
  const courseDist = new Map<string, UniversityDistributionPoint>();
  const recentActivity: ActivityFeedItem[] = [];

  for (const docSnap of studentsSnap.docs) {
    const data = docSnap.data();
    const vStatus = String(data.verificationStatus || "PENDING");
    statusCounts.set(vStatus, (statusCounts.get(vStatus) ?? 0) + 1);
    if (vStatus === "VERIFIED") verifiedStudents += 1;
    if (vStatus === "PENDING" || vStatus === "NEEDS_REVIEW") pendingVerifications += 1;

    const courseName = String(data.course || "Unassigned Course");
    const bucket = courseDist.get(courseName) ?? {
      name: courseName.length > 18 ? `${courseName.slice(0, 16)}…` : courseName,
      students: 0,
      verified: 0,
      pending: 0,
    };
    bucket.students += 1;
    if (vStatus === "VERIFIED") bucket.verified += 1;
    if (vStatus === "PENDING" || vStatus === "NEEDS_REVIEW") bucket.pending += 1;
    courseDist.set(courseName, bucket);

    const createdMs = toMillis(data.createdAt);
    if (createdMs) {
      const d = new Date(createdMs);
      const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
      const mBucket = monthlyMap.get(key);
      if (mBucket) {
        mBucket.students += 1;
        if (vStatus === "VERIFIED") mBucket.verifications += 1;
      }
    }

    if (vStatus === "PENDING") {
      recentActivity.push({
        id: `stu-${docSnap.id}`,
        title: `Pending verification: ${String(data.fullName || "Student")}`,
        description: data.course ? `Program: ${String(data.course)}` : "Awaiting institution review",
        category: "VERIFICATION",
        timestampMillis: createdMs,
      });
    }
  }

  if (auditSnap) {
    for (const logDoc of auditSnap.docs) {
      const data = logDoc.data();
      recentActivity.push({
        id: `audit-${logDoc.id}`,
        title: String(data.action || "University Activity"),
        description: String(data.summary || data.actorEmail || ""),
        category: "ADMIN",
        timestampMillis: toMillis(data.createdAt),
      });
    }
  }

  recentActivity.sort((a, b) => b.timestampMillis - a.timestampMillis);

  return {
    stats: {
      totalUniversities: 1,
      activeUniversities: 1,
      pendingUniversityRequests: 0,
      totalStudents: studentsSnap.size,
      verifiedStudents,
      pendingStudentVerifications: pendingVerifications,
      totalFaculty: facultySnap?.size ?? 0,
      totalDepartments: deptSnap?.size ?? 0,
      totalCourses: courseSnap?.size ?? 0,
    },
    universityDistribution: Array.from(courseDist.values()).slice(0, 8),
    monthlyTrends: Array.from(monthlyMap.values()),
    verificationBreakdown: Array.from(statusCounts.entries()).map(([status, count]) => ({
      status,
      count,
    })),
    recentActivity: recentActivity.slice(0, 8),
    erpIntegration: buildUniversityErpSummary(
      facultySnap,
      deptSnap,
      courseSnap,
      importedStudentsSnap,
      syncLogsSnap,
      conflictsSnap
    ),
  };
}

function buildUniversityErpSummary(
  facultySnap: Awaited<ReturnType<typeof getDocs>> | null,
  deptSnap: Awaited<ReturnType<typeof getDocs>> | null,
  courseSnap: Awaited<ReturnType<typeof getDocs>> | null,
  importedStudentsSnap: Awaited<ReturnType<typeof getDocs>> | null,
  syncLogsSnap: Awaited<ReturnType<typeof getDocs>> | null,
  conflictsSnap: Awaited<ReturnType<typeof getDocs>> | null
): ErpIntegrationSummary {
  const importedRecordsCount =
    (deptSnap?.docs.filter((d) => d.get("source") === "EXTERNAL").length ?? 0) +
    (facultySnap?.docs.filter((d) => d.get("source") === "EXTERNAL").length ?? 0) +
    (courseSnap?.docs.filter((d) => d.get("source") === "EXTERNAL").length ?? 0) +
    (importedStudentsSnap?.size ?? 0);

  let connectedSourceSystem: string | null = null;
  let lastSyncedAtMillis = 0;
  let latestSyncStatus = "NOT_SYNCED";
  const recentSyncErrors: string[] = [];

  if (syncLogsSnap && syncLogsSnap.docs.length > 0) {
    const first = syncLogsSnap.docs[0].data() as Record<string, unknown>;
    connectedSourceSystem = first.sourceSystem ? String(first.sourceSystem) : null;
    lastSyncedAtMillis = Number(first.completedAtMillis || first.startedAtMillis || 0);
    latestSyncStatus = String(first.status || "SUCCESS");
    for (const d of syncLogsSnap.docs) {
      const err = d.get("errorDetails");
      if (err && recentSyncErrors.length < 3) {
        recentSyncErrors.push(String(err));
      }
    }
  }

  return {
    connectedSourceSystem,
    lastSyncedAtMillis,
    latestSyncStatus,
    importedRecordsCount,
    conflictCount: conflictsSnap?.size ?? 0,
    recentSyncErrors,
  };
}
