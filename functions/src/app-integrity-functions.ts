import * as admin from "firebase-admin";
import { onCall, HttpsError } from "firebase-functions/v2/https";

const db = admin.firestore();
const BOOST_DURATION_MS = 24 * 60 * 60 * 1000;

function assertString(value: unknown, field: string): string {
  if (typeof value !== "string" || !value.trim()) {
    throw new HttpsError("invalid-argument", `${field} es requerido.`);
  }
  return value;
}

/**
 * Destaca un evento durante 24 horas descontando 1 crédito de calificación
 * de forma atómica en el servidor. Solo el creador del evento puede usarlo.
 */
export const boostEventWithCredit = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");

  const eventId = assertString(request.data?.eventId, "eventId");
  const now = Date.now();

  try {
    const result = await db.runTransaction(async (tx) => {
      const eventRef = db.collection("events").doc(eventId);
      const userRef = db.collection("users").doc(uid);
      const [eventDoc, userDoc] = await Promise.all([tx.get(eventRef), tx.get(userRef)]);

      if (!eventDoc.exists) throw new HttpsError("not-found", "Evento no encontrado.");
      if (!userDoc.exists) throw new HttpsError("not-found", "Usuario no encontrado.");

      const event = eventDoc.data() || {};
      if (event.creatorId !== uid) {
        throw new HttpsError("permission-denied", "Solo el creador puede destacar el evento.");
      }
      if (event.status !== "OPEN") {
        throw new HttpsError("failed-precondition", "Solo puedes destacar eventos abiertos.");
      }
      if (typeof event.boostExpiry === "number" && event.boostExpiry > now) {
        throw new HttpsError("failed-precondition", "El evento ya está destacado.");
      }

      const user = userDoc.data() || {};
      const credits = typeof user.ratingCredits === "number" ? user.ratingCredits : 0;
      const expiry = typeof user.ratingCreditsExpiry === "number" ? user.ratingCreditsExpiry : 0;
      if (credits <= 0 || expiry <= now) {
        throw new HttpsError("failed-precondition", "No tienes créditos suficientes.");
      }

      const boostExpiry = now + BOOST_DURATION_MS;
      const privateRef = userRef.collection("private").doc("data");
      tx.update(userRef, { ratingCredits: credits - 1 });
      tx.set(privateRef, { ratingCredits: credits - 1 }, { merge: true });
      tx.update(eventRef, {
        isBoosted: true,
        boostExpiry,
        boostedAt: now,
        boostedBy: uid,
      });

      return { boostExpiry, remainingCredits: credits - 1 };
    });

    return { success: true, ...result };
  } catch (error) {
    if (error instanceof HttpsError) throw error;
    console.error("boostEventWithCredit error:", error);
    throw new HttpsError("internal", "No se pudo destacar el evento.");
  }
});

/**
 * Marca una calificación propia como anónima descontando 1 crédito,
 * validando propiedad del rating, créditos vigentes y estado actual.
 */
export const anonymizeRatingSecure = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");

  const ratingId = assertString(request.data?.ratingId, "ratingId");
  const now = Date.now();

  try {
    await db.runTransaction(async (tx) => {
      const ratingRef = db.collection("ratings").doc(ratingId);
      const userRef = db.collection("users").doc(uid);
      const [ratingDoc, userDoc] = await Promise.all([tx.get(ratingRef), tx.get(userRef)]);

      if (!ratingDoc.exists) throw new HttpsError("not-found", "Calificación no encontrada.");
      if (!userDoc.exists) throw new HttpsError("not-found", "Usuario no encontrado.");

      const rating = ratingDoc.data() || {};
      if (rating.fromUserId !== uid) {
        throw new HttpsError("permission-denied", "No eres el dueño de esta calificación.");
      }
      if (rating.isAnonymous === true) {
        throw new HttpsError("failed-precondition", "La calificación ya es anónima.");
      }

      const user = userDoc.data() || {};
      const credits = typeof user.ratingCredits === "number" ? user.ratingCredits : 0;
      const expiry = typeof user.ratingCreditsExpiry === "number" ? user.ratingCreditsExpiry : 0;
      if (credits <= 0 || expiry <= now) {
        throw new HttpsError("failed-precondition", "No hay créditos suficientes.");
      }

      const privateRef = userRef.collection("private").doc("data");
      tx.update(userRef, { ratingCredits: credits - 1 });
      tx.set(privateRef, { ratingCredits: credits - 1 }, { merge: true });
      tx.update(ratingRef, { isAnonymous: true });
    });

    return { success: true };
  } catch (error) {
    if (error instanceof HttpsError) throw error;
    console.error("anonymizeRatingSecure error:", error);
    throw new HttpsError("internal", "No se pudo ocultar la calificación.");
  }
});

