package com.example.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserRepository(
    private val client: FirestoreClient,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(FirestoreClient.getInstance(context))

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun defaultDisplayName(): String {
        val user = auth.currentUser
        return (user?.displayName?.trim().takeIf { !it.isNullOrBlank() }
            ?: user?.email?.substringBefore("@")?.trim().takeIf { !it.isNullOrBlank() }
            ?: "FocusFlow Member").take(80)
    }

    fun observeUser(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation." }
        val path = "${FirestoreCollections.USERS}/$uid"
        emitAll(
            client.userDocument(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getUser(userId: String): Result<UserProfile?> {
        val path = "${FirestoreCollections.USERS}/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile read." }
            val snap = client.userDocument(uid).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "${FirestoreCollections.USERS}/$uid"
        return try {
            val user = auth.currentUser ?: error("Not signed in")
            val docRef = client.userDocument(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", defaultDisplayName())
                    user.email?.take(120)?.let { put("email", it) }
                    user.photoUrl?.toString()?.take(500)?.let { put("photoUrl", it) }
                    put("bio", "Planning smarter with FocusFlow")
                    put("dailyGoal", 5L)
                    put("themeMode", ThemeMode.SYSTEM.name)
                    put("notificationsEnabled", true)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String,
        bio: String,
        dailyGoal: Long,
        themeMode: ThemeMode,
        notificationsEnabled: Boolean
    ): Result<Unit> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "${FirestoreCollections.USERS}/$uid"
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            client.userDocument(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "bio" to bio.trim().take(240),
                    "dailyGoal" to dailyGoal.coerceIn(1L, 50L),
                    "themeMode" to themeMode.name,
                    "notificationsEnabled" to notificationsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserProfile(): Result<Unit> {
        var path = "${FirestoreCollections.USERS}/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "${FirestoreCollections.USERS}/$uid"
            client.userDocument(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
