package com.mothblank.notasegura.ui.screens.timeline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.mothblank.notasegura.NotaSeguraApplication
import com.mothblank.notasegura.R
import com.mothblank.notasegura.ViewModelFactory
import com.mothblank.notasegura.ui.AccessibilityTags
import com.mothblank.notasegura.domain.model.Attachment
import com.mothblank.notasegura.domain.model.PurchaseWithAttachments
import com.mothblank.notasegura.navigation.AppScreen
import com.mothblank.notasegura.ui.components.DocumentViewerDialog
import com.mothblank.notasegura.util.CurrencyUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    navController: NavController,
    viewModel: TimelineViewModel = viewModel(
        factory = (LocalContext.current.applicationContext as NotaSeguraApplication).let { app ->
            ViewModelFactory(
                purchaseDocumentStore = app.purchaseDocumentStore,
                paymentRepository = app.paymentRepository
            )
        }
    )
) {
    val page by viewModel.page.collectAsState()
    val purchases = page.items
    val searchQuery by viewModel.searchQuery.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val warrantyFilter by viewModel.warrantyFilter.collectAsState()
    val attachmentFilter by viewModel.attachmentFilter.collectAsState()
    val purchasePeriod by viewModel.purchasePeriod.collectAsState()
    val attentionDashboard by viewModel.attentionDashboard.collectAsState()
    val focusManager = LocalFocusManager.current
    var previewAttachment by remember { mutableStateOf<Attachment?>(null) }

    val hasFilters = searchQuery.isNotBlank() || selectedCategory != null ||
        warrantyFilter != WarrantyFilter.ALL || attachmentFilter != AttachmentFilter.ALL ||
        purchasePeriod != PurchasePeriod.ALL

    // The deadlines overview and the purchase list share the same scroll container.
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag(AccessibilityTags.PURCHASE_LIST),
        contentPadding = PaddingValues(bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "dashboard_and_filters") {
            Surface(
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AttentionOverview(
                        dashboard = attentionDashboard,
                        onOpenPayment = { paymentId ->
                            navController.navigate(
                                AppScreen.PaymentDetails.createRoute(paymentId)
                            )
                        },
                        onOpenWarranty = { purchaseId ->
                            navController.navigate(
                                AppScreen.PurchaseDetails.createRoute(purchaseId)
                            )
                        }
                    )
    
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(AccessibilityTags.PURCHASE_SEARCH),
                        label = { Text(stringResource(R.string.purchase_search_label)) },
                        placeholder = { Text(stringResource(R.string.purchase_search_hint)) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { focusManager.clearFocus() }
                        ),
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null)
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = stringResource(R.string.search_clear)
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
    
                    Text(
                        stringResource(R.string.purchase_filter_warranty),
                        style = MaterialTheme.typography.labelLarge
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(WarrantyFilter.entries.toList()) { filter ->
                            FilterChip(
                                selected = warrantyFilter == filter,
                                onClick = { viewModel.onWarrantyFilterSelected(filter) },
                                label = { Text(when (filter) {
                                    WarrantyFilter.ALL -> stringResource(R.string.purchase_filter_all)
                                    WarrantyFilter.ACTIVE -> stringResource(R.string.purchase_filter_warranty_active)
                                    WarrantyFilter.EXPIRING_SOON -> stringResource(R.string.purchase_filter_warranty_expiring)
                                    WarrantyFilter.EXPIRED -> stringResource(R.string.purchase_filter_warranty_expired)
                                    WarrantyFilter.NONE -> stringResource(R.string.purchase_filter_warranty_none)
                                }) }
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.purchase_filter_documents),
                        style = MaterialTheme.typography.labelLarge
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AttachmentFilter.entries.toList()) { filter ->
                            FilterChip(
                                selected = attachmentFilter == filter,
                                onClick = { viewModel.onAttachmentFilterSelected(filter) },
                                label = { Text(when (filter) {
                                    AttachmentFilter.ALL -> stringResource(R.string.purchase_filter_documents_all)
                                    AttachmentFilter.WITH_DOCUMENTS -> stringResource(R.string.purchase_filter_documents_present)
                                    AttachmentFilter.WITHOUT_DOCUMENTS -> stringResource(R.string.purchase_filter_documents_missing)
                                }) }
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.purchase_filter_date),
                        style = MaterialTheme.typography.labelLarge
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PurchasePeriod.entries.toList()) { period ->
                            FilterChip(
                                selected = purchasePeriod == period,
                                onClick = { viewModel.onPurchasePeriodSelected(period) },
                                label = { Text(when (period) {
                                    PurchasePeriod.ALL -> stringResource(R.string.purchase_filter_date_all)
                                    PurchasePeriod.LAST_30_DAYS -> stringResource(R.string.purchase_filter_date_last_30_days)
                                    PurchasePeriod.THIS_YEAR -> stringResource(R.string.purchase_filter_date_this_year)
                                }) }
                            )
                        }
                    }
                    if (hasFilters) {
                        TextButton(onClick = viewModel::clearFilters) {
                            Text(stringResource(R.string.purchase_clear_filters))
                        }
                    }

                    if (categories.isNotEmpty()) {
                        Text(
                            stringResource(R.string.purchase_filter_category),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { viewModel.onCategorySelected(null) },
                                    label = { Text(stringResource(R.string.purchase_filter_all)) }
                                )
                            }
                            items(categories) { category ->
                                FilterChip(
                                    selected = selectedCategory == category,
                                    onClick = { viewModel.onCategorySelected(category) },
                                    label = { Text(category) }
                                )
                            }
                        }
                    }
                }
            }
        }
        if (purchases.isEmpty()) {
            item(key = "empty_purchases") {
                EmptyPurchaseState(
                    filtered = hasFilters,
                    onPrimaryAction = {
                        if (hasFilters) {
                            viewModel.clearFilters()
                        } else {
                            navController.navigate(AppScreen.AddEditItem.createRoute())
                        }
                    }
                )
            }
        } else {
            items(purchases, key = { it.purchase.id }) { purchaseItem ->
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    PurchaseCard(
                        item = purchaseItem,
                        onOpen = {
                            navController.navigate(
                                AppScreen.PurchaseDetails.createRoute(purchaseItem.purchase.id)
                            )
                        },
                        onOpenReceipt = {
                            previewAttachment = purchaseItem.attachments.firstOrNull()
                        }
                    )
                }
            }
        }
        if (page.hasMore) {
            item(key = "load_more_purchases") {
                TextButton(
                    onClick = viewModel::loadMore,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.purchase_load_more))
                }
            }
        }
    }

    previewAttachment?.let { attachment ->
        DocumentViewerDialog(
            path = attachment.filePath,
            mimeType = attachment.mimeType,
            displayName = attachment.displayName ?: stringResource(R.string.purchase_document_default_name),
            onDismiss = { previewAttachment = null }
        )
    }
}

