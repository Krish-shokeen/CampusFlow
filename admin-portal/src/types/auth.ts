export type AdminRole = "SUPER_ADMIN" | "UNIVERSITY_ADMIN";

export interface AdminSession {
  uid: string;
  email: string;
  displayName: string;
  role: AdminRole;
  universityId: string | null;
  universityName: string | null;
  lastSignInTime?: string;
}

export interface AdminProfileDoc {
  uid: string;
  email: string;
  fullName: string;
  role: AdminRole;
  universityId: string | null;
  universityName: string | null;
  isActive: boolean;
  createdAt?: unknown;
  updatedAt?: unknown;
}
