package com.pocketdev.advance_erp.feature.sales

import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContactPhone
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.pocketdev.advance_erp.core.designsystem.rememberImageModel
import com.pocketdev.advance_erp.core.model.AppLanguage
import com.pocketdev.advance_erp.core.model.Money
import com.pocketdev.advance_erp.core.theme.ErpTheme
import com.pocketdev.advance_erp.core.util.ContactPickerHelper
import com.pocketdev.advance_erp.core.util.Formatters
import com.pocketdev.advance_erp.data.entity.Customer
import com.pocketdev.advance_erp.domain.repository.NewCustomerDraft
import com.pocketdev.advance_erp.feature.inventory.BarcodeQrScannerDialog
import java.io.File

/** Pure search & scan matcher for customer name (EN/BN), mobile digits (EN/BN), code, or address. */
internal object CustomerLookupMatcher {

    fun normalizePhoneOrCode(raw: String): String =
        Formatters.toEnglishDigits(raw)
            .replace("[\\s\\-_().+]".toRegex(), "")
            .trim()
            .lowercase()

    fun filterCustomers(customers: List<Customer>, rawQuery: String): List<Customer> {
        val trimmed = rawQuery.trim()
        if (trimmed.isBlank()) return customers

        val lower = trimmed.lowercase()
        val asciiDigitsQuery = Formatters.toEnglishDigits(trimmed)
            .replace("[^0-9+]".toRegex(), "")
        val normalizedQuery = normalizePhoneOrCode(trimmed)

        return customers.filter { customer ->
            val phoneAscii = Formatters.toEnglishDigits(customer.phone)
            val phoneNormalized = normalizePhoneOrCode(customer.phone)
            val codeNormalized = normalizePhoneOrCode(customer.customerCode)
            val codeAscii = Formatters.toEnglishDigits(customer.customerCode).lowercase()

            customer.name.lowercase().contains(lower) ||
                customer.address.lowercase().contains(lower) ||
                customer.phone.lowercase().contains(lower) ||
                phoneAscii.contains(trimmed, ignoreCase = true) ||
                (asciiDigitsQuery.isNotBlank() && phoneAscii.contains(asciiDigitsQuery)) ||
                (normalizedQuery.isNotBlank() && (
                    phoneNormalized.contains(normalizedQuery) ||
                        codeNormalized.contains(normalizedQuery)
                    )) ||
                codeAscii.contains(lower)
        }
    }

    fun findScannedCustomer(customers: List<Customer>, rawCode: String): Customer? {
        val trimmed = rawCode.trim()
        if (trimmed.isBlank()) return null

        val normScanned = normalizePhoneOrCode(trimmed)
        val exactMatch = customers.firstOrNull { customer ->
            customer.id.equals(trimmed, ignoreCase = true) ||
                customer.customerCode.equals(trimmed, ignoreCase = true) ||
                (normScanned.isNotBlank() && (
                    normalizePhoneOrCode(customer.customerCode) == normScanned ||
                        normalizePhoneOrCode(customer.phone) == normScanned
                    ))
        }
        if (exactMatch != null) return exactMatch

        val filtered = filterCustomers(customers, trimmed)
        return filtered.singleOrNull()
    }
}

