package com.pocketdev.advance_erp.core.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Paired background/foreground/border tokens for a single semantic financial or inventory status.
 */
@Immutable
data class SemanticStatusPair(
    val background: Color,
    val foreground: Color,
    val border: Color = foreground.copy(alpha = 0.24f)
)

enum class FinancialSemanticStatus {
    OUTSTANDING,
    PARTIALLY_PAID,
    FULLY_PAID,
    ADVANCE_CREDIT,
    OVERDUE,
    LOW_STOCK,
    CANCELLED
}

/**
 * Gentle, theme-independent financial and operational status colours across Light and Dark modes.
 */
@Immutable
data class SemanticColors(
    val isDark: Boolean,
    val outstanding: SemanticStatusPair,
    val partiallyPaid: SemanticStatusPair,
    val fullyPaid: SemanticStatusPair,
    val advanceCredit: SemanticStatusPair,
    val overdue: SemanticStatusPair,
    val lowStock: SemanticStatusPair,
    val cancelled: SemanticStatusPair
) {
    fun pairFor(status: FinancialSemanticStatus): SemanticStatusPair = when (status) {
        FinancialSemanticStatus.OUTSTANDING -> outstanding
        FinancialSemanticStatus.PARTIALLY_PAID -> partiallyPaid
        FinancialSemanticStatus.FULLY_PAID -> fullyPaid
        FinancialSemanticStatus.ADVANCE_CREDIT -> advanceCredit
        FinancialSemanticStatus.OVERDUE -> overdue
        FinancialSemanticStatus.LOW_STOCK -> lowStock
        FinancialSemanticStatus.CANCELLED -> cancelled
    }

    fun iconFor(status: FinancialSemanticStatus): ImageVector = when (status) {
        FinancialSemanticStatus.OUTSTANDING -> Icons.Outlined.Schedule
        FinancialSemanticStatus.PARTIALLY_PAID -> Icons.Outlined.Timelapse
        FinancialSemanticStatus.FULLY_PAID -> Icons.Outlined.CheckCircle
        FinancialSemanticStatus.ADVANCE_CREDIT -> Icons.Outlined.AccountBalanceWallet
        FinancialSemanticStatus.OVERDUE -> Icons.Outlined.WarningAmber
        FinancialSemanticStatus.LOW_STOCK -> Icons.Outlined.Inventory2
        FinancialSemanticStatus.CANCELLED -> Icons.Outlined.Cancel
    }

    fun defaultLabel(status: FinancialSemanticStatus, isBangla: Boolean): String = when (status) {
        FinancialSemanticStatus.OUTSTANDING -> if (isBangla) "বকেয়া" else "Outstanding"
        FinancialSemanticStatus.PARTIALLY_PAID -> if (isBangla) "আংশিক পরিশোধিত" else "Partially Paid"
        FinancialSemanticStatus.FULLY_PAID -> if (isBangla) "পরিশোধিত" else "Fully Paid"
        FinancialSemanticStatus.ADVANCE_CREDIT -> if (isBangla) "অগ্রিম ক্রেডিট" else "Advance Credit"
        FinancialSemanticStatus.OVERDUE -> if (isBangla) "মেয়াদোত্তীর্ণ" else "Overdue"
        FinancialSemanticStatus.LOW_STOCK -> if (isBangla) "স্বল্প মজুদ" else "Low Stock"
        FinancialSemanticStatus.CANCELLED -> if (isBangla) "বাতিল" else "Cancelled"
    }
}

val LightSemanticColors = SemanticColors(
    isDark = false,
    outstanding = SemanticStatusPair(background = Color(0xFFFFF4DF), foreground = Color(0xFF855B1D)),
    partiallyPaid = SemanticStatusPair(background = Color(0xFFEDE7FA), foreground = Color(0xFF69478C)),
    fullyPaid = SemanticStatusPair(background = Color(0xFFE5F4EB), foreground = Color(0xFF286847)),
    advanceCredit = SemanticStatusPair(background = Color(0xFFE6EFFB), foreground = Color(0xFF365D92)),
    overdue = SemanticStatusPair(background = Color(0xFFFFF0F3), foreground = Color(0xFFA13F58)),
    lowStock = SemanticStatusPair(background = Color(0xFFFAEDE5), foreground = Color(0xFF93583D)),
    cancelled = SemanticStatusPair(background = Color(0xFFF0F1F4), foreground = Color(0xFF555D68))
)

val DarkSemanticColors = SemanticColors(
    isDark = true,
    outstanding = SemanticStatusPair(background = Color(0xFF40331F), foreground = Color(0xFFE8C483)),
    partiallyPaid = SemanticStatusPair(background = Color(0xFF392E4D), foreground = Color(0xFFCDB5EF)),
    fullyPaid = SemanticStatusPair(background = Color(0xFF203B2D), foreground = Color(0xFF91D3AE)),
    advanceCredit = SemanticStatusPair(background = Color(0xFF24384F), foreground = Color(0xFFA4C7F5)),
    overdue = SemanticStatusPair(background = Color(0xFF472A35), foreground = Color(0xFFF1A8BA)),
    lowStock = SemanticStatusPair(background = Color(0xFF432F25), foreground = Color(0xFFE9B69B)),
    cancelled = SemanticStatusPair(background = Color(0xFF303640), foreground = Color(0xFFC0C6D0))
)

fun semanticColorsFor(darkTheme: Boolean): SemanticColors =
    if (darkTheme) DarkSemanticColors else LightSemanticColors

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

/**
 * Accessible status badge pairing gentle semantic colour with an explicit icon and text label.
 */
@Composable
fun SemanticStatusChip(
    status: FinancialSemanticStatus,
    modifier: Modifier = Modifier,
    label: String? = null,
    isBangla: Boolean = false,
    showIcon: Boolean = true
) {
    val semantic = LocalSemanticColors.current
    val pair = semantic.pairFor(status)
    val icon = semantic.iconFor(status)
    val resolvedLabel = label ?: semantic.defaultLabel(status, isBangla)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = pair.background,
        border = BorderStroke(1.dp, pair.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (showIcon) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = pair.foreground,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = resolvedLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = pair.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
