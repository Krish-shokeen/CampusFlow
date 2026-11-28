import * as admin from "firebase-admin";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { logger } from "firebase-functions/v2";

admin.initializeApp();

const db = admin.firestore();
const messaging = admin.messaging();

interface NotificationPayload {
  title: string;
  body: string;
  type:
    | "ASSIGNMENT_REMINDER"
    | "TASK_REMINDER"
    | "STUDY_REMINDER"
    | "VERIFICATION_UPDATE";
  referenceId: string;
}

/**
 * Helper to send an FCM notification to all registered devices for a user,
 * automatically cleaning up invalid/expired registration tokens.
 */
async function sendNotificationToUser(
  uid: string,
  payload: NotificationPayload
): Promise<number> {
  const tokensSnapshot = await db
    .collection("users")
    .doc(uid)
    .collection("fcmTokens")
    .get();

  if (tokensSnapshot.empty) {
    return 0;
  }

  const tokens = tokensSnapshot.docs
    .map((doc) => doc.get("token") as string | undefined)
    .filter((token): token is string => Boolean(token));

  if (tokens.length === 0) {
    return 0;
  }

  const response = await messaging.sendEachForMulticast({
    tokens,
    notification: {
      title: payload.title,
      body: payload.body,
    },
    data: {
      type: payload.type,
      referenceId: payload.referenceId,
    },
    android: {
      priority: "high",
      notification: {
        channelId:
          payload.type === "ASSIGNMENT_REMINDER"
            ? "campusflow_assignments"
            : payload.type === "TASK_REMINDER"
              ? "campusflow_tasks"
              : "campusflow_study_planner",
      },
    },
  });

  // Remove stale tokens
  const cleanupPromises: Promise<FirebaseFirestore.WriteResult>[] = [];
  response.responses.forEach((res, idx) => {
    if (!res.success) {
      const code = res.error?.code;
      if (
        code === "messaging/invalid-registration-token" ||
        code === "messaging/registration-token-not-registered"
      ) {
        const docToDelete = tokensSnapshot.docs[idx];
        if (docToDelete) {
          cleanupPromises.push(docToDelete.ref.delete());
        }
      }
    }
  });
  await Promise.all(cleanupPromises);

  return response.successCount;
}

/**
 * Scheduled function running every 60 minutes to check upcoming assignments,
 * pending tasks, and study sessions, and push FCM reminders.
 */
export const sendScheduledReminders = onSchedule(
  {
    schedule: "every 60 minutes",
    region: "asia-south1",
  },
  async () => {
    const nowMillis = Date.now();
    const in24HoursMillis = nowMillis + 24 * 60 * 60 * 1000;
    const in1HourMillis = nowMillis + 60 * 60 * 1000;

    const usersSnapshot = await db.collection("users").get();
    let totalSent = 0;

    for (const userDoc of usersSnapshot.docs) {
      const uid = userDoc.id;

      // Check user notification preferences
      const prefsDoc = await db
        .collection("users")
        .doc(uid)
        .collection("settings")
        .doc("preferences")
        .get();

      const notificationsEnabled =
        prefsDoc.exists && prefsDoc.get("notificationsEnabled") !== undefined
          ? Boolean(prefsDoc.get("notificationsEnabled"))
          : true;

      if (!notificationsEnabled) {
        continue;
      }

      // 1. Upcoming assignments due within 24 hours
      const assignmentsSnap = await db
        .collection("users")
        .doc(uid)
        .collection("assignments")
        .where("isCompleted", "==", false)
        .where("dueDateMillis", ">=", nowMillis)
        .where("dueDateMillis", "<=", in24HoursMillis)
        .get();

      for (const doc of assignmentsSnap.docs) {
        if (doc.get("reminderSentAtMillis")) continue;
        const title = (doc.get("title") as string) || "Assignment";
        const sent = await sendNotificationToUser(uid, {
          title: "Upcoming Assignment Deadline",
          body: `"${title}" is due within the next 24 hours.`,
          type: "ASSIGNMENT_REMINDER",
          referenceId: doc.id,
        });
        if (sent > 0) {
          totalSent += sent;
          await doc.ref.update({ reminderSentAtMillis: nowMillis });
        }
      }

      // 2. Pending tasks due within 24 hours
      const tasksSnap = await db
        .collection("users")
        .doc(uid)
        .collection("tasks")
        .where("dueDateMillis", ">=", nowMillis)
        .where("dueDateMillis", "<=", in24HoursMillis)
        .get();

      for (const doc of tasksSnap.docs) {
        const status = doc.get("status") as string | undefined;
        if (status === "COMPLETED" || doc.get("reminderSentAtMillis")) continue;
        const title = (doc.get("title") as string) || "Task";
        const sent = await sendNotificationToUser(uid, {
          title: "Task Due Soon",
          body: `Don't forget: "${title}" is due soon.`,
          type: "TASK_REMINDER",
          referenceId: doc.id,
        });
        if (sent > 0) {
          totalSent += sent;
          await doc.ref.update({ reminderSentAtMillis: nowMillis });
        }
      }

      // 3. Study sessions starting within 1 hour
      const sessionsSnap = await db
        .collection("users")
        .doc(uid)
        .collection("studySessions")
        .where("startTimeMillis", ">=", nowMillis)
        .where("startTimeMillis", "<=", in1HourMillis)
        .get();

      for (const doc of sessionsSnap.docs) {
        const isCompleted = Boolean(doc.get("isCompleted"));
        if (isCompleted || doc.get("reminderSentAtMillis")) continue;
        const duration = Number(doc.get("durationMinutes") || 60);
        const sent = await sendNotificationToUser(uid, {
          title: "Study Session Starting Soon",
          body: `Your ${duration}-minute study session starts within an hour.`,
          type: "STUDY_REMINDER",
          referenceId: doc.id,
        });
        if (sent > 0) {
          totalSent += sent;
          await doc.ref.update({ reminderSentAtMillis: nowMillis });
        }
      }
    }

    logger.info(`sendScheduledReminders completed. Sent ${totalSent} notifications.`);
  }
);

/**
 * Callable endpoint allowing the authenticated Android client to register/refresh
 * its FCM device token securely.
 */
