package com.pocketdev.advance_erp.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketdev.advance_erp.core.theme.ErpTheme

/**
 * Reusable floating card styled via centralized theme design and surface tokens.
 */
@Composable
fun ERPCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(ErpTheme.design.cardCornerRadius),
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    elevation: Dp = ErpTheme.design.cardElevationDefault,
    border: BorderStroke? = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = ErpTheme.design.space16,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val shadowBase = ErpTheme.palette.primaryText
    val ambientShadow = shadowBase.copy(alpha = if (isDark) 0.22f else 0.08f)
    val spotShadow = shadowBase.copy(alpha = if (isDark) 0.30f else 0.12f)

    Card(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = ambientShadow,
                spotColor = spotShadow
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        border = border,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(modifier = Modifier.padding(contentPadding), content = content)
    }
}
