import * as admin from "firebase-admin";
import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { checkRateLimit } from "./rateLimiter";



/**
 * 🧹 Helper to cleanup invalid FCM tokens
 */
async function cleanupInvalidToken(userId: string, error: any) {
  const adminCodes = [
    "messaging/registration-token-not-registered",
    "messaging/invalid-registration-token",
  ];

  if (error.code && adminCodes.includes(error.code)) {
    console.log(`Cleaning up invalid token for user ${userId} due to ${error.code}`);
    try {
      const userRef = admin.firestore().collection("users").doc(userId);
      const batch = admin.firestore().batch();
      batch.update(userRef, {
        fcmToken: admin.firestore.FieldValue.delete(),
      });
      batch.set(
        userRef.collection("private").doc("data"),
        { fcmToken: admin.firestore.FieldValue.delete() },
        { merge: true }
      );
      await batch.commit();
    } catch (e) {
      console.error(`Failed to delete token for ${userId}`, e);
    }
  }
}

/**
 * =====================================================
 * 🔔 EXISTENTE — ENVÍO DE PUSH AL CREAR NOTIFICACIÓN
 * =====================================================
 */
export const onNotificationCreated = onDocumentCreated(
  "notifications/{notificationId}",
  async (event) => {
    const snapshot = event.data;
    if (!snapshot) return;

    const notification = snapshot.data();
    const userId = notification.userId;

    const db = admin.firestore();
    const userRef = db.collection("users").doc(userId);
    const [userSnap, privateSnap] = await Promise.all([
      userRef.get(),
      userRef.collection("private").doc("data").get(),
    ]);

    if (!userSnap.exists) {
      console.log(`[PUSH_DIAG] Usuario no existe: ${userId}`);
      return;
    }

    const userData = userSnap.data();
    const privateToken = privateSnap.exists ? privateSnap.data()?.fcmToken : undefined;
    const fcmToken = privateToken || userData?.fcmToken;

    if (!fcmToken) {
      console.log(`[PUSH_DIAG] Usuario ${userId} (${userData?.nickname || "sin nick"}) NO tiene token FCM.`);
      return;
    }

    const notificationType = notification.type || "GENERIC";
    let channelId = "banana_channel_01";

    // 📺 CHANNEL MAPPING (Matching NotificationHelper.kt)
    switch (notificationType) {
      case "NEW_MESSAGE":
        channelId = "banana_messages";
        break;
      case "JOIN_REQUEST_SENT":
      case "JOIN_APPROVED":
      case "JOIN_REJECTED":
      case "RATING":
      case "RATING_REMINDER":
        channelId = "banana_reminders";
        break;
      case "EVENT_CREATED":
      case "EVENT_WALL_POST":
      case "EVENT_UPDATE":
      case "EVENT_CANCELLED":
      case "EVENT_CLOSED":
      case "REMOVED_FROM_EVENT":
      case "EVENT_MENTION":
      case "EVENT_SHARED":
      case "COLLABORATOR_INVITE":
      case "COLLABORATOR_ACCEPTED":
        channelId = "banana_channel_01";
        break;
    }

    const message = {
      token: fcmToken,
      notification: {
        title: notification.title,
        body: notification.message,
      },
      data: {
        eventId: notification.eventId ?? "",
        conversationId: notification.conversationId ?? notification.eventId ?? "",
        fromUserId: notification.fromUserId ?? "",
        type: notificationType,
        channelId: channelId,
      },
      android: {
        priority: "high" as const,
        notification: {
          channelId: channelId,
          sound: "default",
          // Sin clickAction → Android abre la app automáticamente al tocar la notificación
        }
      },
      apns: {
        payload: {
          aps: {
            contentAvailable: true,
            sound: "default"
          }
        }
      }
    };

    try {
      await admin.messaging().send(message);
      console.log(`[PUSH_DIAG] Enviado ok a ${userId}. Tipo: ${notificationType}. Canal: ${channelId}`);
    } catch (e: any) {
      console.error(`[PUSH_DIAG] Error en ${userId}:`, e);
      await cleanupInvalidToken(userId, e);
    }
  }
);

