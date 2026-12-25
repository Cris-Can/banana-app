import * as admin from "firebase-admin";
import { onCall, HttpsError } from "firebase-functions/v2/https";

function getDb() {
  return admin.firestore();
}

export const repairCorruptedConversations = onCall({ invoker: "private" }, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Must be authenticated");

  const db = getDb();
  const callerDoc = await db.collection("users").doc(uid).get();
  const userRecord = await admin.auth().getUser(uid);
  if (userRecord.customClaims?.admin !== true && (!callerDoc.exists || callerDoc.data()?.admin !== true)) {
    throw new HttpsError("permission-denied", "Solo administradores pueden ejecutar esta funcion.");
  }

  const targetUid = request.data.uid as string | undefined;
  const cleanUid = targetUid || uid;

  try {
    const snapshot = await db.collection("conversations").get();
    const allConvs = snapshot.docs;
    let removed = 0;
    let migrated = 0;
    let errors = 0;
    let fixedType = 0;

    for (const doc of allConvs) {
      const data = doc.data();
      const participants = data?.participants as any;
      const docId = doc.id;

      // Skip docs where the user is not a participant
      const userInParticipants = Array.isArray(participants) && participants.includes(cleanUid);

      if (!userInParticipants) continue;

      // Fix: lastMessageTimestamp debe ser número, no Timestamp
      if (data?.lastMessageTimestamp != null && typeof data.lastMessageTimestamp !== "number") {
        try {
          const ts = data.lastMessageTimestamp;
          // Convertir Timestamp a milliseconds number
          if (typeof ts.toMillis === "function") {
            await doc.ref.update({ lastMessageTimestamp: ts.toMillis() });
            fixedType++;
            console.log(`repairCorruptedConversations: fixed lastMessageTimestamp type in ${docId}`);
          }
        } catch (e) {
          console.error(`repairCorruptedConversations: error fixing type in ${docId}:`, e);
          errors++;
        }
      }

      // Los IDs legacy "conv_*" son válidos mientras el doc sea legible por el
      // usuario; la fusión de duplicados se hace sin borrar mensajes.
      // Caso: participantes inválidos (array vacío, elementos no string, etc.)
      const validParticipants = Array.isArray(participants) &&
        participants.length > 0 &&
        participants.every((p: any) => typeof p === "string" && p.length > 0);
      if (!validParticipants) {
        try {
          await doc.ref.delete();
          removed++;
          console.log(`repairCorruptedConversations: removed ${docId} (invalid participants)`);
        } catch (e) {
          console.error(`repairCorruptedConversations: error deleting ${docId}:`, e);
          errors++;
        }
      }
    }

    return {
      success: true,
      removed,
      migrated,
      errors,
      fixedType,
      message: `Cleaned up ${removed} corrupted, migrated ${migrated}, fixed type ${fixedType}, errors ${errors}`
    };
  } catch (error: any) {
    console.error("repairCorruptedConversations error:", error);
    throw new HttpsError("internal", "Failed to repair conversations");
  }
});

/**
 * Elimina una conversación completa del lado servidor (Admin SDK).
 * Solo un participante de la conversación puede ejecutarla.
 * Permite cerrar allow delete en conversations y messages en firestore.rules.
 */
export const deleteConversationSecure = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");

  const conversationId = request.data?.conversationId;
  if (typeof conversationId !== "string" || conversationId.trim().length === 0) {
    throw new HttpsError("invalid-argument", "conversationId requerido.");
  }

  const db = getDb();
  const convRef = db.collection("conversations").doc(conversationId.trim());
  const convDoc = await convRef.get();
  if (!convDoc.exists) {
    throw new HttpsError("not-found", "Conversación no encontrada.");
  }

  const participants = convDoc.data()?.participants;
  if (!Array.isArray(participants) || !participants.includes(uid)) {
    throw new HttpsError("permission-denied", "No eres participante de esta conversación.");
  }

  try {
    let deletedMessages = 0;
    let lastDoc: admin.firestore.QueryDocumentSnapshot | null = null;

    do {
      let query = convRef.collection("messages")
        .orderBy(admin.firestore.FieldPath.documentId())
        .limit(400);
      if (lastDoc) {
        query = query.startAfter(lastDoc);
      }
      const snapshot = await query.get();
      if (snapshot.empty) break;

      const batch = db.batch();
      snapshot.docs.forEach((doc) => batch.delete(doc.ref));
      await batch.commit();
      deletedMessages += snapshot.size;
      lastDoc = snapshot.size === 400 ? snapshot.docs[snapshot.docs.length - 1] : null;
    } while (lastDoc !== null);

    await convRef.delete();
    return { success: true, deletedMessages };
  } catch (error: unknown) {
    const message = error instanceof Error ? error.message : String(error);
    console.error("deleteConversationSecure error:", message);
    throw new HttpsError("internal", "No se pudo eliminar la conversación.");
  }
});
