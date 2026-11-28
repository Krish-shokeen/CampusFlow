import {
  collection,
  doc,
  getDoc,
  getDocs,
  serverTimestamp,
  updateDoc,
  type Timestamp,
} from "firebase/firestore";
import { db, isFirebaseConfigured } from "@/firebase/config";
import { recordAuditLog } from "@/services/auditHelper";
import type { AdminProfileDoc, AdminRole } from "@/types/auth";
import { mapFirebaseError } from "@/utils/errors";

export interface AdminProfileRow extends AdminProfileDoc {
  updatedAtMillis: number;
}

export interface ProvisionAdminInput {
  email: string;
  fullName: string;
  role: AdminRole;
  universityId: string | null;
}

function toMillis(value: unknown): number {
  if (typeof value === "number") return value;
  if (value && typeof value === "object" && "toMillis" in value) {
    return (value as Timestamp).toMillis();
  }
  return 0;
}

export async function fetchAdminProfiles(): Promise<AdminProfileRow[]> {
  if (!isFirebaseConfigured || !db) {
    throw new Error("Firestore is not initialized.");
  }
  try {
    const snap = await getDocs(collection(db, "adminProfiles"));
    const rows: AdminProfileRow[] = snap.docs.map((docSnap) => {
      const d = docSnap.data();
      return {
        uid: String(d.uid || docSnap.id),
        email: String(d.email || ""),
        fullName: String(d.fullName || d.email || "Administrator"),
        role: d.role === "SUPER_ADMIN" ? "SUPER_ADMIN" : "UNIVERSITY_ADMIN",
        universityId: d.universityId ? String(d.universityId) : null,
        universityName: d.universityName ? String(d.universityName) : null,
        isActive: d.isActive !== false,
        updatedAtMillis: toMillis(dataUpdatedAt(d)),
      };
    });
    return rows.sort((a, b) => a.fullName.localeCompare(b.fullName));
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

function dataUpdatedAt(d: Record<string, unknown>): unknown {
  return d.updatedAt ?? d.createdAt ?? 0;
}

/**
 * Generates the exact local Admin SDK CLI command required on Firebase Spark Plan
 * to assign authoritative Custom Claims (since Firebase Auth Custom Claims cannot be set from the browser).
 */
export function buildClaimCliCommand(input: ProvisionAdminInput): string {
  const base = `node scripts/set-admin-claim.mjs --email "${input.email.trim()}" --role ${input.role}`;
  if (input.role === "UNIVERSITY_ADMIN" && input.universityId) {
    return `${base} --universityId "${input.universityId.trim()}"`;
  }
  return base;
}

export async function toggleAdminStatus(uid: string, isActive: boolean): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const profileRef = doc(db, "adminProfiles", uid);
    const snap = await getDoc(profileRef);
    if (!snap.exists()) {
      throw new Error("Administrator profile not found.");
    }

    await updateDoc(profileRef, {
      isActive,
      updatedAt: serverTimestamp(),
    });

    await recordAuditLog({
      action: isActive ? "ADMIN_REACTIVATED" : "ADMIN_SUSPENDED",
      targetType: "ADMIN",
      targetId: uid,
      universityId: snap.get("universityId") ? String(snap.get("universityId")) : null,
      summary: `${isActive ? "Reactivated" : "Suspended"} admin ${String(
        snap.get("email") || uid
      )}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}
