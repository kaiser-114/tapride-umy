package id.ac.umy.tapride.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ac.umy.tapride.R
import id.ac.umy.tapride.ui.theme.UmyBorder
import id.ac.umy.tapride.ui.theme.UmyCanvas
import id.ac.umy.tapride.ui.theme.UmyDeepGreen
import id.ac.umy.tapride.ui.theme.UmyEmerald
import id.ac.umy.tapride.ui.theme.UmyInkMuted
import id.ac.umy.tapride.ui.theme.UmyInkPrimary
import id.ac.umy.tapride.ui.theme.UmyInkSecondary
import id.ac.umy.tapride.ui.theme.UmyMintSoft
import id.ac.umy.tapride.ui.theme.UmySubtle

@Composable
fun LoginScreen(
    deviceId: String,
    deviceName: String,
    syncConnected: Boolean,
    onLoginEmail: (name: String, nim: String, email: String) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var passwordOrNim by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var isEnglish by remember { mutableStateOf(false) }
    var accountMenuOpen by remember { mutableStateOf(false) }
    var hintMessage by remember { mutableStateOf<String?>(null) }

    val quickAccounts = remember {
        listOf(
            Triple("Bagas Setiawan", "bagas.setiawan.ft20@mail.umy.ac.id", "Mahasiswa"),
            Triple("Nadia Kusuma", "nadia.kusuma.fk24@mail.umy.ac.id", "Mahasiswa"),
            Triple("Farhan Hakim", "farhan.hakim.ft24@mail.umy.ac.id", "Mahasiswa"),
            Triple("Bpk. Agus Santoso", "agus.pos@umy.ac.id", "Pos P1"),
            Triple("Bpk. Suryo Wibowo", "suryo.pos@umy.ac.id", "Pos P2"),
            Triple("Bpk. Budi Hartono", "budi.jaga@umy.ac.id", "Pending"),
        )
    }

    val isStudentDomain = email.trim().lowercase().endsWith("@mail.umy.ac.id")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(UmyMintSoft, UmyCanvas, UmyMintSoft),
                ),
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = Color.White,
            border = BorderStroke(1.dp, UmyBorder),
            shadowElevation = 10.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.tapride_logo_mark),
                            contentDescription = "Logo TapRide UMY",
                            modifier = Modifier.size(40.dp),
                        )
                        Column {
                            Text(
                                text = "TapRide UMY",
                                color = UmyDeepGreen,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = when {
                                    isEnglish && syncConnected -> "Connected to Campus Server"
                                    isEnglish -> "Local Mode"
                                    syncConnected -> "Terhubung Server Kampus"
                                    else -> "Mode Lokal"
                                },
                                color = UmyInkMuted,
                                fontSize = 11.sp,
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = UmyMintSoft,
                        border = BorderStroke(1.2.dp, UmyEmerald),
                        modifier = Modifier.clickable {
                            isEnglish = !isEnglish
                            hintMessage = null
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = UmyDeepGreen,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (isEnglish) "EN" else "ID",
                                color = UmyDeepGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                Text(
                    text = if (isEnglish) {
                        "*Use your UMY campus account (@mail.umy.ac.id for students or @umy.ac.id for station officers)"
                    } else {
                        "*Gunakan akun kampus UMY (@mail.umy.ac.id untuk mahasiswa atau @umy.ac.id untuk petugas pos)"
                    },
                    color = UmyInkSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    CapsuleField(
                        value = email,
                        onValueChange = { email = it },
                        placeholder = if (isEnglish) "UMY Campus Email" else "Email Kampus UMY",
                        icon = Icons.Default.Person,
                        trailingIcon = Icons.Default.ArrowDropDown,
                        onTrailingClick = { accountMenuOpen = !accountMenuOpen },
                    )
                    DropdownMenu(
                        expanded = accountMenuOpen,
                        onDismissRequest = { accountMenuOpen = false },
                        modifier = Modifier.background(Color.White),
                    ) {
                        quickAccounts.forEach { (accName, accEmail, accRole) ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = "$accName ($accRole)",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = UmyInkPrimary,
                                        )
                                        Text(
                                            text = accEmail,
                                            fontSize = 11.sp,
                                            color = UmyInkMuted,
                                        )
                                    }
                                },
                                onClick = {
                                    email = accEmail
                                    passwordOrNim = "123456"
                                    name = accName
                                    accountMenuOpen = false
                                },
                            )
                        }
                    }
                }

                CapsuleField(
                    value = passwordOrNim,
                    onValueChange = { passwordOrNim = it },
                    placeholder = if (isEnglish) "Password / Student ID (NIM)" else "Password / NIM",
                    icon = Icons.Default.Lock,
                    isPassword = true,
                    passwordVisible = showPassword,
                    onTogglePassword = { showPassword = !showPassword },
                )

                if (isStudentDomain) {
                    CapsuleField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = if (isEnglish) "Full Name (new account)" else "Nama Lengkap (akun baru)",
                        icon = Icons.Default.Person,
                    )
                }

                if (hintMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = UmyMintSoft,
                        border = BorderStroke(1.dp, UmyEmerald.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = hintMessage.orEmpty(),
                            color = UmyDeepGreen,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Button(
                    onClick = { onLoginEmail(name, passwordOrNim, email) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = UmyEmerald,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(
                        text = "Login",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Text(
                    text = if (isEnglish) "Forgot Password" else "Lupa Password",
                    color = UmyEmerald,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        hintMessage = if (isEnglish) {
                            "Reset your UMY account password via the MyUMY SSO / BTI UMY service."
                        } else {
                            "Reset password akun UMY melalui layanan SSO MyUMY / BTI UMY."
                        }
                    },
                )

                Text(
                    text = if (isEnglish) {
                        "Station officer access info ($deviceId · $deviceName)"
                    } else {
                        "Info akses petugas pos ($deviceId · $deviceName)"
                    },
                    color = UmyEmerald,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clickable {
                        hintMessage = if (isEnglish) {
                            "New station officers can log in with @umy.ac.id and be activated by Admin."
                        } else {
                            "Petugas pos baru dapat login dengan @umy.ac.id lalu diaktifkan Admin."
                        }
                    },
                )

                Text(
                    text = "Copyright © 2026 TapRide. All rights reserved",
                    color = UmyInkMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CapsuleField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    trailingIcon: ImageVector? = null,
    onTrailingClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .border(1.5.dp, UmyEmerald, RoundedCornerShape(999.dp))
            .background(UmySubtle, RoundedCornerShape(999.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = UmyEmerald,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(22.dp)
                .background(UmyBorder),
        )
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = UmyInkMuted,
                    fontSize = 13.5.sp,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = UmyInkPrimary, fontSize = 13.5.sp),
                cursorBrush = SolidColor(UmyEmerald),
                visualTransformation = if (isPassword && !passwordVisible) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (isPassword && onTogglePassword != null) {
            IconButton(onClick = onTogglePassword, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = "Tampilkan password",
                    tint = UmyEmerald,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else if (trailingIcon != null && onTrailingClick != null) {
            IconButton(onClick = onTrailingClick, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = "Pilih akun",
                    tint = UmyEmerald,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
