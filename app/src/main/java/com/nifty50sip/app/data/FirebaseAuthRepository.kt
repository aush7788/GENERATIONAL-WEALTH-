package com.nifty50sip.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.nifty50sip.app.model.RegisteredUserProfile
import kotlinx.coroutines.tasks.await

object FirebaseAuthRepository {
    const val ADMIN_UID = "FJrLtTcltaSA2WRvrxC0D5g2fog1"

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    fun currentUid(): String? = auth.currentUser?.uid
    fun isAdminUid(uid: String?): Boolean = uid != null && uid == ADMIN_UID

    fun signOut() {
        auth.signOut()
    }

    suspend fun getUserProfile(uid: String): Result<RegisteredUserProfile?> {
        return try {
            val snap = db.collection("users").document(uid).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(
                    RegisteredUserProfile(
                        uid = snap.getString("uid") ?: uid,
                        fullName = snap.getString("fullName") ?: "",
                        phone = snap.getString("phone") ?: "",
                        email = snap.getString("email") ?: "",
                        language = snap.getString("language") ?: "gu",
                        role = snap.getString("role") ?: "user",
                        status = snap.getString("status") ?: "active",
                        registeredAt = snap.getLong("registeredAt") ?: 0L
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun login(email: String, password: String): Result<RegisteredUserProfile?> {
        return try {
            val res = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val uid = res.user?.uid ?: return Result.failure(IllegalStateException("Missing UID"))
            if (uid == ADMIN_UID) {
                return Result.success(
                    RegisteredUserProfile(
                        uid = uid,
                        fullName = "Admin",
                        phone = "",
                        email = email.trim(),
                        language = "gu",
                        role = "admin",
                        status = "active",
                        registeredAt = System.currentTimeMillis()
                    )
                )
            }
            val profileRes = getUserProfile(uid)
            if (profileRes.isSuccess) {
                Result.success(profileRes.getOrNull())
            } else {
                Result.failure(profileRes.exceptionOrNull() ?: Exception("Profile load failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun register(
        fullName: String,
        phone: String,
        email: String,
        password: String,
        languageTag: String
    ): Result<RegisteredUserProfile> {
        return try {
            val res = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val uid = res.user?.uid ?: return Result.failure(IllegalStateException("Missing UID"))
            val profile = RegisteredUserProfile(
                uid = uid,
                fullName = fullName.trim(),
                phone = phone.trim(),
                email = email.trim(),
                language = languageTag,
                role = "user",
                status = "active",
                registeredAt = System.currentTimeMillis()
            )
            val data = mapOf(
                "uid" to profile.uid,
                "fullName" to profile.fullName,
                "phone" to profile.phone,
                "email" to profile.email,
                "language" to profile.language,
                "role" to profile.role,
                "status" to profile.status,
                "registeredAt" to profile.registeredAt
            )
            db.collection("users").document(uid).set(data).await()
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAllUsersForAdmin(): Result<List<RegisteredUserProfile>> {
        val uid = currentUid()
        if (!isAdminUid(uid)) {
            return Result.failure(SecurityException("Admin access only"))
        }
        return try {
            val snap = db.collection("users")
                .orderBy("registeredAt", Query.Direction.DESCENDING)
                .get()
                .await()
            val list = snap.documents.map { doc ->
                RegisteredUserProfile(
                    uid = doc.getString("uid") ?: doc.id,
                    fullName = doc.getString("fullName") ?: "",
                    phone = doc.getString("phone") ?: "",
                    email = doc.getString("email") ?: "",
                    language = doc.getString("language") ?: "gu",
                    role = doc.getString("role") ?: "user",
                    status = doc.getString("status") ?: "active",
                    registeredAt = doc.getLong("registeredAt") ?: 0L
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleUserStatus(user: RegisteredUserProfile): Result<String> {
        val uid = currentUid()
        if (!isAdminUid(uid)) {
            return Result.failure(SecurityException("Admin access only"))
        }
        return try {
            val nextStatus = if (user.status == "blocked") "active" else "blocked"
            db.collection("users").document(user.uid).update("status", nextStatus).await()
            Result.success(nextStatus)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
