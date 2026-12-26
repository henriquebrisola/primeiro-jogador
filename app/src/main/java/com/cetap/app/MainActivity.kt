package com.cetap.app

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.cetap.app.ads.AdsInitializer
import com.cetap.app.billing.RemoveAdsBillingManager
import com.cetap.app.ui.FingerPickerScreen
import com.cetap.app.ui.theme.CeTapTheme

class MainActivity : ComponentActivity() {

    private lateinit var billingManager: RemoveAdsBillingManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        billingManager = RemoveAdsBillingManager(this).also { manager ->
            manager.start()
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            val billingState by billingManager.uiState.collectAsState()

            LaunchedEffect(billingState.adsRemoved) {
                if (!billingState.adsRemoved) {
                    AdsInitializer.initializeIfNeeded(applicationContext)
                }
            }

            CeTapTheme {
                FingerPickerScreen(
                    billingState = billingState,
                    onPurchaseRemoveAds = {
                        billingManager.launchPurchaseFlow(this@MainActivity)
                    },
                    onRestorePurchases = {
                        billingManager.restorePurchases()
                    },
                    onDismissBillingMessage = {
                        billingManager.clearStatusMessage()
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        billingManager.refreshPurchases()
    }

    override fun onDestroy() {
        billingManager.destroy()
        super.onDestroy()
    }
}