export const registerFcmToken = onCall(
  { region: "asia-south1" },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Authentication is required.");
    }

    const token = request.data?.token;
    if (typeof token !== "string" || token.trim().length === 0 || token.length > 512) {
      throw new HttpsError("invalid-argument", "A valid FCM token is required.");
    }

    const uid = request.auth.uid;
    const tokenHash = Buffer.from(token).toString("base64url").slice(0, 64);

    await db
      .collection("users")
      .doc(uid)
      .collection("fcmTokens")
      .doc(tokenHash)
      .set(
        {
          ownerUid: uid,
          token,
          platform: "android",
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

    return { registered: true };
  }
);

/**
 * Verifies the authenticated caller's server-side Custom Claims for the Admin Portal.
 */
export const verifyAdminSession = onCall(
  { region: "asia-south1" },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Authentication is required.");
    }

    const role = request.auth.token.role;
    const universityId =
      typeof request.auth.token.universityId === "string"
        ? request.auth.token.universityId
        : null;

    if (role !== "SUPER_ADMIN" && role !== "UNIVERSITY_ADMIN") {
      throw new HttpsError("permission-denied", "Caller is not an authorized administrator.");
    }

    if (role === "UNIVERSITY_ADMIN" && !universityId) {
      throw new HttpsError(
        "failed-precondition",
        "University Admin account is missing an assigned universityId."
      );
    }

    return {
      uid: request.auth.uid,
      role,
      universityId,
    };
  }
);

// ============================================================================
// PHASE 2: SUPER ADMIN PRIVILEGED CLOUD FUNCTIONS
// ============================================================================

type UniversityStatus = "PENDING" | "ACTIVE" | "REJECTED" | "SUSPENDED";
type AdminRole = "SUPER_ADMIN" | "UNIVERSITY_ADMIN";

async function assertSuperAdmin(auth: { uid: string; token: Record<string, unknown> } | undefined) {
  if (!auth) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  if (auth.token.role !== "SUPER_ADMIN") {
    throw new HttpsError("permission-denied", "Only Super Admins can perform this action.");
  }
  const profileSnap = await db.collection("adminProfiles").doc(auth.uid).get();
  if (profileSnap.exists && profileSnap.get("isActive") === false) {
    throw new HttpsError("permission-denied", "Your administrator account is suspended.");
  }
  return auth.uid;
}

async function writeAuditLog(params: {
  actorUid: string;
  actorEmail: string;
  actorRole: string;
  action: string;
  targetType: string;
  targetId: string;
  universityId?: string | null;
  summary: string;
  metadata?: Record<string, unknown>;
}) {
  await db.collection("auditLogs").add({
    actorUid: params.actorUid,
    actorEmail: params.actorEmail,
    actorRole: params.actorRole,
    action: params.action,
    targetType: params.targetType,
    targetId: params.targetId,
    universityId: params.universityId ?? null,
    summary: params.summary,
    metadata: params.metadata ?? {},
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
}

function slugifyUniversityId(name: string, code?: string): string {
  const base = (code && code.trim().length >= 2 ? code : name)
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "_")
    .replace(/^_+|_+$/g, "")
    .slice(0, 40);
  return base || `uni_${Date.now()}`;
}

export const upsertUniversity = onCall(
  { region: "asia-south1" },
  async (request) => {
    const actorUid = await assertSuperAdmin(request.auth);
    const actorEmail = String(request.auth?.token.email || "");
    const payload = request.data ?? {};

    const universityName = String(payload.universityName || "").trim();
    const institutionCode = String(payload.institutionCode || "").trim().toUpperCase();
    const contactEmail = String(payload.contactEmail || "").trim();

    if (universityName.length < 3 || universityName.length > 150) {
      throw new HttpsError("invalid-argument", "University name must be 3–150 characters.");
    }
    if (institutionCode.length < 2 || institutionCode.length > 24) {
      throw new HttpsError("invalid-argument", "Institution code must be 2–24 characters.");
    }
    if (!contactEmail || !contactEmail.includes("@")) {
      throw new HttpsError("invalid-argument", "A valid contact email is required.");
    }

    const rawDomains = Array.isArray(payload.officialEmailDomains)
      ? payload.officialEmailDomains
          .map((d: unknown) => String(d).trim().toLowerCase())
          .filter((d: string) => d.length > 0)
      : [];

    const allowedStatuses: UniversityStatus[] = ["PENDING", "ACTIVE", "REJECTED", "SUSPENDED"];
    const requestedStatus = String(payload.status || "ACTIVE") as UniversityStatus;
    const status: UniversityStatus = allowedStatuses.includes(requestedStatus)
      ? requestedStatus
      : "ACTIVE";

    const isUpdate = typeof payload.universityId === "string" && payload.universityId.trim().length > 0;
    const universityId = isUpdate
      ? String(payload.universityId).trim()
      : slugifyUniversityId(universityName, institutionCode);

    const docRef = db.collection("universities").doc(universityId);
    const existingSnap = await docRef.get();
    if (!isUpdate && existingSnap.exists) {
      throw new HttpsError(
        "already-exists",
        `A university with ID "${universityId}" already exists.`
      );
    }

    const docData: Record<string, unknown> = {
      universityId,
      universityName,
      name: universityName, // Android directory compatibility
      institutionCode,
      officialEmailDomains: rawDomains,
      logoUrl: String(payload.logoUrl || "").trim(),
      website: String(payload.website || "").trim(),
      country: String(payload.country || "").trim(),
      state: String(payload.state || "").trim(),
      city: String(payload.city || "").trim(),
      address: String(payload.address || "").trim(),
      contactEmail,
      contactPhone: String(payload.contactPhone || "").trim(),
      status,
      isActive: status === "ACTIVE", // Android directory compatibility
      verificationEnabled:
        payload.verificationEnabled === undefined ? true : Boolean(payload.verificationEnabled),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    };

    if (!existingSnap.exists) {
      docData.createdAt = admin.firestore.FieldValue.serverTimestamp();
    }

    await docRef.set(docData, { merge: true });

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole: "SUPER_ADMIN",
      action: existingSnap.exists ? "UNIVERSITY_UPDATED" : "UNIVERSITY_CREATED",
      targetType: "UNIVERSITY",
      targetId: universityId,
      universityId,
      summary: `${existingSnap.exists ? "Updated" : "Registered"} university ${universityName} (${institutionCode})`,
    });

    return { universityId, status };
  }
);

