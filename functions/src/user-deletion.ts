import * as admin from "firebase-admin";
import { onCall, HttpsError } from "firebase-functions/v2/https";

const db = admin.firestore();
const bucket = admin.storage().bucket();

/**
 * =====================================================
 * 🗑️ ELIMINACIÓN DE CUENTA Y DATOS (GDPR / LGPD)
 * =====================================================
 * Elimina TODOS los datos del usuario de Firestore y Storage,
 * luego elimina la cuenta de Firebase Auth.
 * Solo el propio usuario puede eliminar su cuenta.
 * =====================================================
 */
export const deleteUserAccount = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Debe iniciar sesión para eliminar su cuenta.");
  }

  const uid = request.auth.uid;
  console.log(`[DELETE_ACCOUNT] User ${uid} requesting account deletion...`);

  try {
    // 1. Delete Firestore data in batches
    await deleteFirestoreData(uid);

    // 2. Delete Storage files
    await deleteStorageFiles(uid);

    // 3. Delete Firebase Auth user
    await admin.auth().deleteUser(uid);

    console.log(`[DELETE_ACCOUNT] Successfully deleted account for user ${uid}`);
    return { success: true, message: "Cuenta eliminada correctamente." };
  } catch (error: any) {
    console.error(`[DELETE_ACCOUNT] Error deleting account for ${uid}:`, error);
    throw new HttpsError("internal", "Error al eliminar la cuenta: " + error.message);
  }
});

/**
 * Deletes all Firestore data for a user across all collections.
 */
async function deleteFirestoreData(uid: string): Promise<void> {
  let totalDeleted = 0;

  // ── users/{uid} + subcollections ──
  totalDeleted += await deleteDocumentAndSubcollections(`users/${uid}`);

  // ── events (creator) ──
  totalDeleted += await deleteQueryBatch(
    db.collection("events").where("creatorId", "==", uid)
  );

  // ── ratings (from or to) ──
  totalDeleted += await deleteQueryBatch(
    db.collection("ratings").where("fromUserId", "==", uid)
  );
  totalDeleted += await deleteQueryBatch(
    db.collection("ratings").where("toUserId", "==", uid)
  );

  // ── notifications ──
  totalDeleted += await deleteQueryBatch(
    db.collection("notifications").where("userId", "==", uid)
  );

  // ── friend_requests ──
  totalDeleted += await deleteQueryBatch(
    db.collection("friend_requests").where("fromUserId", "==", uid)
  );
  totalDeleted += await deleteQueryBatch(
    db.collection("friend_requests").where("toUserId", "==", uid)
  );

  // ── friendships ──
  totalDeleted += await deleteQueryBatch(
    db.collection("friendships").where("userId1", "==", uid)
  );
  totalDeleted += await deleteQueryBatch(
    db.collection("friendships").where("userId2", "==", uid)
  );

  // ── reports ──
  totalDeleted += await deleteQueryBatch(
    db.collection("reports").where("reporterId", "==", uid)
  );

  // ── event_checkins ──
  totalDeleted += await deleteQueryBatch(
    db.collection("event_checkins").where("userId", "==", uid)
  );

  // ── encounters ──
  totalDeleted += await deleteQueryBatch(
    db.collection("encounters").where("userId1", "==", uid)
  );
  totalDeleted += await deleteQueryBatch(
    db.collection("encounters").where("userId2", "==", uid)
  );

  // ── rating_skips ──
  totalDeleted += await deleteQueryBatch(
    db.collection("rating_skips").where("userId", "==", uid)
  );

  // ── conversations (remove from participants) ──
  totalDeleted += await removeFromConversations(uid);

  // ── events where user is participant/collaborator (remove from arrays) ──
  totalDeleted += await removeFromEvents(uid);

  console.log(`[DELETE_ACCOUNT] Deleted ${totalDeleted} Firestore documents for ${uid}`);
}

/**
 * Deletes a document and all its subcollections.
 */
