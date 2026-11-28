package com.pocketdev.advance_erp.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pocketdev.advance_erp.R
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.theme.ErpTheme

val LocalERPOnNavigate = staticCompositionLocalOf<((BottomNavDestination) -> Unit)?> { null }

enum class BottomNavDestination(
    val route: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val labelResId: Int
) {
    DASHBOARD("dashboard", Icons.Outlined.Home, Icons.Filled.Home, R.string.nav_home),
    PURCHASES("purchases", Icons.Outlined.ShoppingCart, Icons.Filled.ShoppingCart, R.string.nav_purchase_short),
    INVENTORY("inventory", Icons.Outlined.Inventory2, Icons.Filled.Inventory2, R.string.nav_stock),
    SALES("sales", Icons.Outlined.PointOfSale, Icons.Filled.PointOfSale, R.string.nav_sales),
    MORE("more", Icons.Outlined.MoreHoriz, Icons.Filled.MoreHoriz, R.string.nav_more);

    fun contains(route: String): Boolean = when (this) {
        PURCHASES -> route in setOf("purchases", "import_management", "shipments")
        MORE -> route !in setOf("dashboard", "purchases", "import_management", "shipments", "inventory", "sales")
        else -> this.route == route
    }
}

@Composable
fun ERPBottomNavigation(
    currentRoute: String,
    onNavigate: (BottomNavDestination) -> Unit,
    modifier: Modifier = Modifier,
    language: AppLanguage? = null
) {
    val colors = MaterialTheme.colorScheme
    val palette = ErpTheme.palette
    val design = ErpTheme.design
    val dark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(design.bottomNavRadius)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .navigationBarsPadding(),
        shape = shape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.85f)),
        shadowElevation = design.floatingElevationDefault
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavDestination.entries.forEach { destination ->
                val selected = destination.contains(currentRoute.substringBefore('?'))
                val itemShape = RoundedCornerShape(21.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = design.minTouchTarget)
                        .clip(itemShape)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onNavigate(destination) }
                        )
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        val activePillBrush = if (dark) {
                            Brush.verticalGradient(
                                listOf(palette.accent, lerp(palette.accent, palette.container, 0.25f))
                            )
                        } else {
                            Brush.verticalGradient(
                                listOf(palette.accent, palette.primary)
                            )
                        }
                        val pillModifier = if (selected) {
                            Modifier.background(activePillBrush)
                        } else {
                            Modifier.background(Color.Transparent)
                        }
                        val iconTint = if (selected) {
                            if (dark) palette.onAccent else palette.onBrandGradient
                        } else {
                            colors.onSurfaceVariant
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .then(pillModifier)
                                .padding(horizontal = 20.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (selected) destination.selectedIcon else destination.icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(design.standardIconSize)
                            )
                        }
                        Spacer(Modifier.size(2.dp))
                        Text(
                            text = if (language == null) {
                                stringResource(destination.labelResId)
                            } else {
                                val bn = language == AppLanguage.BANGLA
                                when (destination) {
                                    BottomNavDestination.DASHBOARD -> if (bn) "হোম" else "Home"
                                    BottomNavDestination.PURCHASES -> if (bn) "ক্রয়" else "Buy"
                                    BottomNavDestination.INVENTORY -> if (bn) "স্টক" else "Stock"
                                    BottomNavDestination.SALES -> if (bn) "বিক্রয়" else "Sell"
                                    BottomNavDestination.MORE -> if (bn) "আরও" else "More"
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) colors.primary else colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
