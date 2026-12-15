package com.azr.photo.ui.screens

import androidx.biometric.BiometricManager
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.azr.photo.security.PinManager
import com.azr.photo.system.AppIcon
import com.azr.photo.system.AppIconSwitcher
import com.azr.photo.ui.components.PinPad
import com.azr.photo.ui.glass.AmbientBackground
import com.azr.photo.ui.glass.glassPanel
import com.azr.photo.ui.theme.CrimsonAccent
import com.azr.photo.ui.theme.CrimsonLight

@Composable
fun SettingsScreen(pins: PinManager, onBack: () -> Unit) {
    val context = LocalContext.current
    var currentIcon by remember { mutableStateOf(AppIconSwitcher.current(context)) }
    var biometric by remember { mutableStateOf(pins.isBiometricEnabled()) }
    var settingDecoy by remember { mutableStateOf(false) }
    var decoyError by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(tint = CrimsonAccent)

        if (settingDecoy) {
            PinPad(
                title = "Đặt PIN giả",
                subtitle = "Mở kho phụ khi bị ép mở khóa. Phải khác PIN thật.",
                error = decoyError,
                onSubmit = { entered ->
                    try {
                        pins.setDecoyPin(entered)
                        decoyError = null
                        settingDecoy = false
                        message = "Đã đặt PIN giả"
                    } catch (e: IllegalArgumentException) {
                        decoyError = e.message
                    }
                },
                footer = {
                    androidx.compose.material3.TextButton(onClick = { settingDecoy = false; decoyError = null }) {
                        Text("Hủy", color = Color(0xFFB8B8C4))
                    }
                }
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Cài đặt", style = MaterialTheme.typography.headlineSmall, color = Color.White)

                Column(
                    modifier = Modifier.fillMaxWidth().glassPanel(RoundedCornerShape(28.dp)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Đổi icon ứng dụng", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    AppIcon.values().forEach { icon ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    AppIconSwitcher.switchTo(context, icon)
                                    currentIcon = icon
                                }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(icon.label, color = Color.White)
                            if (icon == currentIcon) Text("Đang dùng", color = CrimsonLight)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassPanel(RoundedCornerShape(28.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Mở khóa bằng vân tay", color = Color.White)
                    Switch(
                        checked = biometric,
                        onCheckedChange = { wanted ->
                            if (!wanted) {
                                pins.setBiometricEnabled(false)
                                biometric = false
                            } else {
                                val can = BiometricManager.from(context)
                                    .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                                if (can == BiometricManager.BIOMETRIC_SUCCESS) {
                                    pins.setBiometricEnabled(true)
                                    biometric = true
                                } else {
                                    message = "Thiết bị chưa đăng ký vân tay hoặc không hỗ trợ"
                                }
                            }
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassPanel(RoundedCornerShape(28.dp))
                        .clickable { settingDecoy = true }
                        .padding(16.dp)
                ) {
                    Text("Đặt PIN giả", color = Color.White)
                }

                message?.let { Text(it, color = CrimsonLight) }

                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassPanel(RoundedCornerShape(28.dp))
                        .clickable(onClick = onBack)
                        .padding(16.dp)
                ) {
                    Text("Quay lại kho ảnh", color = Color.White)
                }
            }
        }
    }
}