async function deleteDocumentAndSubcollections(docPath: string): Promise<number> {
  let count = 0;
  const docRef = db.doc(docPath);

  // Delete subcollections
  const subcollections = await docRef.listCollections();
  for (const subcol of subcollections) {
    count += await deleteQueryBatch(subcol);
  }

  // Delete the document itself
  await docRef.delete();
  count++;

  return count;
}

/**
 * Deletes all documents matching a query, respecting the 500 batch limit.
 */
async function deleteQueryBatch(query: admin.firestore.Query): Promise<number> {
  let totalDeleted = 0;
  let batch = db.batch();
  let countInBatch = 0;

  const snapshot = await query.get();

  for (const doc of snapshot.docs) {
    batch.delete(doc.ref);
    countInBatch++;
    totalDeleted++;

    if (countInBatch >= 500) {
      await batch.commit();
      batch = db.batch();
      countInBatch = 0;
    }
  }

  if (countInBatch > 0) {
    await batch.commit();
  }

  return totalDeleted;
}

/**
 * Removes user from conversations' participants arrays.
 */
async function removeFromConversations(uid: string): Promise<number> {
  let count = 0;
  const batch = db.batch();

  // Find conversations where user is a participant
  const snap = await db.collection("conversations")
    .where("participants", "array-contains", uid)
    .get();

  for (const doc of snap.docs) {
    batch.update(doc.ref, {
      participants: admin.firestore.FieldValue.arrayRemove(uid),
    });
    count++;
  }

  if (count > 0) {
    await batch.commit();
  }

  return count;
}

/**
 * Removes user from events' approvedParticipants, collaborators, pendingRequests arrays.
 */
async function removeFromEvents(uid: string): Promise<number> {
  let count = 0;

  // approvedParticipants
  const approved = await db.collection("events")
    .where("approvedParticipants", "array-contains", uid)
    .get();
  let batch = db.batch();
  let batchCount = 0;

  for (const doc of approved.docs) {
    batch.update(doc.ref, {
      approvedParticipants: admin.firestore.FieldValue.arrayRemove(uid),
    });
    batchCount++;
    count++;

    if (batchCount >= 500) {
      await batch.commit();
      batch = db.batch();
      batchCount = 0;
    }
  }

  // collaborators
  const collabs = await db.collection("events")
    .where("collaborators", "array-contains", uid)
    .get();

  for (const doc of collabs.docs) {
    batch.update(doc.ref, {
      collaborators: admin.firestore.FieldValue.arrayRemove(uid),
    });
    batchCount++;
    count++;

    if (batchCount >= 500) {
      await batch.commit();
      batch = db.batch();
      batchCount = 0;
    }
  }

  // pendingRequests (if stored as array of UIDs)
  const pending = await db.collection("events")
    .where("pendingRequests", "array-contains", uid)
    .get();

  for (const doc of pending.docs) {
    batch.update(doc.ref, {
      pendingRequests: admin.firestore.FieldValue.arrayRemove(uid),
    });
    batchCount++;
    count++;

    if (batchCount >= 500) {
      await batch.commit();
      batch = db.batch();
      batchCount = 0;
    }
  }

  if (batchCount > 0) {
    await batch.commit();
  }

  return count;
}

/**
 * Deletes all Storage files under users/{uid}/
 */
async function deleteStorageFiles(uid: string): Promise<number> {
  let count = 0;

  try {
    const [files] = await bucket.getFiles({ prefix: `users/${uid}/` });
    for (const file of files) {
      await file.delete();
      count++;
    }
    console.log(`[DELETE_ACCOUNT] Deleted ${count} storage files for ${uid}`);
  } catch (error) {
    console.warn(`[DELETE_ACCOUNT] Error deleting storage files for ${uid}:`, error);
  }

  // Also try to delete identity verification photos
  try {
    const [idFiles] = await bucket.getFiles({ prefix: `identity/${uid}/` });
    for (const file of idFiles) {
      await file.delete();
      count++;
    }
  } catch (error) {
    // Identity photos may not exist
  }

  return count;
}
