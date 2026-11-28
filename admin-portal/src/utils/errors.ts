import { FirebaseError } from "firebase/app";

export function mapFirebaseError(error: unknown): string {
  if (error instanceof FirebaseError) {
    switch (error.code) {
      case "auth/invalid-credential":
      case "auth/wrong-password":
      case "auth/user-not-found":
        return "Invalid administrator email or password.";
      case "auth/invalid-email":
        return "Please enter a valid email address.";
      case "auth/user-disabled":
        return "This administrator account has been disabled.";
      case "auth/too-many-requests":
        return "Too many sign-in attempts. Please wait a few minutes and try again.";
      case "auth/network-request-failed":
        return "Network unavailable. Check your internet connection and retry.";
      case "permission-denied":
        return "You do not have permission to access this resource.";
      case "unavailable":
      case "deadline-exceeded":
        return "Cloud Firestore is temporarily unavailable. Please try again shortly.";
      default:
        return error.message || "A Firebase error occurred. Please try again.";
    }
  }
  if (error instanceof Error) {
    return error.message;
  }
  return "An unexpected error occurred. Please try again.";
}