/**
 * Revela el autor de una calificación para el usuario que paga el crédito.
 * Valida que el rating exista, no sea anónimo (el autor no pidió ocultarse),
 * no haya sido revelado antes por este usuario y que los créditos estén vigentes.
 */
export const revealRatingSecure = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");

  const ratingId = assertString(request.data?.ratingId, "ratingId");
  const now = Date.now();

  try {
    await db.runTransaction(async (tx) => {
      const ratingRef = db.collection("ratings").doc(ratingId);
      const userRef = db.collection("users").doc(uid);
      const [ratingDoc, userDoc] = await Promise.all([tx.get(ratingRef), tx.get(userRef)]);

      if (!ratingDoc.exists) throw new HttpsError("not-found", "Calificación no encontrada.");
      if (!userDoc.exists) throw new HttpsError("not-found", "Usuario no encontrado.");

      const rating = ratingDoc.data() || {};
      if (rating.isAnonymous === true) {
        throw new HttpsError("failed-precondition", "El usuario decidió permanecer anónimo.");
      }

      const user = userDoc.data() || {};
      const credits = typeof user.ratingCredits === "number" ? user.ratingCredits : 0;
      const expiry = typeof user.ratingCreditsExpiry === "number" ? user.ratingCreditsExpiry : 0;
      if (credits <= 0 || expiry <= now) {
        throw new HttpsError("failed-precondition", "No hay créditos suficientes.");
      }

      const revealed: string[] = Array.isArray(user.revealedRatingIds)
        ? user.revealedRatingIds.filter((id: unknown): id is string => typeof id === "string")
        : [];
      if (revealed.includes(ratingId)) {
        throw new HttpsError("failed-precondition", "Ya revelaste esta calificación.");
      }

      const privateRef = userRef.collection("private").doc("data");
      tx.update(userRef, {
        ratingCredits: credits - 1,
        revealedRatingIds: admin.firestore.FieldValue.arrayUnion(ratingId),
      });
      tx.set(privateRef, {
        ratingCredits: credits - 1,
        revealedRatingIds: admin.firestore.FieldValue.arrayUnion(ratingId),
      }, { merge: true });
    });

    return { success: true };
  } catch (error) {
    if (error instanceof HttpsError) throw error;
    console.error("revealRatingSecure error:", error);
    throw new HttpsError("internal", "No se pudo revelar la calificación.");
  }
});

function toMillis(value: unknown): number {
  if (typeof value === "number" && Number.isFinite(value)) return value;
  if (
    value !== null &&
    typeof value === "object" &&
    typeof (value as { toMillis?: unknown }).toMillis === "function"
  ) {
    return (value as { toMillis: () => number }).toMillis();
  }
  return 0;
}

function messageSignature(data: admin.firestore.DocumentData): string {
  return [
    data.senderId || "",
    toMillis(data.timestamp),
    data.content || "",
    data.audioUrl || "",
    data.replyToId || "",
  ].join("|");
}

