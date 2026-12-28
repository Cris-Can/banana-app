import * as admin from "firebase-admin";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { checkRateLimit } from "./rateLimiter";

const db = admin.firestore();

/**
 * =====================================================
 * 🎯 CONFIGURACIÓN — MODO V2 COMPLETO
 * =====================================================
 * ENABLE_LEGACY_COMPATIBILITY = false: Las funciones NO escriben en
 * arrays legacy (friends[], friendRequestsReceived[], etc.).
 * El cliente Android lee ÚNICAMENTE de las colecciones V2:
 *   - friendships/{docId}: { ownerId, friendId, createdAt }
 *   - friend_requests/{docId}: { senderId, receiverId, status, createdAt }
 *
 * Rollback: cambiar ENABLE_LEGACY_COMPATIBILITY a true y re-deployar.
 */
const CONFIG = {
    MAX_FRIENDS_PER_USER: 10000,
    ENABLE_LEGACY_COMPATIBILITY: false,
};

// ──────────────────────────────────────────────────────
// 🔧 HELPERS
// ──────────────────────────────────────────────────────

async function validateUserInteraction(senderUid: string, targetUid: string) {
    if (!targetUid || typeof targetUid !== "string") {
        return { isValid: false, error: { code: "invalid-argument", message: "El ID del destinatario es obligatorio." } };
    }
    if (senderUid === targetUid) {
        return { isValid: false, error: { code: "failed-precondition", message: "No puedes interactuar contigo mismo." } };
    }

    const senderRef = db.collection("users").doc(senderUid);
    const targetRef = db.collection("users").doc(targetUid);
    const [senderDoc, targetDoc, senderPrivateDoc, targetPrivateDoc] = await Promise.all([
        senderRef.get(),
        targetRef.get(),
        senderRef.collection("private").doc("data").get(),
        targetRef.collection("private").doc("data").get()
    ]);

    if (!senderDoc.exists || !targetDoc.exists) {
        return { isValid: false, error: { code: "not-found", message: "Usuario no encontrado." } };
    }

    const senderData = senderDoc.data() || {};
    const targetData = targetDoc.data() || {};
    const senderBlocked = (senderPrivateDoc.exists && Array.isArray(senderPrivateDoc.data()?.blockedUsers))
        ? senderPrivateDoc.data()!.blockedUsers
        : (senderData.blockedUsers || []);
    const targetBlocked = (targetPrivateDoc.exists && Array.isArray(targetPrivateDoc.data()?.blockedUsers))
        ? targetPrivateDoc.data()!.blockedUsers
        : (targetData.blockedUsers || []);

    if (targetBlocked.includes(senderUid)) {
        return { isValid: false, error: { code: "permission-denied", message: "No puedes interactuar con este usuario." } };
    }
    if (senderBlocked.includes(targetUid)) {
        return { isValid: false, error: { code: "permission-denied", message: "Has bloqueado a este usuario." } };
    }

    return { isValid: true, senderData, targetData };
}

async function createNotification(data: any) {
    const notifRef = db.collection("notifications").doc();
    await notifRef.set({
        ...data,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
        read: false
    });
}

/**
 * Obtiene IDs excluidos de sugerencias leyendo colecciones V2.
 */
async function getSociallyExcludedIds(currentUid: string): Promise<Set<string>> {
    const excluded = new Set<string>([currentUid]);

    try {
        const [friendshipsSnap, sentSnap, receivedSnap] = await Promise.all([
            db.collection("friendships").where("ownerId", "==", currentUid).get(),
            db.collection("friend_requests").where("senderId", "==", currentUid).where("status", "==", "pending").get(),
            db.collection("friend_requests").where("receiverId", "==", currentUid).where("status", "==", "pending").get(),
        ]);

        friendshipsSnap.docs.forEach(doc => {
            const friendId = doc.data().friendId;
            if (friendId) excluded.add(friendId);
        });
        sentSnap.docs.forEach(doc => {
            const receiverId = doc.data().receiverId;
            if (receiverId) excluded.add(receiverId);
        });
        receivedSnap.docs.forEach(doc => {
            const senderId = doc.data().senderId;
            if (senderId) excluded.add(senderId);
        });
    } catch (error) {
        console.error("[SOCIAL_V2] Error fetching excluded IDs from V2:", error);
    }

    return excluded;
}

