package id.ac.umy.tapride.ui.screens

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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ac.umy.tapride.R
import id.ac.umy.tapride.model.AccountRole
import id.ac.umy.tapride.model.OfficerGrantStatus
import id.ac.umy.tapride.model.UserAccount
import id.ac.umy.tapride.ui.theme.UmyBorder
import id.ac.umy.tapride.ui.theme.UmyCanvas
import id.ac.umy.tapride.ui.theme.UmyDeepGreen
import id.ac.umy.tapride.ui.theme.UmyEmerald
import id.ac.umy.tapride.ui.theme.UmyGold
import id.ac.umy.tapride.ui.theme.UmyInkMuted
import id.ac.umy.tapride.ui.theme.UmyInkPrimary
import id.ac.umy.tapride.ui.theme.UmyMintSoft
import id.ac.umy.tapride.ui.theme.UmyNegativeSoft
import id.ac.umy.tapride.ui.theme.UmyPositive
import id.ac.umy.tapride.ui.theme.UmyPositiveSoft
import id.ac.umy.tapride.ui.theme.UmyWarning
import id.ac.umy.tapride.ui.theme.UmyWarningSoft

@Composable
fun LoginScreen(
    accounts: List<UserAccount>,
    deviceId: String,
    deviceName: String,
    syncConnected: Boolean,
    onLoginEmail: (name: String, nim: String, email: String) -> Unit,
    onLoginPreset: (accountId: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var nim by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UmyCanvas)
            .verticalScroll(rememberScrollState()),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(UmyDeepGreen, UmyEmerald)),
                )
                .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.tapride_logo_mark),
                        contentDescription = "Logo TapRide UMY",
                        modifier = Modifier.size(56.dp),
                    )
                    Column {
                        Text(
                            text = "TapRide UMY",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Satu Aplikasi untuk Mahasiswa & Petugas Pos",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = if (syncConnected) "Sync Admin Web: Live" else "Mode Lokal Rust Core",
                            color = UmyGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = "$deviceId · $deviceName",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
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
                        text = "Masuk dengan Akun Kampus",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = UmyInkPrimary,
                    )
                    Text(
                        text = "Peran tampilan otomatis ditentukan dari akun Anda. Petugas pos baru hanya bisa menampilkan QR dinamis setelah di-grant oleh Admin Web.",
                        fontSize = 12.5.sp,
                        color = UmyInkMuted,
                        lineHeight = 18.sp,
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email UMY (@mail.umy.ac.id / @umy.ac.id)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Lengkap (untuk akun baru)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = nim,
                        onValueChange = { nim = it },
                        label = { Text("NIM (wajib untuk mahasiswa baru)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onLoginEmail(name, nim, email) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = UmyEmerald),
                    ) {
                        Text("Masuk ke TapRide", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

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
                        text = "Pilih Akun Demo Cepat",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = UmyInkPrimary,
                    )
                    accounts.forEachIndexed { index, acc ->
                        if (index > 0) {
                            HorizontalDivider(color = UmyBorder.copy(alpha = 0.7f))
                        }
                        AccountPresetRow(account = acc, onClick = { onLoginPreset(acc.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountPresetRow(
    account: UserAccount,
    onClick: () -> Unit,
) {
    val (badgeText, badgeBg, badgeFg, icon) = when (account.role) {
        AccountRole.STUDENT -> Quad(
            "Mahasiswa",
            UmyMintSoft,
            UmyDeepGreen,
            Icons.Default.DirectionsBike,
        )
        AccountRole.OFFICER -> when (account.officerGrant.status) {
            OfficerGrantStatus.ACTIVE -> Quad(
                "Pos Aktif",
                UmyPositiveSoft,
                UmyPositive,
                Icons.Default.VerifiedUser,
            )
            OfficerGrantStatus.PENDING -> Quad(
                "Pending Grant",
                UmyWarningSoft,
                UmyWarning,
                Icons.Default.Lock,
            )
            OfficerGrantStatus.REVOKED -> Quad(
                "Dicabut",
                UmyNegativeSoft,
                Color(0xFFB91C1C),
                Icons.Default.Lock,
            )
            OfficerGrantStatus.NONE -> Quad(
                "Belum Di-Grant",
                UmyWarningSoft,
                UmyWarning,
                Icons.Default.Lock,
            )
        }
        AccountRole.ADMIN -> Quad(
            "Admin Web",
            Color(0xFFFEF6DC),
            Color(0xFF7C5800),
            Icons.Default.AdminPanelSettings,
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = badgeFg,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = account.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = UmyInkPrimary,
                )
                Text(
                    text = account.email,
                    fontSize = 11.5.sp,
                    color = UmyInkMuted,
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = badgeBg,
        ) {
            Text(
                text = badgeText,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = badgeFg,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
