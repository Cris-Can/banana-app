import * as admin from "firebase-admin";
import { onDocumentCreated, onDocumentUpdated } from "firebase-functions/v2/firestore";

const db = admin.firestore();

/**
 * =====================================================
 * 🔔 A31 — RATING AGGREGATION (INCREMENTAL + TRANSACTION)
 * Trigger: When a rating is created
 * Action: Incrementally update average score for the target user
 * Uses transactions to prevent race conditions
 * Includes retry logic for reliability
 * =====================================================
 */
export const onRatingCreated = onDocumentCreated(
  "ratings/{ratingId}",
  async (event) => {
    const snapshot = event.data;
    if (!snapshot) return;

    const ratingData = snapshot.data();
    const ratingId = event.params.ratingId;
    const fromUserId = ratingData.fromUserId;
    const toUserId = ratingData.toUserId;
    const score = ratingData.score as number;
    const ratingEventId = ratingData.eventId;

    // VALIDATION 1: Required fields
    if (!fromUserId || !toUserId || score === undefined) {
      console.log(`[RATING] Invalid rating data in ${ratingId}. Missing fields.`);
      return;
    }

    // VALIDATION 2: No self-rating
    if (fromUserId === toUserId) {
      console.log(`[RATING] Self-rating blocked for ${fromUserId} in ${ratingId}`);
      await snapshot.ref.delete().catch(() => {});
      return;
    }

    // VALIDATION 3: Score must be 1-5
    if (typeof score !== "number" || score < 1 || score > 5) {
      console.log(`[RATING] Invalid score ${score} in ${ratingId}`);
      await snapshot.ref.delete().catch(() => {});
      return;
    }

    // VALIDATION 4: Check for duplicate rating (same from + to + event)
    const existingRatings = await db.collection("ratings")
      .where("fromUserId", "==", fromUserId)
      .where("toUserId", "==", toUserId)
      .where("eventId", "==", ratingEventId || "")
      .limit(1)
      .get();

    if (!existingRatings.empty) {
      console.log(`[RATING] Duplicate rating blocked: ${fromUserId} → ${toUserId} for event ${ratingEventId}`);
      await snapshot.ref.delete().catch(() => {});
      return;
    }

    // VALIDATION 5: Verify encounter exists (encounter OR GPS check-in)
    // Run checks concurrently to simplify and speed up validation
    const [encounters1, encounters2, checkins] = await Promise.all([
      db.collection("encounters")
        .where("eventId", "==", ratingEventId || "")
        .where("userId1", "==", fromUserId)
        .limit(1)
        .get(),
      db.collection("encounters")
        .where("eventId", "==", ratingEventId || "")
        .where("userId2", "==", fromUserId)
        .limit(1)
        .get(),
      db.collection("event_checkins")
        .where("eventId", "==", ratingEventId || "")
        .where("userId", "==", fromUserId)
        .limit(1)
        .get()
    ]);

    const hasEncounter = !encounters1.empty || !encounters2.empty || !checkins.empty;

    if (!hasEncounter) {
      console.log(`[RATING] No encounter or check-in found. ${fromUserId} cannot rate for event ${ratingEventId}`);
      await snapshot.ref.delete().catch(() => {});
      return;
    }

    console.log(`[RATING] All validations passed. ${fromUserId} → ${toUserId} score=${score}`);

    // 6. 📊 REPUTATION WEIGHTED SCORE
    // Weight by calibrator's own rating count: experienced users' ratings count more
    let weightedScore = score;
    try {
      const calibratorSnap = await db.collection("users").doc(fromUserId).get();
      if (calibratorSnap.exists) {
        const calData = calibratorSnap.data() || {};
        const calRatingCount = typeof calData.ratingCount === "number" ? calData.ratingCount : 0;
        // Weight ranges from 0.5 (new user) to 1.0 (experienced with 20+ ratings)
        const weight = 0.5 + 0.5 * Math.min(calRatingCount, 20) / 20;
        weightedScore = Math.round(score * weight * 100) / 100;
        if (weight < 1.0) {
          console.log(`[RATING_WEIGHT] Calibrator ${fromUserId}: count=${calRatingCount}, weight=${weight.toFixed(2)}, raw=${score} → weighted=${weightedScore}`);
        }
      }
    } catch (wError) {
      console.warn(`[RATING_WEIGHT] Failed to get calibrator weight:`, wError);
      weightedScore = score;
    }

    console.log(`[RATING_AGGREGATION] New rating for user ${toUserId}: score=${score}, weighted=${weightedScore}. Starting incremental update...`);
    const userRef = db.collection("users").doc(toUserId);
    const maxRetries = 3;
    let lastError: Error | null = null;

    // Retry logic for transaction failures
    for (let attempt = 1; attempt <= maxRetries; attempt++) {
      try {
        await db.runTransaction(async (transaction) => {
          // 1. Get current user data
          const userDoc = await transaction.get(userRef);
          
          if (!userDoc.exists) {
            console.warn(`[RATING_AGGREGATION] User ${toUserId} not found. Creating initial rating stats.`);
            // User doesn't exist - this shouldn't happen, but handle gracefully
            transaction.set(userRef, {
              ratingSum: weightedScore,
              ratingCount: 1,
              averageScore: weightedScore,
              score: Math.round(weightedScore * 100) + 1, // Composite: avg*100 + volume bonus
              updatedAt: admin.firestore.FieldValue.serverTimestamp()
            }, { merge: true });
            return;
          }

          const userData = userDoc.data() || {};
          
          // 2. Get current rating stats (with defaults for missing fields)
          const currentSum = typeof userData.ratingSum === "number" ? userData.ratingSum : 0;
          const currentCount = typeof userData.ratingCount === "number" ? userData.ratingCount : 0;
          
          // 3. Calculate new values (using weighted score)
          const newSum = currentSum + weightedScore;
          const newCount = currentCount + 1;
          const newAverage = newCount > 0 ? newSum / newCount : 0;
          // Composite score: average * 100 + volume bonus (capped at 50)
          const volumeBonus = Math.min(newCount, 50);
          const newScoreForLeaderboard = Math.round(newAverage * 100) + volumeBonus;
          
          console.log(`[RATING_AGGREGATION] User ${toUserId}: Sum ${currentSum} → ${newSum}, Count ${currentCount} → ${newCount}, Avg ${newAverage.toFixed(2)}`);

          // 4. Update with transaction (atomic operation prevents race conditions)
          transaction.update(userRef, {
            ratingSum: newSum,
            ratingCount: newCount,
            averageScore: newAverage,
            score: newScoreForLeaderboard,
            updatedAt: admin.firestore.FieldValue.serverTimestamp()
          });
        });

        // Success - exit retry loop
        console.log(`[RATING_AGGREGATION] ✅ Successfully updated rating stats for ${toUserId} (attempt ${attempt})`);
        lastError = null;
        break;

      } catch (error: any) {
        lastError = error;
        console.warn(`[RATING_AGGREGATION] Transaction attempt ${attempt}/${maxRetries} failed for ${toUserId}:`, error.message);
        
        // Don't retry on certain errors
        if (error.code === "not-found" || error.code === "permission-denied") {
          console.error(`[RATING_AGGREGATION] Non-retryable error:`, error.message);
          break;
        }
        
        // Wait before retry (exponential backoff)
        if (attempt < maxRetries) {
          const delay = Math.pow(2, attempt) * 100; // 200ms, 400ms, 800ms
          await new Promise(resolve => setTimeout(resolve, delay));
        }
      }
    }

    // Log final error if all retries failed
    if (lastError) {
      console.error(`[RATING_AGGREGATION] ❌ Failed to update rating stats for ${toUserId} after ${maxRetries} attempts:`, lastError);
      // Don't throw - we don't want to fail the function completely
    }

    // 5. 🚨 HARASSMENT DETECTION
    try {
      const thirtyDaysAgo = new Date();
      thirtyDaysAgo.setDate(thirtyDaysAgo.getDate() - 30);
      const cutoffTimestamp = admin.firestore.Timestamp.fromDate(thirtyDaysAgo);

      const recentLowRatings = await db.collection("ratings")
        .where("toUserId", "==", toUserId)
        .where("createdAt", ">=", cutoffTimestamp)
        .get();

      let lowCount = 0;
      for (const doc of recentLowRatings.docs) {
        const s = doc.data().score;
        if (typeof s === "number" && s < 2.5) lowCount++;
      }

      if (lowCount > 3) {
        const flagId = `harassment_${toUserId}_${Date.now()}`;
        await db.collection("admin_flags").doc(flagId).set({
          type: "HARASSMENT_ALERT",
          userId: toUserId,
          reason: `${lowCount} ratings under 2.5 in the last 30 days`,
          lowRatingCount: lowCount,
          createdAt: admin.firestore.FieldValue.serverTimestamp(),
          status: "pending"
        });
        console.log(`[HARASSMENT] 🚨 Alert created for user ${toUserId}: ${lowCount} low ratings`);
      }
    } catch (harassError) {
      console.warn(`[HARASSMENT] Failed to check harassment for ${toUserId}:`, harassError);
    }

    // 6. 👻 SHADOW BAN CHECK
    try {
      const userSnap = await db.collection("users").doc(toUserId).get();
      if (userSnap.exists) {
        const userData = userSnap.data() || {};
        const avg = typeof userData.averageScore === "number" ? userData.averageScore : 0;
        const count = typeof userData.ratingCount === "number" ? userData.ratingCount : 0;
        const isShadowBanned = count > 10 && avg < 2.0;
        const wasShadowBanned = userData.shadowBanned === true;

        if (isShadowBanned !== wasShadowBanned) {
          await db.collection("users").doc(toUserId).update({
            shadowBanned: isShadowBanned,
            shadowBannedAt: isShadowBanned ? admin.firestore.FieldValue.serverTimestamp() : null,
            updatedAt: admin.firestore.FieldValue.serverTimestamp()
          });
          console.log(`[SHADOW_BAN] User ${toUserId}: shadowBanned=${isShadowBanned} (avg=${avg.toFixed(2)}, count=${count})`);
        }
      }
    } catch (sbError) {
      console.warn(`[SHADOW_BAN] Failed to check shadow ban for ${toUserId}:`, sbError);
    }

    // 7. 🔥 RATING STREAK TRACKING
    try {
      const userSnap2 = await db.collection("users").doc(toUserId).get();
      if (userSnap2.exists) {
        const userData2 = userSnap2.data() || {};
        const now = new Date();
        const currentWeekStart = new Date(now);
        currentWeekStart.setDate(now.getDate() - now.getDay());
        currentWeekStart.setHours(0, 0, 0, 0);
        const currentWeekMs = currentWeekStart.getTime();

        const lastRatingWeek = typeof userData2.lastRatingWeek === "number" ? userData2.lastRatingWeek : 0;
        const currentStreak = typeof userData2.ratingStreak === "number" ? userData2.ratingStreak : 0;

        let newStreak = currentStreak;
        if (lastRatingWeek === 0) {
          // First rating ever
          newStreak = 1;
        } else if (currentWeekMs > lastRatingWeek) {
          // Check if consecutive week (within 7+1 days tolerance)
          const weeksDiff = Math.floor((currentWeekMs - lastRatingWeek) / (7 * 24 * 60 * 60 * 1000));
          if (weeksDiff === 1) {
            newStreak = currentStreak + 1;
          } else if (weeksDiff > 1) {
            newStreak = 1; // Streak broken
          }
          // weeksDiff === 0 means same week, don't change streak
        }

        if (newStreak !== currentStreak || currentWeekMs !== lastRatingWeek) {
          await db.collection("users").doc(toUserId).update({
            ratingStreak: newStreak,
            lastRatingWeek: currentWeekMs,
            updatedAt: admin.firestore.FieldValue.serverTimestamp()
          });
          console.log(`[STREAK] User ${toUserId}: streak=${newStreak} weeks`);
        }
      }
    } catch (streakError) {
      console.warn(`[STREAK] Failed to track streak for ${toUserId}:`, streakError);
    }

    // 6. 🔔 PERSISTENT NOTIFICATION (Through hub)
    try {
      const numericScore = Number(score);
      if (numericScore >= 1.0) {
        const notifRef = db.collection("notifications").doc();
        await notifRef.set({
          userId: toUserId,
          title: "¡Nueva calificación! ⭐",
          message: `Has recibido una calificación de ${numericScore} estrellas.`,
          type: "RATING",
          createdAt: admin.firestore.FieldValue.serverTimestamp(),
          read: false
        });
        console.log(`[RATING_AGGREGATION] Notification created for user ${toUserId}`);
      }
    } catch (notifError) {
      // Notification failure shouldn't fail the entire function
      console.warn(`[RATING_AGGREGATION] Failed to create notification:`, notifError);
    }
  }
);