/**
 * =====================================================
 * 🧹 SCHEDULED: CLEANUP ORPHANED FCM TOKENS
 * =====================================================
 */
export const cleanupOrphanedTokens = onSchedule(
  { schedule: "every 24 hours", timeZone: "America/Santiago" },
  async () => {
    const db = admin.firestore();
    console.log("[TOKEN_CLEANUP] Starting orphaned token cleanup...");

    const INVALID_CODES = [
      "messaging/registration-token-not-registered",
      "messaging/invalid-registration-token",
    ];
    const BATCH_SIZE = 500;

    try {
      const privateWithTokens = await db.collectionGroup("private")
        .where("fcmToken", "!=", "")
        .get();

      const tokenToDocId = new Map<string, string>();
      const allTokens: string[] = [];

      for (const privateDoc of privateWithTokens.docs) {
        if (privateDoc.id !== "data") continue;
        const userId = privateDoc.ref.parent.parent?.id;
        if (!userId) continue;
        const token = privateDoc.data().fcmToken;
        if (token && typeof token === "string") {
          allTokens.push(token);
          tokenToDocId.set(token, userId);
        }
      }

      console.log(`[TOKEN_CLEANUP] Found ${allTokens.length} users with tokens (private/data).`);

      let cleaned = 0;
      let valid = 0;

      // Procesar en lotes de BATCH_SIZE
      for (let i = 0; i < allTokens.length; i += BATCH_SIZE) {
        const batchTokens = allTokens.slice(i, i + BATCH_SIZE);

        const response = await admin.messaging().sendEachForMulticast(
          {
            tokens: batchTokens,
            data: { type: "TOKEN_VALIDATION" },
            android: { priority: "normal" as const },
          },
          true // dryRun = true → no envía realmente
        );

        const firestoreBatch = db.batch();
        let batchHasDeletes = false;

        response.responses.forEach((result, index) => {
          const token = batchTokens[index];
          if (result.success) {
            valid++;
          } else {
            const errorCode = result.error?.code ?? "";
            if (INVALID_CODES.includes(errorCode)) {
              const docId = tokenToDocId.get(token);
              if (docId) {
                firestoreBatch.set(
                  db.collection("users").doc(docId).collection("private").doc("data"),
                  { fcmToken: admin.firestore.FieldValue.delete() },
                  { merge: true }
                );
                firestoreBatch.set(
                  db.collection("users").doc(docId),
                  { fcmToken: admin.firestore.FieldValue.delete() },
                  { merge: true }
                );
                cleaned++;
                batchHasDeletes = true;
                console.log(`[TOKEN_CLEANUP] Removed orphaned token for ${docId}`);
              }
            }
            // Otros errores (red, cuota) → omitir, no borrar
          }
        });

        if (batchHasDeletes) await firestoreBatch.commit();
      }

      console.log(`[TOKEN_CLEANUP] Done. Valid: ${valid}, Cleaned: ${cleaned}`);
    } catch (error) {
      console.error("[TOKEN_CLEANUP] Major error:", error);
    }
  }
);

const ALLOWED_NOTIFICATION_TYPES = new Set([
  "FRIEND_REQUEST",
  "FRIEND_ACCEPTED",
  "NEW_MESSAGE",
  "JOIN_REQUEST_SENT",
  "JOIN_APPROVED",
  "JOIN_REJECTED",
  "EVENT_CREATED",
  "EVENT_CANCELLED",
  "EVENT_CLOSED",
  "EVENT_UPDATE",
  "EVENT_WALL_POST",
  "EVENT_MENTION",
  "EVENT_SHARED",
  "REMOVED_FROM_EVENT",
  "COLLABORATOR_INVITE",
  "COLLABORATOR_ACCEPTED",
  "PROFILE_VIEW",
  "RATING",
  "RATING_REMINDER",
  "GENERIC",
]);

function assertNotifString(value: unknown, field: string, maxLen: number): string {
  if (typeof value !== "string" || value.trim().length === 0 || value.length > maxLen) {
    throw new HttpsError("invalid-argument", `${field} inválido.`);
  }
  return value;
}

