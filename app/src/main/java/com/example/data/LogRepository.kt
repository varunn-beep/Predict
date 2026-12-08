package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing logs.")
    }

    fun observeLogs(userId: String): Flow<List<LogEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$uid/logs"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("logs")
                .orderBy("sequenceIndex", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LogEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addLog(
        userId: String,
        sequenceIndex: Long,
        choice: Choice,
        numberValue: Long?,
        predictedChoice: Choice?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/logs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(sequenceIndex in 1L..10_000_000L) { "Sequence index out of valid range." }
            if (numberValue != null) {
                require(numberValue in -1_000_000_000L..1_000_000_000L) {
                    "Number must be between -1,000,000,000 and 1,000,000,000."
                }
            }

            val docRef = db.collection("users").document(uid).collection("logs").document()
            docPath = docRef.path

            val matchedPrediction = predictedChoice?.let { it == choice }
            val payload = mapOf(
                "userId" to uid,
                "sequenceIndex" to sequenceIndex,
                "choice" to choice.name,
                "numberValue" to numberValue,
                "predictedChoice" to predictedChoice?.name,
                "matchedPrediction" to matchedPrediction,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addLogsBatch(
        userId: String,
        startSequenceIndex: Long,
        items: List<BatchLogInput>
    ): Result<Int> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/logs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user batch write." }
            require(items.isNotEmpty()) { "No entries to import." }

            val colRef = db.collection("users").document(uid).collection("logs")
            var currentSeq = startSequenceIndex
            val chunks = items.chunked(400)
            for (chunk in chunks) {
                val batch = db.batch()
                for (item in chunk) {
                    require(currentSeq in 1L..10_000_000L) { "Sequence index out of range." }
                    val num = item.numberValue
                    if (num != null) {
                        require(num in -1_000_000_000L..1_000_000_000L) {
                            "Number $num out of valid range."
                        }
                    }
                    val docRef = colRef.document()
                    val payload = mapOf(
                        "userId" to uid,
                        "sequenceIndex" to currentSeq,
                        "choice" to item.choice.name,
                        "numberValue" to num,
                        "createdAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    batch.set(docRef, payload)
                    currentSeq++
                }
                batch.commit().await()
            }
            Result.success(items.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLog(userId: String, logId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/logs/$logId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(logId.isNotBlank()) { "Log ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("logs").document(logId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllLogs(userId: String, logIds: List<String>): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/logs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user clear." }
            val colRef = db.collection("users").document(uid).collection("logs")
            for (chunk in logIds.filter { it.isNotBlank() }.chunked(400)) {
                val batch = db.batch()
                for (id in chunk) {
                    batch.delete(colRef.document(id))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