@Composable
private fun AttentionOverview(
    dashboard: AttentionDashboardState,
    onOpenPayment: (String) -> Unit,
    onOpenWarranty: (String) -> Unit
) {
    val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    val today = LocalDate.now()
    val visiblePayments = dashboard.paymentsRequiringAttention.take(2)
    val visibleWarranties = dashboard.warrantiesExpiringSoon.take(2)
    val overduePayments = dashboard.paymentsRequiringAttention.count { it.isOverdue }
    val deadlinesDueToday =
        dashboard.paymentsRequiringAttention.count { it.dueDate == today } +
            dashboard.warrantiesExpiringSoon.count { it.warrantyEndDate == today }
    // Keep manual collapse available, but show the deadlines on the initial visit.
    var expanded by rememberSaveable { mutableStateOf(true) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(AccessibilityTags.DASHBOARD),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.dashboard_title),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        if (dashboard.isEmpty) stringResource(R.string.dashboard_clear_title)
                        else stringResource(
                            R.string.dashboard_compact_summary,
                            dashboard.paymentsRequiringAttention.size,
                            dashboard.warrantiesExpiringSoon.size
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    // Important deadlines must remain obvious when the details are collapsed.
                    if (overduePayments > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.WarningAmber,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                pluralStringResource(
                                    R.plurals.dashboard_overdue_alert,
                                    overduePayments,
                                    overduePayments
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (deadlinesDueToday > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.Event,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                pluralStringResource(
                                    R.plurals.dashboard_due_today_alert,
                                    deadlinesDueToday,
                                    deadlinesDueToday
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                TextButton(
                    modifier = Modifier.testTag(AccessibilityTags.DASHBOARD_TOGGLE),
                    onClick = { expanded = !expanded }
                ) {
                    Text(
                        stringResource(
                            if (expanded) R.string.dashboard_collapse
                            else R.string.dashboard_expand
                        )
                    )
                }
            }
            if (expanded) {
                Text(
                    stringResource(R.string.dashboard_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                if (dashboard.isEmpty) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.Event,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                stringResource(R.string.dashboard_clear_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                stringResource(R.string.dashboard_clear_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                if (dashboard.paymentsRequiringAttention.isNotEmpty()) {
                    Text(
                        stringResource(R.string.dashboard_payments_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )

                    visiblePayments.forEach { payment ->
                        val deadline = when {
                            payment.isOverdue -> stringResource(
                                R.string.dashboard_payment_overdue,
                                payment.dueDate.format(formatter)
                            )
                            payment.dueDate == today -> stringResource(
                                R.string.dashboard_payment_due_today
                            )
                            else -> stringResource(
                                R.string.dashboard_payment_due_date,
                                payment.dueDate.format(formatter)
                            )
                        }

                        AttentionEntryCard(
                            title = payment.title,
                            detail = stringResource(
                                R.string.dashboard_payment_detail,
                                deadline,
                                CurrencyUtils.formatCents(payment.amountCents)
                            ),
                            urgent = payment.isOverdue,
                            onClick = { onOpenPayment(payment.paymentId) }
                        )
                    }

                    val hiddenPayments =
                        dashboard.paymentsRequiringAttention.size - visiblePayments.size
                    if (hiddenPayments > 0) {
                        Text(
                            pluralStringResource(
                                R.plurals.dashboard_more_payments,
                                hiddenPayments,
                                hiddenPayments
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                if (dashboard.warrantiesExpiringSoon.isNotEmpty()) {
                    Text(
                        stringResource(R.string.dashboard_warranties_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )

                    visibleWarranties.forEach { warranty ->
                        AttentionEntryCard(
                            title = warranty.productName,
                            detail = stringResource(
                                R.string.dashboard_warranty_due_date,
                                warranty.warrantyEndDate.format(formatter)
                            ),
                            urgent = false,
                            onClick = { onOpenWarranty(warranty.purchaseId) }
                        )
                    }

                    val hiddenWarranties =
                        dashboard.warrantiesExpiringSoon.size - visibleWarranties.size
                    if (hiddenWarranties > 0) {
                        Text(
                            pluralStringResource(
                                R.plurals.dashboard_more_warranties,
                                hiddenWarranties,
                                hiddenWarranties
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun AttentionEntryCard(
    title: String,
    detail: String,
    urgent: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (urgent) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentColor = if (urgent) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                if (urgent) Icons.Default.WarningAmber else Icons.Default.Event,
                contentDescription = null,
                tint = contentColor
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                Text(
                    detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor
                )
            }
        }
    }
}

@Composable
private fun EmptyPurchaseState(
    filtered: Boolean,
    onPrimaryAction: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Inventory2,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = if (filtered) {
                    stringResource(R.string.purchase_empty_filtered_title)
                } else {
                    stringResource(R.string.purchase_empty_title)
                },
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (filtered) {
                    stringResource(R.string.purchase_empty_filtered_body)
                } else {
                    stringResource(R.string.purchase_empty_body)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onPrimaryAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag(AccessibilityTags.PURCHASE_EMPTY_ACTION)
            ) {
                Text(
                    if (filtered) {
                        stringResource(R.string.purchase_clear_filters)
                    } else {
                        stringResource(R.string.purchase_add_first)
                    }
                )
            }
        }
    }
}

@Composable
private fun PurchaseCard(
    item: PurchaseWithAttachments,
    onOpen: () -> Unit,
    onOpenReceipt: () -> Unit
) {
    val purchase = item.purchase
    val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth()
            .testTag(AccessibilityTags.PURCHASE_CARD_PREFIX + purchase.id),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                purchase.productName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            purchase.merchant?.takeIf { it.isNotBlank() }?.let {
                Text(
                    stringResource(R.string.purchase_bought_at, it),
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            purchase.purchaseValueCents?.let {
                Text(
                    CurrencyUtils.formatCents(it),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                stringResource(
                    R.string.purchase_date,
                    purchase.purchaseDate.format(formatter)
                ),
                style = MaterialTheme.typography.bodyMedium
            )

            if (purchase.category.isNotBlank()) {
                Text(
                    stringResource(R.string.purchase_category, purchase.category),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.attachments.isNotEmpty()) {
                Text(
                    pluralStringResource(
                        R.plurals.purchase_documents_stored,
                        item.attachments.size,
                        item.attachments.size
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            WarrantyStatus(purchase.warrantyEndDate, formatter)

            if (item.attachments.isNotEmpty()) {
                Button(
                    onClick = onOpenReceipt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null)
                    Text(
                        stringResource(R.string.purchase_open_receipt),
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = onOpen,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
            ) {
                Text(stringResource(R.string.common_view_details))
            }
        }
    }
}

@Composable
private fun WarrantyStatus(
    warrantyEndDate: LocalDate?,
    formatter: DateTimeFormatter
) {
    val today = LocalDate.now()

    val containerColor: androidx.compose.ui.graphics.Color
    val contentColor: androidx.compose.ui.graphics.Color
    val title: String
    val detail: String

    if (warrantyEndDate == null) {
        containerColor = MaterialTheme.colorScheme.surfaceVariant
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        title = stringResource(R.string.warranty_not_informed)
        detail = stringResource(R.string.warranty_not_informed_detail)
    } else {
        val days = ChronoUnit.DAYS.between(today, warrantyEndDate)
        when {
            days < 0 -> {
                containerColor = MaterialTheme.colorScheme.errorContainer
                contentColor = MaterialTheme.colorScheme.onErrorContainer
                title = stringResource(R.string.warranty_ended)
                detail = stringResource(
                    R.string.warranty_ended_on,
                    warrantyEndDate.format(formatter)
                )
            }

            days <= 30 -> {
                containerColor = MaterialTheme.colorScheme.tertiaryContainer
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                title = stringResource(R.string.warranty_ending_soon)
                detail = stringResource(
                    R.string.warranty_ends_on,
                    warrantyEndDate.format(formatter)
                )
            }

            else -> {
                containerColor = MaterialTheme.colorScheme.primaryContainer
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                title = stringResource(R.string.warranty_active)
                detail = stringResource(
                    R.string.warranty_until,
                    warrantyEndDate.format(formatter)
                )
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = contentColor
            )
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor
            )
        }
    }
}
