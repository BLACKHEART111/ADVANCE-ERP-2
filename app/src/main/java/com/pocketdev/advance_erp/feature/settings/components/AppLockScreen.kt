package com.pocketdev.advance_erp.feature.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.pocketdev.advance_erp.core.designsystem.AdvanceErpLogo
import com.pocketdev.advance_erp.core.designsystem.BrandConfig
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.security.BiometricHelper
import com.pocketdev.advance_erp.core.security.PinSecurityHelper
import com.pocketdev.advance_erp.core.theme.DarkSemanticColors
import com.pocketdev.advance_erp.core.theme.ErpTheme
import com.pocketdev.advance_erp.core.theme.SharedThemeTokens
import com.pocketdev.advance_erp.core.theme.accessibleContentColorFor

@Composable
fun AppLockScreen(
    storedPinHash: String?,
    storedPinSalt: String?,
    isBiometricEnabled: Boolean,
    language: AppLanguage = AppLanguage.BANGLA,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val isBn = language == AppLanguage.BANGLA
    val design = ErpTheme.design
    val darkSpec = ErpTheme.palette.preset.dark
    val lockBg = darkSpec.background
    val keyBg = darkSpec.surface
    val keyContainer = darkSpec.container
    val accent = darkSpec.accent
    val darkText = SharedThemeTokens.DarkPrimaryText
    val darkSubtext = SharedThemeTokens.DarkSecondaryText
    val darkDisabled = SharedThemeTokens.DarkDisabledText
    val darkOutline = SharedThemeTokens.DarkOutline
    val errorColor = DarkSemanticColors.overdue.foreground
    val unlockContentColor = accessibleContentColorFor(
        background = accent,
        darkCandidate = lockBg,
        lightCandidate = darkText
    )

    var enteredPin by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun verifyAndUnlock() {
        if (enteredPin.length in 4..8) {
            val isMatch = PinSecurityHelper.verifyPin(enteredPin, storedPinHash, storedPinSalt)
            if (isMatch) {
                errorMessage = null
                onUnlocked()
            } else {
                errorMessage = if (isBn) "ভুল পিন কোড! পুনরায় চেষ্টা করুন।" else "Incorrect PIN code! Please try again."
                enteredPin = ""
            }
        } else {
            errorMessage = if (isBn) "পিন কোড ৪ থেকে ৮ ডিজিট হতে হবে।" else "PIN must be 4 to 8 digits."
        }
    }

    LaunchedEffect(isBiometricEnabled) {
        if (isBiometricEnabled && context is FragmentActivity) {
            BiometricHelper.showBiometricPrompt(
                activity = context,
                title = if (isBn) "ফিঙ্গারপ্রিন্ট আনলক" else "Biometric Unlock",
                subtitle = if (isBn) "Advance ERP আনলক করতে আঙুলের ছাপ দিন" else "Touch fingerprint sensor to unlock Advance ERP",
                negativeButtonText = if (isBn) "পিন ব্যবহার করুন" else "Use PIN",
                onAuthenticated = { onUnlocked() },
                onError = { err -> errorMessage = err }
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = lockBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = design.space24),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = design.space16)
            ) {
                AdvanceErpLogo(
                    variant = BrandConfig.LogoVariant.HORIZONTAL,
                    isDarkBackground = true,
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(44.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isBn) "অ্যাপ নিরাপত্তা লক" else "App Security Lock",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = darkText
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isBn) "আপনার ৪ থেকে ৮ ডিজিটের পিন কোড দিন" else "Enter your 4 to 8 digit security PIN",
                    style = MaterialTheme.typography.bodySmall,
                    color = darkSubtext,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val maxDots = maxOf(4, enteredPin.length.coerceAtMost(8))
                    for (i in 0 until maxDots) {
                        val isFilled = i < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (isFilled) accent else keyBg)
                                .border(1.5.dp, if (isFilled) accent else darkOutline, CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(design.space12))

                AnimatedVisibility(visible = errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        color = errorColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = design.space12),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(design.space12)
            ) {
                val keypadRows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )

                for (row in keypadRows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(0.85f),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (digit in row) {
                            KeypadButton(
                                text = digit,
                                background = keyBg,
                                borderColor = darkOutline,
                                textColor = darkText,
                                onClick = {
                                    if (enteredPin.length < 8) {
                                        enteredPin += digit
                                        errorMessage = null
                                    }
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(0.85f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isBiometricEnabled && context is FragmentActivity) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(keyContainer)
                                .border(1.dp, accent.copy(alpha = 0.45f), CircleShape)
                                .clickable {
                                    BiometricHelper.showBiometricPrompt(
                                        activity = context,
                                        title = if (isBn) "ফিঙ্গারপ্রিন্ট আনলক" else "Biometric Unlock",
                                        subtitle = if (isBn) "Advance ERP আনলক করতে আঙুলের ছাপ দিন" else "Touch fingerprint sensor to unlock Advance ERP",
                                        negativeButtonText = if (isBn) "পিন ব্যবহার করুন" else "Use PIN",
                                        onAuthenticated = { onUnlocked() },
                                        onError = { err -> errorMessage = err }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fingerprint,
                                contentDescription = "Biometric",
                                tint = accent,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(64.dp))
                    }

                    KeypadButton(
                        text = "0",
                        background = keyBg,
                        borderColor = darkOutline,
                        textColor = darkText,
                        onClick = {
                            if (enteredPin.length < 8) {
                                enteredPin += "0"
                                errorMessage = null
                            }
                        }
                    )

                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(keyBg)
                            .border(1.dp, darkOutline, CircleShape)
                            .clickable {
                                if (enteredPin.isNotEmpty()) {
                                    enteredPin = enteredPin.dropLast(1)
                                    errorMessage = null
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Backspace",
                            tint = darkText,
                            modifier = Modifier.size(design.standardIconSize)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(design.space8))

                val canUnlock = enteredPin.length >= 4
                Button(
                    onClick = { verifyAndUnlock() },
                    enabled = canUnlock,
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .heightIn(min = design.minTouchTarget),
                    shape = RoundedCornerShape(design.buttonCornerRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = unlockContentColor,
                        disabledContainerColor = keyBg,
                        disabledContentColor = darkDisabled
                    )
                ) {
                    Text(
                        text = if (isBn) "আনলক করুন (Unlock)" else "Unlock App",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun KeypadButton(
    text: String,
    background: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
    textColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(background)
            .border(1.dp, borderColor, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
