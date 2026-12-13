package com.mothblank.notasegura.ui.screens.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mothblank.notasegura.data.storage.PurchaseDocumentStore
import com.mothblank.notasegura.domain.model.Payment
import com.mothblank.notasegura.domain.model.PurchaseWithAttachments
import com.mothblank.notasegura.domain.repository.PaymentRepository
import com.mothblank.notasegura.util.CategoryNormalizer
import com.mothblank.notasegura.util.PurchaseSearchQuery
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class WarrantyAttentionItem(
    val purchaseId: String,
    val productName: String,
    val warrantyEndDate: LocalDate
)

data class PaymentAttentionItem(
    val paymentId: String,
    val title: String,
    val amountCents: Long,
    val dueDate: LocalDate,
    val isOverdue: Boolean
)

data class AttentionDashboardState(
    val warrantiesExpiringSoon: List<WarrantyAttentionItem> = emptyList(),
    val paymentsRequiringAttention: List<PaymentAttentionItem> = emptyList()
) {
    val overduePayments: Int
        get() = paymentsRequiringAttention.count { it.isOverdue }

    val paymentsDueThisWeek: Int
        get() = paymentsRequiringAttention.size - overduePayments

    val isEmpty: Boolean
        get() = warrantiesExpiringSoon.isEmpty() && paymentsRequiringAttention.isEmpty()
}

internal fun buildAttentionDashboard(
    purchases: List<PurchaseWithAttachments>,
    payments: List<Payment>,
    today: LocalDate
): AttentionDashboardState {
    val warrantyLimit = today.plusDays(30)
    val paymentLimit = today.plusDays(7)

    val warranties = purchases
        .mapNotNull { item ->
            val endDate = item.purchase.warrantyEndDate ?: return@mapNotNull null
            if (endDate.isBefore(today) || endDate.isAfter(warrantyLimit)) {
                return@mapNotNull null
            }

            WarrantyAttentionItem(
                purchaseId = item.purchase.id,
                productName = item.purchase.productName,
                warrantyEndDate = endDate
            )
        }
        .sortedWith(
            compareBy<WarrantyAttentionItem> { it.warrantyEndDate }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.productName }
        )

    val pendingPayments = payments
        .asSequence()
        .filter { payment ->
            !payment.isPaid && !payment.dueDate.isAfter(paymentLimit)
        }
        .sortedWith(
            compareBy<Payment> { it.dueDate }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        )
        .map { payment ->
            PaymentAttentionItem(
                paymentId = payment.id,
                title = payment.title,
                amountCents = payment.amountCents,
                dueDate = payment.dueDate,
                isOverdue = payment.dueDate.isBefore(today)
            )
        }
        .toList()

    return AttentionDashboardState(
        warrantiesExpiringSoon = warranties,
        paymentsRequiringAttention = pendingPayments
    )
}

enum class WarrantyFilter { ALL, ACTIVE, EXPIRING_SOON, EXPIRED, NONE }
enum class AttachmentFilter { ALL, WITH_DOCUMENTS, WITHOUT_DOCUMENTS }
enum class PurchasePeriod { ALL, LAST_30_DAYS, THIS_YEAR }

private data class TimelineFilters(
    val query: String,
    val category: String?,
    val warranty: WarrantyFilter,
    val attachments: AttachmentFilter,
    val period: PurchasePeriod
)

