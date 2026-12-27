package id.ac.umy.tapride.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ImplementationPhase {
    @SerialName("pilot")
    PILOT,

    @SerialName("iot")
    IOT,
}

@Serializable
enum class AccountRole {
    @SerialName("student")
    STUDENT,

    @SerialName("officer")
    OFFICER,

    @SerialName("admin")
    ADMIN,
}

@Serializable
enum class StudentStatus {
    @SerialName("Aktif")
    AKTIF,

    @SerialName("Auto-Suspended")
    AUTO_SUSPENDED,
}

@Serializable
enum class OfficerGrantStatus {
    @SerialName("none")
    NONE,

    @SerialName("pending")
    PENDING,

    @SerialName("active")
    ACTIVE,

    @SerialName("revoked")
    REVOKED,
}

@Serializable
data class OfficerGrant(
    val status: OfficerGrantStatus = OfficerGrantStatus.NONE,
    val stationId: String? = null,
    val deviceId: String = "",
    val deviceName: String = "",
    val requestedAt: String? = null,
    val grantedBy: String? = null,
    val grantedAt: String? = null,
    val revokedAt: String? = null,
    val note: String? = null,
)

@Serializable
data class UserAccount(
    val id: String,
    val name: String,
    val nim: String,
    val email: String,
    val role: AccountRole,
    val studentStatus: StudentStatus = StudentStatus.AKTIF,
    val officerGrant: OfficerGrant = OfficerGrant(),
)

@Serializable
data class Station(
    val id: String,
    val code: String,
    val name: String,
    val shortName: String,
    val pilot: Boolean,
    val officers: String,
    val totalFleet: Int,
    val iotEnabled: Boolean,
    val trips: Int,
)

@Serializable
enum class BikeStatus {
    @SerialName("Siap Pakai")
    SIAP_PAKAI,

    @SerialName("Dipinjam")
    DIPINJAM,

    @SerialName("Perlu Cek Rem")
    PERLU_CEK_REM,
}

@Serializable
data class Bike(
    val id: String,
    val stationId: String,
    val status: BikeStatus,
    val brake: String,
    val lockState: String,
)

@Serializable
data class QrTokenEntry(
    val token: String,
    val usedCount: Int,
)

@Serializable
enum class LoanStatus {
    @SerialName("Sedang Dipinjam")
    SEDANG_DIPINJAM,

    @SerialName("Menunggu Verifikasi Fisik")
    MENUNGGU_VERIFIKASI_FISIK,
}

@Serializable
data class ActiveLoan(
    val id: String,
    val studentId: String,
    val studentName: String,
    val nim: String,
    val email: String,
    val bikeId: String,
    val fromStation: String,
    val toStation: String? = null,
    val startedAt: String,
    val status: LoanStatus,
    val borrowMethod: String,
    val returnMode: String? = null,
    val watermark: String? = null,
    val photoDataUrl: String? = null,
    val tokenUsed: String,
)

@Serializable
enum class TicketStatus {
    @SerialName("Menunggu Mekanik")
    MENUNGGU_MEKANIK,

    @SerialName("Selesai")
    SELESAI,
}

@Serializable
data class DamageTicket(
    val id: String,
    val bikeId: String,
    val stationName: String,
    val issue: String,
    val reporter: String,
    val time: String,
    val status: TicketStatus,
)

@Serializable
enum class TripResult {
    @SerialName("Selesai")
    SELESAI,

    @SerialName("Ditangguhkan")
    DITANGGUHKAN,
}

@Serializable
data class TripHistory(
    val id: String,
    val studentId: String,
    val studentName: String,
    val nim: String,
    val email: String,
    val bikeId: String,
    val fromStation: String,
    val toStation: String,
    val route: String,
    val startedAt: String,
    val returnedAt: String,
    val duration: String,
    val borrowMethod: String,
    val returnMethod: String,
    val tokenUsed: String,
    val verifiedBy: String,
    val note: String,
    val result: TripResult,
    val damageReported: Boolean = false,
)

@Serializable
data class DemoProgress(
    val checkedStock: Boolean = false,
    val borrowedBike: Boolean = false,
    val returnedBike: Boolean = false,
    val reportedDamage: Boolean = false,
    val inspectedIot: Boolean = false,
)

@Serializable
data class TapRideState(
    val phase: ImplementationPhase = ImplementationPhase.PILOT,
    val currentAccountId: String? = null,
    val accounts: List<UserAccount> = emptyList(),
    val stations: List<Station> = emptyList(),
    val bikes: List<Bike> = emptyList(),
    val qrSecondsLeft: Int = 30,
    val qrTokens: Map<String, QrTokenEntry> = emptyMap(),
    val activeStationId: String = "pos-f",
    val scannedStationId: String? = null,
    val scannedToken: String? = null,
    val activeLoans: List<ActiveLoan> = emptyList(),
    val damageTickets: List<DamageTicket> = emptyList(),
    val history: List<TripHistory> = emptyList(),
    val demoProgress: DemoProgress = DemoProgress(),
    val updatedAt: Long = 0L,
) {
    val currentAccount: UserAccount?
        get() = currentAccountId?.let { id -> accounts.find { it.id == id } }

    fun getStation(stationId: String): Station? = stations.find { it.id == stationId }

    fun visibleStations(): List<Station> =
        if (phase == ImplementationPhase.PILOT) stations.filter { it.pilot } else stations
}

@Serializable
data class ActionResponse(
    val ok: Boolean,
    val message: String,
    val code: String,
    val state: TapRideState,
)