export const updateUniversityStatus = onCall(
  { region: "asia-south1" },
  async (request) => {
    const actorUid = await assertSuperAdmin(request.auth);
    const actorEmail = String(request.auth?.token.email || "");
    const universityId = String(request.data?.universityId || "").trim();
    const status = String(request.data?.status || "").trim() as UniversityStatus;
    const reason = String(request.data?.reason || "").trim();

    if (!universityId) {
      throw new HttpsError("invalid-argument", "universityId is required.");
    }
    if (!["PENDING", "ACTIVE", "REJECTED", "SUSPENDED"].includes(status)) {
      throw new HttpsError("invalid-argument", "Invalid university status.");
    }
    if ((status === "REJECTED" || status === "SUSPENDED") && reason.length < 3) {
      throw new HttpsError(
        "invalid-argument",
        "A reason is required when rejecting or suspending a university."
      );
    }

    const docRef = db.collection("universities").doc(universityId);
    const snap = await docRef.get();
    if (!snap.exists) {
      throw new HttpsError("not-found", "University not found.");
    }

    const universityName = String(snap.get("universityName") || snap.get("name") || universityId);

    await docRef.update({
      status,
      isActive: status === "ACTIVE",
      statusReason: reason || null,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole: "SUPER_ADMIN",
      action: `UNIVERSITY_${status}`,
      targetType: "UNIVERSITY",
      targetId: universityId,
      universityId,
      summary: `Set ${universityName} status to ${status}${reason ? `: ${reason}` : ""}`,
    });

    return { universityId, status };
  }
);

export const reviewInstitutionRequest = onCall(
  { region: "asia-south1" },
  async (request) => {
    const actorUid = await assertSuperAdmin(request.auth);
    const actorEmail = String(request.auth?.token.email || "");
    const requestId = String(request.data?.requestId || "").trim();
    const decision = String(request.data?.decision || "").trim();
    const reason = String(request.data?.reason || "").trim();

    if (!requestId || !["APPROVE", "REJECT"].includes(decision)) {
      throw new HttpsError("invalid-argument", "requestId and valid decision are required.");
    }

    const reqRef = db.collection("institutionRequests").doc(requestId);
    const reqSnap = await reqRef.get();
    if (!reqSnap.exists) {
      throw new HttpsError("not-found", "Onboarding request not found.");
    }

    const reqData = reqSnap.data() || {};
    const requestedName = String(request.data?.universityName || reqData.universityName || "").trim();
    const contactEmail = String(request.data?.contactEmail || reqData.contactEmail || "").trim();
    const officialDomain = String(request.data?.officialDomain || reqData.officialDomain || "")
      .trim()
      .toLowerCase();

    if (decision === "REJECT") {
      if (reason.length < 3) {
        throw new HttpsError("invalid-argument", "Please provide a rejection reason.");
      }
      await reqRef.update({
        status: "REJECTED",
        rejectionReason: reason,
        reviewedByUid: actorUid,
        reviewedAt: admin.firestore.FieldValue.serverTimestamp(),
      });

      await writeAuditLog({
        actorUid,
        actorEmail,
        actorRole: "SUPER_ADMIN",
        action: "INSTITUTION_REQUEST_REJECTED",
        targetType: "INSTITUTION_REQUEST",
        targetId: requestId,
        summary: `Rejected onboarding request for ${requestedName}: ${reason}`,
      });

      return { requestId, status: "REJECTED" };
    }

    const institutionCode = String(
      request.data?.institutionCode ||
        requestedName
          .replace(/[^a-zA-Z0-9\s]/g, "")
          .split(/\s+/)
          .map((w: string) => w[0] || "")
          .join("")
          .toUpperCase()
          .slice(0, 8) ||
        "UNIV"
    )
      .trim()
      .toUpperCase();

    let universityId = slugifyUniversityId(requestedName, institutionCode);
    const existingUni = await db.collection("universities").doc(universityId).get();
    if (existingUni.exists) {
      universityId = `${universityId}_${Date.now().toString().slice(-4)}`;
    }

    const batch = db.batch();
    const uniRef = db.collection("universities").doc(universityId);
    batch.set(uniRef, {
      universityId,
      universityName: requestedName,
      name: requestedName,
      institutionCode,
      officialEmailDomains: officialDomain ? [officialDomain] : [],
      logoUrl: "",
      website: String(request.data?.website || "").trim(),
      country: String(request.data?.country || "").trim(),
      state: String(request.data?.state || "").trim(),
      city: String(request.data?.city || "").trim(),
      address: String(request.data?.address || "").trim(),
      contactEmail,
      contactPhone: String(request.data?.contactPhone || "").trim(),
      status: "ACTIVE",
      isActive: true,
      verificationEnabled: true,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    batch.update(reqRef, {
      status: "APPROVED",
      approvedUniversityId: universityId,
      reviewedByUid: actorUid,
      reviewedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    await batch.commit();

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole: "SUPER_ADMIN",
      action: "INSTITUTION_REQUEST_APPROVED",
      targetType: "UNIVERSITY",
      targetId: universityId,
      universityId,
      summary: `Approved onboarding request and created university ${requestedName} (${universityId})`,
    });

    return { requestId, universityId, status: "APPROVED" };
  }
);

export const provisionAdminAccount = onCall(
  { region: "asia-south1" },
  async (request) => {
    const actorUid = await assertSuperAdmin(request.auth);
    const actorEmail = String(request.auth?.token.email || "");
    const payload = request.data ?? {};

    const email = String(payload.email || "").trim().toLowerCase();
    const fullName = String(payload.fullName || "").trim();
    const role = String(payload.role || "").trim() as AdminRole;
    const universityId = payload.universityId ? String(payload.universityId).trim() : null;
    const password = payload.password ? String(payload.password) : "";

    if (!email || !email.includes("@")) {
      throw new HttpsError("invalid-argument", "A valid email address is required.");
    }
    if (fullName.length < 2) {
      throw new HttpsError("invalid-argument", "Full name must be at least 2 characters.");
    }
    if (role !== "SUPER_ADMIN" && role !== "UNIVERSITY_ADMIN") {
      throw new HttpsError("invalid-argument", "Role must be SUPER_ADMIN or UNIVERSITY_ADMIN.");
    }

    let universityName: string | null = null;
    if (role === "UNIVERSITY_ADMIN") {
      if (!universityId) {
        throw new HttpsError(
          "invalid-argument",
          "universityId is required for UNIVERSITY_ADMIN accounts."
        );
      }
      const uniSnap = await db.collection("universities").doc(universityId).get();
      if (!uniSnap.exists) {
        throw new HttpsError("not-found", "Assigned university does not exist.");
      }
      universityName = String(uniSnap.get("universityName") || uniSnap.get("name") || universityId);
    }

    let userRecord: admin.auth.UserRecord;
    let isNewUser = false;
    try {
      userRecord = await admin.auth().getUserByEmail(email);
      if (userRecord.displayName !== fullName) {
        userRecord = await admin.auth().updateUser(userRecord.uid, { displayName: fullName });
      }
    } catch {
      if (password.length < 8) {
        throw new HttpsError(
          "invalid-argument",
          "A password of at least 8 characters is required to create a new administrator account."
        );
      }
      userRecord = await admin.auth().createUser({
        email,
        password,
        displayName: fullName,
      });
      isNewUser = true;
    }

    const claims =
      role === "SUPER_ADMIN"
        ? { role: "SUPER_ADMIN" }
        : { role: "UNIVERSITY_ADMIN", universityId };

    await admin.auth().setCustomUserClaims(userRecord.uid, claims);

    await db
      .collection("adminProfiles")
      .doc(userRecord.uid)
      .set(
        {
          uid: userRecord.uid,
          email,
          fullName,
          role,
          universityId: role === "UNIVERSITY_ADMIN" ? universityId : null,
          universityName: role === "UNIVERSITY_ADMIN" ? universityName : null,
          isActive: true,
          createdByUid: actorUid,
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
          ...(isNewUser ? { createdAt: admin.firestore.FieldValue.serverTimestamp() } : {}),
        },
        { merge: true }
      );

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole: "SUPER_ADMIN",
      action: isNewUser ? "ADMIN_CREATED" : "ADMIN_ROLE_UPDATED",
      targetType: "ADMIN",
      targetId: userRecord.uid,
      universityId: role === "UNIVERSITY_ADMIN" ? universityId : null,
      summary: `${isNewUser ? "Created" : "Updated"} ${role} account for ${email}${
        universityName ? ` (${universityName})` : ""
      }`,
    });

    return { uid: userRecord.uid, email, role, universityId };
  }
);

