package com.azr.photo.ui.screens

import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import com.azr.photo.data.VaultStorage
import com.azr.photo.security.PinManager
import com.azr.photo.security.UnlockResult
import com.azr.photo.ui.components.PinPad
import com.azr.photo.ui.glass.AmbientBackground
import com.azr.photo.ui.glass.glassPanel
import com.azr.photo.ui.theme.CrimsonAccent
import com.azr.photo.ui.theme.CrimsonLight

@Composable
fun SetupScreen(storage: VaultStorage, pins: PinManager, onDone: () -> Unit) {
    var step by remember { mutableIntStateOf(if (pins.isPinSet()) 2 else 0) }
    var first by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val folderPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            storage.saveFolder(uri)
            onDone()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(tint = CrimsonAccent)
        when (step) {
            0 -> PinPad(
                title = "Tạo mã PIN",
                subtitle = "Từ 4 đến 8 chữ số",
                error = error,
                onSubmit = { entered ->
                    if (!pins.isValidPin(entered)) {
                        error = "PIN phải từ 4 đến 8 chữ số"
                    } else {
                        first = entered
                        error = null
                        step = 1
                    }
                }
            )
            1 -> PinPad(
                title = "Nhập lại PIN",
                subtitle = "Xác nhận mã PIN vừa tạo",
                error = error,
                onSubmit = { entered ->
                    if (entered == first) {
                        pins.setPin(entered)
                        error = null
                        step = 2
                    } else {
                        error = "PIN không khớp, thử lại"
                        first = ""
                        step = 0
                    }
                }
            )
            else -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Chọn thư mục lưu ảnh", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Spacer(Modifier.height(16.dp))
                Text(
                    "Ảnh sẽ được mã hóa và lưu trong thư mục riêng bạn chọn. Trong trình chọn, bạn có thể tạo thư mục mới. " +
                        "Nếu gỡ app hoặc xóa dữ liệu, ảnh sẽ không thể khôi phục.",
                    color = Color(0xFFB8B8C4),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .glassPanel(RoundedCornerShape(28.dp))
                        .clickable { folderPicker.launch(null) }
                        .padding(horizontal = 32.dp, vertical = 16.dp)
                ) {
                    Text("Chọn hoặc tạo thư mục", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun LockScreen(activity: FragmentActivity, pins: PinManager, onUnlock: (UnlockResult) -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    val biometricOn = pins.isBiometricEnabled()

    LaunchedEffect(Unit) {
        if (biometricOn) promptBiometric(activity) { onUnlock(UnlockResult.REAL) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(tint = CrimsonAccent)
        PinPad(
            title = "Mở azr photo",
            subtitle = "Nhập mã PIN",
            error = error,
            onSubmit = { entered ->
                val result = pins.verify(entered)
                if (result == UnlockResult.DENIED) {
                    error = "Mã PIN không đúng"
                } else {
                    error = null
                    onUnlock(result)
                }
            },
            footer = {
                if (biometricOn) {
                    TextButton(onClick = { promptBiometric(activity) { onUnlock(UnlockResult.REAL) } }) {
                        Text("Dùng vân tay", color = CrimsonLight)
                    }
                }
            }
        )
    }
}

/** Mở kho thật bằng sinh trắc học. Kho giả chỉ mở bằng PIN giả để không lộ sự khác biệt. */
fun promptBiometric(activity: FragmentActivity, onSuccess: () -> Unit) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("azr photo")
        .setSubtitle("Xác thực để mở kho ảnh")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .setNegativeButtonText("Dùng PIN")
        .build()
    prompt.authenticate(info)
}
