package id.ac.umy.tapride.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.ac.umy.tapride.R
import id.ac.umy.tapride.model.ActiveLoan
import id.ac.umy.tapride.model.BikeStatus
import id.ac.umy.tapride.model.ImplementationPhase
import id.ac.umy.tapride.model.LoanStatus
import id.ac.umy.tapride.model.StudentStatus
import id.ac.umy.tapride.model.TapRideState
import id.ac.umy.tapride.model.UserAccount
import id.ac.umy.tapride.ui.theme.UmyBorder
import id.ac.umy.tapride.ui.theme.UmyCanvas
import id.ac.umy.tapride.ui.theme.UmyDeepGreen
import id.ac.umy.tapride.ui.theme.UmyEmerald
import id.ac.umy.tapride.ui.theme.UmyGoldSoft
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
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

@Composable
fun StudentHomeScreen(
    state: TapRideState,
    account: UserAccount,
    onScanToken: (rawToken: String, method: String, targetStationId: String?) -> Unit,
    onClearScan: () -> Unit,
    onBorrowBike: (bikeId: String, safetyChecked: Boolean) -> Unit,
    onSubmitPhotoReturn: (stationId: String, photoDataUrl: String?) -> Unit,
    onReportDamage: (historyId: String, issue: String?) -> Unit,
    onRequestOfficerAccess: (stationId: String) -> Unit,
    onMarkStockChecked: () -> Unit,
    onFormatQrInput: (String) -> String,
    onLogout: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var requestDialogOpen by remember { mutableStateOf(false) }

    val activeLoan = state.activeLoans.firstOrNull {
        it.studentId == account.id || it.nim == account.nim
    }
    val myHistory = state.history.filter {
        it.studentId == account.id || it.nim == account.nim
    }

    Scaffold(
        containerColor = UmyCanvas,
        topBar = {
            Surface(color = UmyDeepGreen, shadowElevation = 2.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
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
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "NIM ${account.nim} · ${if (account.studentStatus == StudentStatus.AUTO_SUSPENDED) "Auto-Suspended" else "Aktif"}",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 11.5.sp,
                            )
                        }
                    }
                    IconButton(onClick = onLogout) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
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
                    onClick = {
                        selectedTab = 0
                        onMarkStockChecked()
                    },
                    icon = { Icon(Icons.Default.DirectionsBike, contentDescription = null) },
                    label = { Text("Pos") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null) },
                    label = { Text("Pindai") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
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
            if (account.studentStatus == StudentStatus.AUTO_SUSPENDED) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = UmyNegativeSoft),
                    border = BorderStroke(1.dp, UmyNegative.copy(alpha = 0.3f)),
                ) {
                    Text(
                        text = "Akun ditangguhkan otomatis karena pengembalian sebelumnya tidak valid. Hubungi Admin Sarpras / Kemahasiswaan UMY untuk pemulihan.",
                        color = Color(0xFF991B1B),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            if (activeLoan != null) {
                ActiveLoanBanner(loan = activeLoan, state = state)
            }

            when (selectedTab) {
                0 -> {
                    StationsStockSection(
                        state = state,
                        onOpenScan = { selectedTab = 1 },
                    )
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = UmyEmerald)
                                Text(
                                    text = "Ajukan Perangkat Ini sebagai Pos Penjaga",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = UmyInkPrimary,
                                )
                            }
                            Text(
                                text = "Jika Anda petugas jaga pos sepeda, ajukan perangkat HP ini agar Admin Web dapat meng-grant akses QR dinamis pos.",
                                fontSize = 12.sp,
                                color = UmyInkMuted,
                            )
                            if (requestDialogOpen) {
                                val pilotStations = state.visibleStations()
                                var chosenStation by remember {
                                    mutableStateOf(pilotStations.firstOrNull()?.id ?: "pos-f")
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pilotStations.take(3).forEach { st ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (chosenStation == st.id) UmyEmerald else UmyMintSoft,
                                            modifier = Modifier.clickable { chosenStation = st.id },
                                        ) {
                                            Text(
                                                text = st.code,
                                                color = if (chosenStation == st.id) Color.White else UmyDeepGreen,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        onRequestOfficerAccess(chosenStation)
                                        requestDialogOpen = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = UmyEmerald),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Text("Kirim Permintaan ke Admin Web")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { requestDialogOpen = true },
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Text("Ajukan Jadi Petugas Pos", color = UmyEmerald)
                                }
                            }
                        }
                    }
                }
                1 -> ScanAndBorrowOrReturnSection(
                    state = state,
                    account = account,
                    activeLoan = activeLoan,
                    onScanToken = onScanToken,
                    onClearScan = onClearScan,
                    onBorrowBike = onBorrowBike,
                    onSubmitPhotoReturn = onSubmitPhotoReturn,
                    onFormatQrInput = onFormatQrInput,
                )
                else -> StudentHistorySection(
                    history = myHistory,
                    onReportDamage = onReportDamage,
                )
            }
        }
    }
}

