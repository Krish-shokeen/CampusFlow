import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
  type Timestamp,
} from "firebase/firestore";
import { db, isFirebaseConfigured } from "@/firebase/config";
import { getCurrentActorContext, recordAuditLog } from "@/services/auditHelper";
import type { ResourceType, UniversityResource } from "@/types/academics";
import { mapFirebaseError } from "@/utils/errors";

function toMillis(value: unknown): number {
  if (typeof value === "number") return value;
  if (value && typeof value === "object" && "toMillis" in value) {
    return (value as Timestamp).toMillis();
  }
  return 0;
}

export async function fetchUniversityResources(
  universityId: string
): Promise<UniversityResource[]> {
  if (!isFirebaseConfigured || !db) throw new Error("Firestore is not initialized.");
  try {
    const snap = await getDocs(
      query(
        collection(db, "universities", universityId, "resources"),
        orderBy("createdAt", "desc")
      )
    );
    return snap.docs.map((d) => {
      const data = d.data();
      return {
        resourceId: String(data.resourceId || d.id),
        universityId: String(data.universityId || universityId),
        title: String(data.title || ""),
        description: String(data.description || ""),
        resourceType: (data.resourceType as ResourceType) || "NOTICE",
        fileUrl: String(data.fileUrl || ""),
        storagePath: String(data.storagePath || ""),
        targetCourseIds: Array.isArray(data.targetCourseIds)
          ? data.targetCourseIds.map(String)
          : [],
        targetDepartmentIds: Array.isArray(data.targetDepartmentIds)
          ? data.targetDepartmentIds.map(String)
          : [],
        isPublished: data.isPublished !== false,
        publishedBy: String(data.publishedBy || ""),
        createdAtMillis: toMillis(data.createdAt),
        updatedAtMillis: toMillis(data.updatedAt),
      };
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function saveUniversityResource(input: {
  universityId: string;
  resourceId?: string;
  title: string;
  description: string;
  resourceType: ResourceType;
  fileUrl: string;
  storagePath: string;
  targetCourseIds: string[];
  targetDepartmentIds: string[];
  isPublished: boolean;
}): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const actor = await getCurrentActorContext();
    const trimmedUrl = input.fileUrl.trim();
    if (trimmedUrl && !/^https?:\/\//i.test(trimmedUrl)) {
      throw new Error("Resource URL must start with https:// or http://");
    }

    const resCol = collection(db, "universities", input.universityId, "resources");
    const docRef = input.resourceId ? doc(resCol, input.resourceId) : doc(resCol);
    const existing = input.resourceId ? await getDoc(docRef) : null;

    await setDoc(
      docRef,
      {
        resourceId: docRef.id,
        universityId: input.universityId,
        title: input.title.trim(),
        description: input.description.trim(),
        resourceType: input.resourceType,
        fileUrl: trimmedUrl,
        storagePath: "",
        targetCourseIds: input.targetCourseIds,
        targetDepartmentIds: input.targetDepartmentIds,
        isPublished: input.isPublished,
        publishedBy: actor.actorEmail,
        ...(existing?.exists() ? {} : { createdAt: serverTimestamp(), createdByUid: actor.actorUid }),
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );

    await recordAuditLog({
      action: existing?.exists() ? "RESOURCE_UPDATED" : "RESOURCE_PUBLISHED",
      targetType: "RESOURCE",
      targetId: docRef.id,
      universityId: input.universityId,
      summary: `${existing?.exists() ? "Updated" : "Created"} resource: ${input.title.trim()}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function removeUniversityResource(
  universityId: string,
  resourceId: string
): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const docRef = doc(db, "universities", universityId, "resources", resourceId);
    const snap = await getDoc(docRef);
    const title = snap.exists() ? String(snap.get("title") || resourceId) : resourceId;

    await deleteDoc(docRef);

    await recordAuditLog({
      action: "RESOURCE_DELETED",
      targetType: "RESOURCE",
      targetId: resourceId,
      universityId,
      summary: `Deleted resource: ${title}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}
