package id.ac.umy.tapride

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import id.ac.umy.tapride.model.AccountRole
import id.ac.umy.tapride.model.OfficerGrantStatus
import id.ac.umy.tapride.ui.screens.AdminRedirectScreen
import id.ac.umy.tapride.ui.screens.LoginScreen
import id.ac.umy.tapride.ui.screens.OfficerActiveScreen
import id.ac.umy.tapride.ui.screens.OfficerPendingScreen
import id.ac.umy.tapride.ui.screens.StudentHomeScreen
import id.ac.umy.tapride.ui.theme.TapRideTheme
import id.ac.umy.tapride.ui.theme.UmyDeepGreen
import id.ac.umy.tapride.ui.theme.UmyNegative
import id.ac.umy.tapride.viewmodel.TapRideViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TapRideTheme {
                val vm: TapRideViewModel = viewModel()
                val ui by vm.uiState.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(ui.message) {
                    val msg = ui.message
                    if (!msg.isNullOrBlank()) {
                        snackbarHostState.showSnackbar(
                            message = msg,
                            duration = SnackbarDuration.Short,
                        )
                        vm.clearMessage()
                    }
                }

                Scaffold(
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = if (ui.isError) UmyNegative else UmyDeepGreen,
                                contentColor = Color.White,
                            )
                        }
                    },
                ) { outerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(outerPadding),
                    ) {
                        val account = ui.state.currentAccount
                        when {
                            account == null -> LoginScreen(
                                accounts = ui.state.accounts,
                                deviceId = ui.deviceId,
                                deviceName = ui.deviceName,
                                syncConnected = ui.syncConnected,
                                onLoginEmail = vm::loginWithEmail,
                                onLoginPreset = vm::loginPreset,
                            )

                            account.role == AccountRole.ADMIN -> AdminRedirectScreen(
                                account = account,
                                adminWebBaseUrl = ui.syncBaseUrl,
                                onUpdateSyncUrl = vm::updateSyncUrl,
                                onLogout = vm::logout,
                            )

                            account.role == AccountRole.OFFICER &&
                                account.officerGrant.status == OfficerGrantStatus.ACTIVE -> OfficerActiveScreen(
                                state = ui.state,
                                account = account,
                                buildQrPayload = vm::buildQrPayload,
                                onRotateQrManual = vm::rotateQrManual,
                                onVerifyReturn = vm::verifyPhysicalReturn,
                                onLogout = vm::logout,
                            )

                            account.role == AccountRole.OFFICER -> OfficerPendingScreen(
                                state = ui.state,
                                account = account,
                                deviceId = ui.deviceId,
                                deviceName = ui.deviceName,
                                syncConnected = ui.syncConnected,
                                onRequestAccess = vm::requestOfficerAccess,
                                onLogout = vm::logout,
                            )

                            else -> StudentHomeScreen(
                                state = ui.state,
                                account = account,
                                onScanToken = vm::scanToken,
                                onClearScan = vm::clearScan,
                                onBorrowBike = vm::borrowBike,
                                onSubmitPhotoReturn = vm::submitPhotoReturn,
                                onReportDamage = vm::reportDamage,
                                onRequestOfficerAccess = vm::requestOfficerAccess,
                                onMarkStockChecked = vm::markStockChecked,
                                onFormatQrInput = vm::formatQrInput,
                                onLogout = vm::logout,
                            )
                        }
                    }
                }
            }
        }
    }
}
