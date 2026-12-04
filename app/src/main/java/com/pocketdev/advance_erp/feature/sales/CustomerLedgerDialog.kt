package com.pocketdev.advance_erp.feature.sales

import com.pocketdev.advance_erp.core.designsystem.StatusError
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pocketdev.advance_erp.core.designsystem.ERPBackground
import com.pocketdev.advance_erp.core.designsystem.ERPDivider
import com.pocketdev.advance_erp.core.designsystem.PrimaryPurple
import com.pocketdev.advance_erp.core.designsystem.SecondaryTeal
import com.pocketdev.advance_erp.core.designsystem.StatusSuccess
import com.pocketdev.advance_erp.core.designsystem.TextMuted
import com.pocketdev.advance_erp.core.designsystem.TextPrimary
import com.pocketdev.advance_erp.core.designsystem.TextSecondary
import com.pocketdev.advance_erp.core.theme.DarkSemanticColors
import com.pocketdev.advance_erp.core.theme.ErpTheme
import com.pocketdev.advance_erp.core.util.Formatters
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.domain.repository.CustomerLedgerEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CustomerLedgerDialog(
    customer: Customer,
    ledger: List<CustomerLedgerEntry>,
    isBangla: Boolean,
    onDismiss: () -> Unit,
    onShareWhatsAppStatement: (Customer) -> Unit = {},
    onSendDueReminder: (Customer) -> Unit = {},
    onCollectDue: ((Customer) -> Unit)? = null,
    totalPurchaseMinor: Long? = null,
    totalPaymentMinor: Long? = null
) {
    val context = LocalContext.current
    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
    val closingBalanceMinor = ledger.lastOrNull()?.runningBalanceMinor ?: customer.outstandingBalanceMinor
    val computedPurchaseMinor = totalPurchaseMinor ?: ledger
        .filter { it.transactionType == "INVOICE" }
        .sumOf { it.debitMinor } - ledger
        .filter { it.transactionType == "INVOICE_CANCELLED" }
        .sumOf { it.creditMinor }
    val computedPaymentMinor = totalPaymentMinor ?: ledger
        .filter { it.transactionType == "PAYMENT" }
        .sumOf { it.creditMinor } - ledger
        .filter { it.transactionType == "PAYMENT_VOID" }
        .sumOf { it.debitMinor }
    val ledgerPalette = ErpTheme.palette
    val ledgerSemantic = ErpTheme.semantic
    val design = ErpTheme.design
    val balanceColor = when {
        closingBalanceMinor > 0L -> DarkSemanticColors.outstanding.foreground
        closingBalanceMinor < 0L -> DarkSemanticColors.advanceCredit.foreground
        else -> DarkSemanticColors.fullyPaid.foreground
    }
    val balanceLabel = when {
        closingBalanceMinor > 0L -> if (isBangla) "মোট বকেয়া:" else "Outstanding Due:"
        closingBalanceMinor < 0L -> if (isBangla) "অগ্রিম ক্রেডিট:" else "Advance Credit:"
        else -> if (isBangla) "পরিশোধিত:" else "Settled:"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .widthIn(max = 640.dp)
                .clip(RoundedCornerShape(16.dp)),
            color = ERPBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val photoPath = customer.profileImagePath
                        val hasPhoto = !photoPath.isNullOrBlank() && File(photoPath).exists()

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(PrimaryPurple.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasPhoto) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(File(photoPath!!))
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = customer.name,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Text(
                                    text = customer.name.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryPurple
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = if (isBangla) "গ্রাহক লেজার / STATEMENT" else "Customer Ledger Statement",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = "${customer.name} • ${customer.customerCode} • ${customer.phone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = TextMuted)
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = ERPDivider)

                // Customer Summary Bar
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(design.cardCornerRadius),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, ledgerPalette.onBrandGradient.copy(alpha = 0.16f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(ledgerPalette.brandGradientColors))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = if (isBangla) "মোট ক্রয়:" else "Total Purchase:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ledgerPalette.onBrandGradientMuted
                                )
                                Text(
                                    text = SalesCustomerLedgerUiLogic.formatBdtIndian(computedPurchaseMinor, alwaysShowDecimals = false),
                                    color = ledgerPalette.onBrandGradient,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isBangla) "মোট পরিশোধ:" else "Total Payment:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ledgerPalette.onBrandGradientMuted
                                )
                                Text(
                                    text = SalesCustomerLedgerUiLogic.formatBdtIndian(computedPaymentMinor, alwaysShowDecimals = false),
                                    color = DarkSemanticColors.fullyPaid.foreground,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (isBangla) "ক্রেডিট লিমিট:" else "Credit Limit:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ledgerPalette.onBrandGradientMuted
                                )
                                Text(
                                    text = SalesCustomerLedgerUiLogic.formatBdtIndian(customer.creditLimitMinor, alwaysShowDecimals = false),
                                    color = ledgerPalette.onBrandGradient,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        HorizontalDivider(color = ledgerPalette.onBrandGradient.copy(alpha = 0.16f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = balanceLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = ledgerPalette.onBrandGradientMuted
                            )
                            Text(
                                text = SalesCustomerLedgerUiLogic.formatBdtIndian(
                                    kotlin.math.abs(closingBalanceMinor),
                                    alwaysShowDecimals = true
                                ),
                                color = balanceColor,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Table Column Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("DATE / TXN", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TextMuted, modifier = Modifier.weight(1.45f), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    Text("DEBIT (৳)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TextMuted, modifier = Modifier.weight(0.95f), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    Text("CREDIT (৳)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TextMuted, modifier = Modifier.weight(0.95f), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    Text("BALANCE (৳)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TextMuted, modifier = Modifier.weight(1.05f), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (ledger.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isBangla) "কোন লেনদেনের তথ্য নেই" else "No ledger transactions found",
                                    color = TextMuted,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    itemsIndexed(ledger) { _, entry ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1.45f)) {
                                    Text(
                                        text = dateFormat.format(Date(entry.date)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.referenceNumber,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Text(
                                    text = if (entry.debitMinor > 0) "৳" + Formatters.formatMinorUnit(entry.debitMinor) else "-",
                                    fontSize = 11.5.sp,
                                    color = if (entry.debitMinor > 0) ledgerSemantic.outstanding.foreground else TextMuted,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(0.95f)
                                )

                                Text(
                                    text = if (entry.creditMinor > 0) "৳" + Formatters.formatMinorUnit(entry.creditMinor) else "-",
                                    fontSize = 11.5.sp,
                                    color = if (entry.creditMinor > 0) ledgerSemantic.fullyPaid.foreground else TextMuted,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(0.95f)
                                )

                                Text(
                                    text = "৳" + Formatters.formatMinorUnit(entry.runningBalanceMinor),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (entry.runningBalanceMinor > 0) ledgerSemantic.outstanding.foreground else PrimaryPurple,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1.05f)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = ERPDivider)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (closingBalanceMinor > 0 && onCollectDue != null) {
                            Button(
                                onClick = { onCollectDue(customer) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(design.buttonCornerRadius),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    if (isBangla) "বকেয়া আদায়" else "Collect Due",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (closingBalanceMinor > 0) {
                            Button(
                                onClick = { onSendDueReminder(customer) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                shape = RoundedCornerShape(design.buttonCornerRadius),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (isBangla) "বকেয়া তাগাদা" else "Reminder",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = { onShareWhatsAppStatement(customer) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            ),
                            shape = RoundedCornerShape(design.buttonCornerRadius),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (isBangla) "স্টেটমেন্ট" else "Statement",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(if (isBangla) "বন্ধ করুন" else "Close", color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}
