import {
  collection,
  doc,
  getDoc,
  getDocs,
  serverTimestamp,
  setDoc,
  updateDoc,
  writeBatch,
  type Timestamp,
} from "firebase/firestore";
import { db, isFirebaseConfigured } from "@/firebase/config";
import { getCurrentActorContext, recordAuditLog } from "@/services/auditHelper";
import type {
  Course,
  Department,
  EntityStatus,
  FacultyMember,
  RecordSource,
  Semester,
} from "@/types/academics";
import { mapFirebaseError } from "@/utils/errors";

function toMillis(value: unknown): number {
  if (typeof value === "number") return value;
  if (value && typeof value === "object" && "toMillis" in value) {
    return (value as Timestamp).toMillis();
  }
  return 0;
}

function parseSource(value: unknown): RecordSource {
  return value === "EXTERNAL" ? "EXTERNAL" : "CAMPUSFLOW";
}

export async function fetchDepartments(universityId: string): Promise<Department[]> {
  if (!isFirebaseConfigured || !db) throw new Error("Firestore is not initialized.");
  try {
    const snap = await getDocs(collection(db, "universities", universityId, "departments"));
    return snap.docs
      .map((d) => {
        const data = d.data();
        return {
          departmentId: String(data.departmentId || d.id),
          universityId: String(data.universityId || universityId),
          departmentName: String(data.departmentName || ""),
          departmentCode: String(data.departmentCode || ""),
          description: String(data.description || ""),
          status: (data.status === "INACTIVE" ? "INACTIVE" : "ACTIVE") as EntityStatus,
          source: parseSource(data.source),
          sourceSystem: data.sourceSystem ? String(data.sourceSystem) : undefined,
          createdAtMillis: toMillis(data.createdAt),
        };
      })
      .sort((a, b) => a.departmentName.localeCompare(b.departmentName));
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function saveDepartment(input: {
  universityId: string;
  departmentId?: string;
  departmentName: string;
  departmentCode: string;
  description: string;
  status: EntityStatus;
}): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const actor = await getCurrentActorContext();
    const deptCol = collection(db, "universities", input.universityId, "departments");
    const docRef = input.departmentId ? doc(deptCol, input.departmentId) : doc(deptCol);
    const existing = input.departmentId ? await getDoc(docRef) : null;

    await setDoc(
      docRef,
      {
        departmentId: docRef.id,
        universityId: input.universityId,
        departmentName: input.departmentName.trim(),
        departmentCode: input.departmentCode.trim().toUpperCase(),
        description: input.description.trim(),
        status: input.status,
        ...(existing?.exists()
          ? {}
          : {
              source: "CAMPUSFLOW",
              createdAt: serverTimestamp(),
              createdByUid: actor.actorUid,
            }),
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );

    await recordAuditLog({
      action: existing?.exists() ? "DEPARTMENT_UPDATED" : "DEPARTMENT_CREATED",
      targetType: "DEPARTMENT",
      targetId: docRef.id,
      universityId: input.universityId,
      summary: `${existing?.exists() ? "Updated" : "Created"} department ${input.departmentName.trim()}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function fetchCourses(universityId: string): Promise<Course[]> {
  if (!isFirebaseConfigured || !db) throw new Error("Firestore is not initialized.");
  try {
    const snap = await getDocs(collection(db, "universities", universityId, "courses"));
    return snap.docs
      .map((d) => {
        const data = d.data();
        return {
          courseId: String(data.courseId || d.id),
          universityId: String(data.universityId || universityId),
          departmentId: String(data.departmentId || ""),
          departmentName: String(data.departmentName || ""),
          courseName: String(data.courseName || ""),
          courseCode: String(data.courseCode || ""),
          duration: String(data.duration || ""),
          semesterCount: Number(data.semesterCount || 8),
          description: String(data.description || ""),
          assignedFacultyIds: Array.isArray(data.assignedFacultyIds)
            ? data.assignedFacultyIds.map(String)
            : [],
          enrolledStudentUids: Array.isArray(data.enrolledStudentUids)
            ? data.enrolledStudentUids.map(String)
            : [],
          status: (data.status === "INACTIVE" ? "INACTIVE" : "ACTIVE") as EntityStatus,
          source: parseSource(data.source),
          sourceSystem: data.sourceSystem ? String(data.sourceSystem) : undefined,
          createdAtMillis: toMillis(data.createdAt),
        };
      })
      .sort((a, b) => a.courseName.localeCompare(b.courseName));
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function saveCourse(input: {
  universityId: string;
  courseId?: string;
  departmentId: string;
  courseName: string;
  courseCode: string;
  duration: string;
  semesterCount: number;
  description: string;
  status: EntityStatus;
}): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const actor = await getCurrentActorContext();
    let departmentName = "";
    if (input.departmentId) {
      const deptSnap = await getDoc(
        doc(db, "universities", input.universityId, "departments", input.departmentId)
      );
      if (deptSnap.exists()) {
        departmentName = String(deptSnap.get("departmentName") || "");
      }
    }

    const courseCol = collection(db, "universities", input.universityId, "courses");
    const docRef = input.courseId ? doc(courseCol, input.courseId) : doc(courseCol);
    const existing = input.courseId ? await getDoc(docRef) : null;

    await setDoc(
      docRef,
      {
        courseId: docRef.id,
        universityId: input.universityId,
        departmentId: input.departmentId,
        departmentName,
        courseName: input.courseName.trim(),
        courseCode: input.courseCode.trim().toUpperCase(),
        duration: input.duration.trim(),
        semesterCount: Number(input.semesterCount) || 8,
        description: input.description.trim(),
        status: input.status,
        ...(existing?.exists()
          ? {}
          : {
              source: "CAMPUSFLOW",
              assignedFacultyIds: [],
              enrolledStudentUids: [],
              createdAt: serverTimestamp(),
              createdByUid: actor.actorUid,
            }),
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );

    await recordAuditLog({
      action: existing?.exists() ? "COURSE_UPDATED" : "COURSE_CREATED",
      targetType: "COURSE",
      targetId: docRef.id,
      universityId: input.universityId,
      summary: `${existing?.exists() ? "Updated" : "Created"} course ${input.courseCode.trim().toUpperCase()}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function assignCourseParticipants(input: {
  universityId: string;
  courseId: string;
  facultyIds: string[];
  studentUids: string[];
}): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const courseRef = doc(db, "universities", input.universityId, "courses", input.courseId);
    const courseSnap = await getDoc(courseRef);
    if (!courseSnap.exists()) throw new Error("Course not found.");

    const facultySnap = await getDocs(collection(db, "universities", input.universityId, "faculty"));
    const facultySet = new Set(input.facultyIds);

    const batch = writeBatch(db);
    batch.update(courseRef, {
      assignedFacultyIds: input.facultyIds,
      enrolledStudentUids: input.studentUids,
      updatedAt: serverTimestamp(),
    });

    for (const fDoc of facultySnap.docs) {
      const currentCourses: string[] = Array.isArray(fDoc.get("assignedCourseIds"))
        ? fDoc.get("assignedCourseIds").map(String)
        : [];
      const shouldHave = facultySet.has(fDoc.id);
      const hasNow = currentCourses.includes(input.courseId);
      if (shouldHave !== hasNow) {
        const nextCourses = shouldHave
          ? [...currentCourses, input.courseId]
          : currentCourses.filter((id) => id !== input.courseId);
        batch.update(fDoc.ref, { assignedCourseIds: nextCourses, updatedAt: serverTimestamp() });
      }
    }

    await batch.commit();

    await recordAuditLog({
      action: "COURSE_PARTICIPANTS_ASSIGNED",
      targetType: "COURSE",
      targetId: input.courseId,
      universityId: input.universityId,
      summary: `Assigned ${input.facultyIds.length} faculty and ${input.studentUids.length} students to ${String(
        courseSnap.get("courseCode") || input.courseId
      )}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function fetchFaculty(universityId: string): Promise<FacultyMember[]> {
  if (!isFirebaseConfigured || !db) throw new Error("Firestore is not initialized.");
  try {
    const snap = await getDocs(collection(db, "universities", universityId, "faculty"));
    return snap.docs
      .map((d) => {
        const data = d.data();
        return {
          facultyId: String(data.facultyId || d.id),
          fullName: String(data.fullName || ""),
          email: String(data.email || ""),
          employeeId: String(data.employeeId || ""),
          universityId: String(data.universityId || universityId),
          departmentId: String(data.departmentId || ""),
          departmentName: String(data.departmentName || ""),
          designation: String(data.designation || "Faculty"),
          assignedCourseIds: Array.isArray(data.assignedCourseIds)
            ? data.assignedCourseIds.map(String)
            : [],
          status: (data.status === "INACTIVE" ? "INACTIVE" : "ACTIVE") as EntityStatus,
          source: parseSource(data.source),
          sourceSystem: data.sourceSystem ? String(data.sourceSystem) : undefined,
          authUid: data.authUid ? String(data.authUid) : null,
          createdAtMillis: toMillis(data.createdAt),
        };
      })
      .sort((a, b) => a.fullName.localeCompare(b.fullName));
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function saveFacultyMember(input: {
  universityId: string;
  facultyId?: string;
  fullName: string;
  email: string;
  employeeId: string;
  departmentId: string;
  designation: string;
  status: EntityStatus;
}): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const actor = await getCurrentActorContext();
    let departmentName = "";
    if (input.departmentId) {
      const deptSnap = await getDoc(
        doc(db, "universities", input.universityId, "departments", input.departmentId)
      );
      if (deptSnap.exists()) {
        departmentName = String(deptSnap.get("departmentName") || "");
      }
    }

    const facCol = collection(db, "universities", input.universityId, "faculty");
    const docRef = input.facultyId ? doc(facCol, input.facultyId) : doc(facCol);
    const existing = input.facultyId ? await getDoc(docRef) : null;

    await setDoc(
      docRef,
      {
        facultyId: docRef.id,
        universityId: input.universityId,
        fullName: input.fullName.trim(),
        email: input.email.trim().toLowerCase(),
        employeeId: input.employeeId.trim(),
        departmentId: input.departmentId,
        departmentName,
        designation: input.designation.trim() || "Faculty",
        status: input.status,
        ...(existing?.exists()
          ? {}
          : {
              source: "CAMPUSFLOW",
              assignedCourseIds: [],
              authUid: null,
              createdAt: serverTimestamp(),
              createdByUid: actor.actorUid,
            }),
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );

    await recordAuditLog({
      action: existing?.exists() ? "FACULTY_UPDATED" : "FACULTY_CREATED",
      targetType: "FACULTY",
      targetId: docRef.id,
      universityId: input.universityId,
      summary: `${existing?.exists() ? "Updated" : "Added"} faculty member ${input.fullName.trim()}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function toggleFacultyStatus(
  universityId: string,
  facultyId: string,
  status: EntityStatus
): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const docRef = doc(db, "universities", universityId, "faculty", facultyId);
    const snap = await getDoc(docRef);
    if (!snap.exists()) throw new Error("Faculty record not found.");

    await updateDoc(docRef, {
      status,
      updatedAt: serverTimestamp(),
    });

    await recordAuditLog({
      action: status === "ACTIVE" ? "FACULTY_ACTIVATED" : "FACULTY_DEACTIVATED",
      targetType: "FACULTY",
      targetId: facultyId,
      universityId,
      summary: `Set status of faculty ${String(snap.get("fullName") || facultyId)} to ${status}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function fetchSemesters(universityId: string): Promise<Semester[]> {
  if (!isFirebaseConfigured || !db) throw new Error("Firestore is not initialized.");
  try {
    const snap = await getDocs(collection(db, "universities", universityId, "semesters"));
    return snap.docs
      .map((d) => {
        const data = d.data();
        return {
          semesterId: String(data.semesterId || d.id),
          universityId: String(data.universityId || universityId),
          name: String(data.name || d.id),
          academicYear: String(data.academicYear || ""),
          termNumber: Number(data.termNumber || 1),
          startDate: String(data.startDate || ""),
          endDate: String(data.endDate || ""),
          isCurrent: Boolean(data.isCurrent),
          isActive: data.isActive !== false,
          source: parseSource(data.source),
          sourceSystem: data.sourceSystem ? String(data.sourceSystem) : undefined,
          createdAtMillis: toMillis(data.createdAt),
        };
      })
      .sort((a, b) => a.termNumber - b.termNumber || a.name.localeCompare(b.name));
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}

export async function saveSemester(input: {
  universityId: string;
  semesterId?: string;
  name: string;
  academicYear: string;
  termNumber: number;
  startDate: string;
  endDate: string;
  isCurrent: boolean;
  isActive: boolean;
}): Promise<void> {
  if (!db) throw new Error("Firestore is not initialized.");
  try {
    const actor = await getCurrentActorContext();
    const semCol = collection(db, "universities", input.universityId, "semesters");
    const docRef = input.semesterId ? doc(semCol, input.semesterId) : doc(semCol);
    const existing = input.semesterId ? await getDoc(docRef) : null;

    await setDoc(
      docRef,
      {
        semesterId: docRef.id,
        universityId: input.universityId,
        name: input.name.trim(),
        academicYear: input.academicYear.trim(),
        termNumber: Number(input.termNumber) || 1,
        startDate: input.startDate.trim(),
        endDate: input.endDate.trim(),
        isCurrent: Boolean(input.isCurrent),
        isActive: Boolean(input.isActive),
        ...(existing?.exists()
          ? {}
          : {
              source: "CAMPUSFLOW",
              createdAt: serverTimestamp(),
              createdByUid: actor.actorUid,
            }),
        updatedAt: serverTimestamp(),
      },
      { merge: true }
    );

    await recordAuditLog({
      action: existing?.exists() ? "SEMESTER_UPDATED" : "SEMESTER_CREATED",
      targetType: "SEMESTER",
      targetId: docRef.id,
      universityId: input.universityId,
      summary: `${existing?.exists() ? "Updated" : "Created"} semester ${input.name.trim()}`,
    });
  } catch (error) {
    throw new Error(mapFirebaseError(error));
  }
}
