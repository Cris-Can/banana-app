import * as admin from "firebase-admin";
import { onCall, HttpsError } from "firebase-functions/v2/https";

const db = admin.firestore();

export const USER_PRIVATE_FIELDS = [
  "email",
  "birthDate",
  "age",
  "latitude",
  "longitude",
  "searchRadiusKm",
  "fcmToken",
  "blockedUsers",
  "savedEventIds",
  "invitationCode",
  "shadowBanned",
  "shadowBannedAt",
  "banned",
  "admin",
  "appTheme",
  "notifyEventsByCommune",
  "notifyEventWall",
  "notifyByInterest",
  "notificationsReady",
  "notificationRetentionDays",
  "subscribedCategories",
  "subscriptionType",
  "subscriptionExpiry",
  "subscriptionState",
  "subscriptionAutoRenewing",
  "goldSource",
  "goldPurchaseToken",
  "goldUpdatedAt",
  "googlePlayValidated",
  "currentCycleStartDate",
  "eventsCreatedInCycle",
  "joinRequestsInCycle",
  "adEventsUnlocked",
  "adsWatchedProgress",
  "ratingCredits",
  "ratingCreditsExpiry",
  "revealedRatingIds",
  "pendingRequestsSentCount",
  "pendingRequestsReceivedCount",
  "profileViews",
  "recentViewers",
  "lastRatingWeek",
  "isLegacyMigrated",
] as const;

export const EVENT_PRIVATE_FIELDS = [
  "exactLatitude",
  "exactLongitude",
  "exactAddress",
  "rejectedParticipants",
  "pendingCollaboratorInvites",
] as const;

export function pickDefinedFields(
  source: admin.firestore.DocumentData,
  fields: readonly string[]
): Record<string, unknown> {
  const result: Record<string, unknown> = {};
  for (const field of fields) {
    if (Object.prototype.hasOwnProperty.call(source, field) && source[field] !== undefined) {
      result[field] = source[field];
    }
  }
  return result;
}

export function extractUserPrivateFields(
  source: admin.firestore.DocumentData
): Record<string, unknown> {
  return pickDefinedFields(source, USER_PRIVATE_FIELDS);
}

export function extractEventPrivateFields(
  source: admin.firestore.DocumentData
): Record<string, unknown> {
  return pickDefinedFields(source, EVENT_PRIVATE_FIELDS);
}

interface BackfillRequest {
  target?: unknown;
  batchSize?: unknown;
  startAfterId?: unknown;
  dryRun?: unknown;
}

interface BackfillStats {
  processed: number;
  written: number;
  skipped: number;
  nextCursor: string | null;
  hasMore: boolean;
}

async function assertCallerIsAdmin(uid: string): Promise<void> {
  const userSnap = await db.collection("users").doc(uid).get();
  if (!userSnap.exists || userSnap.data()?.admin !== true) {
    throw new HttpsError("permission-denied", "Solo administradores pueden ejecutar el backfill.");
  }
}

async function backfillCollection(
  collectionName: "users" | "events",
  privateDocId: "data" | "access",
  fields: readonly string[],
  batchSize: number,
  startAfterId: string | null,
  dryRun: boolean
): Promise<BackfillStats> {
  let query: admin.firestore.Query = db
    .collection(collectionName)
    .orderBy(admin.firestore.FieldPath.documentId())
    .limit(batchSize);

  if (startAfterId) {
    query = query.startAfter(startAfterId);
  }

  const snapshot = await query.get();
  if (snapshot.empty) {
    return {
      processed: 0,
      written: 0,
      skipped: 0,
      nextCursor: null,
      hasMore: false,
    };
  }

  let written = 0;
  let skipped = 0;
  const batch = db.batch();

  for (const doc of snapshot.docs) {
    const payload = pickDefinedFields(doc.data(), fields);
    if (Object.keys(payload).length === 0) {
      skipped += 1;
      continue;
    }

    payload.migratedFromRootAt = admin.firestore.FieldValue.serverTimestamp();
    if (!dryRun) {
      const privateRef = doc.ref.collection("private").doc(privateDocId);
      batch.set(privateRef, payload, { merge: true });
    }
    written += 1;
  }

  if (!dryRun && written > 0) {
    await batch.commit();
  }

  const lastDoc = snapshot.docs[snapshot.docs.length - 1];
  return {
    processed: snapshot.size,
    written,
    skipped,
    nextCursor: lastDoc.id,
    hasMore: snapshot.size === batchSize,
  };
}

/**
 * Fase 2 (Opción B — Dual-write / Dual-read gradual):
 * Copia campos privados de /users y /events a sus subcolecciones privadas sin borrar
 * los campos raíz. Idempotente, paginado y con dryRun=true por defecto.
 */
export const migratePrivacySplitBackfill = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Debes iniciar sesión.");
  }
  await assertCallerIsAdmin(uid);

  const body = (request.data ?? {}) as BackfillRequest;
  const target = body.target ?? "events";
  if (target !== "users" && target !== "events") {
    throw new HttpsError("invalid-argument", "target debe ser 'users' o 'events'.");
  }

  const rawBatchSize = typeof body.batchSize === "number" ? Math.floor(body.batchSize) : 100;
  const batchSize = Math.min(Math.max(rawBatchSize, 1), 250);
  const startAfterId = typeof body.startAfterId === "string" && body.startAfterId.length > 0
    ? body.startAfterId
    : null;
  const dryRun = body.dryRun !== false;

  try {
    const stats = target === "users"
      ? await backfillCollection("users", "data", USER_PRIVATE_FIELDS, batchSize, startAfterId, dryRun)
      : await backfillCollection("events", "access", EVENT_PRIVATE_FIELDS, batchSize, startAfterId, dryRun);

    return {
      success: true,
      target,
      dryRun,
      ...stats,
    };
  } catch (error: unknown) {
    const message = error instanceof Error ? error.message : String(error);
    console.error("migratePrivacySplitBackfill error:", message);
    throw new HttpsError("internal", "Error ejecutando backfill de privacidad.");
  }
});
