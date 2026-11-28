import {
  collection,
  doc,
  getDoc,
  getDocs,
  limit,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  type Timestamp,
} from "firebase/firestore";
import { db, isFirebaseConfigured } from "@/firebase/config";
import { getCurrentActorContext, recordAuditLog } from "@/services/auditHelper";
import type { AuditLogEntry, PlatformSettings } from "@/types/academics";
import type { AdminSession } from "@/types/auth";
import { mapFirebaseError } from "@/utils/errors";

function toMillis(value: unknown): number {
  if (typeof value === "number") return value;
  if (value && typeof value === "object" && "toMillis" in value) {
    return (value as Timestamp).toMillis();
  }
  return 0;
}

export async function fetchAuditLogs(session: AdminSession): Promise<AuditLogEntry[]> {
  if (!isFirebaseConfigured || !db) throw new Error("Firestore is not initialized.");
  try {
    const q =
      session.role === "SUPER_ADMIN"
        ? query(collection(db, "auditLogs"), orderBy("createdAt", "desc"), limit(150))
        : query(
            collection(db, "auditLogs"),
            where("universityId", "==", session.universityId),
            orderBy("createdAt", "desc"),
            limit(150)
          );

    const snap = await getDocs(q);
    return snap.docs.map((d) => {
      const data = d.data();
      return {
        id: d.id,
        actorUid: String(data.actorUid || ""),
        actorEmail: String(data.actorEmail || ""),
        actorRole: String(data.actorRole || ""),
        action: String(data.action || ""),
        targetType: String(data.targetType || ""),
        targetId: String(data.targetId || ""),
        universityId: data.universityId ? String(data.universityId) : null,
        summary: String(data.summary || ""),
        createdAtMillis: toMillis(data.createdAt),
      };
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function fetchPlatformSettings(): Promise<PlatformSettings> {
  if (!isFirebaseConfigured || !db) throw new Error("Firestore is not initialized.");
  try {
    const snap = await getDoc(doc(db, "platformSettings", "global"));
    if (!snap.exists()) {
      return {
        platformName: "CampusFlow",
        supportEmail: "support@campusflow.app",
        allowInstitutionOnboardingRequests: true,
        requireManualStudentVerification: true,
        maintenanceNotice: "",
      };
    }
    const d = snap.data();
    return {
      platformName: String(d.platformName || "CampusFlow"),
      supportEmail: String(d.supportEmail || "support@campusflow.app"),
      allowInstitutionOnboardingRequests: d.allowInstitutionOnboardingRequests !== false,
      requireManualStudentVerification: d.requireManualStudentVerification !== false,
      maintenanceNotice: String(d.maintenanceNotice || ""),
    };
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function savePlatformSettings(input: PlatformSettings): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const actor = await getCurrentActorContext();
    await setDoc(
      doc(db, "platformSettings", "global"),
      {
        platformName: input.platformName.trim() || "CampusFlow",
        supportEmail: input.supportEmail.trim() || "support@campusflow.app",
        allowInstitutionOnboardingRequests: input.allowInstitutionOnboardingRequests,
        requireManualStudentVerification: input.requireManualStudentVerification,
        maintenanceNotice: input.maintenanceNotice.trim(),
        updatedByUid: actor.actorUid,
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );

    await recordAuditLog({
      action: "PLATFORM_SETTINGS_UPDATED",
      targetType: "PLATFORM_SETTINGS",
      targetId: "global",
      summary: "Updated global CampusFlow platform settings",
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function saveUniversitySettings(input: {
  universityId: string;
  contactEmail: string;
  contactPhone: string;
  website: string;
  city: string;
  state: string;
  country: string;
  address: string;
  verificationEnabled: boolean;
}): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const uniRef = doc(db, "universities", input.universityId);
    const snap = await getDoc(uniRef);
    if (!snap.exists()) throw new Error("University not found.");

    await updateDoc(uniRef, {
      contactEmail: input.contactEmail.trim(),
      contactPhone: input.contactPhone.trim(),
      website: input.website.trim(),
      city: input.city.trim(),
      state: input.state.trim(),
      country: input.country.trim(),
      address: input.address.trim(),
      verificationEnabled: input.verificationEnabled,
      updatedAt: serverTimestamp(),
    });

    await recordAuditLog({
      action: "UNIVERSITY_SETTINGS_UPDATED",
      targetType: "UNIVERSITY",
      targetId: input.universityId,
      universityId: input.universityId,
      summary: `Updated institutional profile settings for ${String(
        snap.get("universityName") || input.universityId
      )}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}