// ──────────────────────────────────────────────────────
// 🚀 PASO 0: MIGRACIÓN LEGACY → V2 (Admin only, one-shot)
// ──────────────────────────────────────────────────────

export const migrateLegacyToV2 = onCall(async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");

    const callerDoc = await db.collection("users").doc(request.auth.uid).get();
    if (!callerDoc.exists || !callerDoc.data()?.admin) {
        throw new HttpsError("permission-denied", "Solo administradores pueden ejecutar esta migración.");
    }

    console.log("[MIGRATE_V2] Iniciando migración legacy → V2...");

    const BATCH_SIZE = 500;
    let lastDoc: admin.firestore.DocumentSnapshot | null = null;
    let totalUsuarios = 0;
    let friendsCreados = 0;
    let requestsCreados = 0;

    const serverTime = admin.firestore.FieldValue.serverTimestamp();

    while (true) {
        let query: admin.firestore.Query = db.collection("users").limit(BATCH_SIZE);
        if (lastDoc) query = query.startAfter(lastDoc);

        const usersSnap = await query.get();
        if (usersSnap.empty) break;

        for (const userDoc of usersSnap.docs) {
            const uid = userDoc.id;
            const userData = userDoc.data();

            const legacyFriends: string[] = Array.isArray(userData.friends) ? userData.friends : [];
            const legacyReceived: string[] = Array.isArray(userData.friendRequestsReceived) ? userData.friendRequestsReceived : [];
            const legacySent: string[] = Array.isArray(userData.friendRequestsSent) ? userData.friendRequestsSent : [];

            let userFriendsCreated = 0;
            let userRequestsCreated = 0;

            // A. Migrar amigos → colección friendships (bidireccional)
            for (const friendId of legacyFriends) {
                const docId1 = `${uid}_friend_${friendId}`;
                const docId2 = `${friendId}_friend_${uid}`;

                const [snap1, snap2] = await Promise.all([
                    db.collection("friendships").doc(docId1).get(),
                    db.collection("friendships").doc(docId2).get(),
                ]);

                const batch = db.batch();
                if (!snap1.exists) {
                    batch.set(db.collection("friendships").doc(docId1), { ownerId: uid, friendId, createdAt: serverTime });
                    userFriendsCreated++;
                }
                if (!snap2.exists) {
                    batch.set(db.collection("friendships").doc(docId2), { ownerId: friendId, friendId: uid, createdAt: serverTime });
                    userFriendsCreated++;
                }
                await batch.commit();
            }

            // B. Migrar solicitudes recibidas → friend_requests
            for (const senderId of legacyReceived) {
                const snap = await db.collection("friend_requests")
                    .where("senderId", "==", senderId)
                    .where("receiverId", "==", uid)
                    .where("status", "==", "pending")
                    .limit(1)
                    .get();

                if (snap.empty) {
                    await db.collection("friend_requests").doc(`${senderId}_to_${uid}`).set({
                        senderId,
                        receiverId: uid,
                        status: "pending",
                        createdAt: serverTime,
                    });
                    userRequestsCreated++;
                }
            }

            // C. Migrar solicitudes enviadas → friend_requests
            for (const receiverId of legacySent) {
                const snap = await db.collection("friend_requests")
                    .where("senderId", "==", uid)
                    .where("receiverId", "==", receiverId)
                    .where("status", "==", "pending")
                    .limit(1)
                    .get();

                if (snap.empty) {
                    await db.collection("friend_requests").doc(`${uid}_to_${receiverId}`).set({
                        senderId: uid,
                        receiverId,
                        status: "pending",
                        createdAt: serverTime,
                    });
                    userRequestsCreated++;
                }
            }

            // D. Recalcular y actualizar contadores desde V2
            const [friendCountSnap, receivedCountSnap, sentCountSnap] = await Promise.all([
                db.collection("friendships").where("ownerId", "==", uid).get(),
                db.collection("friend_requests").where("receiverId", "==", uid).where("status", "==", "pending").get(),
                db.collection("friend_requests").where("senderId", "==", uid).where("status", "==", "pending").get(),
            ]);

            await db.collection("users").doc(uid).update({
                friendCount: friendCountSnap.size,
                pendingRequestsReceivedCount: receivedCountSnap.size,
                pendingRequestsSentCount: sentCountSnap.size,
            });

            friendsCreados += userFriendsCreated;
            requestsCreados += userRequestsCreated;
            totalUsuarios++;
            console.log(`[MIGRATE_V2] ${uid}: +${userFriendsCreated} friendships, +${userRequestsCreated} requests`);
        }

        lastDoc = usersSnap.docs[usersSnap.docs.length - 1];
        if (usersSnap.size < BATCH_SIZE) break;
    }

    console.log(`[MIGRATE_V2] COMPLETADO: ${totalUsuarios} usuarios, ${friendsCreados} friendships, ${requestsCreados} requests`);
    return { success: true, usuariosProcesados: totalUsuarios, friendsCreados, requestsCreados };
});