/**
 * =====================================================
 * 🔄 A32 — RATING EDIT RE-AGGREGATION
 * Trigger: When a rating document is updated (score changed)
 * Action: Recalculate aggregates for the target user
 * Uses full recalculation from all ratings for accuracy
 * =====================================================
 */
export const onRatingUpdated = onDocumentUpdated(
  "ratings/{ratingId}",
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after) return;

    const oldScore = before.score as number;
    const newScore = after.score as number;
    const toUserId = after.toUserId as string;

    // Only recalculate if score actually changed
    if (oldScore === newScore || !toUserId) return;

    console.log(`[RATING_EDIT] Score changed for rating ${event.params.ratingId}: ${oldScore} → ${newScore}. Recalculating for ${toUserId}...`);

    // Full recalculation from all ratings for accuracy
    const userRef = db.collection("users").doc(toUserId);
    const maxRetries = 3;
    let lastError: Error | null = null;

    for (let attempt = 1; attempt <= maxRetries; attempt++) {
      try {
        await db.runTransaction(async (transaction) => {
          // 1. Fetch ALL ratings for this user (read-only, no write conflict)
          const allRatingsSnap = await db.collection("ratings")
            .where("toUserId", "==", toUserId)
            .get();

          // Batch-fetch all rater profiles to avoid N+1 queries
          const raterIds = [...new Set(
            allRatingsSnap.docs
              .map(d => d.data().fromUserId)
              .filter((id): id is string => typeof id === "string" && id.length > 0)
          )];
          const raterProfiles = new Map<string, number>();
          for (const raterId of raterIds) {
            try {
              const raterSnap = await db.collection("users").doc(raterId).get();
              if (raterSnap.exists) {
                const raterData = raterSnap.data() || {};
                const raterCount = typeof raterData.ratingCount === "number" ? raterData.ratingCount : 0;
                raterProfiles.set(raterId, 0.5 + 0.5 * Math.min(raterCount, 20) / 20);
              }
            } catch (_) { /* default weight 1.0 */ }
          }

          let totalSum = 0;
          let totalCount = 0;

          for (const doc of allRatingsSnap.docs) {
            const ratingData = doc.data();
            const scoreVal = ratingData.score;
            const raterId = ratingData.fromUserId;
            if (typeof scoreVal === "number" && scoreVal >= 1 && scoreVal <= 5 && raterId) {
              const weight = raterProfiles.get(raterId) ?? 1.0;
              totalSum += Math.round(scoreVal * weight * 100) / 100;
              totalCount += 1;
            }
          }

          const newAverage = totalCount > 0 ? totalSum / totalCount : 0;
          // Composite score: average * 100 + volume bonus (capped at 50)
          const volumeBonus = Math.min(totalCount, 50);
          const newScoreForLeaderboard = Math.round(newAverage * 100) + volumeBonus;

          console.log(`[RATING_EDIT] User ${toUserId}: Sum=${totalSum}, Count=${totalCount}, Avg=${newAverage.toFixed(2)}`);

          // 2. Update user document atomically
          const userDoc = await transaction.get(userRef);

          if (!userDoc.exists) {
            console.warn(`[RATING_EDIT] User ${toUserId} not found. Skipping.`);
            return;
          }

          transaction.update(userRef, {
            ratingSum: totalSum,
            ratingCount: totalCount,
            averageScore: newAverage,
            score: newScoreForLeaderboard,
            updatedAt: admin.firestore.FieldValue.serverTimestamp()
          });
        });

        console.log(`[RATING_EDIT] ✅ Successfully recalculated rating stats for ${toUserId} (attempt ${attempt})`);
        lastError = null;
        break;

      } catch (error: any) {
        lastError = error;
        console.warn(`[RATING_EDIT] Transaction attempt ${attempt}/${maxRetries} failed for ${toUserId}:`, error.message);

        if (error.code === "not-found" || error.code === "permission-denied") {
          console.error(`[RATING_EDIT] Non-retryable error:`, error.message);
          break;
        }

        if (attempt < maxRetries) {
          const delay = Math.pow(2, attempt) * 100;
          await new Promise(resolve => setTimeout(resolve, delay));
        }
      }
    }

    if (lastError) {
      console.error(`[RATING_EDIT] ❌ Failed to recalculate rating stats for ${toUserId} after ${maxRetries} attempts:`, lastError);
    }

    // 👻 SHADOW BAN CHECK (after recalculation)
    try {
      const userSnap = await db.collection("users").doc(toUserId).get();
      if (userSnap.exists) {
        const userData = userSnap.data() || {};
        const avg = typeof userData.averageScore === "number" ? userData.averageScore : 0;
        const count = typeof userData.ratingCount === "number" ? userData.ratingCount : 0;
        const isShadowBanned = count > 10 && avg < 2.0;
        const wasShadowBanned = userData.shadowBanned === true;

        if (isShadowBanned !== wasShadowBanned) {
          await db.collection("users").doc(toUserId).update({
            shadowBanned: isShadowBanned,
            shadowBannedAt: isShadowBanned ? admin.firestore.FieldValue.serverTimestamp() : null,
            updatedAt: admin.firestore.FieldValue.serverTimestamp()
          });
          console.log(`[SHADOW_BAN] User ${toUserId}: shadowBanned=${isShadowBanned} (avg=${avg.toFixed(2)}, count=${count})`);
        }
      }
    } catch (sbError) {
      console.warn(`[SHADOW_BAN] Failed to check shadow ban for ${toUserId}:`, sbError);
    }
  }
);
