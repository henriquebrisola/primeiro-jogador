package com.cetap.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cetap.app.R
import com.cetap.app.billing.BillingMessage
import com.cetap.app.billing.BillingUiState
import com.cetap.app.ui.theme.AppAccent
import com.cetap.app.ui.theme.AppBackground
import com.cetap.app.ui.theme.AppMutedText
import com.cetap.app.ui.theme.AppOnBackground
import com.cetap.app.ui.theme.AppSurface

@Composable
fun RemoveAdsDialog(
    billingState: BillingUiState,
    onPurchaseClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val isBusy = billingState.isPurchasing || billingState.isRestoring
    val buyButtonLabel = when {
        billingState.isLoadingProduct -> stringResource(R.string.billing_loading)
        billingState.formattedPrice != null -> stringResource(
            R.string.remove_ads_buy_with_price,
            billingState.formattedPrice
        )
        else -> stringResource(R.string.remove_ads_buy_no_price)
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = AppSurface,
        titleContentColor = AppOnBackground,
        textContentColor = AppMutedText,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.remove_ads_dialog_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.remove_ads_dialog_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppMutedText
                )

                val messageText = billingState.statusMessage?.let { billingMessageText(it) }
                    ?: if (billingState.isPendingPurchase) {
                        stringResource(R.string.billing_purchase_pending)
                    } else {
                        null
                    }

                if (messageText != null) {
                    val isPositive = billingState.statusMessage == BillingMessage.PURCHASE_SUCCESS ||
                        billingState.statusMessage == BillingMessage.RESTORE_SUCCESS
                    Text(
                        text = messageText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (isPositive) Color(0xFF4ADE80) else AppAccent
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onPurchaseClick,
                    enabled = !isBusy && !billingState.adsRemoved,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppAccent,
                        contentColor = AppBackground
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (billingState.isPurchasing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = AppBackground
                        )
                    } else {
                        Text(
                            text = buyButtonLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onRestoreClick,
                enabled = !isBusy && !billingState.adsRemoved
            ) {
                Text(
                    text = if (billingState.isRestoring) {
                        stringResource(R.string.billing_loading)
                    } else {
                        stringResource(R.string.remove_ads_restore)
                    },
                    color = AppAccent
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy
            ) {
                Text(
                    text = stringResource(R.string.remove_ads_close),
                    color = AppMutedText
                )
            }
        }
    )
}

@Composable
private fun billingMessageText(message: BillingMessage): String {
    return when (message) {
        BillingMessage.PURCHASE_SUCCESS -> stringResource(R.string.billing_purchase_success)
        BillingMessage.PURCHASE_PENDING -> stringResource(R.string.billing_purchase_pending)
        BillingMessage.RESTORE_SUCCESS -> stringResource(R.string.billing_restore_success)
        BillingMessage.RESTORE_NOT_FOUND -> stringResource(R.string.billing_restore_not_found)
        BillingMessage.PRODUCT_UNAVAILABLE -> stringResource(R.string.billing_product_unavailable)
        BillingMessage.BILLING_UNAVAILABLE -> stringResource(R.string.billing_unavailable)
        BillingMessage.PURCHASE_ERROR -> stringResource(R.string.billing_purchase_error)
    }
}
