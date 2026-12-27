package id.ac.umy.tapride.data

import id.ac.umy.tapride.model.AccountRole
import id.ac.umy.tapride.model.ImplementationPhase
import id.ac.umy.tapride.model.OfficerGrant
import id.ac.umy.tapride.model.OfficerGrantStatus
import id.ac.umy.tapride.model.QrTokenEntry
import id.ac.umy.tapride.model.StudentStatus
import id.ac.umy.tapride.model.TapRideState
import id.ac.umy.tapride.model.UserAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class RemoteFetchResult(
    val ok: Boolean,
    val mergedState: TapRideState?,
    val updatedAt: Long,
)

/**
 * Sync client for the Vercel Admin Control Panel (`/api/state`).
 *
 * Bridges seamlessly between the Android Rust schema (`accounts` + `currentAccountId`)
 * and the Web/PWA schema (`students` + `officerAccess`) so Admin grants/revokes on
 * Vercel immediately unlock or lock dynamic Pos QR codes on Android phones.
 */
class RemoteSyncClient {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun fetchAndMerge(
        baseUrl: String,
        localState: TapRideState,
    ): RemoteFetchResult = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isEmpty() || !cleanBase.startsWith("http")) {
            return@withContext RemoteFetchResult(ok = false, mergedState = null, updatedAt = 0L)
        }
        var conn: HttpURLConnection? = null
        try {
            val url = URL("$cleanBase/api/state")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) {
                return@withContext RemoteFetchResult(ok = false, mergedState = null, updatedAt = 0L)
            }
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
            val root = json.parseToJsonElement(body).jsonObject
            val stateObj = root["state"] as? JsonObject
                ?: return@withContext RemoteFetchResult(ok = true, mergedState = null, updatedAt = 0L)
            val remoteUpdatedAt = stateObj["updatedAt"]?.jsonPrimitive?.longOrNull ?: 0L
            if (remoteUpdatedAt <= localState.updatedAt) {
                return@withContext RemoteFetchResult(
                    ok = true,
                    mergedState = null,
                    updatedAt = remoteUpdatedAt,
                )
            }

            val merged = if (stateObj.containsKey("accounts")) {
                val decoded = json.decodeFromJsonElement(TapRideState.serializer(), stateObj)
                decoded.copy(currentAccountId = localState.currentAccountId)
            } else {
                mergeWebSchemaIntoLocal(stateObj, localState, remoteUpdatedAt)
            }
            RemoteFetchResult(ok = true, mergedState = merged, updatedAt = remoteUpdatedAt)
        } catch (_: Exception) {
            RemoteFetchResult(ok = false, mergedState = null, updatedAt = 0L)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun pushOfficerOrState(
        baseUrl: String,
        state: TapRideState,
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isEmpty() || !cleanBase.startsWith("http")) {
            return@withContext false
        }
        var conn: HttpURLConnection? = null
        try {
            val url = URL("$cleanBase/api/state")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 5000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val webCompatibleState = buildWebCompatiblePayload(state)
            val envelope = buildJsonObject {
                put("state", webCompatibleState)
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(envelope.toString())
                writer.flush()
            }
            conn.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    private fun mergeWebSchemaIntoLocal(
        remote: JsonObject,
        local: TapRideState,
        remoteUpdatedAt: Long,
    ): TapRideState {
        val phase = when (remote["phase"]?.jsonPrimitive?.contentOrNull) {
            "iot" -> ImplementationPhase.IOT
            else -> ImplementationPhase.PILOT
        }
        val qrSecondsLeft = remote["qrSecondsLeft"]?.jsonPrimitive?.intOrNull ?: local.qrSecondsLeft
        val mergedTokens = local.qrTokens.toMutableMap()
        (remote["qrTokens"] as? JsonObject)?.forEach { (stationId, value) ->
            val obj = value as? JsonObject ?: return@forEach
            val token = obj["token"]?.jsonPrimitive?.contentOrNull ?: return@forEach
            val usedCount = obj["usedCount"]?.jsonPrimitive?.intOrNull ?: 0
            mergedTokens[stationId] = QrTokenEntry(token = token, usedCount = usedCount)
        }

        val accountsByEmail = local.accounts.associateBy { it.email.lowercase() }.toMutableMap()

        // Merge officer grant decisions from Vercel Admin Web
        (remote["officerAccess"] as? JsonArray)?.forEach { el ->
            val obj = el as? JsonObject ?: return@forEach
            val email = obj["email"]?.jsonPrimitive?.contentOrNull?.lowercase() ?: return@forEach
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: "off-remote"
            val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: email
            val statusStr = obj["status"]?.jsonPrimitive?.contentOrNull ?: "none"
            val status = when (statusStr) {
                "active" -> OfficerGrantStatus.ACTIVE
                "pending" -> OfficerGrantStatus.PENDING
                "revoked" -> OfficerGrantStatus.REVOKED
                else -> OfficerGrantStatus.NONE
            }
            val grant = OfficerGrant(
                status = status,
                stationId = obj["stationId"]?.jsonPrimitive?.contentOrNull,
                deviceId = obj["deviceId"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                deviceName = obj["deviceName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                requestedAt = obj["requestedAt"]?.jsonPrimitive?.contentOrNull,
                grantedBy = obj["grantedBy"]?.jsonPrimitive?.contentOrNull,
                grantedAt = obj["grantedAt"]?.jsonPrimitive?.contentOrNull,
                revokedAt = obj["revokedAt"]?.jsonPrimitive?.contentOrNull,
                note = obj["note"]?.jsonPrimitive?.contentOrNull,
            )
            val existing = accountsByEmail[email]
            if (existing != null) {
                accountsByEmail[email] = existing.copy(
                    name = name,
                    role = AccountRole.OFFICER,
                    officerGrant = grant,
                )
            } else {
                accountsByEmail[email] = UserAccount(
                    id = id,
                    name = name,
                    nim = "STF-WEB",
                    email = email,
                    role = AccountRole.OFFICER,
                    studentStatus = StudentStatus.AKTIF,
                    officerGrant = grant,
                )
            }
        }

        // Merge student suspension/restore updates from Admin Web
        (remote["students"] as? JsonArray)?.forEach { el ->
            val obj = el as? JsonObject ?: return@forEach
            val email = obj["email"]?.jsonPrimitive?.contentOrNull?.lowercase() ?: return@forEach
            val statusStr = obj["status"]?.jsonPrimitive?.contentOrNull ?: "Aktif"
            val stStatus = if (statusStr == "Auto-Suspended") {
                StudentStatus.AUTO_SUSPENDED
            } else {
                StudentStatus.AKTIF
            }
            val existing = accountsByEmail[email]
            if (existing != null && existing.role == AccountRole.STUDENT) {
                accountsByEmail[email] = existing.copy(studentStatus = stStatus)
            }
        }

        return local.copy(
            phase = phase,
            qrSecondsLeft = qrSecondsLeft,
            qrTokens = mergedTokens,
            accounts = accountsByEmail.values.toList(),
            updatedAt = remoteUpdatedAt,
        )
    }

    private fun buildWebCompatiblePayload(state: TapRideState): JsonObject {
        val stateJson = json.encodeToJsonElement(TapRideState.serializer(), state).jsonObject
        val studentsArray = buildJsonArray {
            state.accounts
                .filter { it.role == AccountRole.STUDENT }
                .forEach { acc ->
                    add(
                        buildJsonObject {
                            put("id", acc.id)
                            put("name", acc.name)
                            put("nim", acc.nim)
                            put("email", acc.email)
                            put(
                                "status",
                                if (acc.studentStatus == StudentStatus.AUTO_SUSPENDED) {
                                    "Auto-Suspended"
                                } else {
                                    "Aktif"
                                },
                            )
                        },
                    )
                }
        }
        val officerArray = buildJsonArray {
            state.accounts
                .filter { it.role == AccountRole.OFFICER }
                .forEach { acc ->
                    val statusWire = when (acc.officerGrant.status) {
                        OfficerGrantStatus.ACTIVE -> "active"
                        OfficerGrantStatus.PENDING -> "pending"
                        OfficerGrantStatus.REVOKED -> "revoked"
                        OfficerGrantStatus.NONE -> "none"
                    }
                    add(
                        buildJsonObject {
                            put("id", acc.id)
                            put("name", acc.name)
                            put("email", acc.email)
                            put("status", statusWire)
                            put("stationId", acc.officerGrant.stationId ?: "pos-f")
                            put("deviceId", acc.officerGrant.deviceId)
                            put("deviceName", acc.officerGrant.deviceName)
                            put("requestedAt", acc.officerGrant.requestedAt)
                            put("grantedBy", acc.officerGrant.grantedBy)
                            put("grantedAt", acc.officerGrant.grantedAt)
                            put("revokedAt", acc.officerGrant.revokedAt)
                            put("note", acc.officerGrant.note)
                        },
                    )
                }
        }
        val activeStudentId = state.currentAccount
            ?.takeIf { it.role == AccountRole.STUDENT }
            ?.id
            ?: state.accounts.firstOrNull { it.role == AccountRole.STUDENT }?.id
            ?: "m1"

        return buildJsonObject {
            stateJson.forEach { (k, v) -> put(k, v) }
            put("activeStudentId", JsonPrimitive(activeStudentId))
            put("loggedOut", JsonPrimitive(state.currentAccountId == null))
            put("students", studentsArray)
            put("officerAccess", officerArray)
        }
    }
}