export const updateAdminStatus = onCall(
  { region: "asia-south1" },
  async (request) => {
    const actorUid = await assertSuperAdmin(request.auth);
    const actorEmail = String(request.auth?.token.email || "");
    const targetUid = String(request.data?.uid || "").trim();
    const isActive = Boolean(request.data?.isActive);

    if (!targetUid) {
      throw new HttpsError("invalid-argument", "uid is required.");
    }
    if (targetUid === actorUid && !isActive) {
      throw new HttpsError(
        "failed-precondition",
        "You cannot suspend your own active Super Admin account."
      );
    }

    const profileRef = db.collection("adminProfiles").doc(targetUid);
    const profileSnap = await profileRef.get();
    if (!profileSnap.exists) {
      throw new HttpsError("not-found", "Administrator profile not found.");
    }

    await admin.auth().updateUser(targetUid, { disabled: !isActive });
    await profileRef.update({
      isActive,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole: "SUPER_ADMIN",
      action: isActive ? "ADMIN_REACTIVATED" : "ADMIN_SUSPENDED",
      targetType: "ADMIN",
      targetId: targetUid,
      universityId: (profileSnap.get("universityId") as string | null) ?? null,
      summary: `${isActive ? "Reactivated" : "Suspended"} admin ${String(
        profileSnap.get("email") || targetUid
      )}`,
    });

    return { uid: targetUid, isActive };
  }
);

// ============================================================================
// PHASE 3: STUDENT VERIFICATION & STUDENT MANAGEMENT CLOUD FUNCTIONS
// ============================================================================

async function assertUniversityOrSuperAdmin(
  auth: { uid: string; token: Record<string, unknown> } | undefined,
  targetUniversityId: string
): Promise<{ actorUid: string; actorRole: AdminRole; actorEmail: string }> {
  if (!auth) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  const role = auth.token.role;
  if (role !== "SUPER_ADMIN" && role !== "UNIVERSITY_ADMIN") {
    throw new HttpsError("permission-denied", "Administrator privileges are required.");
  }
  if (role === "UNIVERSITY_ADMIN" && auth.token.universityId !== targetUniversityId) {
    throw new HttpsError(
      "permission-denied",
      "You can only manage students belonging to your assigned university."
    );
  }
  const profileSnap = await db.collection("adminProfiles").doc(auth.uid).get();
  if (profileSnap.exists && profileSnap.get("isActive") === false) {
    throw new HttpsError("permission-denied", "Your administrator account is suspended.");
  }
  return {
    actorUid: auth.uid,
    actorRole: role,
    actorEmail: String(auth.token.email || ""),
  };
}

