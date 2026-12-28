package com.example.parent.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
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
    val targetAudience: String = "ALL",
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
    val wireChannel: String = "",
    val groupTag: String = "General",
    val authorRole: String = "Parent",
    val authorAlias: String,
    val body: String,
    val likes: Int,
    val isCrossSchool: Boolean = false,
    val createdAtMs: Long = 0L
)

data class ParentBusLiveFeed(
    val alerts: List<ParentSyncedPost> = emptyList(),
    val circulars: List<ParentStudyResourceItem> = emptyList()
)

/**
 * Authenticated HTTP/REST sync bridge for Parent Suite features (`suitePolicies`,
 * `studyResources`, `videoRooms`, `communityPosts`, `crossSchoolPosts`, and `guardianLinks`).
 *
 * Uses Firestore REST v1 + Cloud Functions HTTPS endpoints directly so the core read-only
 * client Firestore architecture (`ParentLinkCodeRepository` only) remains strictly isolated.
 */
object ParentSuiteCloudSync {

    private fun currentUid(): String = runCatching {
        FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    }.getOrDefault("")

    private fun resolveProjectAndDb(context: Context): Pair<String, String>? {
        val appCtx = context.applicationContext
        val hasApp = runCatching { FirebaseApp.getApps(appCtx).isNotEmpty() }.getOrDefault(false)
        if (!hasApp) return null
        val projectId = runCatching {
            FirebaseApp.getInstance().options.projectId?.trim().orEmpty()
        }.getOrDefault("")
        if (projectId.isBlank()) return null
        val dbId = ParentFirestoreProvider.resolveDatabaseId(appCtx).ifBlank { "(default)" }
        return projectId to dbId
    }

