package com.example.parent.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ParentSyncedSuitePolicy(
    val allowParentCommunityAccess: Boolean = true,
    val allowParentVideoPtm: Boolean = true,
    val allowParentOnlineFeeGateway: Boolean = true,
    val allowParentOfflineChess: Boolean = true,
    val allowParentChildWiki: Boolean = true,
    val allowCrossSchoolNetwork: Boolean = true,
    val studyToolsEnabled: Boolean = true,
    val uiPattern: ParentUiPattern = ParentUiPattern.AURORA_GLASS,
    val announcementBanner: String = ""
)

data class ParentStudyResourceItem(
    val id: String,
    val kind: String,
    val title: String,
    val subjectOrRoute: String,
    val body: String,
    val quizOptions: List<String> = emptyList(),
    val correctOptionIdx: Int = -1,
    val createdByName: String = "Faculty"
)

data class ParentVideoRoomItem(
    val id: String,
    val topic: String,
    val roomCode: String,
    val joinUrl: String,
    val targetRole: String,
    val createdByName: String
)

data class ParentSyncedPost(
    val id: String,
    val channel: String,
    val authorAlias: String,
    val body: String,
    val likes: Int,
    val isCrossSchool: Boolean = false
)

object ParentSuiteCloudSync {

    private fun firestoreOrNull(context: Context): FirebaseFirestore? = runCatching {
        if (FirebaseApp.getApps(context.applicationContext).isEmpty()) return null
        ParentFirestoreProvider.getFirestore(context)
    }.getOrNull()

    private fun currentUid(): String = runCatching {
        FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    }.getOrDefault("")

