package id.ac.umy.tapride.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ac.umy.tapride.R
import id.ac.umy.tapride.model.LoanStatus
import id.ac.umy.tapride.model.OfficerGrantStatus
import id.ac.umy.tapride.model.TapRideState
import id.ac.umy.tapride.model.UserAccount
import id.ac.umy.tapride.ui.theme.UmyBorder
import id.ac.umy.tapride.ui.theme.UmyCanvas
import id.ac.umy.tapride.ui.theme.UmyDeepGreen
import id.ac.umy.tapride.ui.theme.UmyEmerald
import id.ac.umy.tapride.ui.theme.UmyInkMuted
import id.ac.umy.tapride.ui.theme.UmyInkPrimary
import id.ac.umy.tapride.ui.theme.UmyMintSoft
import id.ac.umy.tapride.ui.theme.UmyNegative
import id.ac.umy.tapride.ui.theme.UmyNegativeSoft
import id.ac.umy.tapride.ui.theme.UmyPositive
import id.ac.umy.tapride.ui.theme.UmyPositiveSoft
import id.ac.umy.tapride.ui.theme.UmyWarning
import id.ac.umy.tapride.ui.theme.UmyWarningSoft
import id.ac.umy.tapride.util.QrBitmapUtil

@Composable
fun OfficerPendingScreen(
    state: TapRideState,
    account: UserAccount,
    deviceId: String,
    deviceName: String,
    syncConnected: Boolean,
    onRequestAccess: (stationId: String) -> Unit,
    onLogout: () -> Unit,
) {
    val grant = account.officerGrant
    val isRevoked = grant.status == OfficerGrantStatus.REVOKED
    val isPending = grant.status == OfficerGrantStatus.PENDING
    val stations = state.stations.take(3)
    var selectedStation by remember { mutableStateOf(grant.stationId ?: "pos-f") }
    var showLogoutDialog by remember { mutableStateOf(false) }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Keluar dari Akun?", fontWeight = FontWeight.Bold) },
            text = { Text("Anda harus login kembali untuk mengakses TapRide UMY.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                ) {
                    Text("Ya, Keluar", color = UmyNegative, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Batal", color = UmyInkPrimary)
                }
            },
        )
    }

    Scaffold(
        containerColor = UmyCanvas,
        topBar = {
            Surface(color = UmyDeepGreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.tapride_logo_mark),
                            contentDescription = "TapRide UMY",
                            modifier = Modifier.size(34.dp),
                        )
                        Column {
                            Text(
                                text = account.name,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            )
                            Text(
                                text = if (isRevoked) "Akses Pos Dicabut" else "Menunggu Grant Admin Web",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 11.5.sp,
                            )
                        }
                    }
                    IconButton(onClick = { showLogoutDialog = true }) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Keluar",
                            tint = Color.White,
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(
                    1.dp,
                    if (isRevoked) UmyNegative.copy(alpha = 0.4f) else UmyWarning.copy(alpha = 0.4f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(
                                if (isRevoked) UmyNegativeSoft else UmyWarningSoft,
                                RoundedCornerShape(16.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (isRevoked) UmyNegative else UmyWarning,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Text(
                        text = if (isRevoked) {
                            "Akses Perangkat Pos Dicabut"
                        } else if (isPending) {
                            "Menunggu Persetujuan Admin Web"
                        } else {
                            "Perangkat Belum Di-Grant sebagai Pos"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = UmyInkPrimary,
                    )
                    Text(
                        text = if (isRevoked) {
                            "Admin Web mencabut izin perangkat ini. QR Code Pos dikunci otomatis sampai Admin mengaktifkan kembali."
                        } else if (isPending) {
                            "Permintaan untuk pos ${state.getStation(grant.stationId ?: "pos-f")?.shortName ?: "P1"} sudah masuk antrean Panel Admin Web Vercel. Layar QR dinamis akan terbuka otomatis begitu Admin menekan Grant Akses Pos."
                        } else {
                            "Pilih pos jaga lalu ajukan perangkat ini. Hanya Admin Web yang dapat mengizinkan perangkat HP menampilkan QR Code pos."
                        },
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = UmyInkMuted,
                    )
                    Surface(
                        color = UmyMintSoft,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Device ID: ${grant.deviceId.ifBlank { deviceId }}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = UmyDeepGreen,
                            )
                            Text(
                                text = "Perangkat: ${grant.deviceName.ifBlank { deviceName }}",
                                fontSize = 12.sp,
                                color = UmyDeepGreen,
                            )
                            Text(
                                text = if (syncConnected) "Sync Vercel: Terhubung (polling 3 dtk)" else "Sync Vercel: Menunggu koneksi",
                                fontSize = 11.sp,
                                color = UmyInkMuted,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        stations.forEach { st ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selectedStation == st.id) UmyEmerald else Color(0xFFF3F4F6),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedStation = st.id },
                            ) {
                                Text(
                                    text = st.code,
                                    color = if (selectedStation == st.id) Color.White else UmyInkPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { onRequestAccess(selectedStation) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = UmyEmerald),
                    ) {
                        Text(
                            text = if (isPending) "Perbarui Pengajuan ke Admin Web" else "Ajukan Ulang Akses Pos",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { showLogoutDialog = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Ganti Akun")
            }
        }
    }
}

@Composable
fun OfficerActiveScreen(
    state: TapRideState,
    account: UserAccount,
    buildQrPayload: (stationId: String, token: String) -> String,
    onRotateQrManual: (stationId: String) -> Unit,
    onVerifyReturn: (loanId: String, isValid: Boolean) -> Unit,
    onLogout: () -> Unit,
) {
    val lockedStationId = account.officerGrant.stationId ?: state.activeStationId
    val station = state.getStation(lockedStationId) ?: state.stations.firstOrNull()
    val tokenEntry = state.qrTokens[lockedStationId]
    val tokenValue = tokenEntry?.token ?: "P1-0000"
    val usedCount = tokenEntry?.usedCount ?: 0

    var selectedTab by remember { mutableIntStateOf(0) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Keluar dari Akun?", fontWeight = FontWeight.Bold) },
            text = { Text("Anda harus login kembali untuk menampilkan QR Pos penjaga.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                ) {
                    Text("Ya, Keluar", color = UmyNegative, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Batal", color = UmyInkPrimary)
                }
            },
        )
    }
    val pendingReturns = state.activeLoans.filter {
        it.status == LoanStatus.MENUNGGU_VERIFIKASI_FISIK &&
            (it.toStation ?: it.fromStation) == lockedStationId
    }
    val activeLoansAtStation = state.activeLoans.filter {
        it.fromStation == lockedStationId || it.toStation == lockedStationId
    }

    Scaffold(
        containerColor = UmyCanvas,
        topBar = {
            Surface(color = UmyDeepGreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.tapride_logo_mark),
                            contentDescription = "TapRide UMY",
                            modifier = Modifier.size(34.dp),
                        )
                        Column {
                            Text(
                                text = "Pos ${station?.code ?: "P1"} · ${account.name}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = Color(0xFF86EFAC),
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "Di-grant ${account.officerGrant.grantedBy ?: "Admin Web"}",
                                    color = Color(0xFFDCFCE7),
                                    fontSize = 11.5.sp,
                                )
                            }
                        }
                    }
                    IconButton(onClick = { showLogoutDialog = true }) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Keluar",
                            tint = Color.White,
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.QrCode2, contentDescription = null) },
                    label = { Text("QR Pos") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null) },
                    label = { Text("Verif (${pendingReturns.size})") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.DirectionsBike, contentDescription = null) },
                    label = { Text("Aktif") },
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                    label = { Text("Riwayat") },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (selectedTab) {
                0 -> {
                    val qrPayload = remember(lockedStationId, tokenValue) {
                        buildQrPayload(lockedStationId, tokenValue)
                    }
                    val qrBitmap = remember(qrPayload) {
                        QrBitmapUtil.generateQrBitmap(qrPayload, 640)
                    }
                    val progress = (state.qrSecondsLeft.toFloat() / 30f).coerceIn(0f, 1f)
                    val isLow = state.qrSecondsLeft <= 7

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, UmyBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                color = UmyPositiveSoft,
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    text = "QR Dinamis Aktif · ${station?.shortName ?: lockedStationId}",
                                    color = UmyPositive,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "QR Dinamis Pos $tokenValue",
                                modifier = Modifier.size(260.dp),
                            )
                            Text(
                                text = tokenValue,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = UmyDeepGreen,
                                letterSpacing = 2.sp,
                            )
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                                color = if (isLow) UmyNegative else UmyEmerald,
                                trackColor = UmyMintSoft,
                            )
                            Text(
                                text = "Ganti otomatis dalam ${state.qrSecondsLeft} dtk · Dipakai $usedCount kali (sekali pakai)",
                                fontSize = 12.sp,
                                color = if (isLow) UmyNegative else UmyInkMuted,
                            )
                            Button(
                                onClick = { onRotateQrManual(lockedStationId) },
                                colors = ButtonDefaults.buttonColors(containerColor = UmyEmerald),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Ganti QR Sekarang")
                            }
                        }
                    }
                }
                1 -> {
                    Text(
                        text = "Verifikasi Pengembalian Foto (${pendingReturns.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = UmyInkPrimary,
                    )
                    if (pendingReturns.isEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, UmyBorder),
                        ) {
                            Text(
                                text = "Tidak ada foto pengembalian yang menunggu verifikasi fisik di pos ini.",
                                color = UmyInkMuted,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    } else {
                        pendingReturns.forEach { loan ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, UmyBorder),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${loan.id} · Unit ${loan.bikeId} · ${loan.studentName}",
                                        fontWeight = FontWeight.Bold,
                                        color = UmyInkPrimary,
                                    )
                                    Text(
                                        text = "NIM ${loan.nim} · Mulai ${loan.startedAt}",
                                        fontSize = 12.sp,
                                        color = UmyInkMuted,
                                    )
                                    val decoded = remember(loan.photoDataUrl) {
                                        decodeDataUrl(loan.photoDataUrl)
                                    }
                                    if (decoded != null) {
                                        Image(
                                            bitmap = decoded.asImageBitmap(),
                                            contentDescription = "Bukti parkir ${loan.bikeId}",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(180.dp),
                                        )
                                    } else {
                                        Surface(
                                            color = UmyMintSoft,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "Watermark: ${loan.watermark ?: "Kamera langsung terverifikasi"}",
                                                fontSize = 11.5.sp,
                                                color = UmyDeepGreen,
                                                modifier = Modifier.padding(10.dp),
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onVerifyReturn(loan.id, true) },
                                            colors = ButtonDefaults.buttonColors(containerColor = UmyPositive),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Sesuai", fontSize = 12.5.sp)
                                        }
                                        Button(
                                            onClick = { onVerifyReturn(loan.id, false) },
                                            colors = ButtonDefaults.buttonColors(containerColor = UmyNegative),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Tolak & Suspend", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    Text(
                        text = "Peminjaman Aktif Pos (${activeLoansAtStation.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = UmyInkPrimary,
                    )
                    activeLoansAtStation.forEach { loan ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, UmyBorder),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "${loan.id} · ${loan.bikeId} · ${loan.studentName}",
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Status: ${if (loan.status == LoanStatus.MENUNGGU_VERIFIKASI_FISIK) "Menunggu Verifikasi Fisik" else "Sedang Dipinjam"}",
                                    fontSize = 12.sp,
                                    color = UmyInkMuted,
                                )
                            }
                        }
                    }
                }
                else -> {
                    Text(
                        text = "Riwayat Transaksi (${state.history.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = UmyInkPrimary,
                    )
                    state.history.forEach { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, UmyBorder),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "${item.id} · Unit ${item.bikeId} · ${item.studentName}",
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${item.route} · ${item.duration} · ${item.returnMethod}",
                                    fontSize = 12.sp,
                                    color = UmyInkMuted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun decodeDataUrl(dataUrl: String?) = runCatching {
    if (dataUrl.isNullOrBlank()) return@runCatching null
    val base64Part = dataUrl.substringAfter("base64,", "")
    if (base64Part.isBlank()) return@runCatching null
    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()