// ──────────────────────────────────────────────────────
// 🤝 PASO 1: sendFriendRequestV2 — escribe en friend_requests
// ──────────────────────────────────────────────────────

export const sendFriendRequestV2 = onCall(async (request) => {
    const startTime = Date.now();
    const operationId = `send_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`;
    const logPrefix = `[SOCIAL_V2] ${operationId}`;

    if (!request.auth) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");
    const senderUid = request.auth.uid;
    const { targetUid } = request.data;

    try {
        const rateLimitResult = await checkRateLimit(senderUid, "socialAction");
        if (!rateLimitResult.success) throw new HttpsError("resource-exhausted", "Demasiadas solicitudes. Intenta más tarde.");

        const validation = await validateUserInteraction(senderUid, targetUid);
        if (!validation.isValid) throw new HttpsError(validation.error!.code as any, validation.error!.message);
        const { senderData } = validation as { isValid: true; senderData: any; targetData: any };

        // Verificar en V2 si ya son amigos
        const existingFriendshipSnap = await db.collection("friendships")
            .where("ownerId", "==", senderUid)
            .where("friendId", "==", targetUid)
            .limit(1)
            .get();

        if (!existingFriendshipSnap.empty) {
            return { success: true, message: "Ya son amigos.", alreadyFriends: true };
        }

        // Verificar en V2 si ya hay solicitud pendiente enviada
        const existingSentSnap = await db.collection("friend_requests")
            .where("senderId", "==", senderUid)
            .where("receiverId", "==", targetUid)
            .where("status", "==", "pending")
            .limit(1)
            .get();

        if (!existingSentSnap.empty) {
            return { success: true, message: "Ya has enviado una solicitud.", alreadySent: true };
        }

        // Verificar si el target ya envió solicitud (cross-request)
        const crossRequestSnap = await db.collection("friend_requests")
            .where("senderId", "==", targetUid)
            .where("receiverId", "==", senderUid)
            .where("status", "==", "pending")
            .limit(1)
            .get();

        if (!crossRequestSnap.empty) {
            return {
                success: false,
                code: "CROSS_REQUEST_EXISTS",
                message: "Este usuario ya te envió una solicitud. Por favor acéptala desde tu lista.",
            };
        }

        const serverTime = admin.firestore.FieldValue.serverTimestamp();
        const docId = `${senderUid}_to_${targetUid}`;

        await db.runTransaction(async (transaction) => {
            const reqRef = db.collection("friend_requests").doc(docId);
            const reqSnap = await transaction.get(reqRef);

            if (reqSnap.exists && reqSnap.data()?.status === "pending") {
                throw new HttpsError("already-exists", "Ya existe una solicitud pendiente.");
            }

            // Crear documento en friend_requests
            transaction.set(reqRef, {
                senderId: senderUid,
                receiverId: targetUid,
                status: "pending",
                createdAt: serverTime,
            });

            // Actualizar contadores
            transaction.update(db.collection("users").doc(senderUid), {
                pendingRequestsSentCount: admin.firestore.FieldValue.increment(1),
            });
            transaction.update(db.collection("users").doc(targetUid), {
                pendingRequestsReceivedCount: admin.firestore.FieldValue.increment(1),
            });

            // Auditoría
            transaction.set(db.collection("social_audit").doc(`audit_${operationId}`), {
                type: "FRIEND_REQUEST_SENT",
                senderId: senderUid,
                receiverId: targetUid,
                timestamp: serverTime,
                operationId,
            });
        });

        await createNotification({
            userId: targetUid,
            title: "Nueva solicitud de amistad 👥",
            message: `${senderData.nickname || "Alguien"} te ha enviado una solicitud.`,
            type: "FRIEND_REQUEST",
            fromUserId: senderUid,
        }).catch(err => console.error("Error sending notification:", err));

        console.log(`${logPrefix} - SUCCESS: ${senderUid} -> ${targetUid} (${Date.now() - startTime}ms)`);
        return { success: true, message: "Solicitud enviada exitosamente." };
    } catch (error: any) {
        console.error(`${logPrefix} - ERROR:`, error);
        if (error instanceof HttpsError) throw error;
        throw new HttpsError("internal", "Error procesando solicitud.");
    }
});

