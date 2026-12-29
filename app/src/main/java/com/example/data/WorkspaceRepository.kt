package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.isFirebaseInitialized
import com.example.core.safeFirebaseAuth
import com.example.studio.ThreeJsTemplates
import com.example.studio.ThreePreset
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.random.Random

/**
 * Dual-engine repository supporting:
 * 1) Full Google Sign-In cloud sync via Firestore + Room offline cache
 * 2) Instant on-device Guest Mode / Local Email Profile via Room (zero Firebase Auth calls needed!)
 */
class WorkspaceRepository(
    private val dbOrNull: FirebaseFirestore?,
    private val cacheDao: VeloCacheDao,
    private val auth: FirebaseAuth? = null
) {
    constructor(context: Context) : this(
        dbOrNull = safeFirestore(context),
        cacheDao = VeloCodeDatabase.getInstance(context.applicationContext).cacheDao(),
        auth = safeFirebaseAuth(context)
    )

    private val db: FirebaseFirestore
        get() = dbOrNull ?: throw IllegalStateException("Cloud sync is unavailable without Firebase configuration.")

    private fun isCloudSignedIn(): Boolean =
        dbOrNull != null && runCatching { auth?.currentUser != null }.getOrDefault(false)

    private fun requireUserId(): String =
        runCatching { auth?.currentUser?.uid }.getOrNull()
            ?: throw IllegalStateException("Cloud sync requires Google Sign-In.")

    private fun currentUserName(): String =
        runCatching {
            auth?.currentUser?.displayName?.takeIf { it.isNotBlank() }
                ?: auth?.currentUser?.email?.substringBefore("@")
        }.getOrNull() ?: "Guest"

    private fun currentUserEmail(): String =
        runCatching { auth?.currentUser?.email }.getOrNull().orEmpty().ifBlank { "guest@local" }

    companion object {
        private fun safeFirestore(context: Context): FirebaseFirestore? {
            if (!isFirebaseInitialized(context)) return null
            return try {
                val appCtx = context.applicationContext
                val resId = appCtx.resources.getIdentifier("firestore_database_id", "string", appCtx.packageName)
                val dbId = if (resId != 0) appCtx.getString(resId).trim() else ""
                if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId) else FirebaseFirestore.getInstance()
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) { repeat(6) { append(chars[Random.nextInt(chars.length)]) } }
    }

    private fun generateShortHash(): String {
        val hex = "0123456789abcdef"
        return buildString(7) { repeat(7) { append(hex[Random.nextInt(hex.length)]) } }
    }

    private fun cleanDocId(): String =
        UUID.randomUUID().toString().replace("-", "").take(20)

    // =========================================================
    // CHATGPT-STYLE CONVERSATION THREADS (LOCAL + CLOUD SYNC)
    // =========================================================

    fun observeCachedThreads(userId: String): Flow<List<ChatThread>> =
        cacheDao.observeThreads(userId).map { list ->
            list.map {
                ChatThread(
                    id = it.id,
                    title = it.title,
                    preview = it.preview,
                    modelLabel = it.modelLabel,
                    pinned = it.pinned,
                    updatedAtMillis = it.updatedAtMillis,
                    updatedAt = Timestamp(it.updatedAtMillis / 1000L, 0)
                )
            }
        }

    fun observeCachedThreadMessages(threadId: String): Flow<List<ThreadMessage>> =
        cacheDao.observeThreadMessages(threadId).map { list ->
            list.map {
                ThreadMessage(
                    id = it.id,
                    threadId = it.threadId,
                    role = it.role,
                    content = it.content,
                    modelLabel = it.modelLabel,
                    attachments = it.attachmentsJoined.split("||").filter { s -> s.isNotBlank() },
                    createdAtMillis = it.createdAtMillis,
                    createdAt = Timestamp(it.createdAtMillis / 1000L, 0)
                )
            }
        }

    suspend fun searchThreadIds(userId: String, query: String): Set<String> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptySet()
        return runCatching { cacheDao.searchThreadIds(userId, clean).toSet() }.getOrDefault(emptySet())
    }

    fun observeCloudThreads(): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/threads"
        emitAll(
            db.collection("users").document(uid).collection("threads")
                .snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        ChatThread::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map {
                        it.copy(updatedAtMillis = (it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()))
                    }.sortedWith(compareByDescending<ChatThread> { it.pinned }.thenByDescending { it.updatedAtMillis })

                    cacheDao.upsertThreads(items.map { t ->
                        CachedThreadEntity(
                            id = t.id,
                            userId = uid,
                            title = t.title,
                            preview = t.preview,
                            modelLabel = t.modelLabel,
                            pinned = t.pinned,
                            updatedAtMillis = t.updatedAtMillis
                        )
                    })
                    items
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCloudThreadMessages(threadId: String): Flow<List<ThreadMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/threads/$threadId/messages"
        emitAll(
            db.collection("users").document(uid).collection("threads").document(threadId)
                .collection("messages")
                .snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        ThreadMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map {
                        it.copy(
                            threadId = threadId,
                            createdAtMillis = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }.sortedBy { it.createdAtMillis }

                    cacheDao.upsertThreadMessages(items.map { m ->
                        CachedThreadMessageEntity(
                            id = m.id,
                            threadId = threadId,
                            userId = uid,
                            role = m.role,
                            content = m.content,
                            modelLabel = m.modelLabel,
                            attachmentsJoined = m.attachments.joinToString("||"),
                            createdAtMillis = m.createdAtMillis
                        )
                    })
                    items
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createThread(userId: String, title: String, modelLabel: String, cloudEnabled: Boolean): ChatThread {
        val id = cleanDocId()
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().take(120).ifBlank { "New chat" }
        val thread = ChatThread(
            id = id,
            title = cleanTitle,
            preview = "",
            modelLabel = modelLabel.take(100),
            pinned = false,
            updatedAtMillis = now
        )
        cacheDao.upsertThread(
            CachedThreadEntity(id, userId, cleanTitle, "", thread.modelLabel, false, now)
        )
        if (cloudEnabled && isCloudSignedIn()) {
            try {
                val uid = requireUserId()
                db.collection("users").document(uid).collection("threads").document(id).set(
                    mapOf(
                        "title" to cleanTitle,
                        "preview" to "",
                        "modelLabel" to thread.modelLabel,
                        "pinned" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, "users/$userId/threads/$id")
            }
        }
        return thread
    }

    suspend fun updateThreadMeta(
        userId: String,
        thread: ChatThread,
        title: String,
        preview: String,
        modelLabel: String,
        pinned: Boolean,
        cloudEnabled: Boolean
    ) {
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().take(120).ifBlank { thread.title }
        val cleanPreview = preview.trim().take(180)
        cacheDao.upsertThread(
            CachedThreadEntity(thread.id, userId, cleanTitle, cleanPreview, modelLabel.take(100), pinned, now)
        )
        if (cloudEnabled && isCloudSignedIn()) {
            try {
                val uid = requireUserId()
                db.collection("users").document(uid).collection("threads").document(thread.id).update(
                    mapOf(
                        "title" to cleanTitle,
                        "preview" to cleanPreview,
                        "modelLabel" to modelLabel.take(100),
                        "pinned" to pinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "users/$userId/threads/${thread.id}")
            }
        }
    }

    suspend fun deleteThread(userId: String, threadId: String, cloudEnabled: Boolean) {
        cacheDao.deleteMessagesForThread(threadId)
        cacheDao.deleteThread(threadId)
        if (cloudEnabled && isCloudSignedIn()) {
            try {
                val uid = requireUserId()
                db.collection("users").document(uid).collection("threads").document(threadId).delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, "users/$userId/threads/$threadId")
            }
        }
    }

    suspend fun saveThreadMessage(
        userId: String,
        threadId: String,
        role: String,
        content: String,
        modelLabel: String,
        attachments: List<String>,
        cloudEnabled: Boolean
    ): ThreadMessage {
        val msgId = cleanDocId()
        val now = System.currentTimeMillis()
        val cleanRole = if (role == "assistant") "assistant" else "user"
        val cleanContent = content.take(32_000)
        val cleanAttachments = attachments.take(10)
        val msg = ThreadMessage(
            id = msgId,
            threadId = threadId,
            role = cleanRole,
            content = cleanContent,
            modelLabel = modelLabel.take(100),
            attachments = cleanAttachments,
            createdAtMillis = now
        )
        cacheDao.upsertThreadMessage(
            CachedThreadMessageEntity(
                id = msgId,
                threadId = threadId,
                userId = userId,
                role = cleanRole,
                content = cleanContent,
                modelLabel = msg.modelLabel,
                attachmentsJoined = cleanAttachments.joinToString("||"),
                createdAtMillis = now
            )
        )
        if (cloudEnabled && isCloudSignedIn()) {
            try {
                val uid = requireUserId()
                val payload = mutableMapOf<String, Any>(
                    "role" to cleanRole,
                    "content" to cleanContent,
                    "modelLabel" to msg.modelLabel,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                if (cleanAttachments.isNotEmpty()) {
                    payload["attachments"] = cleanAttachments
                }
                db.collection("users").document(uid).collection("threads").document(threadId)
                    .collection("messages").document(msgId)
                    .set(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, "users/$userId/threads/$threadId/messages/$msgId")
            }
        }
        return msg
    }

    // =========================================================
    // CUSTOM AI PROVIDERS (NO REQUIRED MODEL ID + AUTO MODELS)
    // =========================================================

    fun observeCachedProviders(userId: String): Flow<List<CustomProviderConfig>> =
        cacheDao.observeProviders(userId).map { list ->
            list.map {
                CustomProviderConfig(
                    id = it.id,
                    name = it.name,
                    baseUrl = it.baseUrl,
                    modelId = it.modelId,
                    models = it.modelsJoined.split("||").filter { s -> s.isNotBlank() },
                    protocol = it.protocol,
                    enabled = it.enabled,
                    updatedAt = Timestamp(it.updatedAtMillis / 1000L, 0)
                )
            }
        }

    fun observeProviders(): Flow<List<CustomProviderConfig>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/providers"
        emitAll(
            db.collection("users").document(uid).collection("providers")
                .snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        CustomProviderConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }

                    cacheDao.upsertProviders(items.map { p ->
                        CachedProviderEntity(
                            id = p.id,
                            userId = uid,
                            name = p.name,
                            baseUrl = p.baseUrl,
                            modelId = p.modelId,
                            modelsJoined = p.models.joinToString("||"),
                            protocol = p.protocol,
                            enabled = p.enabled,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    })
                    items
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addProvider(
        userId: String,
        name: String,
        baseUrl: String,
        modelId: String,
        models: List<String>,
        protocol: ProviderProtocol,
        cloudEnabled: Boolean
    ): Result<String> {
        var path = "users/$userId/providers"
        return try {
            val cleanUrl = baseUrl.trim().take(300)
            require(cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://")) {
                "Base URL must start with https:// or http://"
            }
            val id = cleanDocId()
            val cleanModels = models.distinct().take(100)
            val cleanModel = modelId.trim().take(120).ifBlank { cleanModels.firstOrNull().orEmpty() }
            cacheDao.upsertProvider(
                CachedProviderEntity(
                    id = id,
                    userId = userId,
                    name = name.trim().take(60),
                    baseUrl = cleanUrl,
                    modelId = cleanModel,
                    modelsJoined = cleanModels.joinToString("||"),
                    protocol = protocol.name,
                    enabled = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            if (cloudEnabled && isCloudSignedIn()) {
                val uid = requireUserId()
                path = "users/$uid/providers/$id"
                db.collection("users").document(uid).collection("providers").document(id).set(
                    mapOf(
                        "name" to name.trim().take(60),
                        "baseUrl" to cleanUrl,
                        "modelId" to cleanModel,
                        "models" to cleanModels,
                        "protocol" to protocol.name,
                        "enabled" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProviderModels(
        userId: String,
        provider: CustomProviderConfig,
        models: List<String>,
        cloudEnabled: Boolean
    ): Result<Unit> {
        val cleanModels = models.distinct().take(100)
        val defaultModel = provider.modelId.ifBlank { cleanModels.firstOrNull().orEmpty() }
        cacheDao.upsertProvider(
            CachedProviderEntity(
                id = provider.id,
                userId = userId,
                name = provider.name,
                baseUrl = provider.baseUrl,
                modelId = defaultModel,
                modelsJoined = cleanModels.joinToString("||"),
                protocol = provider.protocol,
                enabled = provider.enabled,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        if (!cloudEnabled || !isCloudSignedIn()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("providers").document(provider.id)
                .update(
                    mapOf(
                        "modelId" to defaultModel,
                        "models" to cleanModels,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/providers/${provider.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteProvider(userId: String, providerId: String, cloudEnabled: Boolean): Result<Unit> {
        cacheDao.deleteProvider(providerId)
        if (!cloudEnabled || !isCloudSignedIn()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("providers").document(providerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/providers/$providerId")
            Result.failure(e)
        }
    }

    // =========================================================
    // WORKSPACES & FILES (OFFLINE ROOM + CLOUD COLLABORATION)
    // =========================================================

    fun observeCachedWorkspaces(): Flow<List<Workspace>> =
        cacheDao.observeWorkspaces().map { list ->
            list.map {
                Workspace(
                    id = it.id,
                    ownerId = it.ownerId,
                    name = it.name,
                    description = it.description,
                    language = it.language,
                    branch = it.branch,
                    inviteCode = it.inviteCode,
                    memberUids = it.memberUidsCsv.split(",").filter { s -> s.isNotBlank() },
                    memberEmails = it.memberEmailsCsv.split(",").filter { s -> s.isNotBlank() },
                    updatedAt = Timestamp(it.updatedAtMillis / 1000, 0)
                )
            }
        }

    fun observeCachedFiles(workspaceId: String): Flow<List<CodeFile>> =
        cacheDao.observeFiles(workspaceId).map { list ->
            list.map {
                CodeFile(
                    id = it.id,
                    ownerId = it.ownerId,
                    workspaceId = it.workspaceId,
                    memberUids = it.memberUidsCsv.split(",").filter { s -> s.isNotBlank() },
                    path = it.path,
                    name = it.name,
                    language = it.language,
                    content = it.content,
                    lastEditedBy = it.lastEditedBy,
                    lastEditedByName = it.lastEditedByName,
                    version = it.version,
                    updatedAt = Timestamp(it.updatedAtMillis / 1000, 0)
                )
            }
        }

    fun observeCachedTasks(userId: String): Flow<List<DevTask>> =
        cacheDao.observeTasks(userId).map { list ->
            list.map {
                DevTask(
                    id = it.id,
                    title = it.title,
                    notes = it.notes,
                    status = it.status,
                    priority = it.priority,
                    workspaceId = it.workspaceId,
                    updatedAt = Timestamp(it.updatedAtMillis / 1000, 0)
                )
            }
        }

    fun observePendingFileCount(): Flow<Int> = cacheDao.observePendingFileCount()

    fun observeWorkspaces(): Flow<List<Workspace>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("workspaces")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        Workspace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                    cacheDao.upsertWorkspaces(items.map { ws ->
                        CachedWorkspaceEntity(
                            id = ws.id, ownerId = ws.ownerId, name = ws.name,
                            description = ws.description, language = ws.language,
                            branch = ws.branch, inviteCode = ws.inviteCode,
                            memberUidsCsv = ws.memberUids.joinToString(","),
                            memberEmailsCsv = ws.memberEmails.joinToString(","),
                            updatedAtMillis = (ws.updatedAt?.seconds ?: 0L) * 1000L
                        )
                    })
                    items
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, "workspaces")
                    }
                    throw error
                }
        )
    }

    suspend fun ensureLocalStarterWorkspace(userId: String) {
        val id = "local_starter"
        val now = System.currentTimeMillis()
        cacheDao.upsertWorkspaces(
            listOf(
                CachedWorkspaceEntity(
                    id = id, ownerId = userId, name = "Winter Studio Lab",
                    description = "Local workspace with Three.js scene & PowerShell render script",
                    language = "javascript", branch = "main", inviteCode = "LOCAL",
                    memberUidsCsv = userId, memberEmailsCsv = "local", updatedAtMillis = now
                )
            )
        )
        cacheDao.upsertFiles(
            listOf(
                CachedFileEntity(
                    id = "local_scene_js", workspaceId = id, ownerId = userId,
                    memberUidsCsv = userId, path = "scene.js", name = "scene.js",
                    language = "javascript", content = ThreeJsTemplates.starterSceneJs(ThreePreset.NEON_ORBIT),
                    lastEditedBy = userId, lastEditedByName = "You", version = 1L,
                    pendingSync = false, updatedAtMillis = now
                ),
                CachedFileEntity(
                    id = "local_render_ps1", workspaceId = id, ownerId = userId,
                    memberUidsCsv = userId, path = "render_threejs.ps1", name = "render_threejs.ps1",
                    language = "powershell", content = ThreeJsTemplates.generatePowerShellRenderScript(),
                    lastEditedBy = userId, lastEditedByName = "You", version = 1L,
                    pendingSync = false, updatedAtMillis = now
                )
            )
        )
    }

    suspend fun createWorkspace(
        name: String,
        description: String,
        language: String,
        seedStarterFiles: Boolean = true
    ): Result<Workspace> {
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Workspace name is required." }
            val cleanDesc = description.trim().take(300)
            val cleanLang = language.trim().take(40).ifBlank { "javascript" }
            val inviteCode = generateInviteCode()
            val docRef = db.collection("workspaces").document()

            docRef.set(
                mapOf(
                    "ownerId" to uid, "name" to cleanName, "description" to cleanDesc,
                    "language" to cleanLang, "branch" to "main", "inviteCode" to inviteCode,
                    "memberUids" to listOf(uid), "memberEmails" to listOf(currentUserEmail()),
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection("workspaceInvites").document(inviteCode).set(
                mapOf(
                    "workspaceId" to docRef.id, "workspaceName" to cleanName,
                    "ownerId" to uid, "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val ws = Workspace(
                id = docRef.id, ownerId = uid, name = cleanName, description = cleanDesc,
                language = cleanLang, branch = "main", inviteCode = inviteCode,
                memberUids = listOf(uid), memberEmails = listOf(currentUserEmail())
            )
            if (seedStarterFiles) {
                createFileInternal(ws, "scene.js", ThreeJsTemplates.starterSceneJs(ThreePreset.NEON_ORBIT))
                createFileInternal(ws, "render_threejs.ps1", ThreeJsTemplates.generatePowerShellRenderScript())
                createCommitInternal(ws, "feat: initialize Openwill Three.js starter", 2L)
            }
            Result.success(ws)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "workspaces")
            Result.failure(e)
        }
    }

    suspend fun joinWorkspaceByInviteCode(codeInput: String): Result<String> {
        val code = codeInput.trim().uppercase()
        return try {
            val uid = requireUserId()
            val inviteSnap = db.collection("workspaceInvites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Invite code '$code' was not found."))
            }
            val workspaceId = inviteSnap.getString("workspaceId").orEmpty()
            val workspaceName = inviteSnap.getString("workspaceName").orEmpty().ifBlank { "Workspace" }
            db.collection("workspaces").document(workspaceId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberEmails" to FieldValue.arrayUnion(currentUserEmail()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(workspaceName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "workspaceInvites/$code")
            Result.failure(e)
        }
    }

    suspend fun updateWorkspaceBranch(workspaceId: String, branch: String): Result<Unit> {
        if (!isCloudSignedIn()) return Result.success(Unit)
        return try {
            requireUserId()
            db.collection("workspaces").document(workspaceId).update(
                mapOf("branch" to branch.trim().take(60), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "workspaces/$workspaceId")
            Result.failure(e)
        }
    }

    fun observeFiles(workspaceId: String): Flow<List<CodeFile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("workspaces").document(workspaceId).collection("files")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        CodeFile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.path.lowercase() }
                    cacheDao.upsertFiles(items.map { f ->
                        CachedFileEntity(
                            id = f.id, workspaceId = f.workspaceId, ownerId = f.ownerId,
                            memberUidsCsv = f.memberUids.joinToString(","), path = f.path,
                            name = f.name, language = f.language, content = f.content,
                            lastEditedBy = f.lastEditedBy, lastEditedByName = f.lastEditedByName,
                            version = f.version, pendingSync = false,
                            updatedAtMillis = (f.updatedAt?.seconds ?: 0L) * 1000L
                        )
                    })
                    items
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    throw error
                }
        )
    }

    private suspend fun createFileInternal(workspace: Workspace, name: String, content: String): CodeFile {
        val uid = requireUserId()
        val cleanName = name.trim().take(100)
        val lang = detectLanguageFromFileName(cleanName)
        val members = (workspace.memberUids + uid).distinct().take(20)
        val docRef = db.collection("workspaces").document(workspace.id).collection("files").document()
        docRef.set(
            mapOf(
                "ownerId" to workspace.ownerId, "workspaceId" to workspace.id,
                "memberUids" to members, "path" to cleanName, "name" to cleanName,
                "language" to lang, "content" to content.take(250_000),
                "lastEditedBy" to uid, "lastEditedByName" to currentUserName().take(80),
                "version" to 1L, "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        return CodeFile(
            id = docRef.id, ownerId = workspace.ownerId, workspaceId = workspace.id,
            memberUids = members, path = cleanName, name = cleanName, language = lang,
            content = content, lastEditedBy = uid, lastEditedByName = currentUserName(), version = 1L
        )
    }

    suspend fun createFile(workspace: Workspace, name: String, content: String = "", cloudEnabled: Boolean = true): Result<CodeFile> {
        val cleanName = name.trim().take(100)
        val lang = detectLanguageFromFileName(cleanName)
        if (!cloudEnabled || !isCloudSignedIn()) {
            val id = cleanDocId()
            val uid = workspace.ownerId.ifBlank { "local" }
            val file = CodeFile(
                id = id, ownerId = uid, workspaceId = workspace.id, memberUids = listOf(uid),
                path = cleanName, name = cleanName, language = lang, content = content,
                lastEditedBy = uid, lastEditedByName = "You", version = 1L
            )
            cacheDao.upsertFile(
                CachedFileEntity(
                    id = id, workspaceId = workspace.id, ownerId = uid,
                    memberUidsCsv = uid, path = cleanName, name = cleanName,
                    language = lang, content = content, lastEditedBy = uid,
                    lastEditedByName = "You", version = 1L, pendingSync = false,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            return Result.success(file)
        }
        return try {
            Result.success(createFileInternal(workspace, cleanName, content))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "workspaces/${workspace.id}/files")
            Result.failure(e)
        }
    }

    suspend fun saveFileContent(file: CodeFile, newContent: String, offlineMode: Boolean): Result<Unit> {
        val uid = runCatching { auth?.currentUser?.uid }.getOrNull() ?: "local"
        val nextVersion = file.version + 1L
        cacheDao.upsertFile(
            CachedFileEntity(
                id = file.id, workspaceId = file.workspaceId, ownerId = file.ownerId,
                memberUidsCsv = file.memberUids.joinToString(","), path = file.path,
                name = file.name, language = file.language, content = newContent.take(250_000),
                lastEditedBy = uid, lastEditedByName = currentUserName(), version = nextVersion,
                pendingSync = offlineMode && isCloudSignedIn(), updatedAtMillis = System.currentTimeMillis()
            )
        )
        if (offlineMode || !isCloudSignedIn()) return Result.success(Unit)
        return try {
            val activeUid = requireUserId()
            db.collection("workspaces").document(file.workspaceId)
                .collection("files").document(file.id)
                .update(
                    mapOf(
                        "content" to newContent.take(250_000),
                        "lastEditedBy" to activeUid,
                        "lastEditedByName" to currentUserName().take(80),
                        "version" to nextVersion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "workspaces/${file.workspaceId}/files/${file.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteFile(file: CodeFile, cloudEnabled: Boolean = true): Result<Unit> {
        cacheDao.deleteFile(file.id)
        if (!cloudEnabled || !isCloudSignedIn()) return Result.success(Unit)
        return try {
            requireUserId()
            db.collection("workspaces").document(file.workspaceId)
                .collection("files").document(file.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "workspaces/${file.workspaceId}/files/${file.id}")
            Result.failure(e)
        }
    }

    suspend fun syncPendingChanges(): Result<Int> {
        if (!isCloudSignedIn()) return Result.success(0)
        return try {
            val uid = requireUserId()
            var synced = 0
            for (f in cacheDao.getPendingFiles()) {
                db.collection("workspaces").document(f.workspaceId)
                    .collection("files").document(f.id)
                    .update(
                        mapOf(
                            "content" to f.content.take(250_000),
                            "lastEditedBy" to uid, "lastEditedByName" to currentUserName().take(80),
                            "version" to f.version, "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                cacheDao.upsertFile(f.copy(pendingSync = false))
                synced++
            }
            for (t in cacheDao.getPendingTasks(uid)) {
                db.collection("users").document(uid).collection("tasks").document(t.id)
                    .update(
                        mapOf(
                            "title" to t.title, "notes" to t.notes, "status" to t.status,
                            "priority" to t.priority, "workspaceId" to t.workspaceId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                cacheDao.upsertTask(t.copy(pendingSync = false))
                synced++
            }
            Result.success(synced)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "offline_sync_queue")
            Result.failure(e)
        }
    }

    fun observeCommits(workspaceId: String): Flow<List<GitCommit>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("workspaces").document(workspaceId).collection("gitCommits")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GitCommit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    throw error
                }
        )
    }

    private suspend fun createCommitInternal(workspace: Workspace, message: String, filesChanged: Long) {
        val uid = requireUserId()
        val members = (workspace.memberUids + uid).distinct().take(20)
        db.collection("workspaces").document(workspace.id).collection("gitCommits").document().set(
            mapOf(
                "ownerId" to workspace.ownerId, "workspaceId" to workspace.id,
                "memberUids" to members, "message" to message.trim().take(200),
                "authorUid" to uid, "authorName" to currentUserName().take(80),
                "branch" to workspace.branch, "hash" to generateShortHash(),
                "filesChanged" to filesChanged.coerceIn(0, 1000),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun commitChanges(workspace: Workspace, message: String, filesChanged: Int): Result<Unit> {
        if (!isCloudSignedIn()) return Result.success(Unit)
        return try {
            createCommitInternal(workspace, message, filesChanged.toLong())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "workspaces/${workspace.id}/gitCommits")
            Result.failure(e)
        }
    }

    fun observeTasks(): Flow<List<DevTask>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(uid).collection("tasks")
                .snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(DevTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                    cacheDao.upsertTasks(items.map { t ->
                        CachedTaskEntity(
                            id = t.id, userId = uid, title = t.title, notes = t.notes,
                            status = t.status, priority = t.priority, workspaceId = t.workspaceId,
                            pendingSync = false, updatedAtMillis = (t.updatedAt?.seconds ?: 0L) * 1000L
                        )
                    })
                    items
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    throw error
                }
        )
    }

    suspend fun addTask(userId: String, title: String, notes: String, priority: TaskPriority, workspaceId: String, cloudEnabled: Boolean): Result<Unit> {
        val id = cleanDocId()
        val now = System.currentTimeMillis()
        cacheDao.upsertTask(
            CachedTaskEntity(
                id = id, userId = userId, title = title.trim().take(120),
                notes = notes.trim().take(600), status = TaskStatus.TODO.name,
                priority = priority.name, workspaceId = workspaceId.take(128),
                pendingSync = false, updatedAtMillis = now
            )
        )
        if (!cloudEnabled || !isCloudSignedIn()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("tasks").document(id).set(
                mapOf(
                    "title" to title.trim().take(120), "notes" to notes.trim().take(600),
                    "status" to TaskStatus.TODO.name, "priority" to priority.name,
                    "workspaceId" to workspaceId.take(128),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$userId/tasks/$id")
            Result.failure(e)
        }
    }

    suspend fun updateTaskStatus(userId: String, task: DevTask, status: TaskStatus, offlineMode: Boolean): Result<Unit> {
        cacheDao.upsertTask(
            CachedTaskEntity(
                id = task.id, userId = userId, title = task.title, notes = task.notes,
                status = status.name, priority = task.priority, workspaceId = task.workspaceId,
                pendingSync = offlineMode && isCloudSignedIn(), updatedAtMillis = System.currentTimeMillis()
            )
        )
        if (offlineMode || !isCloudSignedIn()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("tasks").document(task.id).update(
                mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId/tasks/${task.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String, cloudEnabled: Boolean): Result<Unit> {
        cacheDao.deleteTask(taskId)
        if (!cloudEnabled || !isCloudSignedIn()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/tasks/$taskId")
            Result.failure(e)
        }
    }

    fun observeExtensions(): Flow<List<TerminalExtension>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(uid).collection("extensions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TerminalExtension::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    throw error
                }
        )
    }

    suspend fun seedDefaultExtensionsIfEmpty(existing: List<TerminalExtension>) {
        if (existing.isNotEmpty() || !isCloudSignedIn()) return
        listOf(
            Triple("threejs-render", "three", "Generates & previews a PowerShell Three.js MP4 render command"),
            Triple("ps-lint", "pslint", "Checks PowerShell scripts for strict error handling & FFmpeg"),
            Triple("git-flow", "gflow", "Quick branch & status summary for active workspace")
        ).forEach { (name, prefix, desc) ->
            addExtension(name, prefix, desc, "Workflow", when (prefix) {
                "three" -> "pwsh ./render_threejs.ps1 -Fps 60 -Duration 8"
                "pslint" -> "pwsh -Command Test-ScriptSyntax"
                else -> "git status && git branch"
            })
        }
    }

    suspend fun addExtension(name: String, commandPrefix: String, description: String, category: String, scriptTemplate: String): Result<Unit> {
        if (!isCloudSignedIn()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("extensions").document().set(
                mapOf(
                    "name" to name.trim().take(60),
                    "commandPrefix" to commandPrefix.trim().lowercase().take(30),
                    "description" to description.trim().take(200),
                    "category" to category.trim().take(40).ifBlank { "Workflow" },
                    "scriptTemplate" to scriptTemplate.trim().take(4000),
                    "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/extensions")
            Result.failure(e)
        }
    }

    suspend fun toggleExtension(ext: TerminalExtension, enabled: Boolean): Result<Unit> {
        if (!isCloudSignedIn()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("extensions").document(ext.id)
                .update(mapOf("enabled" to enabled, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/extensions/${ext.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteExtension(extId: String): Result<Unit> {
        if (!isCloudSignedIn()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("extensions").document(extId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/extensions/$extId")
            Result.failure(e)
        }
    }
}
