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

      // Caso 1: ID determinístico conv_ — siempre problemático, eliminar
      if (docId.startsWith("conv_")) {
        try {
          const msgsSnapshot = await doc.ref.collection("messages").get();
          if (!msgsSnapshot.empty) {
            const newDocRef = db.collection("conversations").doc();
            // Construir datos limpios, sin tipos Timestamp
            const newData: Record<string, any> = {};
            for (const [key, value] of Object.entries(data)) {
              if (value && typeof value === "object" && typeof value.toMillis === "function") {
                newData[key] = value.toMillis();
              } else {
                newData[key] = value;
              }
            }
            newData.id = newDocRef.id;
            // Asegurar que lastMessageTimestamp sea número
            if (typeof newData.lastMessageTimestamp !== "number") {
              newData.lastMessageTimestamp = Date.now();
            }
            await newDocRef.set(newData);

            const batch = db.batch();
            for (const msgDoc of msgsSnapshot.docs) {
              const newMsgRef = newDocRef.collection("messages").doc();
              batch.set(newMsgRef, msgDoc.data());
            }
            await batch.commit();
            migrated++;
          }

          await doc.ref.delete();
          removed++;
          console.log(`repairCorruptedConversations: removed ${docId}`);
        } catch (e) {
          console.error(`repairCorruptedConversations: error processing ${docId}:`, e);
          errors++;
        }
        continue;
      }

      // Caso 2: participantes inválidos (array vacío, elementos no string, etc.)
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
