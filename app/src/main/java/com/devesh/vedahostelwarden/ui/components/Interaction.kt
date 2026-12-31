package com.devesh.vedahostelwarden.ui.components
import androidx.compose.ui.composed

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

@Composable
internal fun rememberTabFeedback(): () -> Unit {
    val view = LocalView.current
    val focus = LocalFocusManager.current
    return {
        focus.clearFocus()
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        Unit
    }
}

internal fun Modifier.pressMotion(source: MutableInteractionSource): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val factor = animateFloatAsState(
        if (pressed) .955f else 1f,
        if (pressed) tween(95, easing = FastOutSlowInEasing)
        else spring(dampingRatio = .82f, stiffness = 520f),
        label = "Press"
    )
    graphicsLayer {
        scaleX = factor.value
        scaleY = factor.value
    }
}

@Composable
internal fun OfflineStatus() {
    val context = LocalContext.current.applicationContext
    val offline by produceState(false, context) {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return@produceState
        fun update() {
            val capabilities = manager.getNetworkCapabilities(manager.activeNetwork)
            value = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) != true
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) = update()
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = update()
        }
        manager.registerDefaultNetworkCallback(callback)
        update()
        awaitDispose { manager.unregisterNetworkCallback(callback) }
    }
    if (offline) Surface(color = MaterialTheme.colorScheme.errorContainer) {
        Text("Offline · Showing saved information", Modifier.fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }.padding(12.dp),
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun LoadingRows(description: String) {
    Column(Modifier.fillMaxWidth().semantics {
        contentDescription = description
        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
    }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) {
            Surface(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    listOf(.45f, .76f).forEach { fraction ->
                        Spacer(Modifier.fillMaxWidth(fraction).height(13.dp)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = .10f), RoundedCornerShape(8.dp)))
                    }
                }
            }
        }
    }
}

@Composable
internal fun rememberFormBack(dirty: Boolean, saving: Boolean, leave: () -> Unit): () -> Unit {
    var confirm by remember { mutableStateOf(false) }
    val back: () -> Unit = {
        if (!saving) {
            if (dirty) confirm = true else leave()
        }
    }
    BackHandler(enabled = dirty || saving, onBack = back)
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Discard changes?") },
        text = { Text("Your unsaved changes will be lost.") },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep editing") } },
        confirmButton = { TextButton(onClick = { confirm = false; leave() }) { Text("Discard") } }
    )
    return back
}
