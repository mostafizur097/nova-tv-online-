package com.example.repository

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AppLanguage
import com.example.model.Channel
import com.example.model.FavoriteRecord
import com.example.model.HistoryRecord
import com.example.model.ThemeMode
import com.example.model.UserPreferences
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChannelRepository(
    private val db: FirebaseFirestore,
    private val preferencesRepository: PreferencesRepository,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, preferencesRepository: PreferencesRepository) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        preferencesRepository = preferencesRepository
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before writing to Firestore.")
    }

    fun observeRemoteChannels(userId: String?): Flow<List<Channel>> {
        if (userId.isNullOrBlank()) {
            return flowOf(emptyList())
        }
        val path = "channels"
        return db.collection(path)
            .whereEqualTo("active", true)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                emit(emptyList())
            }
    }

    fun observeImportedChannels(userId: String?): Flow<List<Channel>> {
        if (userId.isNullOrBlank()) {
            return flowOf(preferencesRepository.getLocalImportedChannels())
        }
        val path = "users/$userId/imported_channels"
        return flow {
            emitAll(
                db.collection("users").document(userId).collection("imported_channels")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .map { it.copy(active = true, userImported = true) }
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        if (auth.currentUser?.uid == userId) {
                            handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }
    }

    fun observeFavorites(userId: String?): Flow<List<FavoriteRecord>> {
        if (userId.isNullOrBlank()) {
            return flowOf(emptyList())
        }
        val path = "users/$userId/favorites"
        return flow {
            emitAll(
                db.collection("users").document(userId).collection("favorites")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(FavoriteRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        if (auth.currentUser?.uid == userId) {
                            handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }
    }

    fun observeHistory(userId: String?): Flow<List<HistoryRecord>> {
        if (userId.isNullOrBlank()) {
            return flowOf(emptyList())
        }
        val path = "users/$userId/history"
        return flow {
            emitAll(
                db.collection("users").document(userId).collection("history")
                    .orderBy("watchedAt", Query.Direction.DESCENDING)
                    .limit(25)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(HistoryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        if (auth.currentUser?.uid == userId) {
                            handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }
    }

    fun observePreferences(userId: String?): Flow<UserPreferences?> {
        if (userId.isNullOrBlank()) {
            return flowOf(null)
        }
        val path = "users/$userId/preferences/default"
        return db.collection("users").document(userId)
            .collection("preferences").document("default")
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserPreferences::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                }
                emit(null)
            }
    }

    suspend fun ensureUserProfile(displayName: String, photoUrl: String?): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "NOVA Viewer" }.take(80)
            val safePhoto = photoUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
            if (!snapshot.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (safePhoto != null) put("photoUrl", safePhoto)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("displayName", safeName)
                    if (safePhoto != null) put("photoUrl", safePhoto)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setFavorite(channel: Channel, isFavorite: Boolean): Result<Unit> {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank()) {
            preferencesRepository.toggleLocalFavorite(channel.id)
            return Result.success(Unit)
        }

        val docId = sanitizeDocId(channel.id)
        val docPath = "users/$currentUid/favorites/$docId"
        return try {
            val docRef = db.collection("users").document(currentUid)
                .collection("favorites").document(docId)
            if (!isFavorite) {
                docRef.delete().await()
            } else {
                val payload = buildMap<String, Any> {
                    put("userId", currentUid)
                    put("channelId", channel.id.take(128))
                    put("channelName", channel.name.ifBlank { "Live TV" }.take(100))
                    if (channel.logoUrl.isNotBlank()) put("logoUrl", channel.logoUrl.take(500))
                    put("country", channel.country.ifBlank { "International" }.take(80))
                    put("language", channel.language.ifBlank { "English" }.take(60))
                    put("category", channel.category.ifBlank { "General" }.take(60))
                    put("streamUrl", channel.streamUrl.take(1000))
                    put("streamFormat", channel.parsedFormat.name)
                    put("sourceName", channel.sourceName.ifBlank { "Public Stream" }.take(100))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                val existing = docRef.get().await()
                if (!existing.exists()) {
                    docRef.set(payload).await()
                } else {
                    val updatePayload = buildMap<String, Any> {
                        put("channelName", channel.name.ifBlank { "Live TV" }.take(100))
                        if (channel.logoUrl.isNotBlank()) put("logoUrl", channel.logoUrl.take(500))
                        put("country", channel.country.ifBlank { "International" }.take(80))
                        put("language", channel.language.ifBlank { "English" }.take(60))
                        put("category", channel.category.ifBlank { "General" }.take(60))
                        put("streamUrl", channel.streamUrl.take(1000))
                        put("streamFormat", channel.parsedFormat.name)
                        put("sourceName", channel.sourceName.ifBlank { "Public Stream" }.take(100))
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    docRef.update(updatePayload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordWatchHistory(channel: Channel): Result<Unit> {
        preferencesRepository.recordLocalHistory(channel.id)
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank()) {
            return Result.success(Unit)
        }

        val docId = sanitizeDocId(channel.id)
        val docPath = "users/$currentUid/history/$docId"
        return try {
            val docRef = db.collection("users").document(currentUid)
                .collection("history").document(docId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", currentUid)
                    put("channelId", channel.id.take(128))
                    put("channelName", channel.name.ifBlank { "Live TV" }.take(100))
                    if (channel.logoUrl.isNotBlank()) put("logoUrl", channel.logoUrl.take(500))
                    put("country", channel.country.ifBlank { "International" }.take(80))
                    put("category", channel.category.ifBlank { "General" }.take(60))
                    put("streamUrl", channel.streamUrl.take(1000))
                    put("streamFormat", channel.parsedFormat.name)
                    put("watchedAt", FieldValue.serverTimestamp())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("channelName", channel.name.ifBlank { "Live TV" }.take(100))
                    if (channel.logoUrl.isNotBlank()) put("logoUrl", channel.logoUrl.take(500))
                    put("country", channel.country.ifBlank { "International" }.take(80))
                    put("category", channel.category.ifBlank { "General" }.take(60))
                    put("streamUrl", channel.streamUrl.take(1000))
                    put("streamFormat", channel.parsedFormat.name)
                    put("watchedAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearHistory(): Result<Unit> {
        preferencesRepository.clearLocalHistory()
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank()) {
            return Result.success(Unit)
        }
        val path = "users/$currentUid/history"
        return try {
            val docs = db.collection("users").document(currentUid).collection("history").get().await()
            val batch = db.batch()
            docs.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun savePreferences(
        themeMode: ThemeMode,
        language: AppLanguage,
        autoPlay: Boolean,
        preferHttpsOnly: Boolean
    ): Result<Unit> {
        preferencesRepository.setThemeMode(themeMode)
        preferencesRepository.setLanguage(language)
        preferencesRepository.setAutoPlayEnabled(autoPlay)
        preferencesRepository.setHttpsOnlyEnabled(preferHttpsOnly)

        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank()) {
            return Result.success(Unit)
        }
        val path = "users/$currentUid/preferences/default"
        return try {
            val docRef = db.collection("users").document(currentUid)
                .collection("preferences").document("default")
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to currentUid,
                        "themeMode" to themeMode.name,
                        "languageCode" to language.code,
                        "autoPlay" to autoPlay,
                        "preferHttpsOnly" to preferHttpsOnly,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "themeMode" to themeMode.name,
                        "languageCode" to language.code,
                        "autoPlay" to autoPlay,
                        "preferHttpsOnly" to preferHttpsOnly,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveImportedChannels(channels: List<Channel>): Result<Unit> {
        preferencesRepository.saveLocalImportedChannels(channels)
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank()) {
            return Result.success(Unit)
        }
        val path = "users/$currentUid/imported_channels"
        return try {
            val colRef = db.collection("users").document(currentUid).collection("imported_channels")
            val batch = db.batch()
            channels.take(100).forEach { ch ->
                val docId = sanitizeDocId(ch.id)
                val docRef = colRef.document(docId)
                val payload = buildMap<String, Any> {
                    put("userId", currentUid)
                    put("name", ch.name.ifBlank { "Imported Stream" }.take(100))
                    if (ch.logoUrl.isNotBlank()) put("logoUrl", ch.logoUrl.take(500))
                    put("country", ch.country.ifBlank { "International" }.take(80))
                    put("language", ch.language.ifBlank { "English" }.take(60))
                    put("category", ch.category.ifBlank { "Entertainment" }.take(60))
                    put("streamUrl", ch.streamUrl.take(1000))
                    put("streamFormat", ch.parsedFormat.name)
                    put("sourceName", ch.sourceName.ifBlank { "User M3U Playlist" }.take(100))
                    if (ch.sourceAttribution.isNotBlank()) put("sourceAttribution", ch.sourceAttribution.take(240))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearImportedChannels(): Result<Unit> {
        preferencesRepository.clearLocalImportedChannels()
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank()) {
            return Result.success(Unit)
        }
        val path = "users/$currentUid/imported_channels"
        return try {
            val docs = db.collection("users").document(currentUid)
                .collection("imported_channels").get().await()
            val batch = db.batch()
            docs.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(rawId: String): String {
        val cleaned = rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "ch_default" }.take(128)
    }
}