@Composable
private fun ActiveLoanBanner(
    loan: ActiveLoan,
    state: TapRideState,
) {
    val fromName = state.getStation(loan.fromStation)?.shortName ?: loan.fromStation
    val isPending = loan.status == LoanStatus.MENUNGGU_VERIFIKASI_FISIK
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPending) UmyWarningSoft else UmyPositiveSoft,
        ),
        border = BorderStroke(1.dp, if (isPending) UmyWarning.copy(alpha = 0.35f) else UmyPositive.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = if (isPending) "Menunggu Verifikasi Fisik Petugas" else "Peminjaman Aktif",
                fontWeight = FontWeight.Bold,
                color = if (isPending) UmyWarning else UmyPositive,
                fontSize = 13.5.sp,
            )
            Text(
                text = "Unit ${loan.bikeId} dari $fromName · Mulai ${loan.startedAt}",
                color = UmyInkPrimary,
                fontSize = 13.sp,
            )
            if (isPending && !loan.watermark.isNullOrBlank()) {
                Text(
                    text = "Watermark: ${loan.watermark}",
                    color = UmyInkMuted,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun StationsStockSection(
    state: TapRideState,
    onOpenScan: () -> Unit,
) {
    val stations = state.visibleStations()
    Text(
        text = if (state.phase == ImplementationPhase.PILOT) {
            "Pos Uji Coba Aktif (${stations.size} Pos)"
        } else {
            "Seluruh Pos Kampus (${stations.size} Pos)"
        },
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = UmyInkPrimary,
    )
    stations.forEach { st ->
        val readyCount = state.bikes.count { it.stationId == st.id && it.status == BikeStatus.SIAP_PAKAI }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, UmyBorder),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = st.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = UmyInkPrimary,
                    )
                    Text(
                        text = "${st.officers} · ${st.trips} perjalanan",
                        fontSize = 12.sp,
                        color = UmyInkMuted,
                    )
                    if (st.iotEnabled && state.phase == ImplementationPhase.IOT) {
                        Text(
                            text = "Smart-Lock IoT RFID Aktif",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = UmyEmerald,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$readyCount siap",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = UmyPositive,
                    )
                    Text(
                        text = "dari ${st.totalFleet} slot",
                        fontSize = 11.sp,
                        color = UmyInkMuted,
                    )
                }
            }
        }
    }
    Button(
        onClick = onOpenScan,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = UmyEmerald),
    ) {
        Icon(Icons.Default.QrCodeScanner, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Pindai QR Pos untuk Pinjam / Kembali", fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ScanAndBorrowOrReturnSection(
    state: TapRideState,
    account: UserAccount,
    activeLoan: ActiveLoan?,
    onScanToken: (rawToken: String, method: String, targetStationId: String?) -> Unit,
    onClearScan: () -> Unit,
    onBorrowBike: (bikeId: String, safetyChecked: Boolean) -> Unit,
    onSubmitPhotoReturn: (stationId: String, photoDataUrl: String?) -> Unit,
    onFormatQrInput: (String) -> String,
) {
    val context = LocalContext.current
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPerm = granted
    }

    var manualToken by remember { mutableStateOf("") }
    var photoMode by remember { mutableStateOf(false) }

    if (state.scannedStationId != null && activeLoan == null) {
        val st = state.getStation(state.scannedStationId)
        val stationBikes = state.bikes.filter { it.stationId == state.scannedStationId }
        var selectedBikeId by remember {
            mutableStateOf(stationBikes.firstOrNull { it.status == BikeStatus.SIAP_PAKAI }?.id ?: "")
        }
        var brakeChecked by remember { mutableStateOf(false) }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, UmyBorder),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Pilih Sepeda di ${st?.shortName ?: state.scannedStationId}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = UmyDeepGreen,
                )
                Text(
                    text = "Token valid: ${state.scannedToken.orEmpty()} (sekali pakai, anti-replay aktif)",
                    fontSize = 12.sp,
                    color = UmyPositive,
                )
                stationBikes.forEach { bike ->
                    val ready = bike.status == BikeStatus.SIAP_PAKAI
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = ready) { selectedBikeId = bike.id },
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            selectedBikeId == bike.id -> UmyMintSoft
                            !ready -> Color(0xFFF5F5F5)
                            else -> Color.White
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selectedBikeId == bike.id) UmyEmerald else UmyBorder,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Unit ${bike.id}",
                                    fontWeight = FontWeight.Bold,
                                    color = if (ready) UmyInkPrimary else UmyInkMuted,
                                )
                                Text(
                                    text = "Rem: ${bike.brake} · ${bike.lockState}",
                                    fontSize = 12.sp,
                                    color = UmyInkMuted,
                                )
                            }
                            Text(
                                text = when (bike.status) {
                                    BikeStatus.SIAP_PAKAI -> "Siap Pakai"
                                    BikeStatus.DIPINJAM -> "Dipinjam"
                                    BikeStatus.PERLU_CEK_REM -> "Perlu Cek Rem"
                                },
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (ready) UmyPositive else UmyWarning,
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { brakeChecked = !brakeChecked },
                ) {
                    Checkbox(checked = brakeChecked, onCheckedChange = { brakeChecked = it })
                    Text(
                        text = "Saya sudah memeriksa rem depan/belakang & kondisi ban layak jalan.",
                        fontSize = 12.5.sp,
                        color = UmyInkPrimary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onClearScan, modifier = Modifier.weight(1f)) {
                        Text("Batal")
                    }
                    Button(
                        onClick = { onBorrowBike(selectedBikeId, brakeChecked) },
                        enabled = selectedBikeId.isNotBlank() && brakeChecked,
                        colors = ButtonDefaults.buttonColors(containerColor = UmyEmerald),
                        modifier = Modifier.weight(1.5f),
                    ) {
                        Text("Konfirmasi Pinjam")
                    }
                }
            }
        }
        return
    }

    if (photoMode && activeLoan != null && activeLoan.status == LoanStatus.SEDANG_DIPINJAM) {
        LiveWatermarkedPhotoCard(
            state = state,
            account = account,
            activeLoan = activeLoan,
            hasCameraPerm = hasCameraPerm,
            onRequestPermission = { permLauncher.launch(Manifest.permission.CAMERA) },
            onSubmit = { stationId, dataUrl ->
                onSubmitPhotoReturn(stationId, dataUrl)
                photoMode = false
            },
            onCancel = { photoMode = false },
        )
        return
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, UmyBorder),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (activeLoan != null) "Pindai QR Pos untuk Pengembalian" else "Pindai QR Dinamis Pos",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = UmyInkPrimary,
            )
            if (!hasCameraPerm) {
                Button(
                    onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = UmyEmerald),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Izinkan Kamera untuk Scan QR")
                }
            } else {
                CameraQrScannerBox(
                    onQrDetected = { raw ->
                        onScanToken(raw, "qr", null)
                    },
                )
            }

            HorizontalDivider(color = UmyBorder)
            Text(
                text = "Input Kode Token Manual (cadangan saat silau)",
                fontSize = 12.5.sp,
                color = UmyInkMuted,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = manualToken,
                    onValueChange = { manualToken = onFormatQrInput(it) },
                    label = { Text("Contoh: P1-84K9") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        onScanToken(manualToken, "qr", null)
                        manualToken = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = UmyEmerald),
                    modifier = Modifier.height(52.dp),
                ) {
                    Text("Validasi")
                }
            }

            if (state.phase == ImplementationPhase.IOT) {
                Button(
                    onClick = {
                        onScanToken("", "rfid", state.activeStationId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = UmyDeepGreen),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Sensors, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Tap KTM (RFID) di Dok IoT")
                }
            }

            if (activeLoan != null && activeLoan.status == LoanStatus.SEDANG_DIPINJAM) {
                OutlinedButton(
                    onClick = { photoMode = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = UmyEmerald)
                    Spacer(Modifier.width(8.dp))
                    Text("Pos Tanpa Petugas? Kembali via Foto Langsung", color = UmyEmerald)
                }
            }
        }
    }
}

