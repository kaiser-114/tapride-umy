package id.ac.umy.tapride.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ac.umy.tapride.R
import id.ac.umy.tapride.model.UserAccount
import id.ac.umy.tapride.ui.theme.UmyBorder
import id.ac.umy.tapride.ui.theme.UmyDeepGreen
import id.ac.umy.tapride.ui.theme.UmyEmerald
import id.ac.umy.tapride.ui.theme.UmyInkMuted
import id.ac.umy.tapride.ui.theme.UmyInkPrimary
import id.ac.umy.tapride.ui.theme.UmyMintSoft

const val DEFAULT_ADMIN_WEB_URL = "https://tapride-umy.vercel.app/portal-admin"

@Composable
fun AdminRedirectScreen(
    account: UserAccount,
    adminWebBaseUrl: String,
    onUpdateSyncUrl: (String) -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val initialUrl = remember(adminWebBaseUrl) {
        if (adminWebBaseUrl.isBlank()) {
            DEFAULT_ADMIN_WEB_URL
        } else {
            val base = adminWebBaseUrl.trimEnd('/')
            if (base.endsWith("/portal-admin") || base.contains("view=admin")) base else "$base/portal-admin"
        }
    }
    var customUrl by remember { mutableStateOf(initialUrl) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.tapride_logo_mark),
                contentDescription = "Logo TapRide UMY",
                modifier = Modifier.size(44.dp),
            )
            Column {
                Text(
                    text = "Kontrol Admin di Web",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = UmyDeepGreen,
                )
                Text(
                    text = "${account.name} (${account.email})",
                    fontSize = 13.sp,
                    color = UmyInkMuted,
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, UmyBorder),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = null,
                        tint = UmyEmerald,
                    )
                    Text(
                        text = "Panel Admin Web Vercel",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = UmyInkPrimary,
                    )
                }

                Text(
                    text = "Untuk keamanan dan kemudahan audit armada, seluruh akses Admin (grant/revoke perangkat HP petugas pos, tiket mekanik, pemulihan akun, dan kontrol IoT Tahap 2) dijalankan di Web Admin Vercel yang tersinkronisasi dengan aplikasi HP ini.",
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = UmyInkMuted,
                )

                HorizontalDivider(color = UmyBorder)

                OutlinedTextField(
                    value = customUrl,
                    onValueChange = { customUrl = it },
                    label = { Text("URL Panel Admin Web") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = {
                        val trimmed = customUrl.trim()
                        val base = trimmed.substringBefore("?").trimEnd('/')
                        if (base.startsWith("http")) {
                            onUpdateSyncUrl(base)
                        }
                        val target = if (trimmed.startsWith("http")) trimmed else DEFAULT_ADMIN_WEB_URL
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target))
                        context.startActivity(intent)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = UmyEmerald),
                ) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Buka Panel Admin Web", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = UmyMintSoft),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Alur Pemberian Akses Petugas",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = UmyDeepGreen,
                )
                Text(
                    text = "1. Petugas login di aplikasi HP ini dan mengajukan perangkat pos.\n2. Buka menu Akses Pos di Panel Admin Web.\n3. Klik Grant Akses Pos — QR dinamis di HP petugas langsung terbuka.",
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = UmyDeepGreen,
                )
            }
        }

        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, UmyBorder),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                tint = UmyInkPrimary,
            )
            Spacer(Modifier.width(8.dp))
            Text("Keluar dari Akun Admin", color = UmyInkPrimary)
        }
    }
}
