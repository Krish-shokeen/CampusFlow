export interface DashboardStats {
  totalUniversities: number;
  activeUniversities: number;
  pendingUniversityRequests: number;
  totalStudents: number;
  verifiedStudents: number;
  pendingStudentVerifications: number;
  totalFaculty: number;
  totalDepartments: number;
  totalCourses: number;
}

export interface UniversityDistributionPoint {
  name: string;
  students: number;
  verified: number;
  pending: number;
}

export interface MonthlyActivityPoint {
  month: string;
  students: number;
  universities: number;
  verifications: number;
}

export interface VerificationBreakdownPoint {
  status: string;
  count: number;
}

export interface ActivityFeedItem {
  id: string;
  title: string;
  description: string;
  category: "UNIVERSITY" | "VERIFICATION" | "ADMIN" | "SYSTEM";
  timestampMillis: number;
}

export interface ErpIntegrationSummary {
  connectedSourceSystem: string | null;
  lastSyncedAtMillis: number;
  latestSyncStatus: string;
  importedRecordsCount: number;
  conflictCount: number;
  recentSyncErrors: string[];
}

export interface DashboardPayload {
  stats: DashboardStats;
  universityDistribution: UniversityDistributionPoint[];
  monthlyTrends: MonthlyActivityPoint[];
  verificationBreakdown: VerificationBreakdownPoint[];
  recentActivity: ActivityFeedItem[];
  erpIntegration: ErpIntegrationSummary;
}
