package com.example.firebase

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = FirebaseAuth.getInstance().currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class CloudKbSnapshot(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val summary: String = "",
    val cycleCount: Long = 0L,
    val revisionCount: Long = 0L,
    val rulesCount: Long = 0L,
    val automataCount: Long = 0L,
    val formationsCount: Long = 0L,
    val snapshotData: Map<String, Any?> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudRulesetEntry(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val ruleText: String = "",
    val modality: String = "ruleset",
    val epistemicStatus: String = "explicit",
    val confidence: Double = 0.85,
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("Signed-in user mismatch; refusing cross-user Firestore access.")
        }
        return uid
    }

    fun observeSnapshots(userId: String): Flow<List<CloudKbSnapshot>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/kb_snapshots"
        emitAll(
            db.collection("users").document(uid).collection("kb_snapshots")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudKbSnapshot::class.java,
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

    fun observeRulesets(userId: String): Flow<List<CloudRulesetEntry>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/rulesets"
        emitAll(
            db.collection("users").document(uid).collection("rulesets")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudRulesetEntry::class.java,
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

    suspend fun saveKbSnapshot(
        userId: String,
        title: String,
        summary: String,
        cycleCount: Int,
        revisionCount: Int,
        rulesCount: Int,
        automataCount: Int,
        formationsCount: Int,
        kbJson: JSONObject
    ): Result<String> {
        var docPath = "users/$userId/kb_snapshots"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Snapshot title must be 1-120 characters." }
            val cleanSummary = summary.trim().take(1000)
            val approxBytes = kbJson.toString().toByteArray(Charsets.UTF_8).size
            require(approxBytes <= 750_000) {
                "Knowledge Base snapshot (${approxBytes / 1024} KB) exceeds Firestore document budget (~750 KB). Export locally as JSON instead."
            }

            val nativeMap = jsonObjectToFirestoreMap(kbJson)
            val docRef = db.collection("users").document(uid).collection("kb_snapshots").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "summary" to cleanSummary,
                "cycleCount" to cycleCount.coerceAtLeast(0).toLong(),
                "revisionCount" to revisionCount.coerceAtLeast(0).toLong(),
                "rulesCount" to rulesCount.coerceAtLeast(0).toLong(),
                "automataCount" to automataCount.coerceAtLeast(0).toLong(),
                "formationsCount" to formationsCount.coerceAtLeast(0).toLong(),
                "snapshotData" to nativeMap,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteKbSnapshot(userId: String, snapshotId: String): Result<Unit> {
        val docPath = "users/$userId/kb_snapshots/$snapshotId"
        return try {
            val uid = requireUserId(userId)
            require(snapshotId.isNotBlank()) { "Snapshot ID must not be blank." }
            db.collection("users").document(uid).collection("kb_snapshots")
                .document(snapshotId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveRuleset(
        userId: String,
        title: String,
        ruleText: String,
        modality: String = "ruleset",
        epistemicStatus: String = "explicit",
        confidence: Double = 0.85,
        tags: List<String> = emptyList()
    ): Result<String> {
        var docPath = "users/$userId/rulesets"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(120)
            val cleanText = ruleText.trim().take(20_000)
            require(cleanTitle.isNotEmpty()) { "Ruleset title must not be empty." }
            require(cleanText.isNotEmpty()) { "Ruleset text must not be empty." }
            val validStatus = if (epistemicStatus in VALID_EPISTEMIC_STATUSES) epistemicStatus else "explicit"
            val cleanModality = modality.trim().ifBlank { "ruleset" }.take(40)
            val cleanTags = tags.map { it.trim().take(32) }.filter { it.isNotEmpty() }.take(10)

            val docRef = db.collection("users").document(uid).collection("rulesets").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "ruleText" to cleanText,
                "modality" to cleanModality,
                "epistemicStatus" to validStatus,
                "confidence" to confidence.coerceIn(0.0, 1.0),
                "tags" to cleanTags,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRuleset(userId: String, rulesetId: String): Result<Unit> {
        val docPath = "users/$userId/rulesets/$rulesetId"
        return try {
            val uid = requireUserId(userId)
            require(rulesetId.isNotBlank()) { "Ruleset ID must not be blank." }
            db.collection("users").document(uid).collection("rulesets")
                .document(rulesetId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        private val VALID_EPISTEMIC_STATUSES = setOf("explicit", "empirical", "inferred", "hypothesis")

        fun jsonObjectToFirestoreMap(obj: JSONObject): Map<String, Any> {
            val result = LinkedHashMap<String, Any>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val raw = obj.opt(key)
                if (raw != null && raw !== JSONObject.NULL) {
                    convertJsonValue(raw)?.let { result[key] = it }
                }
            }
            return result
        }

        private fun convertJsonValue(value: Any): Any? = when (value) {
            JSONObject.NULL -> null
            is JSONObject -> jsonObjectToFirestoreMap(value)
            is JSONArray -> {
                val list = ArrayList<Any>(value.length())
                for (i in 0 until value.length()) {
                    val elem = value.opt(i)
                    if (elem != null && elem !== JSONObject.NULL) {
                        convertJsonValue(elem)?.let { list.add(it) }
                    }
                }
                list
            }
            is Int -> value.toLong()
            is Float -> value.toDouble()
            is Long, is Double, is Boolean, is String -> value
            else -> value.toString()
        }

        fun firestoreMapToJsonObject(map: Map<String, Any?>): JSONObject {
            val obj = JSONObject()
            for ((k, v) in map) {
                obj.put(k, convertFirestoreValueToJson(v))
            }
            return obj
        }

        private fun convertFirestoreValueToJson(value: Any?): Any = when (value) {
            null -> JSONObject.NULL
            is Map<*, *> -> {
                val nested = JSONObject()
                value.forEach { (k, v) ->
                    if (k is String) nested.put(k, convertFirestoreValueToJson(v))
                }
                nested
            }
            is Iterable<*> -> {
                val arr = JSONArray()
                value.forEach { arr.put(convertFirestoreValueToJson(it)) }
                arr
            }
            is Timestamp -> value.seconds * 1000L
            else -> value
        }
    }
}
