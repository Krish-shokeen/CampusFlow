import { addDoc, collection, serverTimestamp } from "firebase/firestore";
import { auth, db } from "@/firebase/config";

export interface AuditEventInput {
  action: string;
  targetType: string;
  targetId: string;
  universityId?: string | null;
  summary: string;
}

/**
 * Resolves the signed-in admin identity directly from Firebase Auth + token claims
 * so audit log actor metadata matches Firestore security rule enforcement.
 */
export async function getCurrentActorContext(): Promise<{
  actorUid: string;
  actorEmail: string;
  actorRole: string;
}> {
  const user = auth?.currentUser;
  if (!user) {
    throw new Error("Administrator session expired. Please sign in again.");
  }
  const token = await user.getIdTokenResult();
  const actorRole =
    token.claims.role === "SUPER_ADMIN" || token.claims.role === "UNIVERSITY_ADMIN"
      ? String(token.claims.role)
      : "UNKNOWN";

  return {
    actorUid: user.uid,
    actorEmail: user.email || "",
    actorRole,
  };
}

/**
 * Records an append-only audit log entry directly in Cloud Firestore (Spark-plan compatible).
 */
export async function recordAuditLog(input: AuditEventInput): Promise<void> {
  if (!db) return;
  const actor = await getCurrentActorContext();
  await addDoc(collection(db, "auditLogs"), {
    actorUid: actor.actorUid,
    actorEmail: actor.actorEmail,
    actorRole: actor.actorRole,
    action: input.action,
    targetType: input.targetType,
    targetId: input.targetId,
    universityId: input.universityId ?? null,
    summary: input.summary,
    createdAt: serverTimestamp(),
  });
}