data class TimelinePage(val items: List<PurchaseWithAttachments> = emptyList(), val hasMore: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
class TimelineViewModel(
    private val documentStore: PurchaseDocumentStore,
    private val paymentRepository: PaymentRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory = _selectedCategory.asStateFlow()

    private val _warrantyFilter = MutableStateFlow(WarrantyFilter.ALL)
    val warrantyFilter = _warrantyFilter.asStateFlow()
    private val _attachmentFilter = MutableStateFlow(AttachmentFilter.ALL)
    val attachmentFilter = _attachmentFilter.asStateFlow()
    private val _purchasePeriod = MutableStateFlow(PurchasePeriod.ALL)
    val purchasePeriod = _purchasePeriod.asStateFlow()

    private val pageSize = 40
    private val visibleLimit = MutableStateFlow(pageSize)

    private val allPurchases = documentStore.observePurchaseSummaries()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    // Database flows need not emit at midnight. Keeping the current date as a
    // reactive input makes warranty/date filters and deadline labels roll over
    // correctly while the app remains open.
    private val currentDate = flow {
        while (true) {
            emit(LocalDate.now())
            delay(60_000L)
        }
    }.distinctUntilChanged()

    private val filters = combine(
        _searchQuery,
        _selectedCategory,
        _warrantyFilter,
        _attachmentFilter,
        _purchasePeriod
    ) { query, category, warranty, attachments, period ->
        TimelineFilters(
            query = query.trim(),
            category = category,
            warranty = warranty,
            attachments = attachments,
            period = period
        )
    }

    val page: StateFlow<TimelinePage> =
        combine(allPurchases, filters, currentDate, visibleLimit) { purchases, filters, today, limit ->
            val matchingCategories = filters.category?.let { selected ->
                purchases.map { it.category }.distinct().filter {
                    CategoryNormalizer.key(it) == CategoryNormalizer.key(selected)
                }
            }.orEmpty()
            val startDate = when (filters.period) {
                PurchasePeriod.ALL -> null
                PurchasePeriod.LAST_30_DAYS -> today.minusDays(29)
                PurchasePeriod.THIS_YEAR -> today.withDayOfYear(1)
            }
            val endDate = when (filters.period) {
                PurchasePeriod.ALL -> null
                PurchasePeriod.LAST_30_DAYS -> today
                PurchasePeriod.THIS_YEAR -> today.withMonth(12).withDayOfMonth(31)
            }
            documentStore.observePurchasePage(
                matchQuery = PurchaseSearchQuery.toMatchQuery(filters.query),
                allCategories = filters.category == null,
                categories = matchingCategories,
                warranty = filters.warranty.name,
                today = today,
                warrantyLimit = today.plusDays(30),
                documents = filters.attachments.name,
                startDate = startDate,
                endDate = endDate,
                limit = limit + 1,
                offset = 0
            ).map { items -> TimelinePage(items.take(limit), items.size > limit) }
        }.flatMapLatest { it }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), TimelinePage())

    val uiState: StateFlow<List<PurchaseWithAttachments>> = page.map { it.items }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun loadMore() {
        if (page.value.hasMore) visibleLimit.value += pageSize
    }

    private fun resetPage() { visibleLimit.value = pageSize }

    val categories: StateFlow<List<String>> =
        allPurchases
            .map { items ->
                CategoryNormalizer.distinctDisplay(items.map { it.category })
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000L),
                emptyList()
            )

    val attentionDashboard: StateFlow<AttentionDashboardState> =
        combine(allPurchases, paymentRepository.getAllPayments(), currentDate) {
                purchases, payments, today ->
            buildAttentionDashboard(
                purchases = purchases.map { PurchaseWithAttachments(it, emptyList()) },
                payments = payments,
                today = today
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AttentionDashboardState()
        )

    fun onSearchQueryChange(query: String) {
        resetPage()
        _searchQuery.value = query
    }

    fun onWarrantyFilterSelected(filter: WarrantyFilter) { resetPage(); _warrantyFilter.value = filter }
    fun onAttachmentFilterSelected(filter: AttachmentFilter) { resetPage(); _attachmentFilter.value = filter }
    fun onPurchasePeriodSelected(period: PurchasePeriod) { resetPage(); _purchasePeriod.value = period }

    fun clearFilters() {
        resetPage()
        _searchQuery.value = ""
        _selectedCategory.value = null
        _warrantyFilter.value = WarrantyFilter.ALL
        _attachmentFilter.value = AttachmentFilter.ALL
        _purchasePeriod.value = PurchasePeriod.ALL
    }

    fun onCategorySelected(category: String?) {
        resetPage()
        _selectedCategory.value = category
    }
}