/**
 * Crea una notificación del lado servidor (Admin SDK) con rate limit y validación.
 * Permite cerrar allow create en notifications en firestore.rules.
 */
export const sendNotificationSecure = onCall(async (request) => {
  const fromUid = request.auth?.uid;
  if (!fromUid) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");

  const rateLimit = await checkRateLimit(fromUid, "sendNotification");
  if (!rateLimit.success) {
    throw new HttpsError("resource-exhausted", rateLimit.error || "Rate limit exceeded");
  }

  const body = request.data ?? {};
  const userId = assertNotifString(body.userId, "userId", 128);
  const title = assertNotifString(body.title, "title", 200);
  const message = assertNotifString(body.message, "message", 1000);
  const type = assertNotifString(body.type, "type", 64);
  if (!ALLOWED_NOTIFICATION_TYPES.has(type)) {
    throw new HttpsError("invalid-argument", "Tipo de notificación no permitido.");
  }
  const eventId = typeof body.eventId === "string" && body.eventId.length > 0 ? body.eventId : null;
  const conversationId = typeof body.conversationId === "string" && body.conversationId.length > 0 ? body.conversationId : null;

  const db = admin.firestore();
  const notifRef = db.collection("notifications").doc();
  await notifRef.set({
    id: notifRef.id,
    userId,
    fromUserId: fromUid,
    title,
    message,
    eventId,
    conversationId,
    read: false,
    type,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  return { success: true, id: notifRef.id };
});

/**
 * Crea un lote de notificaciones de un evento del lado servidor (Admin SDK).
 * Requiere que el llamador sea creador, colaborador o participante aprobado del evento.
 */
export const sendBatchNotificationsSecure = onCall(async (request) => {
  const fromUid = request.auth?.uid;
  if (!fromUid) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");

  const rateLimit = await checkRateLimit(fromUid, "sendNotification");
  if (!rateLimit.success) {
    throw new HttpsError("resource-exhausted", rateLimit.error || "Rate limit exceeded");
  }

  const body = request.data ?? {};
  const eventId = assertNotifString(body.eventId, "eventId", 128);
  const title = assertNotifString(body.title, "title", 200);
  const message = assertNotifString(body.message, "message", 1000);
  const type = assertNotifString(body.type, "type", 64);
  if (!ALLOWED_NOTIFICATION_TYPES.has(type)) {
    throw new HttpsError("invalid-argument", "Tipo de notificación no permitido.");
  }

  const rawRecipients = body.recipientIds;
  if (!Array.isArray(rawRecipients) || rawRecipients.length === 0 || rawRecipients.length > 250) {
    throw new HttpsError("invalid-argument", "recipientIds debe tener entre 1 y 250 UIDs.");
  }
  const recipientIds = [...new Set(rawRecipients.filter((id): id is string => typeof id === "string" && id.trim().length > 0))];
  if (recipientIds.length === 0) {
    return { success: true, sentCount: 0 };
  }

  const db = admin.firestore();
  const eventSnap = await db.collection("events").doc(eventId).get();
  if (!eventSnap.exists) {
    throw new HttpsError("not-found", "Evento no encontrado.");
  }
  const eventData = eventSnap.data() || {};
  const isAllowed =
    eventData.creatorId === fromUid ||
    (Array.isArray(eventData.collaborators) && eventData.collaborators.includes(fromUid)) ||
    (Array.isArray(eventData.approvedParticipants) && eventData.approvedParticipants.includes(fromUid));

  if (!isAllowed) {
    throw new HttpsError("permission-denied", "No tienes permisos para notificar este evento.");
  }

  const batch = db.batch();
  for (const pid of recipientIds) {
    const notifRef = db.collection("notifications").doc();
    batch.set(notifRef, {
      id: notifRef.id,
      userId: pid,
      fromUserId: fromUid,
      title,
      message,
      eventId,
      conversationId: null,
      read: false,
      type,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  }
  await batch.commit();

  return { success: true, sentCount: recipientIds.length };
});
