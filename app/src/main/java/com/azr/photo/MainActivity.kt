package com.azr.photo

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.azr.photo.ui.theme.AzrPhotoTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Chặn chụp màn hình, quay màn hình và ẩn bản xem trước trong Recents.
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        super.onCreate(savedInstanceState)
        setContent {
            AzrPhotoTheme {
                VaultHome()
            }
        }
    }
}

@Composable
private fun VaultHome() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0D11)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "azr photo",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )
    }
}
