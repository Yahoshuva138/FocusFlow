package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Centralized Cloud Firestore initialization and structured collection accessors for FocusFlow.
 *
 * Always resolves the provisioned enterprise database ID from `R.string.firestore_database_id`
 * and aligns 1:1 with `firestore.rules` and `firebase-blueprint.json`.
 */
object FirestoreCollections {
    const val USERS = "users"
    const val SUBJECTS = "subjects"
    const val TASKS = "tasks"
    const val NOTIFICATIONS = "notifications"
    const val SHARED_TASKS = "sharedTasks"
    const val COLLABORATIONS = "collaborations"
    const val SUBMISSIONS = "submissions"
}

class FirestoreClient(val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        getDatabase(context)
    )

    fun usersCollection(): CollectionReference =
        db.collection(FirestoreCollections.USERS)

    fun userDocument(userId: String): DocumentReference =
        usersCollection().document(userId)

    fun subjectsCollection(userId: String): CollectionReference =
        userDocument(userId).collection(FirestoreCollections.SUBJECTS)

    fun tasksCollection(userId: String): CollectionReference =
        userDocument(userId).collection(FirestoreCollections.TASKS)

    fun notificationsCollection(userId: String): CollectionReference =
        userDocument(userId).collection(FirestoreCollections.NOTIFICATIONS)

    fun sharedTasksCollection(): CollectionReference =
        db.collection(FirestoreCollections.SHARED_TASKS)

    fun collaborationsCollection(): CollectionReference =
        db.collection(FirestoreCollections.COLLABORATIONS)

    fun submissionsCollection(): CollectionReference =
        db.collection(FirestoreCollections.SUBMISSIONS)

    companion object {
        @Volatile
        private var cachedInstance: FirestoreClient? = null

        fun getDatabase(context: Context): FirebaseFirestore {
            val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
            return FirebaseFirestore.getInstance(databaseId)
        }

        fun getInstance(context: Context): FirestoreClient {
            return cachedInstance ?: synchronized(this) {
                cachedInstance ?: FirestoreClient(getDatabase(context)).also { cachedInstance = it }
            }
        }
    }
}