// ──────────────────────────────────────────────────────
// ✅ PASO 2: acceptFriendRequestV2 — crea 2 docs en friendships
// ──────────────────────────────────────────────────────

export const acceptFriendRequestV2 = onCall(async (request) => {
    const operationId = `accept_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
    const startTime = Date.now();

    if (!request.auth) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");
    const currentUid = request.auth.uid;
    const { requesterUid } = request.data;

    if (!requesterUid) throw new HttpsError("invalid-argument", "ID del solicitante requerido.");

    try {
        const rateLimitResult = await checkRateLimit(currentUid, "socialAction");
        if (!rateLimitResult.success) throw new HttpsError("resource-exhausted", "Demasiadas operaciones.");

        const requestDocId = `${requesterUid}_to_${currentUid}`;
        const serverTime = admin.firestore.FieldValue.serverTimestamp();

        const result = await db.runTransaction(async (transaction) => {
            const reqRef = db.collection("friend_requests").doc(requestDocId);
            const [reqSnap, currentUserSnap, requesterUserSnap] = await Promise.all([
                transaction.get(reqRef),
                transaction.get(db.collection("users").doc(currentUid)),
                transaction.get(db.collection("users").doc(requesterUid)),
            ]);

            if (!currentUserSnap.exists || !requesterUserSnap.exists) {
                throw new HttpsError("not-found", "Usuario no encontrado.");
            }

            // Verificar que existe solicitud pendiente en V2
            if (!reqSnap.exists || reqSnap.data()?.status !== "pending") {
                throw new HttpsError("not-found", "No existe solicitud pendiente entre estos usuarios.");
            }

            // Idempotencia: verificar si ya son amigos en V2
            const existingFriendSnap = await db.collection("friendships")
                .where("ownerId", "==", currentUid)
                .where("friendId", "==", requesterUid)
                .limit(1)
                .get();

            if (!existingFriendSnap.empty) {
                return { alreadyFriends: true };
            }

            const currentUserData = currentUserSnap.data() || {};
            if ((currentUserData.friendCount || 0) >= CONFIG.MAX_FRIENDS_PER_USER) {
                throw new HttpsError("resource-exhausted", "Límite de amigos alcanzado.");
            }

            // Crear 2 documentos en friendships (bidireccional)
            const friendship1Id = `${currentUid}_friend_${requesterUid}`;
            const friendship2Id = `${requesterUid}_friend_${currentUid}`;

            transaction.set(db.collection("friendships").doc(friendship1Id), {
                ownerId: currentUid,
                friendId: requesterUid,
                createdAt: serverTime,
            });
            transaction.set(db.collection("friendships").doc(friendship2Id), {
                ownerId: requesterUid,
                friendId: currentUid,
                createdAt: serverTime,
            });

            // Marcar la solicitud como aceptada
            transaction.update(reqRef, { status: "accepted", updatedAt: serverTime });

            // Actualizar contadores
            transaction.update(db.collection("users").doc(currentUid), {
                friendCount: admin.firestore.FieldValue.increment(1),
                pendingRequestsReceivedCount: admin.firestore.FieldValue.increment(-1),
            });
            transaction.update(db.collection("users").doc(requesterUid), {
                friendCount: admin.firestore.FieldValue.increment(1),
                pendingRequestsSentCount: admin.firestore.FieldValue.increment(-1),
            });

            // Auditoría
            transaction.set(db.collection("social_audit").doc(`audit_${operationId}`), {
                type: "FRIENDSHIP_ACCEPTED",
                userIds: [currentUid, requesterUid],
                timestamp: serverTime,
                operationId,
            });

            return { success: true, nickname: currentUserData.nickname || "Alguien" };
        });

        if (result.alreadyFriends) return { success: true, message: "Ya son amigos.", alreadyFriends: true };

        await createNotification({
            userId: requesterUid,
            title: "¡Solicitud aceptada! 👥",
            message: `${result.nickname} aceptó tu solicitud.`,
            type: "FRIEND_REQUEST_ACCEPTED",
            fromUserId: currentUid,
        }).catch(err => console.error("Error sending notification:", err));

        console.log(`[SOCIAL_V2] ${operationId} SUCCESS (${Date.now() - startTime}ms)`);
        return { success: true, message: "Amistad confirmada exitosamente." };
    } catch (error: any) {
        console.error(`[SOCIAL_V2] ERROR in acceptFriendRequestV2:`, error);
        if (error instanceof HttpsError) throw error;
        throw new HttpsError("internal", "Error procesando aceptación.");
    }
});

// ──────────────────────────────────────────────────────
// ❌ PASO 3: rejectFriendRequestV2 — status:"rejected" en V2
// ──────────────────────────────────────────────────────

export const rejectFriendRequestV2 = onCall(async (request) => {
    const operationId = `reject_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`;
    const startTime = Date.now();

    if (!request.auth) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");
    const currentUid = request.auth.uid;
    const { requesterUid } = request.data;

    if (!requesterUid) throw new HttpsError("invalid-argument", "ID del solicitante requerido.");

    const rateLimit = await checkRateLimit(currentUid, "socialAction");
    if (!rateLimit.success) {
        throw new HttpsError("resource-exhausted", rateLimit.error || "Rate limit excedido");
    }

    try {
        const requestDocId = `${requesterUid}_to_${currentUid}`;

        await db.runTransaction(async (transaction) => {
            const reqRef = db.collection("friend_requests").doc(requestDocId);
            const reqSnap = await transaction.get(reqRef);

            // Si la solicitud no existe o ya fue procesada, idempotencia
            if (!reqSnap.exists || reqSnap.data()?.status !== "pending") {
                return { alreadyProcessed: true };
            }

            const serverTime = admin.firestore.FieldValue.serverTimestamp();

            // Marcar como rechazada en V2
            transaction.update(reqRef, { status: "rejected", updatedAt: serverTime });

            // Actualizar contadores
            transaction.update(db.collection("users").doc(currentUid), {
                pendingRequestsReceivedCount: admin.firestore.FieldValue.increment(-1),
            });
            transaction.update(db.collection("users").doc(requesterUid), {
                pendingRequestsSentCount: admin.firestore.FieldValue.increment(-1),
            });

            // Auditoría
            transaction.set(db.collection("social_audit").doc(`audit_${operationId}`), {
                type: "FRIEND_REQUEST_REJECTED",
                userIds: [currentUid, requesterUid],
                timestamp: serverTime,
                operationId,
            });

            return { success: true };
        });

        console.log(`[SOCIAL_V2] ${operationId} SUCCESS: ${currentUid} rejected ${requesterUid} (${Date.now() - startTime}ms)`);
        return { success: true, message: "Solicitud rechazada." };
    } catch (error: any) {
        console.error(`[SOCIAL_V2] ERROR in rejectFriendRequestV2:`, error);
        if (error instanceof HttpsError) throw error;
        throw new HttpsError("internal", "Error rechazando solicitud.");
    }
});

// ──────────────────────────────────────────────────────
// 🗑️ PASO 4: removeFriendV2 — elimina 2 docs de friendships
// ──────────────────────────────────────────────────────

export const removeFriendV2 = onCall(async (request) => {
    const operationId = `remove_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`;
    const startTime = Date.now();

    if (!request.auth) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");
    const currentUid = request.auth.uid;
    const { friendUid } = request.data;

    if (!friendUid) throw new HttpsError("invalid-argument", "ID del amigo requerido.");

    const rateLimit = await checkRateLimit(currentUid, "socialAction");
    if (!rateLimit.success) {
        throw new HttpsError("resource-exhausted", rateLimit.error || "Rate limit excedido");
    }

    try {
        const friendship1Id = `${currentUid}_friend_${friendUid}`;
        const friendship2Id = `${friendUid}_friend_${currentUid}`;

        await db.runTransaction(async (transaction) => {
            const [snap1, snap2] = await Promise.all([
                transaction.get(db.collection("friendships").doc(friendship1Id)),
                transaction.get(db.collection("friendships").doc(friendship2Id)),
            ]);

            // Si ningún doc existe en V2, no son amigos
            if (!snap1.exists && !snap2.exists) {
                return { success: true, message: "No son amigos." };
            }

            const serverTime = admin.firestore.FieldValue.serverTimestamp();

            // Eliminar ambos documentos de friendships (bidireccional)
            if (snap1.exists) transaction.delete(db.collection("friendships").doc(friendship1Id));
            if (snap2.exists) transaction.delete(db.collection("friendships").doc(friendship2Id));

            // Actualizar contadores
            transaction.update(db.collection("users").doc(currentUid), {
                friendCount: admin.firestore.FieldValue.increment(-1),
            });
            transaction.update(db.collection("users").doc(friendUid), {
                friendCount: admin.firestore.FieldValue.increment(-1),
            });

            // Auditoría
            transaction.set(db.collection("social_audit").doc(`audit_${operationId}`), {
                type: "FRIENDSHIP_REMOVED",
                userIds: [currentUid, friendUid],
                timestamp: serverTime,
                operationId,
            });

            return { success: true, removed: true };
        });

        console.log(`[SOCIAL_V2] ${operationId} SUCCESS: ${currentUid} removed ${friendUid} (${Date.now() - startTime}ms)`);
        return { success: true, message: "Amigo eliminado." };
    } catch (error: any) {
        console.error(`[SOCIAL_V2] ERROR in removeFriendV2:`, error);
        if (error instanceof HttpsError) throw error;
        throw new HttpsError("internal", "Error eliminando amigo.");
    }
});

// ──────────────────────────────────────────────────────
// ❌ PASO 5b: cancelFriendRequestV2 — el emisor cancela su solicitud pendiente
// ──────────────────────────────────────────────────────

export const cancelFriendRequestV2 = onCall(async (request) => {
    const operationId = `cancel_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`;
    const startTime = Date.now();

    if (!request.auth) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");
    const currentUid = request.auth.uid;
    const { targetUid } = request.data;

    if (!targetUid) throw new HttpsError("invalid-argument", "ID del destinatario requerido.");

    const rateLimit = await checkRateLimit(currentUid, "socialAction");
    if (!rateLimit.success) {
        throw new HttpsError("resource-exhausted", rateLimit.error || "Rate limit excedido");
    }

    try {
        const requestDocId = `${currentUid}_to_${targetUid}`;

        await db.runTransaction(async (transaction) => {
            const reqRef = db.collection("friend_requests").doc(requestDocId);
            const reqSnap = await transaction.get(reqRef);

            if (!reqSnap.exists || reqSnap.data()?.status !== "pending") {
                return { alreadyProcessed: true };
            }

            const serverTime = admin.firestore.FieldValue.serverTimestamp();

            transaction.update(reqRef, { status: "cancelled", updatedAt: serverTime });

            transaction.update(db.collection("users").doc(currentUid), {
                pendingRequestsSentCount: admin.firestore.FieldValue.increment(-1),
            });
            transaction.update(db.collection("users").doc(targetUid), {
                pendingRequestsReceivedCount: admin.firestore.FieldValue.increment(-1),
            });

            transaction.set(db.collection("social_audit").doc(`audit_${operationId}`), {
                type: "FRIEND_REQUEST_CANCELLED",
                userIds: [currentUid, targetUid],
                timestamp: serverTime,
                operationId,
            });

            return { success: true };
        });

        console.log(`[SOCIAL_V2] ${operationId} SUCCESS: ${currentUid} cancelled -> ${targetUid} (${Date.now() - startTime}ms)`);
        return { success: true, message: "Solicitud cancelada." };
    } catch (error: any) {
        console.error(`[SOCIAL_V2] ERROR in cancelFriendRequestV2:`, error);
        if (error instanceof HttpsError) throw error;
        throw new HttpsError("internal", "Error cancelando solicitud.");
    }
});

// ──────────────────────────────────────────────────────
// PASO 6: repairUserCounters — recalcula desde V2
// ──────────────────────────────────────────────────────

export const repairUserCounters = onCall(async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");
    const adminDoc = await db.collection("users").doc(request.auth.uid).get();
    if (!adminDoc.exists || !adminDoc.data()?.admin) throw new HttpsError("permission-denied", "Solo administradores.");

    const { userId } = request.data;
    if (!userId) throw new HttpsError("invalid-argument", "userId requerido.");

    const userDoc = await db.collection("users").doc(userId).get();
    if (!userDoc.exists) throw new HttpsError("not-found", "Usuario no encontrado.");

    // Recalcular contadores desde colecciones V2
    const [friendCountSnap, receivedCountSnap, sentCountSnap] = await Promise.all([
        db.collection("friendships").where("ownerId", "==", userId).get(),
        db.collection("friend_requests").where("receiverId", "==", userId).where("status", "==", "pending").get(),
        db.collection("friend_requests").where("senderId", "==", userId).where("status", "==", "pending").get(),
    ]);

    const realFriendCount = friendCountSnap.size;
    const realReceivedCount = receivedCountSnap.size;
    const realSentCount = sentCountSnap.size;

    await db.collection("users").doc(userId).update({
        friendCount: realFriendCount,
        pendingRequestsReceivedCount: realReceivedCount,
        pendingRequestsSentCount: realSentCount,
    });

    console.log(`[SOCIAL_REPAIR] Corrected counters for ${userId} from V2 collections`);
    return {
        success: true,
        friendCount: realFriendCount,
        pendingRequestsReceivedCount: realReceivedCount,
        pendingRequestsSentCount: realSentCount,
    };
});

// ──────────────────────────────────────────────────────
// 🔧 PASO 7: repairGhostCounters — bulk, recorre todos los usuarios con contadores > 0
// ──────────────────────────────────────────────────────

export const repairGhostCounters = onCall(async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");
    const adminDoc = await db.collection("users").doc(request.auth.uid).get();
    if (!adminDoc.exists || !adminDoc.data()?.admin) throw new HttpsError("permission-denied", "Solo administradores.");

    const MAX_USERS = 500;
    const userIds = new Set<string>();

    // Recolectar UIDs con friendCount > 0
    const usersWithFriends = await db.collection("users")
        .where("friendCount", ">", 0)
        .limit(MAX_USERS)
        .get();
    usersWithFriends.docs.forEach(d => userIds.add(d.id));

    // Recolectar UIDs con pendingRequestsSentCount > 0
    const usersWithSent = await db.collection("users")
        .where("pendingRequestsSentCount", ">", 0)
        .limit(MAX_USERS)
        .get();
    usersWithSent.docs.forEach(d => userIds.add(d.id));

    // Recolectar UIDs con pendingRequestsReceivedCount > 0
    const usersWithReceived = await db.collection("users")
        .where("pendingRequestsReceivedCount", ">", 0)
        .limit(MAX_USERS)
        .get();
    usersWithReceived.docs.forEach(d => userIds.add(d.id));

    let totalFixed = 0;
    let totalFriendships = 0;
    let totalPendingRequests = 0;

    for (const uid of userIds) {
        const [friendshipsSnap, receivedSnap, sentSnap] = await Promise.all([
            db.collection("friendships").where("ownerId", "==", uid).get(),
            db.collection("friend_requests").where("receiverId", "==", uid).where("status", "==", "pending").get(),
            db.collection("friend_requests").where("senderId", "==", uid).where("status", "==", "pending").get(),
        ]);

        const realFriendCount = friendshipsSnap.size;
        const realReceivedCount = receivedSnap.size;
        const realSentCount = sentSnap.size;

        await db.collection("users").doc(uid).update({
            friendCount: realFriendCount,
            pendingRequestsReceivedCount: realReceivedCount,
            pendingRequestsSentCount: realSentCount,
        });

        totalFixed++;
        totalFriendships += realFriendCount;
        totalPendingRequests += realReceivedCount + realSentCount;
    }

    console.log(`[SOCIAL_REPAIR] Bulk repair: ${totalFixed} usuarios, ${totalFriendships} friendships reales, ${totalPendingRequests} requests pendientes reales`);
    return {
        success: true,
        usuariosProcesados: totalFixed,
        totalFriendships,
        totalPendingRequests,
    };
});

// ──────────────────────────────────────────────────────
// verifySocialSystemConsistency (admin)
// ──────────────────────────────────────────────────────

export const verifySocialSystemConsistency = onCall(async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");
    const adminDoc = await db.collection("users").doc(request.auth.uid).get();
    if (!adminDoc.exists || !adminDoc.data()?.admin) throw new HttpsError("permission-denied", "Solo administradores.");

    const { userId } = request.data;
    const [friendshipsSnap, userDoc] = await Promise.all([
        db.collection("friendships").where("ownerId", "==", userId).get(),
        db.collection("users").doc(userId).get(),
    ]);

    const v2Count = friendshipsSnap.size;
    const storedCount = userDoc.data()?.friendCount || 0;

    return {
        success: true,
        report: {
            userId,
            v2FriendshipsCount: v2Count,
            storedFriendCount: storedCount,
            isConsistent: v2Count === storedCount,
        },
    };
});

// ──────────────────────────────────────────────────────
// getDiscoverySuggestionsV2 — Paso 5: lee exclusiones de V2
// ──────────────────────────────────────────────────────

export const getDiscoverySuggestionsV2 = onCall(async (request) => {
    if (!request.auth) throw new HttpsError("unauthenticated", "Debes iniciar sesión.");
    const currentUid = request.auth.uid;
    const { region, commune, limit = 20 } = request.data;

    try {
        const excludedIds = await getSociallyExcludedIds(currentUid);

        let query: admin.firestore.Query = db.collection("users");
        if (commune) {
            query = query.where("commune", "==", commune);
        } else if (region) {
            query = query.where("region", "==", region);
        }

        const snapshot = await query.limit(limit * 2).get();

        const ALLOWED_FIELDS = ["nickname", "profilePictureUrl", "age", "commune", "region", "interests", "isVerified", "isGold", "averageScore", "friendCount", "isProfileVisible"];

        const suggestions = snapshot.docs
            .map(doc => {
                const data = doc.data() as any;
                const filtered: any = { uid: doc.id };
                ALLOWED_FIELDS.forEach(field => {
                    if (data[field] !== undefined) filtered[field] = data[field];
                });
                return filtered;
            })
            .filter(user => !excludedIds.has(user.uid))
            .filter(user => user.isProfileVisible !== false)
            .slice(0, limit);

        return { success: true, suggestions, count: suggestions.length };
    } catch (error) {
        console.error("[SOCIAL_V2] Error in getDiscoverySuggestionsV2:", error);
        throw new HttpsError("internal", "Error obteniendo sugerencias.");
    }
});