    private suspend fun fetchIdTokenOrNull(context: Context): String? {
        val hasApp = runCatching { FirebaseApp.getApps(context.applicationContext).isNotEmpty() }.getOrDefault(false)
        if (!hasApp) return null
        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() ?: return null
        return suspendCancellableCoroutine { cont ->
            user.getIdToken(false)
                .addOnSuccessListener { if (cont.isActive) cont.resume(it?.token) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        }
    }

    private suspend fun httpJsonRequest(
        method: String,
        endpointUrl: String,
        token: String,
        payload: String? = null
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 6_000
            readTimeout = 6_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            if (payload != null) doOutput = true
        }
        try {
            if (payload != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to text
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun runOrderedQuery(
        context: Context,
        parentDocSuffix: String,
        collectionId: String,
        limit: Int
    ): Result<List<Pair<String, JSONObject>>> {
        val (projectId, dbId) = resolveProjectAndDb(context)
            ?: return Result.failure(IllegalStateException("offline"))
        val token = fetchIdTokenOrNull(context)
            ?: return Result.failure(IllegalStateException("unauthenticated"))
        val prefix = if (parentDocSuffix.isBlank()) "" else "/$parentDocSuffix"
        val url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/$dbId/documents$prefix:runQuery"
        val queryBody = JSONObject().put(
            "structuredQuery",
            JSONObject()
                .put("from", JSONArray().put(JSONObject().put("collectionId", collectionId)))
                .put(
                    "orderBy",
                    JSONArray().put(
                        JSONObject()
                            .put("field", JSONObject().put("fieldPath", "createdAtMs"))
                            .put("direction", "DESCENDING")
                    )
                )
                .put("limit", limit)
        ).toString()

        return runCatching {
            val (code, raw) = httpJsonRequest("POST", url, token, queryBody)
            if (code !in 200..299) error("http_$code")
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val doc = arr.optJSONObject(i)?.optJSONObject("document") ?: continue
                    val docName = doc.optString("name").substringAfterLast('/')
                    val fields = doc.optJSONObject("fields") ?: continue
                    if (docName.isNotBlank()) add(docName to fields)
                }
            }
        }
    }

    private fun JSONObject.strField(key: String, fallback: String = ""): String =
        optJSONObject(key)?.optString("stringValue")?.takeIf { it.isNotBlank() } ?: fallback

    private fun JSONObject.boolField(key: String, fallback: Boolean): Boolean {
        val f = optJSONObject(key) ?: return fallback
        return if (f.has("booleanValue")) f.optBoolean("booleanValue", fallback) else fallback
    }

    private fun JSONObject.intField(key: String, fallback: Int = 0): Int {
        val f = optJSONObject(key) ?: return fallback
        val strInt = f.optString("integerValue")
        if (strInt.isNotBlank()) return strInt.toLongOrNull()?.toInt() ?: fallback
        return if (f.has("doubleValue")) f.optDouble("doubleValue", fallback.toDouble()).toInt() else fallback
    }

    private fun JSONObject.longField(key: String, fallback: Long = 0L): Long {
        val f = optJSONObject(key) ?: return fallback
        val strLong = f.optString("integerValue")
        if (strLong.isNotBlank()) return strLong.toLongOrNull() ?: fallback
        return if (f.has("doubleValue")) f.optDouble("doubleValue", fallback.toDouble()).toLong() else fallback
    }

    fun isAudioRoomTopic(topic: String): Boolean =
        topic.contains("[Audio", ignoreCase = true)

    fun roomModeBadge(topic: String, isHindi: Boolean): String = when {
        isAudioRoomTopic(topic) -> if (isHindi) "ऑडियो कॉल" else "Audio Call"
        topic.contains("[Live", ignoreCase = true) -> if (isHindi) "लाइव क्लास" else "Live Class"
        else -> if (isHindi) "वीडियो कॉल" else "Video Call"
    }

    fun resolveLaunchUriString(topic: String, joinUrl: String): String {
        val clean = joinUrl.trim()
        if (clean.isBlank()) return ""
        return if (isAudioRoomTopic(topic) && !clean.contains("#config.")) {
            "$clean#config.startWithVideoMuted=true"
        } else {
            clean
        }
    }

    fun resolveLaunchUri(room: ParentVideoRoomItem): android.net.Uri =
        android.net.Uri.parse(resolveLaunchUriString(room.topic, room.joinUrl))

    private fun JSONObject.strArrayField(key: String, max: Int = 6): List<String> {
        val vals = optJSONObject(key)?.optJSONObject("arrayValue")?.optJSONArray("values") ?: return emptyList()
        return buildList {
            for (i in 0 until vals.length().coerceAtMost(max)) {
                val item = vals.optJSONObject(i)?.optString("stringValue")?.trim().orEmpty()
                if (item.isNotBlank()) add(item)
            }
        }
    }

    private fun strVal(value: String): JSONObject = JSONObject().put("stringValue", value)
    private fun boolVal(value: Boolean): JSONObject = JSONObject().put("booleanValue", value)
    private fun intVal(value: Long): JSONObject = JSONObject().put("integerValue", value.toString())

    suspend fun tryRegisterGuardianSuiteAccess(
        context: Context,
        orgId: String,
        childKey: String = ""
    ) {
        if (orgId.isBlank()) return
        val (projectId, dbId) = resolveProjectAndDb(context) ?: return
        val token = fetchIdTokenOrNull(context) ?: return
        val uid = currentUid()
        if (uid.isNotBlank() && childKey.isNotBlank()) {
            val docPath = "projects/$projectId/databases/$dbId/documents/organisations/$orgId/guardianLinks/$uid"
            val commitUrl = "https://firestore.googleapis.com/v1/projects/$projectId/databases/$dbId/documents:commit"
            val commitBody = JSONObject().put(
                "writes",
                JSONArray().put(
                    JSONObject()
                        .put(
                            "update",
                            JSONObject()
                                .put("name", docPath)
                                .put(
                                    "fields",
                                    JSONObject()
                                        .put("uid", strVal(uid))
                                        .put("orgId", strVal(orgId))
                                        .put("active", boolVal(true))
                                        .put("proofChildKey", strVal(childKey.trim()))
                                )
                        )
                        .put(
                            "updateTransforms",
                            JSONArray().put(
                                JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME")
                            )
                        )
                )
            ).toString()
            val (code, _) = runCatching { httpJsonRequest("POST", commitUrl, token, commitBody) }
                .getOrDefault(0 to "")
            if (code in 200..299) return
        }

        val fnUrl = "https://asia-south1-$projectId.cloudfunctions.net/registerParentSuiteAccess"
        val body = JSONObject().put("data", JSONObject().put("orgId", orgId)).toString()
        runCatching { httpJsonRequest("POST", fnUrl, token, body) }
    }

    suspend fun fetchSuitePolicy(context: Context, orgId: String): Result<ParentSyncedSuitePolicy> {
        if (orgId.isBlank()) return Result.success(ParentSyncedSuitePolicy())
        val (projectId, dbId) = resolveProjectAndDb(context)
            ?: return Result.failure(IllegalStateException("offline"))
        val token = fetchIdTokenOrNull(context)
            ?: return Result.failure(IllegalStateException("unauthenticated"))
        val url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/$dbId/documents/organisations/$orgId/suitePolicies/default"
        return runCatching {
            val (code, raw) = httpJsonRequest("GET", url, token)
            if (code == 404) return@runCatching ParentSyncedSuitePolicy()
            if (code !in 200..299) error("http_$code")
            val fields = JSONObject(raw).optJSONObject("fields") ?: return@runCatching ParentSyncedSuitePolicy()
            val policy = ParentSyncedSuitePolicy(
                allowParentCommunityAccess = fields.boolField("allowParentCommunityAccess", true),
                allowParentVideoPtm = fields.boolField("allowParentVideoPtm", true),
                allowParentOnlineFeeGateway = fields.boolField("allowParentOnlineFeeGateway", true),
                allowParentOfflineChess = fields.boolField("allowParentOfflineChess", true),
                allowParentChildWiki = fields.boolField("allowParentChildWiki", true),
                allowCrossSchoolNetwork = fields.boolField("allowCrossSchoolNetwork", true),
                studyToolsEnabled = fields.boolField("studyToolsEnabled", true),
                uiPattern = ParentUiPattern.fromWire(fields.strField("uiPattern")),
                announcementBanner = fields.strField("announcementBanner")
            )
            ParentSuiteLocalPrefs.setCachedSuiteBanner(context, policy.announcementBanner)
            policy
        }
    }

    suspend fun fetchStudyResources(context: Context, orgId: String): Result<List<ParentStudyResourceItem>> {
        if (orgId.isBlank()) return Result.success(emptyList())
        return runOrderedQuery(context, "organisations/$orgId", "studyResources", 30).map { docs ->
            docs.mapNotNull { (docId, fields) ->
                val audience = fields.strField("targetAudience", "ALL").uppercase()
                if (audience == "TRANSPORT") return@mapNotNull null
                val title = fields.strField("title").trim()
                val body = fields.strField("body").trim()
                if (title.isBlank() || body.isBlank()) return@mapNotNull null
                ParentStudyResourceItem(
                    id = docId,
                    kind = fields.strField("kind", "STUDY_CARD"),
                    title = title,
                    subjectOrRoute = fields.strField("subjectOrRoute", "General"),
                    body = body,
                    quizOptions = fields.strArrayField("quizOptions", 6),
                    correctOptionIdx = fields.intField("correctOptionIdx", -1),
                    targetAudience = audience,
                    createdByName = fields.strField("createdByName", "Faculty")
                )
            }
        }
    }

    suspend fun fetchVideoRooms(context: Context, orgId: String): Result<List<ParentVideoRoomItem>> {
        if (orgId.isBlank()) return Result.success(emptyList())
        return runOrderedQuery(context, "organisations/$orgId", "videoRooms", 8).map { docs ->
            docs.mapNotNull { (docId, fields) ->
                val active = fields.boolField("active", true)
                val role = fields.strField("targetRole").uppercase()
                if (!active || (role != "ALL" && role != "PARENT")) return@mapNotNull null
                val url = fields.strField("joinUrl").trim()
                val topic = fields.strField("topic").trim()
                if (url.isBlank() || topic.isBlank()) return@mapNotNull null
                ParentVideoRoomItem(
                    id = docId,
                    topic = topic,
                    roomCode = fields.strField("roomCode"),
                    joinUrl = url,
                    targetRole = role,
                    createdByName = fields.strField("createdByName", "Teacher")
                )
            }
        }
    }

    suspend fun fetchCommunityPosts(
        context: Context,
        orgId: String,
        includeCrossSchool: Boolean
    ): Result<List<ParentSyncedPost>> {
        if (orgId.isBlank()) return Result.success(emptyList())
        val orgList = runOrderedQuery(context, "organisations/$orgId", "communityPosts", 30).map { docs ->
            docs.mapNotNull { (docId, fields) ->
                val msg = fields.strField("message").trim()
                if (msg.isBlank()) return@mapNotNull null
                val wireCh = fields.strField("channel").lowercase()
                val role = fields.strField("authorRole", "Parent")
                val groupTag = fields.strField("groupTag", "General")
                val displayCh = when (wireCh) {
                    "network" -> "Cross-School Forum"
                    "parents" -> "Feedback & Leave"
                    "transport" -> "Transport Alert"
                    "campus" -> "School Notice"
                    else -> "Class Group"
                }
                ParentSyncedPost(
                    id = docId,
                    channel = displayCh,
                    wireChannel = wireCh,
                    groupTag = groupTag,
                    authorRole = role,
                    authorAlias = "${fields.strField("authorName", "Member")} ($role)",
                    body = msg,
                    likes = fields.intField("likesCount", 0).coerceAtLeast(0),
                    isCrossSchool = fields.boolField("isCrossSchool", false),
                    createdAtMs = fields.longField("createdAtMs", 0L)
                )
            }
        }.getOrElse { return Result.failure(it) }

        if (!includeCrossSchool) return Result.success(orgList.sortedByDescending { it.createdAtMs })
        val crossList = runOrderedQuery(context, "", "crossSchoolPosts", 12).map { docs ->
            docs.mapNotNull { (docId, fields) ->
                val msg = fields.strField("message").trim()
                if (msg.isBlank()) return@mapNotNull null
                ParentSyncedPost(
                    id = docId,
                    channel = "Cross-School Forum",
                    wireChannel = "network",
                    groupTag = "Network",
                    authorRole = "Educator",
                    authorAlias = "${fields.strField("authorName", "Educator")} · ${fields.strField("schoolName")}",
                    body = msg,
                    likes = fields.intField("likesCount", 0).coerceAtLeast(0),
                    isCrossSchool = true,
                    createdAtMs = fields.longField("createdAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
        return Result.success((orgList + crossList).distinctBy { it.id }.sortedByDescending { it.createdAtMs })
    }

    suspend fun fetchTransportAlertsAndCirculars(
        context: Context,
        orgId: String
    ): Result<ParentBusLiveFeed> {
        if (orgId.isBlank()) return Result.success(ParentBusLiveFeed())
        val posts = fetchCommunityPosts(context, orgId, includeCrossSchool = false)
            .getOrElse { return Result.failure(it) }
        val alerts = posts.filter { it.wireChannel == "transport" || it.channel == "Transport Alert" }.take(4)
        val resources = fetchStudyResources(context, orgId).getOrDefault(emptyList())
        val circulars = resources.filter {
            (it.kind.equals("CIRCULAR", ignoreCase = true) ||
                it.kind.equals("STUDY_CARD", ignoreCase = true)) &&
                (it.targetAudience.equals("ALL", ignoreCase = true) ||
                    it.targetAudience.equals("PARENT", ignoreCase = true) ||
                    it.targetAudience.equals("PARENTS", ignoreCase = true))
        }.take(3)
        val campusCircularPosts = posts
            .filter { it.wireChannel == "campus" || it.channel == "School Notice" }
            .take(3)
            .map {
                ParentStudyResourceItem(
                    id = "notice_${it.id}",
                    kind = "STUDY_CARD",
                    title = it.authorAlias.ifBlank { "School Notice" },
                    subjectOrRoute = it.groupTag,
                    body = it.body,
                    targetAudience = "PARENT",
                    createdAtMs = it.createdAtMs
                )
            }
        return Result.success(
            ParentBusLiveFeed(
                alerts = alerts,
                circulars = (circulars + campusCircularPosts).distinctBy { it.id }.take(4)
            )
        )
    }

    suspend fun publishCommunityPost(
        context: Context,
        orgId: String,
        schoolName: String,
        classTag: String,
        authorName: String,
        body: String,
        isCrossSchool: Boolean,
        wireChannelOverride: String? = null
    ): Result<String> {
        val uid = currentUid()
        if (orgId.isBlank() || uid.isBlank()) return Result.failure(IllegalStateException("Sign in required"))
        val (projectId, dbId) = resolveProjectAndDb(context)
            ?: return Result.failure(IllegalStateException("offline"))
        val token = fetchIdTokenOrNull(context)
            ?: return Result.failure(IllegalStateException("unauthenticated"))
        val cleanBody = body.trim().take(800)
        if (cleanBody.isBlank()) return Result.failure(IllegalArgumentException("Empty post"))
        val docId = "p_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val nowMs = System.currentTimeMillis()
        val docPrefix = "projects/$projectId/databases/$dbId/documents"
        val tsTransforms = JSONArray()
            .put(JSONObject().put("fieldPath", "createdAt").put("setToServerValue", "REQUEST_TIME"))
            .put(JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME"))
        val writes = JSONArray().put(
            JSONObject()
                .put(
                    "update",
                    JSONObject()
                        .put("name", "$docPrefix/organisations/$orgId/communityPosts/$docId")
                        .put(
                            "fields",
                            JSONObject()
                                .put("channel", strVal(wireChannelOverride ?: if (isCrossSchool) "network" else "parents"))
                                .put("groupTag", strVal(classTag.trim().ifBlank { "General" }.take(60)))
                                .put("authorName", strVal(authorName.trim().ifBlank { "Parent" }.take(80)))
                                .put("authorRole", strVal("Parent"))
                                .put("authorUid", strVal(uid))
                                .put("message", strVal(cleanBody))
                                .put("likesCount", intVal(0L))
                                .put("isCrossSchool", boolVal(isCrossSchool))
                                .put("createdAtMs", intVal(nowMs))
                        )
                )
                .put("updateTransforms", tsTransforms)
        )
        if (isCrossSchool) {
            writes.put(
                JSONObject()
                    .put(
                        "update",
                        JSONObject()
                            .put("name", "$docPrefix/crossSchoolPosts/$docId")
                            .put(
                                "fields",
                                JSONObject()
                                    .put("orgId", strVal(orgId))
                                    .put("schoolName", strVal(schoolName.trim().ifBlank { "Partner Parent" }.take(120)))
                                    .put("authorUid", strVal(uid))
                                    .put("authorName", strVal(authorName.trim().ifBlank { "Parent" }.take(80)))
                                    .put("message", strVal(cleanBody))
                                    .put("likesCount", intVal(0L))
                                    .put("createdAtMs", intVal(nowMs))
                            )
                    )
                    .put("updateTransforms", tsTransforms)
            )
        }
        val commitUrl = "https://firestore.googleapis.com/v1/$docPrefix:commit"
        return runCatching {
            val (code, _) = httpJsonRequest("POST", commitUrl, token, JSONObject().put("writes", writes).toString())
            if (code !in 200..299) error("http_$code")
            docId
        }
    }

    suspend fun likeCommunityPost(context: Context, orgId: String, postId: String, isCrossSchool: Boolean) {
        if (orgId.isBlank() || postId.isBlank() || currentUid().isBlank()) return
        val (projectId, dbId) = resolveProjectAndDb(context) ?: return
        val token = fetchIdTokenOrNull(context) ?: return
        val docPrefix = "projects/$projectId/databases/$dbId/documents"
        fun likeTransform(docPath: String): JSONObject = JSONObject().put(
            "transform",
            JSONObject()
                .put("document", docPath)
                .put(
                    "fieldTransforms",
                    JSONArray()
                        .put(JSONObject().put("fieldPath", "likesCount").put("increment", intVal(1L)))
                        .put(JSONObject().put("fieldPath", "updatedAt").put("setToServerValue", "REQUEST_TIME"))
                )
        )
        val writes = JSONArray().put(likeTransform("$docPrefix/organisations/$orgId/communityPosts/$postId"))
        if (isCrossSchool) {
            writes.put(likeTransform("$docPrefix/crossSchoolPosts/$postId"))
        }
        runCatching {
            httpJsonRequest(
                "POST",
                "https://firestore.googleapis.com/v1/$docPrefix:commit",
                token,
                JSONObject().put("writes", writes).toString()
            )
        }
    }
}