@Composable
private fun CameraQrScannerBox(
    onQrDetected: (String) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    var lastHit by remember { mutableStateOf(0L) }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .background(Color.Black, RoundedCornerShape(12.dp)),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val future = ProcessCameraProvider.getInstance(ctx)
                future.addListener({
                    val provider = future.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(executor) { proxy ->
                        try {
                            val now = System.currentTimeMillis()
                            if (now - lastHit > 1600L) {
                                val yData = extractYPlane(proxy)
                                val decoded = QrBitmapUtil.decodeYuvQr(yData, proxy.width, proxy.height)
                                if (!decoded.isNullOrBlank()) {
                                    lastHit = now
                                    ContextCompat.getMainExecutor(ctx).execute {
                                        onQrDetected(decoded)
                                    }
                                }
                            }
                        } finally {
                            proxy.close()
                        }
                    }
                    runCatching {
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis,
                        )
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
        )
    }
}

@Composable
private fun LiveWatermarkedPhotoCard(
    state: TapRideState,
    account: UserAccount,
    activeLoan: ActiveLoan,
    hasCameraPerm: Boolean,
    onRequestPermission: () -> Unit,
    onSubmit: (stationId: String, photoDataUrl: String?) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val visibleStations = state.visibleStations()
    var targetStationId by remember { mutableStateOf(visibleStations.firstOrNull()?.id ?: "pos-f") }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var capturedDataUrl by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, UmyBorder),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Pengembalian Kamera Langsung (Anti-Galeri)",
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                color = UmyDeepGreen,
            )
            Text(
                text = "Pilih pos parkir lalu ambil foto langsung. Aplikasi tidak mengizinkan unggah dari galeri.",
                fontSize = 12.sp,
                color = UmyInkMuted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleStations.take(3).forEach { st ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (targetStationId == st.id) UmyEmerald else UmyMintSoft,
                        modifier = Modifier.clickable { targetStationId = st.id },
                    ) {
                        Text(
                            text = st.code,
                            color = if (targetStationId == st.id) Color.White else UmyDeepGreen,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            if (capturedBitmap != null) {
                Image(
                    bitmap = capturedBitmap!!.asImageBitmap(),
                    contentDescription = "Bukti foto watermark",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                )
            } else if (!hasCameraPerm) {
                Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) {
                    Text("Izinkan Kamera Langsung")
                }
            } else {
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val future = ProcessCameraProvider.getInstance(ctx)
                        future.addListener({
                            val provider = future.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val capture = ImageCapture.Builder().build()
                            imageCaptureRef = capture
                            runCatching {
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    capture,
                                )
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Text("Batal")
                }
                if (capturedBitmap == null) {
                    Button(
                        onClick = {
                            val capture = imageCaptureRef ?: return@Button
                            capture.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        try {
                                            val bmp = imageProxyToBitmap(image)
                                            if (bmp != null) {
                                                val code = state.getStation(targetStationId)?.code ?: "P1"
                                                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                                                val wm = "$stamp WIB | $code | UNIT ${activeLoan.bikeId} | NIM ${account.nim}"
                                                val stamped = QrBitmapUtil.applyWatermark(bmp, wm)
                                                capturedBitmap = stamped
                                                capturedDataUrl = QrBitmapUtil.bitmapToDataUrl(stamped)
                                            }
                                        } finally {
                                            image.close()
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        // Ignored; user can retry capture
                                    }
                                },
                            )
                        },
                        enabled = hasCameraPerm,
                        colors = ButtonDefaults.buttonColors(containerColor = UmyEmerald),
                        modifier = Modifier.weight(1.4f),
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Jepret Bukti")
                    }
                } else {
                    Button(
                        onClick = { onSubmit(targetStationId, capturedDataUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = UmyEmerald),
                        modifier = Modifier.weight(1.4f),
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Kirim ke Petugas")
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentHistorySection(
    history: List<id.ac.umy.tapride.model.TripHistory>,
    onReportDamage: (historyId: String, issue: String?) -> Unit,
) {
    Text(
        text = "Riwayat Perjalanan (${history.size})",
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = UmyInkPrimary,
    )
    if (history.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, UmyBorder),
        ) {
            Text(
                text = "Belum ada riwayat perjalanan tercatat.",
                color = UmyInkMuted,
                modifier = Modifier.padding(16.dp),
            )
        }
        return
    }
    history.forEach { item ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, UmyBorder),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${item.id} · Unit ${item.bikeId}",
                        fontWeight = FontWeight.Bold,
                        color = UmyInkPrimary,
                    )
                    Text(
                        text = item.duration,
                        fontSize = 12.sp,
                        color = UmyInkMuted,
                    )
                }
                Text(text = item.route, fontSize = 13.sp, color = UmyDeepGreen)
                Text(
                    text = "${item.borrowMethod} → ${item.returnMethod}",
                    fontSize = 11.5.sp,
                    color = UmyInkMuted,
                )
                if (item.damageReported) {
                    Surface(
                        color = UmyGoldSoft,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "Kerusakan sudah dilaporkan ke mekanik",
                            color = UmyWarning,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = { onReportDamage(item.id, "Rem Kurang Pakem (Laporan HP)") },
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReportProblem,
                            contentDescription = null,
                            tint = UmyWarning,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Lapor Kerusakan", color = UmyWarning, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

private fun extractYPlane(image: ImageProxy): ByteArray {
    val plane = image.planes[0]
    val buffer = plane.buffer
    val width = image.width
    val height = image.height
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val output = ByteArray(width * height)
    if (pixelStride == 1 && rowStride == width) {
        buffer.rewind()
        buffer.get(output, 0, output.size)
        return output
    }
    var outIdx = 0
    for (row in 0 until height) {
        for (col in 0 until width) {
            val offset = row * rowStride + col * pixelStride
            output[outIdx++] = buffer.get(offset)
        }
    }
    return output
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    return runCatching {
        val bitmap = when (image.format) {
            ImageFormat.JPEG -> {
                val buf = image.planes[0].buffer
                val bytes = ByteArray(buf.remaining())
                buf.get(bytes)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
            else -> {
                val yBuf = image.planes[0].buffer
                val uBuf = image.planes[1].buffer
                val vBuf = image.planes[2].buffer
                val ySize = yBuf.remaining()
                val uSize = uBuf.remaining()
                val vSize = vBuf.remaining()
                val nv21 = ByteArray(ySize + uSize + vSize)
                yBuf.get(nv21, 0, ySize)
                vBuf.get(nv21, ySize, vSize)
                uBuf.get(nv21, ySize + vSize, uSize)
                val yuv = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)
                val out = ByteArrayOutputStream()
                yuv.compressToJpeg(Rect(0, 0, image.width, image.height), 90, out)
                val bytes = out.toByteArray()
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        } ?: return null

        val degrees = image.imageInfo.rotationDegrees.toFloat()
        if (degrees == 0f) {
            bitmap
        } else {
            val matrix = Matrix().apply { postRotate(degrees) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }
    }.getOrNull()
}
