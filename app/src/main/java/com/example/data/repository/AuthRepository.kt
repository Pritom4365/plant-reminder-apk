package com.example.data.repository

import com.example.data.model.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AuthRepository {
    private val auth: FirebaseAuth? get() = try { FirebaseAuth.getInstance() } catch (e: Exception) { null }
    private val db: FirebaseFirestore? get() = try { FirebaseFirestore.getInstance() } catch (e: Exception) { null }

    fun getCurrentUser(): Flow<User?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val firebaseUser = firebaseAuth.currentUser
            if (firebaseUser == null) {
                trySend(null)
            } else {
                val database = db
                if (database == null) {
                    val user = User(
                        uid = firebaseUser.uid,
                        email = firebaseUser.email ?: "",
                        name = firebaseUser.displayName ?: "",
                        photoUrl = firebaseUser.photoUrl?.toString() ?: "",
                        balance = 0,
                        streak = 0,
                        referralCode = firebaseUser.uid.take(6).uppercase()
                    )
                    trySend(user)
                } else {
                    database.collection("users").document(firebaseUser.uid)
                        .addSnapshotListener { snapshot, _ ->
                            if (snapshot != null && snapshot.exists()) {
                                val user = snapshot.toObject(User::class.java)
                                trySend(user)
                            } else {
                                val user = User(
                                    uid = firebaseUser.uid,
                                    email = firebaseUser.email ?: "",
                                    name = firebaseUser.displayName ?: "",
                                    photoUrl = firebaseUser.photoUrl?.toString() ?: "",
                                    balance = 0,
                                    streak = 0,
                                    referralCode = firebaseUser.uid.take(6).uppercase()
                                )
                                trySend(user)
                            }
                        }
                }
            }
        }
        val currentAuth = auth
        if (currentAuth != null) {
            currentAuth.addAuthStateListener(listener)
            awaitClose { currentAuth.removeAuthStateListener(listener) }
        } else {
            trySend(null)
            awaitClose { }
        }
    }

    suspend fun signInWithGoogle(idToken: String): Result<User> {
        return try {
            val currentAuth = auth ?: throw Exception("Auth not initialized")
            val database = db ?: throw Exception("Firestore not initialized")
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = currentAuth.signInWithCredential(credential).await()
            val firebaseUser = authResult.user ?: throw Exception("Sign in failed")

            val userRef = database.collection("users").document(firebaseUser.uid)
            val snapshot = userRef.get().await()

            val user = if (!snapshot.exists()) {
                val newUser = User(
                    uid = firebaseUser.uid,
                    email = firebaseUser.email ?: "",
                    name = firebaseUser.displayName ?: "",
                    photoUrl = firebaseUser.photoUrl?.toString() ?: "",
                    balance = 0,
                    streak = 0,
                    joinedAt = System.currentTimeMillis(),
                    referralCode = firebaseUser.uid.take(6).uppercase()
                )
                userRef.set(newUser).await()
                newUser
            } else {
                snapshot.toObject(User::class.java) ?: throw Exception("Failed to parse user")
            }
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInAnonymously(): Result<User> {
        return try {
            val currentAuth = auth ?: throw Exception("Auth not available")
            val authResult = currentAuth.signInAnonymously().await()
            val firebaseUser = authResult.user ?: throw Exception("Anonymous Sign in failed")

            val database = db
            val userRef = database?.collection("users")?.document(firebaseUser.uid)
            val snapshot = try { userRef?.get()?.await() } catch (e: Exception) { null }

            val user = if (snapshot == null || !snapshot.exists()) {
                val newUser = User(
                    uid = firebaseUser.uid,
                    email = "guest@example.com",
                    name = "Guest User",
                    photoUrl = "",
                    balance = 500,
                    streak = 1,
                    joinedAt = System.currentTimeMillis(),
                    referralCode = firebaseUser.uid.take(6).uppercase()
                )
                try { userRef?.set(newUser)?.await() } catch (e: Exception) { /* ignore */ }
                newUser
            } else {
                snapshot.toObject(User::class.java) ?: User(
                    uid = firebaseUser.uid,
                    email = "guest@example.com",
                    name = "Guest User",
                    photoUrl = "",
                    balance = 500,
                    streak = 1,
                    joinedAt = System.currentTimeMillis(),
                    referralCode = firebaseUser.uid.take(6).uppercase()
                )
            }
            Result.success(user)
        } catch (e: Exception) {
            // Local Guest fallback if Firebase is unreachable
            val localUid = "guest_" + System.currentTimeMillis()
            val localUser = User(
                uid = localUid,
                email = "guest@example.com",
                name = "Guest User",
                photoUrl = "",
                balance = 500,
                streak = 1,
                joinedAt = System.currentTimeMillis(),
                referralCode = "GUEST1"
            )
            Result.success(localUser)
        }
    }

    fun signOut() {
        try {
            auth?.signOut()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
