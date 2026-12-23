package com.example.core.ads

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds

object AdMobController {
    @Volatile
    private var initialized = false

    fun initializeIfConsented(context: Context, enabled: Boolean, consentGranted: Boolean) {
        if (!enabled || !consentGranted || initialized) return
        try {
            MobileAds.initialize(context.applicationContext)
            initialized = true
        } catch (_: Exception) {
        }
    }
}

/**
 * Policy-compliant Google Mobile Ads banner container.
 * Strictly ONLY shown on Chats/Communities directory tabs — NEVER inside private chats,
 * voice calls, or video calls, and DISABLED until explicitly enabled + consent granted.
 */
@Composable
fun CompliantAdBanner(
    enabled: Boolean,
    consentGranted: Boolean,
    testMode: Boolean,
    adUnitId: String,
    modifier: Modifier = Modifier
) {
    if (!enabled || !consentGranted) return
    val context = LocalContext.current
    val resolvedUnitId = remember(testMode, adUnitId) {
        if (testMode || adUnitId.isBlank()) "ca-app-pub-3940256099942544/6300978111" else adUnitId
    }
    DisposableEffect(enabled, consentGranted) {
        AdMobController.initializeIfConsented(context, enabled, consentGranted)
        onDispose { }
    }
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(vertical = 1.dp),
        factory = { ctx ->
            AdView(ctx).apply {
                setAdSize(AdSize.BANNER)
                this.adUnitId = resolvedUnitId
                loadAd(AdRequest.Builder().build())
            }
        }
    )
}