    suspend fun tryRegisterGuardianSuiteAccess(
        context: Context,
        orgId: String,
        childKey: String = ""
    ) {
        if (orgId.isBlank()) return
        val uid = currentUid()
        if (uid.isNotBlank() && childKey.isNotBlank()) {
            val db = firestoreOrNull(context)
            if (db != null) {
                val proofed = suspendCancellableCoroutine<Boolean> { cont ->
                    db.collection("organisations").document(orgId)
                        .collection("guardianLinks").document(uid)
                        .set(
                            hashMapOf(
                                "uid" to uid,
                                "orgId" to orgId,
                                "active" to true,
                                "proofChildKey" to childKey.trim(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        .addOnSuccessListener { if (cont.isActive) cont.resume(true) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(false) }
                }
                if (proofed) return
            }
        }
        val app = runCatching { FirebaseApp.getInstance() }.getOrNull() ?: return
        val projectId = app.options.projectId?.trim().orEmpty()
        if (projectId.isBlank()) return
        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() ?: return
        val token = suspendCancellableCoroutine<String?> { cont ->
            user.getIdToken(false)
                .addOnSuccessListener { if (cont.isActive) cont.resume(it?.token) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        } ?: return

        withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("https://asia-south1-$projectId.cloudfunctions.net/registerParentSuiteAccess")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 5_000
                    readTimeout = 5_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Authorization", "Bearer $token")
                }
                val body = JSONObject().put("data", JSONObject().put("orgId", orgId)).toString()
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
                conn.responseCode
                conn.disconnect()
            }
        }
    }

    suspend fun fetchSuitePolicy(context: Context, orgId: String): Result<ParentSyncedSuitePolicy> {
        if (orgId.isBlank()) return Result.success(ParentSyncedSuitePolicy())
        val db = firestoreOrNull(context) ?: return Result.failure(IllegalStateException("offline"))
        return suspendCancellableCoroutine { cont ->
            db.collection("organisations").document(orgId)
                .collection("suitePolicies").document("default")
                .get()
                .addOnSuccessListener { snap ->
                    if (!cont.isActive) return@addOnSuccessListener
                    if (!snap.exists()) {
                        cont.resume(Result.success(ParentSyncedSuitePolicy()))
                    } else {
                        val policy = ParentSyncedSuitePolicy(
                            allowParentCommunityAccess = snap.getBoolean("allowParentCommunityAccess") ?: true,
                            allowParentVideoPtm = snap.getBoolean("allowParentVideoPtm") ?: true,
                            allowParentOnlineFeeGateway = snap.getBoolean("allowParentOnlineFeeGateway") ?: true,
                            allowParentOfflineChess = snap.getBoolean("allowParentOfflineChess") ?: true,
                            allowParentChildWiki = snap.getBoolean("allowParentChildWiki") ?: true,
                            allowCrossSchoolNetwork = snap.getBoolean("allowCrossSchoolNetwork") ?: true,
                            studyToolsEnabled = snap.getBoolean("studyToolsEnabled") ?: true,
                            uiPattern = ParentUiPattern.fromWire(snap.getString("uiPattern")),
                            announcementBanner = snap.getString("announcementBanner").orEmpty()
                        )
                        ParentSuiteLocalPrefs.setCachedSuiteBanner(context, policy.announcementBanner)
                        cont.resume(Result.success(policy))
                    }
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resume(Result.failure(err))
                }
        }
    }

    suspend fun fetchStudyResources(context: Context, orgId: String): Result<List<ParentStudyResourceItem>> {
        if (orgId.isBlank()) return Result.success(emptyList())
        val db = firestoreOrNull(context) ?: return Result.failure(IllegalStateException("offline"))
        return suspendCancellableCoroutine { cont ->
            db.collection("organisations").document(orgId)
                .collection("studyResources")
                .orderBy("createdAtMs", Query.Direction.DESCENDING)
                .limit(20)
                .get()
                .addOnSuccessListener { snap ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val items = snap.documents.mapNotNull { doc ->
                        val audience = doc.getString("targetAudience").orEmpty().uppercase()
                        if (audience == "TRANSPORT") return@mapNotNull null
                        val title = doc.getString("title")?.trim().orEmpty()
                        val body = doc.getString("body")?.trim().orEmpty()
                        if (title.isBlank() || body.isBlank()) return@mapNotNull null
                        val opts = (doc.get("quizOptions") as? List<*>)
                            ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
                            ?.take(6)
                            .orEmpty()
                        ParentStudyResourceItem(
                            id = doc.id,
                            kind = doc.getString("kind").orEmpty().ifBlank { "STUDY_CARD" },
                            title = title,
                            subjectOrRoute = doc.getString("subjectOrRoute").orEmpty().ifBlank { "General" },
                            body = body,
                            quizOptions = opts,
                            correctOptionIdx = (doc.getLong("correctOptionIdx") ?: -1L).toInt(),
                            createdByName = doc.getString("createdByName").orEmpty().ifBlank { "Faculty" }
                        )
                    }
                    cont.resume(Result.success(items))
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resume(Result.failure(err))
                }
        }
    }

    suspend fun fetchVideoRooms(context: Context, orgId: String): Result<List<ParentVideoRoomItem>> {
        if (orgId.isBlank()) return Result.success(emptyList())
        val db = firestoreOrNull(context) ?: return Result.failure(IllegalStateException("offline"))
        return suspendCancellableCoroutine { cont ->
            db.collection("organisations").document(orgId)
                .collection("videoRooms")
                .orderBy("createdAtMs", Query.Direction.DESCENDING)
                .limit(8)
                .get()
                .addOnSuccessListener { snap ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val rooms = snap.documents.mapNotNull { doc ->
                        val active = doc.getBoolean("active") ?: true
                        val role = doc.getString("targetRole").orEmpty().uppercase()
                        if (!active || (role != "ALL" && role != "PARENT")) return@mapNotNull null
                        val url = doc.getString("joinUrl")?.trim().orEmpty()
                        val topic = doc.getString("topic")?.trim().orEmpty()
                        if (url.isBlank() || topic.isBlank()) return@mapNotNull null
                        ParentVideoRoomItem(
                            id = doc.id,
                            topic = topic,
                            roomCode = doc.getString("roomCode").orEmpty(),
                            joinUrl = url,
                            targetRole = role,
                            createdByName = doc.getString("createdByName").orEmpty().ifBlank { "Teacher" }
                        )
                    }
                    cont.resume(Result.success(rooms))
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resume(Result.failure(err))
                }
        }
    }

    suspend fun fetchCommunityPosts(
        context: Context,
        orgId: String,
        includeCrossSchool: Boolean
    ): Result<List<ParentSyncedPost>> {
        if (orgId.isBlank()) return Result.success(emptyList())
        val db = firestoreOrNull(context) ?: return Result.failure(IllegalStateException("offline"))
        val orgList = suspendCancellableCoroutine<Result<List<ParentSyncedPost>>> { cont ->
            db.collection("organisations").document(orgId)
                .collection("communityPosts")
                .orderBy("createdAtMs", Query.Direction.DESCENDING)
                .limit(18)
                .get()
                .addOnSuccessListener { snap ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val items = snap.documents.mapNotNull { doc ->
                        val msg = doc.getString("message")?.trim().orEmpty()
                        if (msg.isBlank()) return@mapNotNull null
                        val wireCh = doc.getString("channel").orEmpty()
                        val displayCh = if (wireCh == "network") "Cross-School Forum" else "Class Group"
                        ParentSyncedPost(
                            id = doc.id,
                            channel = displayCh,
                            authorAlias = "${doc.getString("authorName").orEmpty().ifBlank { "Member" }} (${doc.getString("authorRole").orEmpty().ifBlank { "Parent" }})",
                            body = msg,
                            likes = (doc.getLong("likesCount") ?: 0L).toInt().coerceAtLeast(0),
                            isCrossSchool = doc.getBoolean("isCrossSchool") ?: false
                        )
                    }
                    cont.resume(Result.success(items))
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resume(Result.failure(err))
                }
        }.getOrElse { return Result.failure(it) }

        if (!includeCrossSchool) return Result.success(orgList)
        val crossList = suspendCancellableCoroutine<List<ParentSyncedPost>> { cont ->
            db.collection("crossSchoolPosts")
                .orderBy("createdAtMs", Query.Direction.DESCENDING)
                .limit(10)
                .get()
                .addOnSuccessListener { snap ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val items = snap.documents.mapNotNull { doc ->
                        val msg = doc.getString("message")?.trim().orEmpty()
                        if (msg.isBlank()) return@addOnSuccessListener.let { emptyList<ParentSyncedPost>() }
                        ParentSyncedPost(
                            id = doc.id,
                            channel = "Cross-School Forum",
                            authorAlias = "${doc.getString("authorName").orEmpty().ifBlank { "Educator" }} · ${doc.getString("schoolName").orEmpty()}",
                            body = msg,
                            likes = (doc.getLong("likesCount") ?: 0L).toInt().coerceAtLeast(0),
                            isCrossSchool = true
                        )
                    }
                    cont.resume(items)
                }
                .addOnFailureListener { if (cont.isActive) cont.resume(emptyList()) }
        }
        return Result.success((orgList + crossList).distinctBy { it.id })
    }

    suspend fun publishCommunityPost(
        context: Context,
        orgId: String,
        schoolName: String,
        classTag: String,
        authorName: String,
        body: String,
        isCrossSchool: Boolean
    ): Result<String> {
        val uid = currentUid()
        if (orgId.isBlank() || uid.isBlank()) return Result.failure(IllegalStateException("Sign in required"))
        val db = firestoreOrNull(context) ?: return Result.failure(IllegalStateException("offline"))
        val cleanBody = body.trim().take(800)
        if (cleanBody.isBlank()) return Result.failure(IllegalArgumentException("Empty post"))
        val col = db.collection("organisations").document(orgId).collection("communityPosts")
        val docId = col.document().id
        val nowMs = System.currentTimeMillis()
        val orgPayload = hashMapOf<String, Any>(
            "channel" to if (isCrossSchool) "network" else "parents",
            "groupTag" to classTag.trim().ifBlank { "General" }.take(60),
            "authorName" to authorName.trim().ifBlank { "Parent" }.take(80),
            "authorRole" to "Parent",
            "authorUid" to uid,
            "message" to cleanBody,
            "likesCount" to 0L,
            "isCrossSchool" to isCrossSchool,
            "createdAtMs" to nowMs,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return suspendCancellableCoroutine { cont ->
            col.document(docId).set(orgPayload)
                .addOnSuccessListener {
                    if (isCrossSchool) {
                        val crossPayload = hashMapOf<String, Any>(
                            "orgId" to orgId,
                            "schoolName" to schoolName.trim().ifBlank { "Partner Parent" }.take(120),
                            "authorUid" to uid,
                            "authorName" to authorName.trim().ifBlank { "Parent" }.take(80),
                            "message" to cleanBody,
                            "likesCount" to 0L,
                            "createdAtMs" to nowMs,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        db.collection("crossSchoolPosts").document(docId).set(crossPayload)
                    }
                    if (cont.isActive) cont.resume(Result.success(docId))
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resume(Result.failure(err))
                }
        }
    }

    fun likeCommunityPost(context: Context, orgId: String, postId: String, isCrossSchool: Boolean) {
        if (orgId.isBlank() || postId.isBlank() || currentUid().isBlank()) return
        val db = firestoreOrNull(context) ?: return
        val inc = mapOf("likesCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        db.collection("organisations").document(orgId)
            .collection("communityPosts").document(postId).update(inc)
        if (isCrossSchool) {
            db.collection("crossSchoolPosts").document(postId).update(inc)
        }
    }
}
