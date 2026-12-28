import * as admin from "firebase-admin";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { checkRateLimit } from "./rateLimiter";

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
export interface AdWatchComputation {
  response: {
    unlocked: boolean;
    progress: number;
    capped: boolean;
    cappedReason?: string;
    idempotent?: boolean;
  };
  shouldWrite: boolean;
  rootUpdates: Record<string, unknown>;
  privateUpdates: Record<string, unknown>;
}

/**
 * Lógica pura de transición de estado para rewarded ads (testeable sin emulador).
 */
export function computeAdWatchState(
  rawData: Record<string, unknown>,
  nowMs: number,
  requestId: string | null
): AdWatchComputation {
  let data: Record<string, unknown> = rawData;

  // Idempotencia: mismo requestId ya procesado → no duplicar.
  if (requestId != null && data.lastAdWatchRequestId === requestId) {
    return {
      response: {
        unlocked: false,
        progress: typeof data.adsWatchedProgress === "number" ? data.adsWatchedProgress : 0,
        capped: false,
        idempotent: true,
      },
      shouldWrite: false,
      rootUpdates: {},
      privateUpdates: {},
    };
  }

  // Reset lazy del ciclo (30 días).
  const cycleStart = typeof data.currentCycleStartDate === "number" ? data.currentCycleStartDate : 0;
  const shouldResetCycle = cycleStart === 0 || nowMs - cycleStart >= CYCLE_MS;
  const rootUpdates: Record<string, unknown> = {};

  if (shouldResetCycle) {
    data = {
      ...data,
      currentCycleStartDate: nowMs,
      eventsCreatedInCycle: 0,
      joinRequestsInCycle: 0,
      adEventsUnlocked: 0,
      adsWatchedProgress: 0,
    };
    rootUpdates.currentCycleStartDate = nowMs;
    rootUpdates.eventsCreatedInCycle = 0;
    rootUpdates.joinRequestsInCycle = 0;
  }

  let unlocked = false;
  let progress = typeof data.adsWatchedProgress === "number" ? data.adsWatchedProgress : 0;
  let unlockedCount = typeof data.adEventsUnlocked === "number" ? data.adEventsUnlocked : 0;

  if (unlockedCount >= ADS_MAX_UNLOCKS) {
    return {
      response: { unlocked: false, progress, capped: true, cappedReason: "MAX_UNLOCKS" },
      shouldWrite: false,
      rootUpdates: {},
      privateUpdates: {},
    };
  }

  progress += 1;
  if (progress >= ADS_PER_UNLOCK) {
    progress = 0;
    unlocked = true;
    unlockedCount += 1;
  }

  rootUpdates.adEventsUnlocked = unlockedCount;
  rootUpdates.adsWatchedProgress = progress;
  if (requestId != null) {
    rootUpdates.lastAdWatchRequestId = requestId;
  }

  const privateUpdates: Record<string, unknown> = {
    adEventsUnlocked: unlockedCount,
    adsWatchedProgress: progress,
  };
  if (shouldResetCycle) {
    privateUpdates.currentCycleStartDate = nowMs;
    privateUpdates.eventsCreatedInCycle = 0;
    privateUpdates.joinRequestsInCycle = 0;
  }

  return {
    response: { unlocked, progress, capped: false },
    shouldWrite: true,
    rootUpdates,
    privateUpdates,
  };
}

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
    const db = admin.firestore();
    const result = await db.runTransaction(async (tx) => {
      const userRef = db.collection("users").doc(uid);
      const userDoc = await tx.get(userRef);
      if (!userDoc.exists) {
        throw new HttpsError("not-found", "Usuario no encontrado.");
      }

      const computed = computeAdWatchState(userDoc.data() || {}, Date.now(), requestId);
      if (computed.shouldWrite) {
        tx.update(userRef, computed.rootUpdates);
        tx.set(userRef.collection("private").doc("data"), computed.privateUpdates, { merge: true });
      }
      return computed.response;
    });

    return { success: true, ...result };
  } catch (error: any) {
    if (error instanceof HttpsError) throw error;
    console.error("recordAdWatchSecure error:", error?.message || error);
    throw new HttpsError("internal", "No se pudo registrar el watch de anuncio.");
  }
});
