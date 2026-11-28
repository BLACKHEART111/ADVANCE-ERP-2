package com.pocketdev.advance_erp.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pocketdev.advance_erp.core.theme.ErpTheme

enum class ERPButtonVariant {
    PRIMARY,
    SECONDARY,
    OUTLINED,
    GHOST
}

@Composable
fun ERPActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ERPButtonVariant = ERPButtonVariant.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
) {
    val colors = MaterialTheme.colorScheme
    val design = ErpTheme.design
    val palette = ErpTheme.palette
    val shape = RoundedCornerShape(design.buttonCornerRadius)
    val disabledBg = colors.onSurface.copy(alpha = 0.12f)
    val disabledFg = palette.disabledText

    when (variant) {
        ERPButtonVariant.PRIMARY -> {
            Button(
                onClick = onClick,
                modifier = modifier.heightIn(min = design.minTouchTarget),
                enabled = enabled && !isLoading,
                shape = shape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    disabledContainerColor = disabledBg,
                    disabledContentColor = disabledFg
                ),
                contentPadding = contentPadding
            ) {
                ButtonInnerContent(text, icon, isLoading, LocalContentColor.current)
            }
        }
        ERPButtonVariant.SECONDARY -> {
            Button(
                onClick = onClick,
                modifier = modifier.heightIn(min = design.minTouchTarget),
                enabled = enabled && !isLoading,
                shape = shape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.secondary,
                    contentColor = colors.onSecondary,
                    disabledContainerColor = disabledBg,
                    disabledContentColor = disabledFg
                ),
                contentPadding = contentPadding
            ) {
                ButtonInnerContent(text, icon, isLoading, LocalContentColor.current)
            }
        }
        ERPButtonVariant.OUTLINED -> {
            OutlinedButton(
                onClick = onClick,
                modifier = modifier.heightIn(min = design.minTouchTarget),
                enabled = enabled && !isLoading,
                shape = shape,
                border = BorderStroke(1.5.dp, if (enabled) colors.primary else colors.outline),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = colors.primary,
                    disabledContentColor = disabledFg
                ),
                contentPadding = contentPadding
            ) {
                ButtonInnerContent(text, icon, isLoading, LocalContentColor.current)
            }
        }
        ERPButtonVariant.GHOST -> {
            Button(
                onClick = onClick,
                modifier = modifier.heightIn(min = design.minTouchTarget),
                enabled = enabled && !isLoading,
                shape = shape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = colors.onSurface,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = disabledFg
                ),
                contentPadding = contentPadding,
                elevation = null
            ) {
                ButtonInnerContent(text, icon, isLoading, LocalContentColor.current)
            }
        }
    }
}

@Composable
private fun ButtonInnerContent(
    text: String,
    icon: ImageVector?,
    isLoading: Boolean,
    tint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = tint,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = tint
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            maxLines = 2,
            softWrap = true
        )
    }
}
