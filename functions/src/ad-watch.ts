import * as admin from "firebase-admin";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { checkRateLimit } from "./rateLimiter";

const db = admin.firestore();

// Constantes del sistema de anuncios (deben coincidir con AppConstants en el cliente).
export const ADS_MAX_UNLOCKS = 2;
export const ADS_PER_UNLOCK = 2;
const CYCLE_MS = 30 * 24 * 60 * 60 * 1000; // ciclo de eventos: 30 días

interface AdWatchRequest {
  requestId?: unknown;
}

/**
 * Registra un "watch" de anuncio (rewarded ad) de forma atómica en el lado
 * del servidor. Se llama una vez por cada anuncio realmente visto (reward).
 *
 * Reglas:
 * - El uid del llamador es el usuario dueño del progreso (request.auth.uid).
 * - Idempotente por `requestId`: repetir el mismo id no duplica el progreso.
 * - Resetea el ciclo de eventos (30 días) si ya pasó.
 * - Cap: no se desbloquean más de ADS_MAX_UNLOCKS eventos/solicitudes extra.
 * - Cada ADS_PER_UNLOCK anuncios consecutivos entregan 1 desbloqueo extra.
 *
 * Respuesta: { success, unlocked, progress, capped, cappedReason? }
 * - `unlocked`: true si este watch completó un desbloqueo (progress == 0).
 * - `progress`: avance hacia el próximo desbloqueo (0 si unlocked).
 * - `capped`: true si se rechazó por el tope de desbloqueos.
 */
// Nota: activar { enforceAppCheck: true } cuando las métricas de Firebase App Check
// muestren tráfico verificado de Play Integrity (proyecto 725444282356).
// Nota: para antifraude fuerte, planificar verificación SSV (Server-Side Verification) de AdMob.
export const recordAdWatchSecure = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Debes iniciar sesión.");
  }

  const body = (request.data ?? {}) as AdWatchRequest;
  if (typeof body.requestId !== "undefined" && typeof body.requestId !== "string") {
    throw new HttpsError("invalid-argument", "requestId debe ser string.");
  }
  const requestId = typeof body.requestId === "string" ? body.requestId : null;

  const rateLimit = await checkRateLimit(uid, "adsWatch");
  if (!rateLimit.success) {
    throw new HttpsError("resource-exhausted", rateLimit.error || "Rate limit exceeded");
  }

  try {
    const result = await db.runTransaction(async (tx) => {
      const userRef = db.collection("users").doc(uid);
      const userDoc = await tx.get(userRef);
      if (!userDoc.exists) {
        throw new HttpsError("not-found", "Usuario no encontrado.");
      }
      let data: admin.firestore.DocumentData = userDoc.data() || {};

      // Idempotencia: mismo requestId ya procesado → no duplicar.
      if (requestId != null && data.lastAdWatchRequestId === requestId) {
        return {
          unlocked: false,
          progress: typeof data.adsWatchedProgress === "number" ? data.adsWatchedProgress : 0,
          capped: false,
          idempotent: true,
        };
      }

      // Reset lazy del ciclo (30 días) dentro de la transacción.
      const cycleStart = typeof data.currentCycleStartDate === "number" ? data.currentCycleStartDate : 0;
      const now = Date.now();
      const shouldResetCycle = cycleStart === 0 || now - cycleStart >= CYCLE_MS;
      const updates: admin.firestore.UpdateData<admin.firestore.DocumentData> = {};

      if (shouldResetCycle) {
        data = Object.assign({}, data, {
          currentCycleStartDate: now,
          eventsCreatedInCycle: 0,
          joinRequestsInCycle: 0,
          adEventsUnlocked: 0,
          adsWatchedProgress: 0,
        });
        updates.currentCycleStartDate = now;
        updates.eventsCreatedInCycle = 0;
        updates.joinRequestsInCycle = 0;
      }

      let unlocked = false;
      let progress = typeof data.adsWatchedProgress === "number" ? data.adsWatchedProgress : 0;
      let unlockedCount = typeof data.adEventsUnlocked === "number" ? data.adEventsUnlocked : 0;

      if (unlockedCount >= ADS_MAX_UNLOCKS) {
        return { unlocked: false, progress, capped: true, cappedReason: "MAX_UNLOCKS" };
      }

      progress += 1;
      if (progress >= ADS_PER_UNLOCK) {
        progress = 0;
        unlocked = true;
        unlockedCount += 1;
      }

      updates.adEventsUnlocked = unlockedCount;
      updates.adsWatchedProgress = progress;
      if (requestId != null) {
        updates.lastAdWatchRequestId = requestId;
      }
      tx.update(userRef, updates);
      // Fase 2 (Opción B): espejo en users/{uid}/private/data (sin lastAdWatchRequestId si no aplica).
      const privateUpdates: Record<string, unknown> = {
        adEventsUnlocked: unlockedCount,
        adsWatchedProgress: progress,
      };
      if (shouldResetCycle) {
        privateUpdates.currentCycleStartDate = now;
        privateUpdates.eventsCreatedInCycle = 0;
        privateUpdates.joinRequestsInCycle = 0;
      }
      tx.set(userRef.collection("private").doc("data"), privateUpdates, { merge: true });

      return { unlocked, progress, capped: false };
    });

    return { success: true, ...result };
  } catch (error: any) {
    if (error instanceof HttpsError) throw error;
    console.error("recordAdWatchSecure error:", error?.message || error);
    throw new HttpsError("internal", "No se pudo registrar el watch de anuncio.");
  }
});
