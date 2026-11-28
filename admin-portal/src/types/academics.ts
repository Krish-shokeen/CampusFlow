export type EntityStatus = "ACTIVE" | "INACTIVE";
export type RecordSource = "CAMPUSFLOW" | "EXTERNAL";

export interface Department {
  departmentId: string;
  universityId: string;
  departmentName: string;
  departmentCode: string;
  description: string;
  status: EntityStatus;
  source?: RecordSource;
  sourceSystem?: string;
  createdAtMillis: number;
}

export interface Course {
  courseId: string;
  universityId: string;
  departmentId: string;
  departmentName: string;
  courseName: string;
  courseCode: string;
  duration: string;
  semesterCount: number;
  description: string;
  assignedFacultyIds: string[];
  enrolledStudentUids: string[];
  status: EntityStatus;
  source?: RecordSource;
  sourceSystem?: string;
  createdAtMillis: number;
}

export interface FacultyMember {
  facultyId: string;
  fullName: string;
  email: string;
  employeeId: string;
  universityId: string;
  departmentId: string;
  departmentName: string;
  designation: string;
  assignedCourseIds: string[];
  status: EntityStatus;
  source?: RecordSource;
  sourceSystem?: string;
  authUid: string | null;
  createdAtMillis: number;
}

export interface Semester {
  semesterId: string;
  universityId: string;
  name: string;
  academicYear: string;
  termNumber: number;
  startDate: string;
  endDate: string;
  isCurrent: boolean;
  isActive: boolean;
  source?: RecordSource;
  sourceSystem?: string;
  createdAtMillis: number;
}

export type ResourceType =
  | "NOTICE"
  | "ANNOUNCEMENT"
  | "STUDY_MATERIAL"
  | "PDF"
  | "DOCUMENT"
  | "LINK"
  | "TIMETABLE";

export interface UniversityResource {
  resourceId: string;
  universityId: string;
  title: string;
  description: string;
  resourceType: ResourceType;
  fileUrl: string;
  storagePath: string;
  targetCourseIds: string[];
  targetDepartmentIds: string[];
  isPublished: boolean;
  publishedBy: string;
  createdAtMillis: number;
  updatedAtMillis: number;
}

export interface AuditLogEntry {
  id: string;
  actorUid: string;
  actorEmail: string;
  actorRole: string;
  action: string;
  targetType: string;
  targetId: string;
  universityId: string | null;
  summary: string;
  createdAtMillis: number;
}

export interface PlatformSettings {
  platformName: string;
  supportEmail: string;
  allowInstitutionOnboardingRequests: boolean;
  requireManualStudentVerification: boolean;
  maintenanceNotice: string;
}