@Composable
fun CustomerLookupDialog(
    customers: List<Customer>,
    selectedCustomerId: String = "",
    pendingNewCustomer: NewCustomerDraft? = null,
    isBangla: Boolean,
    onDismiss: () -> Unit,
    onSelectCustomer: (Customer) -> Unit,
    onCreateNewCustomer: (NewCustomerDraft) -> Unit,
    onCreateCustomerImmediate: ((NewCustomerDraft, onCreated: (Customer) -> Unit, onError: (String) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isCreatingNew by rememberSaveable { mutableStateOf(false) }
    var showQrScanner by rememberSaveable { mutableStateOf(false) }

    // New Customer Form State
    var newName by rememberSaveable { mutableStateOf("") }
    var newPhone by rememberSaveable { mutableStateOf("") }
    var newAddress by rememberSaveable { mutableStateOf("") }
    var newEmail by rememberSaveable { mutableStateOf("") }
    var newOpeningBalanceStr by rememberSaveable { mutableStateOf("0.00") }
    var formError by remember { mutableStateOf<String?>(null) }
    var isSavingNewCustomer by remember { mutableStateOf(false) }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                val (pickedName, pickedPhone) = ContactPickerHelper.extractContactInfo(context, uri)
                if (!pickedName.isNullOrBlank()) {
                    newName = pickedName
                    formError = null
                }
                if (!pickedPhone.isNullOrBlank()) {
                    newPhone = pickedPhone
                    formError = null
                }
            }
        }
    }

    val filteredCustomers = remember(searchQuery, customers) {
        CustomerLookupMatcher.filterCustomers(customers, searchQuery)
    }

    // Palette tokens derived from centralized ErpTheme
    val palette = ErpTheme.palette
    val semantic = ErpTheme.semantic
    val design = ErpTheme.design
    val isDark = palette.isDark
    val dialogBg = palette.cardSurface
    val dialogBorder = palette.outline
    val headerGrad = listOf(palette.container, palette.surfaceVariant, palette.container)
    val waveColor1 = palette.accent.copy(alpha = if (isDark) 0.20f else 0.28f)
    val waveColor2 = palette.primary.copy(alpha = if (isDark) 0.24f else 0.36f)
    val headerDivider = palette.outlineVariant
    val iconBadgeGrad = listOf(palette.container, lerp(palette.container, palette.accent, 0.25f))
    val iconBadgeBorder = palette.outline
    val primaryPurple = palette.primary
    val closeBtnBg = palette.cardSurface
    val closeBtnBorder = palette.outline
    val closeIconTint = palette.primary
    val textPrimary = palette.primaryText
    val textSecondary = palette.secondaryText
    val textMuted = palette.disabledText
    val searchBg = if (isDark) lerp(palette.surface, palette.container, 0.30f) else palette.cardSurface
    val searchBorder = palette.primary
    val qrBtnBg = palette.surfaceVariant
    val qrBtnBorder = palette.outline
    val selectedCardBg = palette.container
    val selectedCardBorder = palette.primary.copy(alpha = 0.65f)
    val defaultCardBg = palette.surfaceVariant
    val defaultCardBorder = palette.outlineVariant
    val avatarBg = palette.container
    val selectedCheckBg = palette.primary
    val unselectedCircleBorder = palette.outline
    val ctaGradient = Brush.horizontalGradient(colors = palette.brandGradientColors)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .imePadding(),
            shape = RoundedCornerShape(design.dialogRadius),
            color = dialogBg,
            border = BorderStroke(1.dp, dialogBorder),
            shadowElevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top Lavender Wave Header Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(colors = headerGrad))
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val w = size.width
                        val h = size.height
                        drawPath(
                            path = Path().apply {
                                moveTo(w * 0.42f, h)
                                cubicTo(w * 0.56f, h * 0.45f, w * 0.72f, h * 0.92f, w * 0.88f, h * 0.48f)
                                lineTo(w, h * 0.35f)
                                lineTo(w, h)
                                close()
                            },
                            color = waveColor2
                        )
                        drawPath(
                            path = Path().apply {
                                moveTo(w * 0.58f, h)
                                cubicTo(w * 0.70f, h * 0.52f, w * 0.84f, h * 1.05f, w, h * 0.65f)
                                lineTo(w, h)
                                close()
                            },
                            color = waveColor1
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Brush.linearGradient(colors = iconBadgeGrad))
                                .border(1.dp, iconBadgeBorder, RoundedCornerShape(13.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Groups,
                                contentDescription = null,
                                tint = primaryPurple,
                                modifier = Modifier.size(25.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp)
                        ) {
                            Text(
                                text = if (isCreatingNew) {
                                    if (isBangla) "নতুন গ্রাহক নিবন্ধন" else "Create New Customer"
                                } else {
                                    if (isBangla) "গ্রাহক অনুসন্ধান ও নির্বাচন" else "Customer Lookup & Selection"
                                },
                                fontSize = 14.5.sp,
                                letterSpacing = (-0.25).sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = if (isCreatingNew) {
                                    if (isBangla) "গ্রাহকের তথ্য দিয়ে চালানে যুক্ত করুন" else "Enter customer details and continue"
                                } else {
                                    if (isBangla) "মোবাইল নম্বর বা নাম দিয়ে খুঁজুন" else "Search by mobile number or name"
                                },
                                fontSize = 11.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            onClick = onDismiss,
                            shape = CircleShape,
                            color = closeBtnBg,
                            border = BorderStroke(1.dp, closeBtnBorder),
                            shadowElevation = if (isDark) 0.dp else 2.dp,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Close",
                                    tint = closeIconTint,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = headerDivider, thickness = 1.dp)

                if (!isCreatingNew) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Search Input Bar with QR/Barcode Scan Button
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = searchBg,
                            border = BorderStroke(1.3.dp, searchBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 12.dp, end = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Search",
                                    tint = primaryPurple,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = if (isBangla) {
                                                "মোবাইল নম্বর বা গ্রাহকের নাম লিখুন..."
                                            } else {
                                                "Enter mobile number or customer name..."
                                            },
                                            fontSize = 12.sp,
                                            letterSpacing = (-0.2).sp,
                                            color = textMuted,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = textPrimary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        cursorBrush = SolidColor(primaryPurple),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (searchQuery.isNotBlank()) {
                                    Surface(
                                        onClick = { searchQuery = "" },
                                        shape = CircleShape,
                                        color = qrBtnBg,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .size(24.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Clear Search",
                                                tint = textSecondary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    onClick = { showQrScanner = true },
                                    shape = RoundedCornerShape(9.dp),
                                    color = qrBtnBg,
                                    border = BorderStroke(1.dp, qrBtnBorder),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.QrCodeScanner,
                                            contentDescription = "Scan Customer QR or Barcode",
                                            tint = primaryPurple,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Teal-to-Purple Gradient CTA Button
                        Surface(
                            onClick = {
                                val normalizedDigits = Formatters.toEnglishDigits(searchQuery.trim())
                                if (normalizedDigits.matches("^[0-9+\\s-]{4,}$".toRegex())) {
                                    newPhone = normalizedDigits.replace("[^0-9+]".toRegex(), "")
                                } else if (searchQuery.isNotBlank()) {
                                    newName = searchQuery.trim()
                                }
                                formError = null
                                isCreatingNew = true
                            },
                            shape = RoundedCornerShape(13.dp),
                            color = Color.Transparent,
                            shadowElevation = if (isDark) 2.dp else 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(ctaGradient)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    tint = palette.onBrandGradient,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isBangla) {
                                        "নতুন গ্রাহক — তৈরি ও চালিয়ে যান"
                                    } else {
                                        "New Customer — Create & Continue"
                                    },
                                    color = palette.onBrandGradient,
                                    fontSize = 13.sp,
                                    letterSpacing = (-0.15).sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = palette.onBrandGradient,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Customers (N) Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Groups,
                                contentDescription = null,
                                tint = primaryPurple,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isBangla) {
                                    "গ্রাহক তালিকা (${filteredCustomers.size})"
                                } else {
                                    "Customers (${filteredCustomers.size})"
                                },
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                        }

                        // Customer List or Empty State
                        if (filteredCustomers.isEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(15.dp),
                                color = defaultCardBg,
                                border = BorderStroke(1.dp, defaultCardBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = if (isBangla) {
                                            "কোনো গ্রাহক খুঁজে পাওয়া যায়নি"
                                        } else {
                                            "No matching customer found"
                                        },
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textMuted
                                    )
                                    if (searchQuery.isNotBlank()) {
                                        Button(
                                            onClick = {
                                                val normalizedDigits = Formatters.toEnglishDigits(searchQuery.trim())
                                                if (normalizedDigits.matches("^[0-9+\\s-]{4,}$".toRegex())) {
                                                    newPhone = normalizedDigits.replace("[^0-9+]".toRegex(), "")
                                                } else {
                                                    newName = searchQuery.trim()
                                                }
                                                formError = null
                                                isCreatingNew = true
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = primaryPurple,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = if (isBangla) {
                                                    "'${searchQuery.trim()}' দিয়ে নতুন গ্রাহক তৈরি করুন"
                                                } else {
                                                    "Create '${searchQuery.trim()}' as New Customer"
                                                },
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 264.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filteredCustomers, key = { it.id }) { customer ->
                                    val isSelected = (selectedCustomerId.isNotBlank() && customer.id == selectedCustomerId) ||
                                        (selectedCustomerId.isBlank() && pendingNewCustomer == null &&
                                            filteredCustomers.size == 1 && customers.firstOrNull()?.id == customer.id)
                                    val photoFileValid = remember(customer.profileImagePath) {
                                        customer.profileImagePath?.takeIf { it.isNotBlank() && File(it).exists() }
                                    }

                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            onSelectCustomer(customer)
                                            onDismiss()
                                        },
                                        shape = RoundedCornerShape(15.dp),
                                        color = if (isSelected) selectedCardBg else defaultCardBg,
                                        border = BorderStroke(
                                            width = if (isSelected) 1.2.dp else 1.dp,
                                            color = if (isSelected) selectedCardBorder else defaultCardBorder
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(CircleShape)
                                                    .background(avatarBg),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (photoFileValid != null) {
                                                    AsyncImage(
                                                        model = rememberImageModel(photoFileValid),
                                                        contentDescription = customer.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .clip(CircleShape)
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Outlined.PersonOutline,
                                                        contentDescription = null,
                                                        tint = primaryPurple,
                                                        modifier = Modifier.size(23.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(11.dp))

                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 8.dp)
                                            ) {
                                                Text(
                                                    text = customer.name,
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "${customer.phone} • ${customer.customerCode}",
                                                    fontSize = 12.sp,
                                                    color = textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            if (isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(26.dp)
                                                        .clip(CircleShape)
                                                        .background(selectedCheckBg)
                                                        .border(
                                                            1.5.dp,
                                                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                                            CircleShape
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Check,
                                                        contentDescription = "Selected",
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .clip(CircleShape)
                                                        .border(1.5.dp, unselectedCircleBorder, CircleShape)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Keyboard-Friendly Scrollable New Customer Form
                    val textFieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primaryPurple,
                        unfocusedBorderColor = defaultCardBorder,
                        focusedLabelColor = primaryPurple,
                        unfocusedLabelColor = textSecondary,
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary,
                        focusedContainerColor = searchBg,
                        unfocusedContainerColor = searchBg
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 480.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBangla) "গ্রাহকের তথ্য পূরণ করুন" else "Fill Customer Information",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary
                            )
                            Surface(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                                    contactPickerLauncher.launch(intent)
                                },
                                shape = RoundedCornerShape(9.dp),
                                color = MaterialTheme.colorScheme.secondary
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContactPhone,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSecondary
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isBangla) "কন্টাক্ট থেকে আনুন" else "Pick from Contacts",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondary
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = newName,
                            onValueChange = {
                                newName = it
                                formError = null
                            },
                            label = { Text(if (isBangla) "গ্রাহকের নাম *" else "Customer Name *") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(11.dp),
                            colors = textFieldColors
                        )

                        OutlinedTextField(
                            value = newPhone,
                            onValueChange = {
                                newPhone = it
                                formError = null
                            },
                            label = { Text(if (isBangla) "মোবাইল নম্বর *" else "Mobile Number *") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(11.dp),
                            colors = textFieldColors
                        )

                        OutlinedTextField(
                            value = newAddress,
                            onValueChange = {
                                newAddress = it
                                formError = null
                            },
                            label = { Text(if (isBangla) "ঠিকানা (ঐচ্ছিক)" else "Address (Optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(11.dp),
                            colors = textFieldColors
                        )

                        OutlinedTextField(
                            value = newEmail,
                            onValueChange = { newEmail = it },
                            label = { Text(if (isBangla) "ইমেইল (ঐচ্ছিক)" else "Email (Optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = RoundedCornerShape(11.dp),
                            colors = textFieldColors
                        )

                        OutlinedTextField(
                            value = newOpeningBalanceStr,
                            onValueChange = { newOpeningBalanceStr = it },
                            label = { Text(if (isBangla) "পূর্বের বকেয়া (৳, ঐচ্ছিক)" else "Opening Due (৳, Optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(11.dp),
                            colors = textFieldColors
                        )

                        if (formError != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(9.dp),
                                color = semantic.overdue.background,
                                border = BorderStroke(1.dp, semantic.overdue.border)
                            ) {
                                Text(
                                    text = formError!!,
                                    color = semantic.overdue.foreground,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    isCreatingNew = false
                                    formError = null
                                },
                                enabled = !isSavingNewCustomer,
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(1.dp, defaultCardBorder),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Text(
                                    text = if (isBangla) "ফিরে যান" else "Back",
                                    color = textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Surface(
                                onClick = {
                                    if (isSavingNewCustomer) return@Surface
                                    val trimmedName = newName.trim()
                                    val trimmedPhone = Formatters.toEnglishDigits(newPhone.trim())
                                        .replace("[^0-9+]".toRegex(), "")
                                    val trimmedAddress = newAddress.trim()

                                    if (trimmedName.isBlank()) {
                                        formError = if (isBangla) "গ্রাহকের নাম আবশ্যক" else "Customer name is required"
                                        return@Surface
                                    }
                                    if (trimmedPhone.isBlank()) {
                                        formError = if (isBangla) "মোবাইল নম্বর আবশ্যক" else "Mobile number is required"
                                        return@Surface
                                    }

                                    val duplicate = customers.find {
                                        Formatters.toEnglishDigits(it.phone)
                                            .replace("[^0-9+]".toRegex(), "") == trimmedPhone
                                    }
                                    if (duplicate != null) {
                                        formError = if (isBangla) {
                                            "এই মোবাইল নম্বরে ইতিমধ্যে একজন গ্রাহক নিবন্ধিত আছে: ${duplicate.name}"
                                        } else {
                                            "Customer already exists with this phone: ${duplicate.name}"
                                        }
                                        return@Surface
                                    }

                                    val normalizedOpeningStr = Formatters.normalizeAsciiNumberInput(newOpeningBalanceStr)
                                    val openBal = runCatching {
                                        if (normalizedOpeningStr.isBlank()) 0L
                                        else Money.parseFromString(normalizedOpeningStr).minorUnits
                                    }.getOrDefault(0L)

                                    val draft = NewCustomerDraft(
                                        name = trimmedName,
                                        phone = trimmedPhone,
                                        address = trimmedAddress,
                                        email = newEmail.trim().takeIf { it.isNotBlank() },
                                        openingBalanceMinor = openBal.coerceAtLeast(0L)
                                    )

                                    if (onCreateCustomerImmediate != null) {
                                        isSavingNewCustomer = true
                                        onCreateCustomerImmediate(
                                            draft,
                                            { createdCustomer ->
                                                isSavingNewCustomer = false
                                                onSelectCustomer(createdCustomer)
                                                onDismiss()
                                            },
                                            { errMsg ->
                                                isSavingNewCustomer = false
                                                formError = errMsg
                                            }
                                        )
                                    } else {
                                        onCreateNewCustomer(draft)
                                        onDismiss()
                                    }
                                },
                                shape = RoundedCornerShape(11.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(ctaGradient),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSavingNewCustomer) {
                                        CircularProgressIndicator(
                                            color = palette.onBrandGradient,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(
                                            text = if (isBangla) "তৈরি ও চালিয়ে যান" else "Create & Continue",
                                            color = palette.onBrandGradient,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQrScanner) {
        BarcodeQrScannerDialog(
            language = if (isBangla) AppLanguage.BANGLA else AppLanguage.ENGLISH,
            onDismiss = { showQrScanner = false },
            onCodeScanned = { scannedCode ->
                showQrScanner = false
                val matched = CustomerLookupMatcher.findScannedCustomer(customers, scannedCode)
                if (matched != null) {
                    onSelectCustomer(matched)
                    onDismiss()
                } else {
                    searchQuery = scannedCode.trim()
                }
            }
        )
    }
}
