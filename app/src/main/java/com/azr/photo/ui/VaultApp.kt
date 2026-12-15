package com.azr.photo.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.azr.photo.data.Partition
import com.azr.photo.data.VaultStorage
import com.azr.photo.security.PinManager
import com.azr.photo.security.UnlockResult
import com.azr.photo.ui.screens.GalleryScreen
import com.azr.photo.ui.screens.LockScreen
import com.azr.photo.ui.screens.SettingsScreen
import com.azr.photo.ui.screens.SetupScreen

enum class Stage { SETUP, LOCKED, GALLERY, SETTINGS }

/** Điều phối luồng: thiết lập lần đầu, khóa, kho ảnh, cài đặt. Rời app là khóa lại ngay. */
@Composable
fun VaultApp(activity: FragmentActivity, storage: VaultStorage, pins: PinManager) {
    var stage by remember {
        mutableStateOf(
            if (storage.isFolderReady() && pins.isPinSet()) Stage.LOCKED else Stage.SETUP
        )
    }
    var partition by remember { mutableStateOf(Partition.REAL) }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (stage == Stage.GALLERY || stage == Stage.SETTINGS) stage = Stage.LOCKED
    }

    when (stage) {
        Stage.SETUP -> SetupScreen(
            storage = storage,
            pins = pins,
            onDone = { stage = Stage.LOCKED }
        )
        Stage.LOCKED -> LockScreen(
            activity = activity,
            pins = pins,
            onUnlock = { result: UnlockResult ->
                partition = if (result == UnlockResult.DECOY) Partition.DECOY else Partition.REAL
                stage = Stage.GALLERY
            }
        )
        Stage.GALLERY -> GalleryScreen(
            storage = storage,
            partition = partition,
            onSettings = { stage = Stage.SETTINGS },
            onLock = { stage = Stage.LOCKED }
        )
        Stage.SETTINGS -> SettingsScreen(
            pins = pins,
            onBack = { stage = Stage.GALLERY }
        )
    }
}
