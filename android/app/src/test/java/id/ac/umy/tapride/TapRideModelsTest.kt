package id.ac.umy.tapride

import id.ac.umy.tapride.model.AccountRole
import id.ac.umy.tapride.model.ImplementationPhase
import id.ac.umy.tapride.model.OfficerGrant
import id.ac.umy.tapride.model.OfficerGrantStatus
import id.ac.umy.tapride.model.Station
import id.ac.umy.tapride.model.StudentStatus
import id.ac.umy.tapride.model.TapRideState
import id.ac.umy.tapride.model.UserAccount
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TapRideModelsTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun tapRideStateRoundTripsCamelCaseJson() {
        val state = TapRideState(
            phase = ImplementationPhase.PILOT,
            currentAccountId = "off-budi",
            accounts = listOf(
                UserAccount(
                    id = "off-budi",
                    name = "Bpk. Budi Hartono",
                    nim = "STF-003",
                    email = "budi.jaga@umy.ac.id",
                    role = AccountRole.OFFICER,
                    studentStatus = StudentStatus.AKTIF,
                    officerGrant = OfficerGrant(
                        status = OfficerGrantStatus.PENDING,
                        stationId = "pos-f",
                        deviceId = "AND-NEW-03",
                        deviceName = "Vivo Y28",
                    ),
                ),
            ),
            stations = listOf(
                Station(
                    id = "pos-f",
                    code = "P1",
                    name = "P1 — Gedung F",
                    shortName = "Gedung F",
                    pilot = true,
                    officers = "Bpk. Agus",
                    totalFleet = 25,
                    iotEnabled = true,
                    trips = 68,
                ),
                Station(
                    id = "pos-u",
                    code = "P3",
                    name = "P3 — Unires",
                    shortName = "Unires",
                    pilot = false,
                    officers = "Petugas",
                    totalFleet = 28,
                    iotEnabled = false,
                    trips = 31,
                ),
            ),
        )

        val encoded = json.encodeToString(TapRideState.serializer(), state)
        assertTrue(encoded.contains("\"currentAccountId\":\"off-budi\""))
        assertTrue(encoded.contains("\"status\":\"pending\""))
        assertFalse(encoded.contains("officer_grant"))

        val decoded = json.decodeFromString(TapRideState.serializer(), encoded)
        assertEquals("off-budi", decoded.currentAccount?.id)
        assertEquals(OfficerGrantStatus.PENDING, decoded.currentAccount?.officerGrant?.status)
        assertEquals(1, decoded.visibleStations().size)
    }
}
