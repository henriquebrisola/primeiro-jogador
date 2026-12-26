package com.cetap.app.ads

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cetap.app.BuildConfig
import com.cetap.app.ui.theme.AppMutedText
import com.cetap.app.ui.theme.AppSurface
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Initializes the Google Mobile Ads SDK once on a background thread.
 */
object AdsInitializer {
    private val initialized = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun initializeIfNeeded(context: Context) {
        if (initialized.compareAndSet(false, true)) {
            val appContext = context.applicationContext
            scope.launch {
                MobileAds.initialize(appContext)
            }
        }
    }
}

/**
 * Anchored adaptive AdMob banner placed cleanly below the multi-touch arena
 * so player touches cannot accidentally click ads.
 */
@Composable
fun AdBanner(
    modifier: Modifier = Modifier,
    adUnitId: String = BuildConfig.ADMOB_BANNER_AD_UNIT_ID
) {
    val isInPreview = LocalInspectionMode.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(AppSurface)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(
            thickness = 1.dp,
            color = AppMutedText.copy(alpha = 0.16f)
        )

        if (isInPreview) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text(
                    text = "Ad Banner",
                    style = MaterialTheme.typography.labelMedium,
                    color = AppMutedText
                )
            }
            return
        }

        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val screenWidthDp = LocalConfiguration.current.screenWidthDp.coerceAtLeast(320)

        val adView = remember(adUnitId, screenWidthDp) {
            AdView(context).apply {
                this.adUnitId = adUnitId
                setAdSize(
                    AdSize.getLargeAnchoredAdaptiveBannerAdSize(
                        context,
                        screenWidthDp
                    )
                )
                loadAd(AdRequest.Builder().build())
            }
        }

        DisposableEffect(lifecycleOwner, adView) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> adView.resume()
                    Lifecycle.Event.ON_PAUSE -> adView.pause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                adView.destroy()
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            AndroidView(
                factory = { adView },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
