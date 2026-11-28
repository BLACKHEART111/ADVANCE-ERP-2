package com.pocketdev.advance_erp.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pocketdev.advance_erp.core.theme.ErpTheme

@Composable
fun ERPLoadingState(
    modifier: Modifier = Modifier,
    message: String = "Loading..."
) {
    val colors = MaterialTheme.colorScheme
    val design = ErpTheme.design

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AdvanceErpLogo(
            variant = BrandConfig.LogoVariant.SYMBOL,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(design.space16))
        CircularProgressIndicator(
            modifier = Modifier.size(32.dp),
            color = colors.primary,
            strokeWidth = 3.dp
        )
        Spacer(modifier = Modifier.height(design.space12))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
    }
}
