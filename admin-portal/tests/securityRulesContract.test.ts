import fs from "node:fs";
import path from "node:path";
import { describe, expect, it } from "vitest";

const firestoreRulesPath = path.resolve(__dirname, "../../Backend/firestore.rules");
const firebaseJsonPath = path.resolve(__dirname, "../../Backend/firebase.json");

describe("Backend Firebase Security Rules (Spark Plan contract)", () => {
  const firestoreRules = fs.readFileSync(firestoreRulesPath, "utf8");
  const firebaseJson = JSON.parse(fs.readFileSync(firebaseJsonPath, "utf8")) as Record<
    string,
    unknown
  >;

  it("deploys only free-tier Firestore rules and indexes in firebase.json", () => {
    expect(firebaseJson.firestore).toBeTruthy();
    expect(firebaseJson.storage).toBeUndefined();
    expect(firebaseJson.functions).toBeUndefined();
  });

  it("enforces authoritative Custom Claims for SUPER_ADMIN and UNIVERSITY_ADMIN", () => {
    expect(firestoreRules).toContain("request.auth.token.role == 'SUPER_ADMIN'");
    expect(firestoreRules).toContain("request.auth.token.role == 'UNIVERSITY_ADMIN'");
    expect(firestoreRules).toContain("request.auth.token.universityId == universityId");
  });

  it("prevents UNIVERSITY_ADMIN from altering university status or cross-tenant data", () => {
    expect(firestoreRules).toContain("affectedKeys().hasOnly([");
    expect(firestoreRules).toMatch(
      /match \/departments\/\{departmentId\}[\s\S]*request\.resource\.data\.universityId == universityId;/
    );
    expect(firestoreRules).toMatch(
      /match \/courses\/\{courseId\}[\s\S]*request\.resource\.data\.universityId == universityId;/
    );
    expect(firestoreRules).toMatch(
      /match \/faculty\/\{facultyId\}[\s\S]*request\.resource\.data\.universityId == universityId;/
    );
    expect(firestoreRules).toMatch(
      /match \/resources\/\{resourceId\}[\s\S]*request\.resource\.data\.universityId == universityId;/
    );
  });

  it("keeps auditLogs append-only and restricts adminProfiles/platformSettings to SUPER_ADMIN", () => {
    expect(firestoreRules).toMatch(/match \/adminProfiles\/\{adminUid\}[\s\S]*allow write: if isSuperAdmin\(\);/);
    expect(firestoreRules).toMatch(/match \/platformSettings\/\{settingId\}[\s\S]*allow read, write: if isSuperAdmin\(\);/);
    expect(firestoreRules).toMatch(/match \/auditLogs\/\{logId\}[\s\S]*allow update, delete: if false;/);
    expect(firestoreRules).toContain("request.resource.data.actorUid == request.auth.uid");
  });

  it("allows active universities to be browsed during pre-signup registration", () => {
    expect(firestoreRules).toMatch(
      /match \/universities\/\{universityId\}[\s\S]*allow read: if resource\.data\.isActive == true \|\| isSignedIn\(\);/
    );
  });

  it("prevents clients from self-creating university accounts or mutating protected fields", () => {
    expect(firestoreRules).toContain("match /directoryLookup/{lookupId}");
    expect(firestoreRules).toMatch(/match \/directoryLookup\/\{lookupId\}[\s\S]*allow get: if true;[\s\S]*allow list: if false;/);
    expect(firestoreRules).toContain("match /staff/{staffId}");
    expect(firestoreRules).toContain("match /semesters/{semesterId}");
    expect(firestoreRules).toContain("match /courseAssignments/{assignmentId}");
    expect(firestoreRules).toContain("resource.data.teacherId == request.auth.uid");
    expect(firestoreRules).toContain("!request.resource.data.diff(resource.data).affectedKeys().hasAny([");
  });

  it("protects official imported ERP subcollections as admin-write only and append-only sync logs", () => {
    expect(firestoreRules).toContain("isMatchingStudentRecord(universityId, recordStudentId)");
    expect(firestoreRules).toContain("match /importedStudents/{studentDocId}");
    expect(firestoreRules).toContain("match /enrollments/{enrollmentDocId}");
    expect(firestoreRules).toContain("match /attendanceRecords/{attendanceDocId}");
    expect(firestoreRules).toContain("match /academicAssignments/{assignmentDocId}");
    expect(firestoreRules).toContain("match /examResults/{resultDocId}");
    expect(firestoreRules).toContain("match /timetable/{slotDocId}");
    expect(firestoreRules).toContain("match /announcements/{announcementDocId}");
    expect(firestoreRules).toMatch(/match \/erpSyncLogs\/\{syncId\}[\s\S]*allow read, create: if isAdminForUniversity\(universityId\);[\s\S]*allow update, delete: if false;/);
    expect(firestoreRules).toMatch(/match \/erpSyncConflicts\/\{conflictId\}[\s\S]*allow read, write: if isAdminForUniversity\(universityId\);/);
  });

  it("restricts teacher academic writes to assigned courses and native CAMPUSFLOW records", () => {
    expect(firestoreRules).toContain("function isAssignedTeacherForCourse(universityId, courseId)");
    expect(firestoreRules).toContain("match /courseQuizzes/{quizId}");
    expect(firestoreRules).toContain("request.resource.data.source == 'CAMPUSFLOW'");
    expect(firestoreRules).toContain("resource.data.source == 'CAMPUSFLOW'");
  });

  it("isolates published university resources to active, verified, non-suspended members", () => {
    expect(firestoreRules).toContain("resource.data.isPublished == true");
    expect(firestoreRules).toContain("verificationStatus == 'VERIFIED'");
    expect(firestoreRules).toContain("universityAccessSuspended != true");
  });
});
