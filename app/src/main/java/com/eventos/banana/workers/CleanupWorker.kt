package com.eventos.banana.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import dagger.assisted.Assisted
import com.google.firebase.auth.FirebaseAuth
import dagger.assisted.AssistedInject
import androidx.hilt.work.HiltWorker
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import com.eventos.banana.core.logging.AppLogger
import java.util.Date

@HiltWorker
class CleanupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val firestore: FirebaseFirestore,
    private val firebaseAuth: FirebaseAuth
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val BATCH_PAGE_SIZE = 450L
        private const val DEFAULT_RETENTION_DAYS = 3
    }

    override suspend fun doWork(): Result {
        val currentUser = firebaseAuth.currentUser ?: return Result.success()
        val uid = currentUser.uid

        // Migrar conversaciones duplicadas al ID determinístico
        try {
            val conversations = firestore.collection("conversations")
                .whereArrayContains("participants", uid)
                .get().await()
            val grouped = conversations.documents.groupBy { doc ->
                @Suppress("UNCHECKED_CAST")
                val p = doc.get("participants") as? List<String> ?: emptyList()
                p.sorted().joinToString("|") // agrupa por par de participantes
            }
            for ((_, docs) in grouped) {
                if (docs.size <= 1) continue
                val sorted = docs.sortedByDescending { it.getLong("lastMessageTimestamp") ?: 0L }
                val keeper = sorted.first()
                @Suppress("UNCHECKED_CAST")
                val participants = keeper.get("participants") as? List<String> ?: continue
                if (participants.size < 2) continue
                val targetId = "conv_${participants.sorted()[0]}_${participants.sorted()[1]}"

                for (dup in sorted.drop(1)) {
                    try {
                        if (dup.id == targetId) continue
                        var lastDoc: DocumentSnapshot? = null
                        do {
                            var q = dup.reference.collection("messages").limit(BATCH_PAGE_SIZE)
                            lastDoc?.let { q = q.startAfter(it) }
                            val msgs = q.get().await()
                            if (msgs.isEmpty) break
                            val batch = firestore.batch()
                            msgs.documents.forEach { msgDoc ->
                                val newRef = firestore.collection("conversations")
                                    .document(targetId).collection("messages").document()
                                batch.set(newRef, msgDoc.data ?: return@forEach)
                                batch.delete(msgDoc.reference)
                            }
                            batch.commit().await()
                            lastDoc = msgs.documents.lastOrNull()
                        } while (lastDoc != null)

                        dup.reference.delete().await()
                        AppLogger.d("Migrated and deleted duplicate conversation ${dup.id}")
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        AppLogger.e(e, "Failed to migrate conversation ${dup.id}")
                    }
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AppLogger.e(e, "Error migrating duplicate conversations: ${e.message}")
        }

        val userDoc = firestore.collection("users").document(uid).get().await()
        val retentionDays = (userDoc.getLong("notificationRetentionDays")?.toInt()) ?: DEFAULT_RETENTION_DAYS
        val cutoffMillis = System.currentTimeMillis() - retentionDays * 24L * 60 * 60 * 1000
        val cutoff = Timestamp(Date(cutoffMillis))

        cleanupNotifications(uid, cutoff)
        cleanupProfileViews(uid, cutoff)

        return Result.success()
    }

    private suspend fun cleanupNotifications(uid: String, cutoff: Timestamp) {
        val snapshot = firestore.collection("notifications")
            .whereEqualTo("userId", uid)
            .whereLessThan("createdAt", cutoff)
            .get()
            .await()

        val toDelete = snapshot.documents

        toDelete.chunked(500).forEach { batch ->
            val writeBatch = firestore.batch()
            batch.forEach { writeBatch.delete(it.reference) }
            writeBatch.commit().await()
        }
    }

    private suspend fun cleanupProfileViews(uid: String, cutoff: Timestamp) {
        val snapshot = firestore.collection("users").document(uid)
            .collection("profile_views")
            .whereLessThan("timestamp", cutoff)
            .get()
            .await()

        val toDelete = snapshot.documents

        toDelete.chunked(500).forEach { batch ->
            val writeBatch = firestore.batch()
            batch.forEach { writeBatch.delete(it.reference) }
            writeBatch.commit().await()
        }
    }
}
