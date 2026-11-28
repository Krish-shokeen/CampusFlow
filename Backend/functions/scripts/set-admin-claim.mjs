import admin from "firebase-admin";

/**
 * Local CLI script to assign the initial SUPER_ADMIN (or UNIVERSITY_ADMIN)
 * custom claim to an existing Firebase Auth user.
 *
 * Usage:
 *   set GOOGLE_APPLICATION_CREDENTIALS=path\to\service-account.json
 *   node scripts/set-admin-claim.mjs --email admin@campusflow.app --role SUPER_ADMIN
 *
 * NEVER commit service account JSON files or run admin SDK credentials in the browser.
 */
function parseArgs(argv) {
  const args = {};
  for (let i = 0; i < argv.length; i += 2) {
    const key = argv[i]?.replace(/^--/, "");
    const val = argv[i + 1];
    if (key && val) args[key] = val;
  }
  return args;
}

const { email, role, universityId } = parseArgs(process.argv.slice(2));

if (!email || !role || !["SUPER_ADMIN", "UNIVERSITY_ADMIN"].includes(role)) {
  console.error(
    "Usage: node scripts/set-admin-claim.mjs --email <email> --role <SUPER_ADMIN|UNIVERSITY_ADMIN> [--universityId <id>]"
  );
  process.exit(1);
}

if (role === "UNIVERSITY_ADMIN" && !universityId) {
  console.error("--universityId is required when --role is UNIVERSITY_ADMIN");
  process.exit(1);
}

admin.initializeApp({
  credential: admin.credential.applicationDefault(),
});

const user = await admin.auth().getUserByEmail(email);
const claims =
  role === "SUPER_ADMIN"
    ? { role: "SUPER_ADMIN" }
    : { role: "UNIVERSITY_ADMIN", universityId };

await admin.auth().setCustomUserClaims(user.uid, claims);

await admin
  .firestore()
  .collection("adminProfiles")
  .doc(user.uid)
  .set(
    {
      uid: user.uid,
      email: user.email || email,
      fullName: user.displayName || email.split("@")[0],
      role,
      universityId: universityId || null,
      isActive: true,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

console.log(`Assigned ${role} claim to ${user.email} (${user.uid}).`);
process.exit(0);


