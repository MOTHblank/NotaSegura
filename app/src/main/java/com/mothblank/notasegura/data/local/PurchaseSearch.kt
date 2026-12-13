package com.mothblank.notasegura.data.local

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import com.mothblank.notasegura.domain.model.Attachment
import com.mothblank.notasegura.domain.model.Purchase

@Entity(tableName = "purchase_search")
@Fts4(contentEntity = Purchase::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)
data class PurchaseSearch(
    val productName: String,
    val merchant: String?,
    val category: String,
    val modelNumber: String?,
    val serialNumber: String?,
    val notes: String
)

@Entity(tableName = "attachment_search")
@Fts4(contentEntity = Attachment::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)
data class AttachmentSearch(val ocrText: String?)
