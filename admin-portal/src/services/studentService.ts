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
import type { AdminSession } from "@/types/auth";
import type {
  UniversityStudent,
  VerificationHistoryItem,
  VerificationStatus,
} from "@/types/student";
import { mapFirebaseError } from "@/utils/errors";

function toMillis(value: unknown): number {
  if (typeof value === "number") return value;
  if (value && typeof value === "object" && "toMillis" in value) {
    return (value as Timestamp).toMillis();
  }
  return 0;
}

export async function fetchUniversityStudents(
  session: AdminSession
): Promise<UniversityStudent[]> {
  if (!isFirebaseConfigured || !db) {
    throw new Error("Firestore is not initialized.");
  }

  try {
    const q =
      session.role === "SUPER_ADMIN"
        ? query(collection(db, "users"), where("accountType", "==", "UNIVERSITY"))
        : query(
            collection(db, "users"),
            where("accountType", "==", "UNIVERSITY"),
            where("universityId", "==", session.universityId)
          );

    const snap = await getDocs(q);
    const list: UniversityStudent[] = snap.docs.map((docSnap) => {
      const d = docSnap.data();
      return {
        uid: String(d.uid || docSnap.id),
        fullName: String(d.fullName || d.name || "Student"),
        email: String(d.email || ""),
        universityId: String(d.universityId || ""),
        universityName: String(d.universityName || d.universityId || ""),
        universityEmail: d.universityEmail ? String(d.universityEmail) : null,
        studentId: String(d.studentId || ""),
        course: d.course ? String(d.course) : null,
        semester: d.semester ? String(d.semester) : null,
        enrollmentYear: d.enrollmentYear ? String(d.enrollmentYear) : null,
        verificationStatus: (d.verificationStatus as VerificationStatus) || "PENDING",
        verificationMessage: d.verificationMessage ? String(d.verificationMessage) : null,
        universityAccessSuspended: Boolean(d.universityAccessSuspended),
        source: d.source === "EXTERNAL" ? "EXTERNAL" : "CAMPUSFLOW",
        sourceSystem: d.sourceSystem ? String(d.sourceSystem) : null,
        reviewedByEmail: d.reviewedByEmail ? String(d.reviewedByEmail) : null,
        reviewedAtMillis: toMillis(d.reviewedAt),
        createdAtMillis: toMillis(d.createdAt),
      };
    });

    return list.sort((a, b) => b.createdAtMillis - a.createdAtMillis);
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function fetchVerificationHistory(
  session: AdminSession
): Promise<VerificationHistoryItem[]> {
  if (!isFirebaseConfigured || !db) {
    throw new Error("Firestore is not initialized.");
  }
  try {
    const q =
      session.role === "SUPER_ADMIN"
        ? query(
            collection(db, "auditLogs"),
            where("targetType", "==", "STUDENT"),
            orderBy("createdAt", "desc"),
            limit(50)
          )
        : query(
            collection(db, "auditLogs"),
            where("universityId", "==", session.universityId),
            where("targetType", "==", "STUDENT"),
            orderBy("createdAt", "desc"),
            limit(50)
          );

    const snap = await getDocs(q).catch(() => null);
    if (!snap) return [];

    return snap.docs.map((docSnap) => {
      const d = docSnap.data();
      return {
        id: docSnap.id,
        action: String(d.action || ""),
        summary: String(d.summary || ""),
        actorEmail: String(d.actorEmail || ""),
        targetId: String(d.targetId || ""),
        universityId: d.universityId ? String(d.universityId) : null,
        createdAtMillis: toMillis(d.createdAt),
      };
    });
  } catch {
    return [];
  }
}

export async function reviewStudentVerification(payload: {
  studentUid: string;
  decision: "APPROVE" | "REJECT" | "NEEDS_REVIEW";
  reason?: string;
}): Promise<{ studentUid: string; verificationStatus: VerificationStatus }> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const actor = await getCurrentActorContext();
    const userRef = doc(db, "users", payload.studentUid);
    const userSnap = await getDoc(userRef);
    if (!userSnap.exists()) {
      throw new Error("Student account not found.");
    }

    const universityId = String(userSnap.get("universityId") || "").trim();
    if (!universityId || userSnap.get("accountType") !== "UNIVERSITY") {
      throw new Error("Target account is not a university student.");
    }

    const nextStatus: VerificationStatus =
      payload.decision === "APPROVE"
        ? "VERIFIED"
        : payload.decision === "REJECT"
        ? "REJECTED"
        : "NEEDS_REVIEW";

    await updateDoc(userRef, {
      verificationStatus: nextStatus,
      verificationMessage: payload.reason?.trim() || null,
      reviewedByUid: actor.actorUid,
      reviewedByEmail: actor.actorEmail,
      reviewedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });

    await setDoc(
      doc(db, "universities", universityId, "studentMemberships", payload.studentUid),
      {
        uid: payload.studentUid,
        universityId,
        studentId: String(userSnap.get("studentId") || ""),
        course: userSnap.get("course") || null,
        semester: userSnap.get("semester") || null,
        verificationStatus: nextStatus,
        verifiedByUid: nextStatus === "VERIFIED" ? actor.actorUid : null,
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );

    const fullName = String(userSnap.get("fullName") || payload.studentUid);
    await recordAuditLog({
      action:
        nextStatus === "VERIFIED"
          ? "STUDENT_APPROVED"
          : nextStatus === "REJECTED"
          ? "STUDENT_REJECTED"
          : "STUDENT_NEEDS_REVIEW",
      targetType: "STUDENT",
      targetId: payload.studentUid,
      universityId,
      summary: `Set verification status of ${fullName} to ${nextStatus}`,
    });

    return { studentUid: payload.studentUid, verificationStatus: nextStatus };
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function updateStudentAcademicInfo(payload: {
  studentUid: string;
  course: string | null;
  semester: string | null;
}): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const userRef = doc(db, "users", payload.studentUid);
    const userSnap = await getDoc(userRef);
    if (!userSnap.exists()) throw new Error("Student account not found.");

    const universityId = String(userSnap.get("universityId") || "").trim();
    await updateDoc(userRef, {
      course: payload.course,
      semester: payload.semester,
      updatedAt: serverTimestamp(),
    });

    if (universityId) {
      await setDoc(
        doc(db, "universities", universityId, "studentMemberships", payload.studentUid),
        {
          course: payload.course,
          semester: payload.semester,
          updatedAt: serverTimestamp(),
        },
        { merge: true }
      );
    }

    await recordAuditLog({
      action: "STUDENT_ACADEMIC_UPDATED",
      targetType: "STUDENT",
      targetId: payload.studentUid,
      universityId: universityId || null,
      summary: `Updated academic details for ${String(userSnap.get("fullName") || payload.studentUid)}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function setStudentUniversityAccess(payload: {
  studentUid: string;
  suspended: boolean;
  reason?: string;
}): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const actor = await getCurrentActorContext();
    const userRef = doc(db, "users", payload.studentUid);
    const userSnap = await getDoc(userRef);
    if (!userSnap.exists()) throw new Error("Student account not found.");

    const universityId = String(userSnap.get("universityId") || "").trim();
    await updateDoc(userRef, {
      universityAccessSuspended: payload.suspended,
      verificationMessage: payload.suspended ? payload.reason?.trim() || "Access suspended." : null,
      reviewedByUid: actor.actorUid,
      reviewedByEmail: actor.actorEmail,
      reviewedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });

    await recordAuditLog({
      action: payload.suspended ? "STUDENT_ACCESS_SUSPENDED" : "STUDENT_ACCESS_RESTORED",
      targetType: "STUDENT",
      targetId: payload.studentUid,
      universityId: universityId || null,
      summary: `${payload.suspended ? "Suspended" : "Restored"} university access for ${String(
        userSnap.get("fullName") || payload.studentUid
      )}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}
