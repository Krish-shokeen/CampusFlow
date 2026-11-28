import {
  collection,
  doc,
  getDoc,
  getDocs,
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
import type {
  InstitutionRequest,
  University,
  UniversityStatistics,
  UniversityStatus,
  UpsertUniversityInput,
} from "@/types/university";
import { mapFirebaseError } from "@/utils/errors";

function toMillis(value: unknown): number {
  if (typeof value === "number") return value;
  if (value && typeof value === "object" && "toMillis" in value) {
    return (value as Timestamp).toMillis();
  }
  return 0;
}

function slugifyId(input: string): string {
  return input
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 48);
}

export async function fetchUniversities(): Promise<University[]> {
  if (!isFirebaseConfigured || !db) {
    throw new Error("Firestore is not initialized.");
  }
  try {
    const snap = await getDocs(collection(db, "universities"));
    const list: University[] = snap.docs.map((docSnap) => {
      const d = docSnap.data();
      const rawDomains = Array.isArray(d.officialEmailDomains)
        ? d.officialEmailDomains.map((x) => String(x))
        : [];
      const fallbackStatus: UniversityStatus = d.isActive === false ? "SUSPENDED" : "ACTIVE";
      const status = (d.status as UniversityStatus) || fallbackStatus;

      return {
        universityId: String(d.universityId || docSnap.id),
        universityName: String(d.universityName || d.name || docSnap.id),
        institutionCode: String(d.institutionCode || docSnap.id.toUpperCase()),
        officialEmailDomains: rawDomains,
        logoUrl: String(d.logoUrl || ""),
        website: String(d.website || ""),
        country: String(d.country || ""),
        state: String(d.state || ""),
        city: String(d.city || ""),
        address: String(d.address || ""),
        contactEmail: String(d.contactEmail || ""),
        contactPhone: String(d.contactPhone || ""),
        status,
        statusReason: d.statusReason ? String(d.statusReason) : null,
        verificationEnabled: d.verificationEnabled !== false,
        createdAtMillis: toMillis(d.createdAt),
        updatedAtMillis: toMillis(d.updatedAt),
      };
    });
    return list.sort((a, b) => a.universityName.localeCompare(b.universityName));
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function fetchUniversityStatistics(universityId: string): Promise<UniversityStatistics> {
  if (!isFirebaseConfigured || !db) {
    throw new Error("Firestore is not initialized.");
  }
  try {
    const [studentsSnap, facultySnap, deptSnap, courseSnap] = await Promise.all([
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
    ]);

    let verifiedStudents = 0;
    let pendingVerifications = 0;
    let rejectedStudents = 0;

    for (const sDoc of studentsSnap.docs) {
      const v = String(sDoc.data().verificationStatus || "PENDING");
      if (v === "VERIFIED") verifiedStudents += 1;
      else if (v === "REJECTED") rejectedStudents += 1;
      else if (v === "PENDING" || v === "NEEDS_REVIEW") pendingVerifications += 1;
    }

    return {
      totalStudents: studentsSnap.size,
      verifiedStudents,
      pendingVerifications,
      rejectedStudents,
      facultyCount: facultySnap?.size ?? 0,
      departmentsCount: deptSnap?.size ?? 0,
      coursesCount: courseSnap?.size ?? 0,
    };
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function fetchInstitutionRequests(): Promise<InstitutionRequest[]> {
  if (!isFirebaseConfigured || !db) {
    throw new Error("Firestore is not initialized.");
  }
  try {
    const snap = await getDocs(
      query(collection(db, "institutionRequests"), orderBy("createdAt", "desc"))
    );
    return snap.docs.map((docSnap) => {
      const d = docSnap.data();
      return {
        requestId: docSnap.id,
        universityName: String(d.universityName || ""),
        contactEmail: String(d.contactEmail || ""),
        officialDomain: String(d.officialDomain || ""),
        requestedByUid: d.requestedByUid ? String(d.requestedByUid) : null,
        status: String(d.status || "PENDING_REVIEW"),
        rejectionReason: d.rejectionReason ? String(d.rejectionReason) : null,
        approvedUniversityId: d.approvedUniversityId ? String(d.approvedUniversityId) : null,
        createdAtMillis: toMillis(d.createdAt),
      };
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function saveUniversity(
  input: UpsertUniversityInput
): Promise<{ universityId: string; status: UniversityStatus }> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const actor = await getCurrentActorContext();
    const universityName = input.universityName.trim();
    const institutionCode = input.institutionCode.trim().toUpperCase();
    const universityId = input.universityId?.trim() || slugifyId(institutionCode || universityName);

    if (!universityId || !universityName || !institutionCode) {
      throw new Error("University ID, name, and institution code are required.");
    }

    const docRef = doc(db, "universities", universityId);
    const existing = await getDoc(docRef);
    const isActive = input.status === "ACTIVE";

    const docPayload: Record<string, unknown> = {
      universityId,
      name: universityName,
      universityName,
      institutionCode,
      officialEmailDomains: input.officialEmailDomains.map((d) => d.trim().toLowerCase()).filter(Boolean),
      logoUrl: input.logoUrl.trim(),
      website: input.website.trim(),
      country: input.country.trim(),
      state: input.state.trim(),
      city: input.city.trim(),
      address: input.address.trim(),
      contactEmail: input.contactEmail.trim(),
      contactPhone: input.contactPhone.trim(),
      status: input.status,
      isActive,
      verificationEnabled: input.verificationEnabled,
      updatedAt: serverTimestamp(),
      updatedByUid: actor.actorUid,
    };

    if (!existing.exists()) {
      docPayload.createdAt = serverTimestamp();
      docPayload.createdByUid = actor.actorUid;
    }

    await setDoc(docRef, docPayload, { merge: true });

    await recordAuditLog({
      action: existing.exists() ? "UNIVERSITY_UPDATED" : "UNIVERSITY_CREATED",
      targetType: "UNIVERSITY",
      targetId: universityId,
      universityId,
      summary: `${existing.exists() ? "Updated" : "Created"} university ${universityName} (${institutionCode})`,
    });

    return { universityId, status: input.status };
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function changeUniversityStatus(
  universityId: string,
  status: UniversityStatus,
  reason?: string
): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const actor = await getCurrentActorContext();
    const docRef = doc(db, "universities", universityId);
    const snap = await getDoc(docRef);
    if (!snap.exists()) {
      throw new Error("University not found.");
    }

    await updateDoc(docRef, {
      status,
      isActive: status === "ACTIVE",
      statusReason: reason?.trim() || null,
      updatedAt: serverTimestamp(),
      updatedByUid: actor.actorUid,
    });

    await recordAuditLog({
      action: `UNIVERSITY_${status}`,
      targetType: "UNIVERSITY",
      targetId: universityId,
      universityId,
      summary: `Changed status of ${String(snap.get("universityName") || universityId)} to ${status}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function reviewInstitutionRequest(payload: {
  requestId: string;
  decision: "APPROVE" | "REJECT";
  reason?: string;
  institutionCode?: string;
  universityName?: string;
  contactEmail?: string;
  officialDomain?: string;
}): Promise<{ universityId?: string; status: string }> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const actor = await getCurrentActorContext();
    const reqRef = doc(db, "institutionRequests", payload.requestId);
    const reqSnap = await getDoc(reqRef);
    if (!reqSnap.exists()) {
      throw new Error("Institution request not found.");
    }

    if (payload.decision === "REJECT") {
      await updateDoc(reqRef, {
        status: "REJECTED",
        rejectionReason: payload.reason?.trim() || "Request declined by platform administrator.",
        reviewedByUid: actor.actorUid,
        reviewedAt: serverTimestamp(),
      });

      await recordAuditLog({
        action: "INSTITUTION_REQUEST_REJECTED",
        targetType: "INSTITUTION_REQUEST",
        targetId: payload.requestId,
        summary: `Rejected onboarding request for ${String(reqSnap.get("universityName") || payload.requestId)}`,
      });

      return { status: "REJECTED" };
    }

    const uniName = (payload.universityName || String(reqSnap.get("universityName") || "")).trim();
    const code = (payload.institutionCode || slugifyId(uniName).slice(0, 8)).toUpperCase();
    const uniId = slugifyId(code || uniName);
    const domain = (payload.officialDomain || String(reqSnap.get("officialDomain") || "")).trim().toLowerCase();
    const contactEmail = (payload.contactEmail || String(reqSnap.get("contactEmail") || "")).trim();

    await setDoc(
      doc(db, "universities", uniId),
      {
        universityId: uniId,
        name: uniName,
        universityName: uniName,
        institutionCode: code,
        officialEmailDomains: domain ? [domain] : [],
        logoUrl: "",
        website: domain ? `https://${domain}` : "",
        country: "",
        state: "",
        city: "",
        address: "",
        contactEmail,
        contactPhone: "",
        status: "ACTIVE",
        isActive: true,
        verificationEnabled: true,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
        createdByUid: actor.actorUid,
      },
      { merge: true }
    );

    await updateDoc(reqRef, {
      status: "APPROVED",
      approvedUniversityId: uniId,
      reviewedByUid: actor.actorUid,
      reviewedAt: serverTimestamp(),
    });

    await recordAuditLog({
      action: "INSTITUTION_REQUEST_APPROVED",
      targetType: "INSTITUTION_REQUEST",
      targetId: payload.requestId,
      universityId: uniId,
      summary: `Approved onboarding request and created active university ${uniName} (${uniId})`,
    });

    return { universityId: uniId, status: "APPROVED" };
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}