export const reviewStudentVerification = onCall(
  { region: "asia-south1" },
  async (request) => {
    const payload = request.data ?? {};
    const studentUid = String(payload.studentUid || "").trim();
    const decision = String(payload.decision || "").trim();
    const reason = String(payload.reason || "").trim();

    if (!studentUid || !["APPROVE", "REJECT", "NEEDS_REVIEW"].includes(decision)) {
      throw new HttpsError("invalid-argument", "studentUid and a valid decision are required.");
    }
    if ((decision === "REJECT" || decision === "NEEDS_REVIEW") && reason.length < 3) {
      throw new HttpsError(
        "invalid-argument",
        "A reason or message (at least 3 characters) is required."
      );
    }

    const userRef = db.collection("users").doc(studentUid);
    const userSnap = await userRef.get();
    if (!userSnap.exists) {
      throw new HttpsError("not-found", "Student profile not found.");
    }

    const userData = userSnap.data() || {};
    if (userData.accountType !== "UNIVERSITY") {
      throw new HttpsError(
        "failed-precondition",
        "Personal CampusFlow accounts cannot be reviewed through university verification."
      );
    }

    const universityId = String(userData.universityId || "").trim();
    if (!universityId) {
      throw new HttpsError("failed-precondition", "Student profile has no universityId.");
    }

    const { actorUid, actorRole, actorEmail } = await assertUniversityOrSuperAdmin(
      request.auth,
      universityId
    );

    const uniSnap = await db.collection("universities").doc(universityId).get();
    if (!uniSnap.exists) {
      throw new HttpsError("not-found", "Associated university record does not exist.");
    }
    const uniStatus = String(
      uniSnap.get("status") || (uniSnap.get("isActive") ? "ACTIVE" : "SUSPENDED")
    );
    if (decision === "APPROVE" && uniStatus !== "ACTIVE") {
      throw new HttpsError(
        "failed-precondition",
        "Cannot approve student verification while the university is not ACTIVE."
      );
    }

    const studentName = String(userData.fullName || userData.name || "Student");
    const studentEmail = String(userData.email || "");
    const studentId = String(userData.studentId || "");
    const universityName = String(
      uniSnap.get("universityName") || uniSnap.get("name") || userData.universityName || universityId
    );

    const nextStatus =
      decision === "APPROVE"
        ? "VERIFIED"
        : decision === "REJECT"
          ? "REJECTED"
          : "NEEDS_REVIEW";

    const batch = db.batch();
    batch.update(userRef, {
      verificationStatus: nextStatus,
      verificationMessage: decision === "APPROVE" ? null : reason,
      universityName,
      universityAccessSuspended: false,
      reviewedByUid: actorUid,
      reviewedByEmail: actorEmail,
      reviewedAt: admin.firestore.FieldValue.serverTimestamp(),
      ...(decision === "APPROVE" ? { verifiedAt: admin.firestore.FieldValue.serverTimestamp() } : {}),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    const membershipRef = db
      .collection("universities")
      .doc(universityId)
      .collection("studentMemberships")
      .doc(studentUid);

    if (decision === "APPROVE") {
      batch.set(
        membershipRef,
        {
          uid: studentUid,
          universityId,
          universityName,
          fullName: studentName,
          email: studentEmail,
          studentId,
          course: userData.course ?? null,
          semester: userData.semester ?? null,
          enrollmentYear: userData.enrollmentYear ?? null,
          status: "ACTIVE",
          approvedByUid: actorUid,
          approvedByEmail: actorEmail,
          approvedAt: admin.firestore.FieldValue.serverTimestamp(),
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    } else {
      batch.set(
        membershipRef,
        {
          uid: studentUid,
          universityId,
          status: nextStatus,
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    }

    await batch.commit();

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole,
      action: `STUDENT_VERIFICATION_${nextStatus}`,
      targetType: "STUDENT",
      targetId: studentUid,
      universityId,
      summary: `${nextStatus} verification for ${studentName} (${universityName})${
        reason ? `: ${reason}` : ""
      }`,
    });

    // Notify student via FCM if tokens are registered
    await sendNotificationToUser(studentUid, {
      title:
        decision === "APPROVE"
          ? "University Account Verified"
          : decision === "REJECT"
            ? "University Verification Rejected"
            : "Verification Requires Review",
      body:
        decision === "APPROVE"
          ? `Your affiliation with ${universityName} has been verified.`
          : reason,
      type: "VERIFICATION_UPDATE",
      referenceId: universityId,
    }).catch(() => 0);

    return { studentUid, verificationStatus: nextStatus };
  }
);

export const updateUniversityStudentAcademic = onCall(
  { region: "asia-south1" },
  async (request) => {
    const payload = request.data ?? {};
    const studentUid = String(payload.studentUid || "").trim();
    const course = payload.course ? String(payload.course).trim() : null;
    const semester = payload.semester ? String(payload.semester).trim() : null;

    if (!studentUid) {
      throw new HttpsError("invalid-argument", "studentUid is required.");
    }

    const userRef = db.collection("users").doc(studentUid);
    const userSnap = await userRef.get();
    if (!userSnap.exists) {
      throw new HttpsError("not-found", "Student not found.");
    }

    const userData = userSnap.data() || {};
    if (userData.accountType !== "UNIVERSITY" || !userData.universityId) {
      throw new HttpsError(
        "failed-precondition",
        "Academic assignments apply only to university-linked accounts."
      );
    }

    const universityId = String(userData.universityId);
    const { actorUid, actorRole, actorEmail } = await assertUniversityOrSuperAdmin(
      request.auth,
      universityId
    );

    const batch = db.batch();
    batch.update(userRef, {
      course,
      semester,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    const membershipRef = db
      .collection("universities")
      .doc(universityId)
      .collection("studentMemberships")
      .doc(studentUid);

    batch.set(
      membershipRef,
      {
        uid: studentUid,
        universityId,
        course,
        semester,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    await batch.commit();

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole,
      action: "STUDENT_ACADEMIC_UPDATED",
      targetType: "STUDENT",
      targetId: studentUid,
      universityId,
      summary: `Updated academic info for ${String(userData.fullName || studentUid)} (Course: ${
        course || "Unassigned"
      }, Semester: ${semester || "Unassigned"})`,
    });

    return { studentUid, course, semester };
  }
);

export const updateStudentUniversityAccess = onCall(
  { region: "asia-south1" },
  async (request) => {
    const payload = request.data ?? {};
    const studentUid = String(payload.studentUid || "").trim();
    const suspended = Boolean(payload.suspended);
    const reason = String(payload.reason || "").trim();

    if (!studentUid) {
      throw new HttpsError("invalid-argument", "studentUid is required.");
    }

    const userRef = db.collection("users").doc(studentUid);
    const userSnap = await userRef.get();
    if (!userSnap.exists) {
      throw new HttpsError("not-found", "Student not found.");
    }

    const userData = userSnap.data() || {};
    if (userData.accountType !== "UNIVERSITY" || !userData.universityId) {
      throw new HttpsError(
        "failed-precondition",
        "Only university-linked accounts have institutional access."
      );
    }

    const universityId = String(userData.universityId);
    const { actorUid, actorRole, actorEmail } = await assertUniversityOrSuperAdmin(
      request.auth,
      universityId
    );

    const batch = db.batch();
    batch.update(userRef, {
      universityAccessSuspended: suspended,
      verificationMessage: suspended ? reason || "University access suspended by admin." : null,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    const membershipRef = db
      .collection("universities")
      .doc(universityId)
      .collection("studentMemberships")
      .doc(studentUid);

    batch.set(
      membershipRef,
      {
        uid: studentUid,
        universityId,
        status: suspended ? "SUSPENDED" : "ACTIVE",
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    await batch.commit();

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole,
      action: suspended ? "STUDENT_ACCESS_SUSPENDED" : "STUDENT_ACCESS_RESTORED",
      targetType: "STUDENT",
      targetId: studentUid,
      universityId,
      summary: `${suspended ? "Suspended" : "Restored"} university access for ${String(
        userData.fullName || studentUid
      )}${reason ? `: ${reason}` : ""}`,
    });

    return { studentUid, suspended };
  }
);

// ============================================================================
// PHASE 4–6: DEPARTMENTS, COURSES, FACULTY, RESOURCES, SETTINGS & AUDIT LOGS
// ============================================================================

export const upsertDepartment = onCall(
  { region: "asia-south1" },
  async (request) => {
    const payload = request.data ?? {};
    const universityId = String(payload.universityId || "").trim();
    const departmentName = String(payload.departmentName || "").trim();
    const departmentCode = String(payload.departmentCode || "").trim().toUpperCase();
    const description = String(payload.description || "").trim();
    const status = payload.status === "INACTIVE" ? "INACTIVE" : "ACTIVE";

    if (!universityId || departmentName.length < 2 || departmentCode.length < 2) {
      throw new HttpsError(
        "invalid-argument",
        "universityId, departmentName, and departmentCode are required."
      );
    }

    const { actorUid, actorRole, actorEmail } = await assertUniversityOrSuperAdmin(
      request.auth,
      universityId
    );

    const deptCol = db.collection("universities").doc(universityId).collection("departments");
    const isUpdate = typeof payload.departmentId === "string" && payload.departmentId.trim().length > 0;
    const departmentId = isUpdate
      ? String(payload.departmentId).trim()
      : departmentCode.toLowerCase().replace(/[^a-z0-9]+/g, "_") || deptCol.doc().id;

    const docRef = deptCol.doc(departmentId);
    const existing = await docRef.get();

    await docRef.set(
      {
        departmentId,
        universityId,
        departmentName,
        departmentCode,
        description,
        status,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        ...(!existing.exists ? { createdAt: admin.firestore.FieldValue.serverTimestamp() } : {}),
      },
      { merge: true }
    );

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole,
      action: existing.exists ? "DEPARTMENT_UPDATED" : "DEPARTMENT_CREATED",
      targetType: "DEPARTMENT",
      targetId: departmentId,
      universityId,
      summary: `${existing.exists ? "Updated" : "Created"} department ${departmentName} (${departmentCode})`,
    });

    return { departmentId, universityId };
  }
);

export const upsertCourse = onCall(
  { region: "asia-south1" },
  async (request) => {
    const payload = request.data ?? {};
    const universityId = String(payload.universityId || "").trim();
    const departmentId = String(payload.departmentId || "").trim();
    const courseName = String(payload.courseName || "").trim();
    const courseCode = String(payload.courseCode || "").trim().toUpperCase();
    const duration = String(payload.duration || "").trim();
    const semesterCount = Number(payload.semesterCount || 8);
    const description = String(payload.description || "").trim();
    const status = payload.status === "INACTIVE" ? "INACTIVE" : "ACTIVE";

    if (!universityId || !departmentId || courseName.length < 2 || courseCode.length < 2) {
      throw new HttpsError(
        "invalid-argument",
        "universityId, departmentId, courseName, and courseCode are required."
      );
    }

    const { actorUid, actorRole, actorEmail } = await assertUniversityOrSuperAdmin(
      request.auth,
      universityId
    );

    const deptSnap = await db
      .collection("universities")
      .doc(universityId)
      .collection("departments")
      .doc(departmentId)
      .get();

    if (!deptSnap.exists) {
      throw new HttpsError(
        "failed-precondition",
        "Department does not exist within this university."
      );
    }

    const departmentName = String(deptSnap.get("departmentName") || departmentId);
    const courseCol = db.collection("universities").doc(universityId).collection("courses");
    const isUpdate = typeof payload.courseId === "string" && payload.courseId.trim().length > 0;
    const courseId = isUpdate
      ? String(payload.courseId).trim()
      : courseCode.toLowerCase().replace(/[^a-z0-9]+/g, "_") || courseCol.doc().id;

    const docRef = courseCol.doc(courseId);
    const existing = await docRef.get();

    await docRef.set(
      {
        courseId,
        universityId,
        departmentId,
        departmentName,
        courseName,
        courseCode,
        duration,
        semesterCount: Number.isFinite(semesterCount) && semesterCount > 0 ? semesterCount : 8,
        description,
        status,
        ...(!existing.exists
          ? {
              assignedFacultyIds: [],
              enrolledStudentUids: [],
              createdAt: admin.firestore.FieldValue.serverTimestamp(),
            }
          : {}),
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole,
      action: existing.exists ? "COURSE_UPDATED" : "COURSE_CREATED",
      targetType: "COURSE",
      targetId: courseId,
      universityId,
      summary: `${existing.exists ? "Updated" : "Created"} course ${courseName} (${courseCode})`,
    });

    return { courseId, universityId };
  }
);

export const upsertFacultyMember = onCall(
  { region: "asia-south1" },
  async (request) => {
    const payload = request.data ?? {};
    const universityId = String(payload.universityId || "").trim();
    const fullName = String(payload.fullName || "").trim();
    const email = String(payload.email || "").trim().toLowerCase();
    const employeeId = String(payload.employeeId || "").trim();
    const departmentId = String(payload.departmentId || "").trim();
    const designation = String(payload.designation || "").trim();
    const status = payload.status === "INACTIVE" ? "INACTIVE" : "ACTIVE";
    const provisionAuth = Boolean(payload.provisionAuth);
    const password = payload.password ? String(payload.password) : "";

    if (!universityId || fullName.length < 2 || !email.includes("@") || !employeeId || !departmentId) {
      throw new HttpsError(
        "invalid-argument",
        "universityId, fullName, email, employeeId, and departmentId are required."
      );
    }

    const { actorUid, actorRole, actorEmail } = await assertUniversityOrSuperAdmin(
      request.auth,
      universityId
    );

    const deptSnap = await db
      .collection("universities")
      .doc(universityId)
      .collection("departments")
      .doc(departmentId)
      .get();

    if (!deptSnap.exists) {
      throw new HttpsError(
        "failed-precondition",
        "Department does not belong to the specified university."
      );
    }
    const departmentName = String(deptSnap.get("departmentName") || departmentId);

    const facultyCol = db.collection("universities").doc(universityId).collection("faculty");
    const isUpdate = typeof payload.facultyId === "string" && payload.facultyId.trim().length > 0;
    const facultyId = isUpdate ? String(payload.facultyId).trim() : facultyCol.doc().id;
    const docRef = facultyCol.doc(facultyId);
    const existing = await docRef.get();

    let authUid: string | null = (existing.get("authUid") as string | null) ?? null;

    if (provisionAuth) {
      let userRecord: admin.auth.UserRecord;
      try {
        userRecord = await admin.auth().getUserByEmail(email);
      } catch {
        if (password.length < 8) {
          throw new HttpsError(
            "invalid-argument",
            "Password (min 8 chars) is required to create a new faculty login."
          );
        }
        userRecord = await admin.auth().createUser({
          email,
          password,
          displayName: fullName,
        });
      }
      authUid = userRecord.uid;
      await admin.auth().setCustomUserClaims(authUid, {
        role: "FACULTY",
        universityId,
      });
    }

    await docRef.set(
      {
        facultyId,
        fullName,
        email,
        employeeId,
        universityId,
        departmentId,
        departmentName,
        designation: designation || "Faculty",
        status,
        authUid,
        ...(!existing.exists
          ? {
              assignedCourseIds: [],
              createdAt: admin.firestore.FieldValue.serverTimestamp(),
            }
          : {}),
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole,
      action: existing.exists ? "FACULTY_UPDATED" : "FACULTY_CREATED",
      targetType: "FACULTY",
      targetId: facultyId,
      universityId,
      summary: `${existing.exists ? "Updated" : "Added"} faculty ${fullName} (${employeeId})`,
    });

    return { facultyId, authUid };
  }
);

export const updateFacultyStatus = onCall(
  { region: "asia-south1" },
  async (request) => {
    const universityId = String(request.data?.universityId || "").trim();
    const facultyId = String(request.data?.facultyId || "").trim();
    const status = request.data?.status === "INACTIVE" ? "INACTIVE" : "ACTIVE";

    if (!universityId || !facultyId) {
      throw new HttpsError("invalid-argument", "universityId and facultyId are required.");
    }

    const { actorUid, actorRole, actorEmail } = await assertUniversityOrSuperAdmin(
      request.auth,
      universityId
    );

    const ref = db.collection("universities").doc(universityId).collection("faculty").doc(facultyId);
    const snap = await ref.get();
    if (!snap.exists) {
      throw new HttpsError("not-found", "Faculty member not found.");
    }

    const authUid = snap.get("authUid") as string | undefined;
    if (authUid) {
      await admin.auth().updateUser(authUid, { disabled: status === "INACTIVE" }).catch(() => null);
    }

    await ref.update({
      status,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole,
      action: status === "ACTIVE" ? "FACULTY_ACTIVATED" : "FACULTY_DEACTIVATED",
      targetType: "FACULTY",
      targetId: facultyId,
      universityId,
      summary: `Set faculty ${String(snap.get("fullName") || facultyId)} status to ${status}`,
    });

    return { facultyId, status };
  }
);

export const assignCourseParticipants = onCall(
  { region: "asia-south1" },
  async (request) => {
    const payload = request.data ?? {};
    const universityId = String(payload.universityId || "").trim();
    const courseId = String(payload.courseId || "").trim();
    const facultyIds = Array.isArray(payload.facultyIds)
      ? payload.facultyIds.map((id: unknown) => String(id).trim()).filter(Boolean)
      : [];
    const studentUids = Array.isArray(payload.studentUids)
      ? payload.studentUids.map((id: unknown) => String(id).trim()).filter(Boolean)
      : [];

    if (!universityId || !courseId) {
      throw new HttpsError("invalid-argument", "universityId and courseId are required.");
    }

    const { actorUid, actorRole, actorEmail } = await assertUniversityOrSuperAdmin(
      request.auth,
      universityId
    );

    const uniRef = db.collection("universities").doc(universityId);
    const courseRef = uniRef.collection("courses").doc(courseId);
    const courseSnap = await courseRef.get();
    if (!courseSnap.exists) {
      throw new HttpsError("not-found", "Course not found within this university.");
    }
    const courseName = String(courseSnap.get("courseName") || courseId);

    // Validate all faculty belong to this university
    for (const fId of facultyIds) {
      const fSnap = await uniRef.collection("faculty").doc(fId).get();
      if (!fSnap.exists) {
        throw new HttpsError(
          "permission-denied",
          `Faculty member ${fId} does not belong to university ${universityId}.`
        );
      }
    }

    // Validate all students belong to this university (strict cross-tenant isolation)
    for (const sUid of studentUids) {
      const sSnap = await db.collection("users").doc(sUid).get();
      if (
        !sSnap.exists ||
        sSnap.get("accountType") !== "UNIVERSITY" ||
        sSnap.get("universityId") !== universityId
      ) {
        throw new HttpsError(
          "permission-denied",
          `Student ${sUid} does not belong to university ${universityId}.`
        );
      }
    }

    const batch = db.batch();
    batch.update(courseRef, {
      assignedFacultyIds: facultyIds,
      enrolledStudentUids: studentUids,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    // Update faculty assignedCourseIds symmetrically
    const allFacultySnap = await uniRef.collection("faculty").get();
    for (const fDoc of allFacultySnap.docs) {
      const current = Array.isArray(fDoc.get("assignedCourseIds"))
        ? (fDoc.get("assignedCourseIds") as string[])
        : [];
      const shouldHave = facultyIds.includes(fDoc.id);
      const next = shouldHave
        ? Array.from(new Set([...current, courseId]))
        : current.filter((id) => id !== courseId);
      if (JSON.stringify(current) !== JSON.stringify(next)) {
        batch.update(fDoc.ref, {
          assignedCourseIds: next,
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        });
      }
    }

    for (const sUid of studentUids) {
      batch.set(
        uniRef.collection("studentMemberships").doc(sUid),
        {
          uid: sUid,
          universityId,
          course: courseName,
          courseIds: admin.firestore.FieldValue.arrayUnion(courseId),
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    }

    await batch.commit();

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole,
      action: "COURSE_PARTICIPANTS_ASSIGNED",
      targetType: "COURSE",
      targetId: courseId,
      universityId,
      summary: `Assigned ${facultyIds.length} faculty and ${studentUids.length} students to ${courseName}`,
    });

    return { courseId, facultyCount: facultyIds.length, studentCount: studentUids.length };
  }
);

export const upsertUniversityResource = onCall(
  { region: "asia-south1" },
  async (request) => {
    const payload = request.data ?? {};
    const universityId = String(payload.universityId || "").trim();
    const title = String(payload.title || "").trim();
    const description = String(payload.description || "").trim();
    const resourceType = String(payload.resourceType || "NOTICE").trim();
    const fileUrl = String(payload.fileUrl || "").trim();
    const storagePath = String(payload.storagePath || "").trim();
    const isPublished = payload.isPublished === undefined ? true : Boolean(payload.isPublished);
    const targetCourseIds = Array.isArray(payload.targetCourseIds)
      ? payload.targetCourseIds.map((x: unknown) => String(x))
      : [];
    const targetDepartmentIds = Array.isArray(payload.targetDepartmentIds)
      ? payload.targetDepartmentIds.map((x: unknown) => String(x))
      : [];

    if (!universityId || title.length < 2) {
      throw new HttpsError("invalid-argument", "universityId and title are required.");
    }

    const { actorUid, actorRole, actorEmail } = await assertUniversityOrSuperAdmin(
      request.auth,
      universityId
    );

    const resCol = db.collection("universities").doc(universityId).collection("resources");
    const isUpdate = typeof payload.resourceId === "string" && payload.resourceId.trim().length > 0;
    const resourceId = isUpdate ? String(payload.resourceId).trim() : resCol.doc().id;
    const docRef = resCol.doc(resourceId);
    const existing = await docRef.get();

    await docRef.set(
      {
        resourceId,
        universityId,
        title,
        description,
        resourceType,
        fileUrl,
        storagePath,
        targetCourseIds,
        targetDepartmentIds,
        isPublished,
        publishedByUid: actorUid,
        publishedBy: actorEmail,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        ...(!existing.exists ? { createdAt: admin.firestore.FieldValue.serverTimestamp() } : {}),
      },
      { merge: true }
    );

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole,
      action: existing.exists ? "RESOURCE_UPDATED" : "RESOURCE_PUBLISHED",
      targetType: "RESOURCE",
      targetId: resourceId,
      universityId,
      summary: `${isPublished ? "Published" : "Saved draft"} ${resourceType}: ${title}`,
    });

    return { resourceId, isPublished };
  }
);

export const deleteUniversityResource = onCall(
  { region: "asia-south1" },
  async (request) => {
    const universityId = String(request.data?.universityId || "").trim();
    const resourceId = String(request.data?.resourceId || "").trim();
    if (!universityId || !resourceId) {
      throw new HttpsError("invalid-argument", "universityId and resourceId are required.");
    }

    const { actorUid, actorRole, actorEmail } = await assertUniversityOrSuperAdmin(
      request.auth,
      universityId
    );

    const docRef = db
      .collection("universities")
      .doc(universityId)
      .collection("resources")
      .doc(resourceId);
    const snap = await docRef.get();
    if (!snap.exists) {
      throw new HttpsError("not-found", "Resource not found.");
    }

    const storagePath = String(snap.get("storagePath") || "").trim();
    if (storagePath) {
      await admin.storage().bucket().file(storagePath).delete().catch(() => null);
    }

    const title = String(snap.get("title") || resourceId);
    await docRef.delete();

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole,
      action: "RESOURCE_DELETED",
      targetType: "RESOURCE",
      targetId: resourceId,
      universityId,
      summary: `Deleted resource: ${title}`,
    });

    return { deleted: true };
  }
);

export const updateUniversityProfileSettings = onCall(
  { region: "asia-south1" },
  async (request) => {
    const payload = request.data ?? {};
    const universityId = String(payload.universityId || "").trim();
    if (!universityId) {
      throw new HttpsError("invalid-argument", "universityId is required.");
    }

    const { actorUid, actorRole, actorEmail } = await assertUniversityOrSuperAdmin(
      request.auth,
      universityId
    );

    const docRef = db.collection("universities").doc(universityId);
    const snap = await docRef.get();
    if (!snap.exists) {
      throw new HttpsError("not-found", "University not found.");
    }

    await docRef.update({
      contactEmail: String(payload.contactEmail || snap.get("contactEmail") || "").trim(),
      contactPhone: String(payload.contactPhone || "").trim(),
      website: String(payload.website || "").trim(),
      city: String(payload.city || "").trim(),
      state: String(payload.state || "").trim(),
      country: String(payload.country || "").trim(),
      address: String(payload.address || "").trim(),
      verificationEnabled:
        payload.verificationEnabled === undefined
          ? Boolean(snap.get("verificationEnabled"))
          : Boolean(payload.verificationEnabled),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole,
      action: "UNIVERSITY_SETTINGS_UPDATED",
      targetType: "UNIVERSITY",
      targetId: universityId,
      universityId,
      summary: `Updated institutional profile settings for ${String(
        snap.get("universityName") || universityId
      )}`,
    });

    return { updated: true };
  }
);

export const updatePlatformSettings = onCall(
  { region: "asia-south1" },
  async (request) => {
    const actorUid = await assertSuperAdmin(request.auth);
    const actorEmail = String(request.auth?.token.email || "");
    const payload = request.data ?? {};

    await db
      .collection("platformSettings")
      .doc("global")
      .set(
        {
          platformName: String(payload.platformName || "CampusFlow").trim(),
          supportEmail: String(payload.supportEmail || "support@campusflow.app").trim(),
          allowInstitutionOnboardingRequests: Boolean(
            payload.allowInstitutionOnboardingRequests ?? true
          ),
          requireManualStudentVerification: Boolean(
            payload.requireManualStudentVerification ?? true
          ),
          maintenanceNotice: String(payload.maintenanceNotice || "").trim(),
          updatedByUid: actorUid,
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

    await writeAuditLog({
      actorUid,
      actorEmail,
      actorRole: "SUPER_ADMIN",
      action: "PLATFORM_SETTINGS_UPDATED",
      targetType: "PLATFORM_SETTINGS",
      targetId: "global",
      summary: "Updated global CampusFlow platform settings",
    });

    return { updated: true };
  }
);
