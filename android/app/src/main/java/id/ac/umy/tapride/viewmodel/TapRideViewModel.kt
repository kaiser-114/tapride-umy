package id.ac.umy.tapride.viewmodel

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.ac.umy.tapride.bridge.TapRideNativeBridge
import id.ac.umy.tapride.data.RemoteSyncClient
import id.ac.umy.tapride.model.ActionResponse
import id.ac.umy.tapride.model.ImplementationPhase
import id.ac.umy.tapride.model.TapRideState
import id.ac.umy.tapride.ui.screens.DEFAULT_ADMIN_WEB_URL
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

data class TapRideUiState(
    val state: TapRideState = TapRideState(),
    val message: String? = null,
    val isError: Boolean = false,
    val isNativeLoaded: Boolean = false,
    val engineVersion: String = "unavailable",
    val syncBaseUrl: String = DEFAULT_ADMIN_WEB_URL.substringBefore("/?"),
    val syncConnected: Boolean = false,
    val deviceId: String = "AND-DEV-01",
    val deviceName: String = "Perangkat Android",
)

class TapRideViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("tapride_prefs", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val syncClient = RemoteSyncClient()

    private val deviceId: String = prefs.getString("device_id", null) ?: run {
        val created = "AND-${UUID.randomUUID().toString().replace("-", "").take(6).uppercase()}"
        prefs.edit().putString("device_id", created).apply()
        created
    }

    private val deviceName: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        .ifBlank { "Perangkat Android" }

    private val _uiState = MutableStateFlow(loadInitialUiState())
    val uiState: StateFlow<TapRideUiState> = _uiState.asStateFlow()

    init {
        startQrCountdownLoop()
        startRemoteSyncLoop()
    }

    private fun loadInitialUiState(): TapRideUiState {
        val savedSyncUrl = prefs.getString(
            "sync_base_url",
            DEFAULT_ADMIN_WEB_URL.substringBefore("/?"),
        ) ?: DEFAULT_ADMIN_WEB_URL.substringBefore("/?")

        val loaded = TapRideNativeBridge.isNativeLoaded
        val engineVer = if (loaded) {
            TapRideNativeBridge.nativeGetEngineVersion()
        } else {
            "native-not-loaded"
        }
        val state = if (loaded) {
            val raw = TapRideNativeBridge.nativeInitState()
            runCatching { json.decodeFromString(TapRideState.serializer(), raw) }
                .getOrElse { TapRideState() }
        } else {
            TapRideState()
        }
        return TapRideUiState(
            state = state,
            isNativeLoaded = loaded,
            engineVersion = engineVer,
            syncBaseUrl = savedSyncUrl,
            deviceId = deviceId,
            deviceName = deviceName,
        )
    }

    private fun startQrCountdownLoop() {
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                if (_uiState.value.isNativeLoaded) {
                    dispatchAction(buildJsonObject { put("type", "tickQrCountdown") }, push = false, silent = true)
                }
            }
        }
    }

    private fun startRemoteSyncLoop() {
        viewModelScope.launch {
            while (true) {
                val current = _uiState.value
                val result = syncClient.fetchAndMerge(current.syncBaseUrl, current.state)
                _uiState.update { ui ->
                    val nextState = result.mergedState ?: ui.state
                    ui.copy(state = nextState, syncConnected = result.ok)
                }
                delay(3000L)
            }
        }
    }

    private fun dispatchAction(
        actionObj: JsonObject,
        push: Boolean = true,
        silent: Boolean = false,
    ) {
        if (!TapRideNativeBridge.isNativeLoaded) {
            if (!silent) {
                _uiState.update {
                    it.copy(
                        message = "Mesin Rust (libtapride_core.so) belum termuat pada build ini.",
                        isError = true,
                    )
                }
            }
            return
        }
        val currentState = _uiState.value.state
        val stateJson = json.encodeToString(TapRideState.serializer(), currentState)
        val rawResp = TapRideNativeBridge.nativeDispatch(stateJson, actionObj.toString())
        val resp = runCatching {
            json.decodeFromString(ActionResponse.serializer(), rawResp)
        }.getOrNull() ?: return

        _uiState.update { ui ->
            ui.copy(
                state = resp.state,
                message = if (silent) ui.message else resp.message,
                isError = if (silent) ui.isError else !resp.ok,
            )
        }

        if (push && resp.ok) {
            val base = _uiState.value.syncBaseUrl
            viewModelScope.launch {
                val pushed = syncClient.pushOfficerOrState(base, resp.state)
                if (pushed) {
                    _uiState.update { it.copy(syncConnected = true) }
                }
            }
        }
    }

    fun loginWithEmail(name: String, nim: String, email: String) {
        dispatchAction(
            buildJsonObject {
                put("type", "loginEmail")
                put("name", name)
                put("nim", nim)
                put("email", email)
                put("deviceId", deviceId)
                put("deviceName", deviceName)
            },
            push = false,
        )
    }

    fun loginPreset(accountId: String) {
        dispatchAction(
            buildJsonObject {
                put("type", "loginPreset")
                put("accountId", accountId)
                put("deviceId", deviceId)
                put("deviceName", deviceName)
            },
            push = false,
        )
    }

    fun logout() {
        dispatchAction(buildJsonObject { put("type", "logout") }, push = false)
    }

    fun requestOfficerAccess(stationId: String) {
        dispatchAction(
            buildJsonObject {
                put("type", "requestOfficerAccess")
                put("stationId", stationId)
                put("deviceId", deviceId)
                put("deviceName", deviceName)
            },
            push = true,
        )
    }

    fun rotateQrManual(stationId: String) {
        dispatchAction(
            buildJsonObject {
                put("type", "rotateStationQr")
                put("stationId", stationId)
                put("consumed", false)
            },
            push = true,
        )
    }

    fun scanToken(rawToken: String, method: String = "qr", targetStationId: String? = null) {
        dispatchAction(
            buildJsonObject {
                put("type", "scanToken")
                put("rawToken", rawToken)
                put("method", method)
                put("targetStationId", targetStationId)
            },
            push = true,
        )
    }

    fun clearScan() {
        dispatchAction(buildJsonObject { put("type", "clearScanState") }, push = false)
    }

    fun borrowBike(bikeId: String, safetyChecked: Boolean) {
        dispatchAction(
            buildJsonObject {
                put("type", "borrowBike")
                put("bikeId", bikeId)
                put("safetyChecked", safetyChecked)
            },
            push = true,
        )
    }

    fun submitPhotoReturn(stationId: String, photoDataUrl: String?) {
        dispatchAction(
            buildJsonObject {
                put("type", "submitPhotoReturn")
                put("stationId", stationId)
                put("photoDataUrl", photoDataUrl)
            },
            push = true,
        )
    }

    fun verifyPhysicalReturn(loanId: String, isValid: Boolean) {
        dispatchAction(
            buildJsonObject {
                put("type", "verifyPhysicalReturn")
                put("loanId", loanId)
                put("isValid", isValid)
            },
            push = true,
        )
    }

    fun reportDamage(historyId: String, issue: String?) {
        dispatchAction(
            buildJsonObject {
                put("type", "reportDamage")
                put("historyId", historyId)
                put("issue", issue)
            },
            push = true,
        )
    }

    fun markStockChecked() {
        dispatchAction(buildJsonObject { put("type", "markStockChecked") }, push = false, silent = true)
    }

    fun setPhase(phase: ImplementationPhase) {
        val wire = if (phase == ImplementationPhase.IOT) "iot" else "pilot"
        dispatchAction(
            buildJsonObject {
                put("type", "setPhase")
                put("phase", wire)
            },
            push = true,
        )
    }

    fun updateSyncUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        prefs.edit().putString("sync_base_url", clean).apply()
        _uiState.update { it.copy(syncBaseUrl = clean) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null, isError = false) }
    }

    fun buildQrPayload(stationId: String, token: String): String {
        return if (TapRideNativeBridge.isNativeLoaded) {
            TapRideNativeBridge.nativeBuildQrPayload(stationId, token)
        } else {
            "TAPRIDE:${token.uppercase()}"
        }
    }

    fun formatQrInput(raw: String): String {
        return if (TapRideNativeBridge.isNativeLoaded) {
            TapRideNativeBridge.nativeFormatQrInput(raw)
        } else {
            val clean = raw.filter { it.isLetterOrDigit() }.uppercase().take(6)
            if (clean.length <= 2) clean else "${clean.take(2)}-${clean.drop(2)}"
        }
    }
}