/**
 * Fusiona conversaciones duplicadas del usuario autenticado.
 * Conserva como keeper la conversación más reciente y mueve los mensajes
 * de los duplicados antes de eliminar el documento duplicado.
 * Reemplaza la migración cliente que ocultaba/eliminaba conversaciones "conv_".
 */
export const mergeDuplicateConversations = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");

  try {
    const snapshot = await db
      .collection("conversations")
      .where("participants", "array-contains", uid)
      .get();

    const groups = new Map<string, admin.firestore.QueryDocumentSnapshot[]>();
    for (const doc of snapshot.docs) {
      const data = doc.data() || {};
      const participants = Array.isArray(data.participants)
        ? data.participants.filter((p: unknown): p is string => typeof p === "string" && p.length > 0)
        : [];
      const unique = Array.from(new Set(participants)).sort();
      if (unique.length < 2 || !unique.includes(uid)) continue;
      const key = unique.join("|");
      const list = groups.get(key) || [];
      list.push(doc);
      groups.set(key, list);
    }

    let merged = 0;
    let movedMessages = 0;
    let errors = 0;

    for (const docs of groups.values()) {
      if (docs.length <= 1) continue;

      const sorted = [...docs].sort(
        (a, b) => toMillis(b.get("lastMessageTimestamp")) - toMillis(a.get("lastMessageTimestamp"))
      );
      const keeper = sorted[0];
      const keeperRef = keeper.ref;

      try {
        const keeperMsgs = await keeperRef.collection("messages").get();
        const existingIds = new Set<string>();
        const existingSignatures = new Set<string>();
        for (const m of keeperMsgs.docs) {
          existingIds.add(m.id);
          existingSignatures.add(messageSignature(m.data()));
        }

        let keeperLatestTs = toMillis(keeper.get("lastMessageTimestamp"));
        let keeperLatestMessage: admin.firestore.DocumentData | null = null;

        for (const dup of [...sorted.slice(1)]) {
          try {
            // Se eliminan los mensajes movidos en cada lote; repetir hasta vaciar.
            for (let guard = 0; guard < 200; guard++) {
              const page = await dup.ref.collection("messages").limit(200).get();
              if (page.empty) break;

              const batch = db.batch();
              let added = 0;
              for (const msgDoc of page.docs) {
                const data = msgDoc.data();
                const sig = messageSignature(data);
                if (!existingIds.has(msgDoc.id) && !existingSignatures.has(sig)) {
                  const targetRef = keeperRef.collection("messages").doc(msgDoc.id);
                  batch.set(targetRef, data);
                  existingIds.add(msgDoc.id);
                  existingSignatures.add(sig);
                  added++;
                  const ts = toMillis(data.timestamp);
                  if (ts > keeperLatestTs) {
                    keeperLatestTs = ts;
                    keeperLatestMessage = data;
                  }
                }
                batch.delete(msgDoc.ref);
              }
              await batch.commit();
              movedMessages += added;
            }

            await dup.ref.delete();
            merged++;
          } catch (e) {
            errors++;
            console.error(`mergeDuplicateConversations: error merging ${dup.id} into ${keeper.id}:`, e);
          }
        }

        if (keeperLatestMessage) {
          const display = keeperLatestMessage.audioUrl
            ? "🎤 Mensaje de audio"
            : (keeperLatestMessage.content || "");
          await keeperRef.update({
            lastMessage: display,
            lastMessageSenderId: keeperLatestMessage.senderId || "",
            lastMessageTimestamp: keeperLatestTs,
          });
        }
      } catch (e) {
        errors++;
        console.error(`mergeDuplicateConversations: error processing keeper ${keeper.id}:`, e);
      }
    }

    return { success: true, merged, movedMessages, errors };
  } catch (error) {
    console.error("mergeDuplicateConversations error:", error);
    throw new HttpsError("internal", "No se pudieron fusionar las conversaciones.");
  }
});
