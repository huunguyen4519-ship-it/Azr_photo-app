package com.azr.photo

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import com.azr.photo.data.VaultStorage
import com.azr.photo.security.PinManager
import com.azr.photo.ui.VaultApp
import com.azr.photo.ui.theme.AzrPhotoTheme

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val storage = VaultStorage(this)
        val pins = PinManager(this)
        setContent {
            AzrPhotoTheme {
                VaultApp(activity = this, storage = storage, pins = pins)
            }
        }
    }
}
