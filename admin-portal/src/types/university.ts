export type UniversityStatus = "PENDING" | "ACTIVE" | "REJECTED" | "SUSPENDED";

export interface University {
  universityId: string;
  universityName: string;
  institutionCode: string;
  officialEmailDomains: string[];
  logoUrl: string;
  website: string;
  country: string;
  state: string;
  city: string;
  address: string;
  contactEmail: string;
  contactPhone: string;
  status: UniversityStatus;
  statusReason?: string | null;
  verificationEnabled: boolean;
  createdAtMillis: number;
  updatedAtMillis: number;
}

export interface UpsertUniversityInput {
  universityId?: string;
  universityName: string;
  institutionCode: string;
  officialEmailDomains: string[];
  logoUrl: string;
  website: string;
  country: string;
  state: string;
  city: string;
  address: string;
  contactEmail: string;
  contactPhone: string;
  status: UniversityStatus;
  verificationEnabled: boolean;
}

export interface UniversityStatistics {
  totalStudents: number;
  verifiedStudents: number;
  pendingVerifications: number;
  rejectedStudents: number;
  facultyCount: number;
  departmentsCount: number;
  coursesCount: number;
}

export interface InstitutionRequest {
  requestId: string;
  universityName: string;
  contactEmail: string;
  officialDomain: string;
  requestedByUid: string | null;
  status: "PENDING_REVIEW" | "APPROVED" | "REJECTED" | string;
  rejectionReason?: string | null;
  approvedUniversityId?: string | null;
  createdAtMillis: number;
}
