export type VerificationStatus =
  | "PENDING"
  | "VERIFIED"
  | "REJECTED"
  | "NEEDS_REVIEW"
  | "NOT_REQUIRED";

export type StudentRecordSource = "CAMPUSFLOW" | "EXTERNAL";

export interface UniversityStudent {
  uid: string;
  fullName: string;
  email: string;
  universityId: string;
  universityName: string;
  universityEmail: string | null;
  studentId: string;
  course: string | null;
  semester: string | null;
  enrollmentYear: string | null;
  verificationStatus: VerificationStatus;
  verificationMessage: string | null;
  universityAccessSuspended: boolean;
  source?: StudentRecordSource;
  sourceSystem?: string | null;
  reviewedByEmail: string | null;
  reviewedAtMillis: number;
  createdAtMillis: number;
}

export interface VerificationHistoryItem {
  id: string;
  action: string;
  summary: string;
  actorEmail: string;
  targetId: string;
  universityId: string | null;
  createdAtMillis: number;
}
