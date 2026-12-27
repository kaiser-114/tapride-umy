package id.ac.umy.tapride.bridge

/**
 * JNI bridge to the Rust domain engine compiled as `libtapride_core.so`.
 *
 * All business rules (single-use QR rotation, anti-replay, brake-check guard,
 * one-bike cap, auto-suspension, and Admin-only officer device grants) live
 * inside `rust/tapride-core`.
 */
object TapRideNativeBridge {
    private var loaded: Boolean = false

    init {
        loaded = try {
            System.loadLibrary("tapride_core")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    val isNativeLoaded: Boolean
        get() = loaded

    external fun nativeInitState(): String

    external fun nativeDispatch(stateJson: String, actionJson: String): String

    external fun nativeBuildQrPayload(stationId: String, token: String): String

    external fun nativeFormatQrInput(raw: String): String

    external fun nativeGetEngineVersion(): String
}
