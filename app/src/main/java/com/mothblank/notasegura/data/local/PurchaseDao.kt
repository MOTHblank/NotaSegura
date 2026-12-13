package com.mothblank.notasegura.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.mothblank.notasegura.domain.model.Attachment
import com.mothblank.notasegura.domain.model.Purchase
import com.mothblank.notasegura.domain.model.PurchaseWithAttachments
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface PurchaseDao {

    @Query("SELECT * FROM purchases")
    fun observePurchaseSummaries(): Flow<List<Purchase>>

    @Transaction
    @Query("""
        SELECT * FROM purchases
        WHERE (:matchQuery IS NULL OR rowid IN (
            SELECT rowid FROM purchase_search WHERE purchase_search MATCH :matchQuery
        ) OR id IN (
            SELECT attachments.purchaseId FROM attachments
            JOIN attachment_search ON attachment_search.rowid = attachments.rowid
            WHERE attachment_search MATCH :matchQuery
        ))
        AND (:allCategories OR category IN (:categories))
        AND (:warranty = 'ALL'
            OR (:warranty = 'ACTIVE' AND warrantyEndDate >= :today)
            OR (:warranty = 'EXPIRING_SOON' AND warrantyEndDate BETWEEN :today AND :warrantyLimit)
            OR (:warranty = 'EXPIRED' AND warrantyEndDate < :today)
            OR (:warranty = 'NONE' AND warrantyEndDate IS NULL))
        AND (:documents = 'ALL'
            OR (:documents = 'WITH_DOCUMENTS' AND EXISTS (SELECT 1 FROM attachments WHERE purchaseId = purchases.id))
            OR (:documents = 'WITHOUT_DOCUMENTS' AND NOT EXISTS (SELECT 1 FROM attachments WHERE purchaseId = purchases.id)))
        AND (:startDate IS NULL OR purchaseDate >= :startDate)
        AND (:endDate IS NULL OR purchaseDate <= :endDate)
        ORDER BY CASE WHEN warrantyEndDate IS NULL THEN 1 ELSE 0 END,
            warrantyEndDate ASC, purchaseDate DESC, id ASC
        LIMIT :limit OFFSET :offset
    """)
    fun observePurchasePage(
        matchQuery: String?,
        allCategories: Boolean,
        categories: List<String>,
        warranty: String,
        today: LocalDate,
        warrantyLimit: LocalDate,
        documents: String,
        startDate: LocalDate?,
        endDate: LocalDate?,
        limit: Int,
        offset: Int
    ): Flow<List<PurchaseWithAttachments>>


    @Transaction
    @Query(
        """
        SELECT * FROM purchases
        ORDER BY
            CASE WHEN warrantyEndDate IS NULL THEN 1 ELSE 0 END,
            warrantyEndDate ASC,
            purchaseDate DESC
        """
    )
    fun getAllPurchases(): Flow<List<PurchaseWithAttachments>>

    @Transaction
    @Query("SELECT * FROM purchases WHERE id = :id")
    suspend fun getPurchaseById(id: String): PurchaseWithAttachments?

    // REPLACE deletes the old parent row, cascading into attachment rows.
    // Upsert updates an existing purchase in place instead.
    @Upsert
    suspend fun insertPurchase(purchase: Purchase)

    @Upsert
    suspend fun insertAttachments(attachments: List<Attachment>)

    @Query("DELETE FROM attachments WHERE id IN (:attachmentIds)")
    suspend fun deleteAttachmentsById(attachmentIds: List<String>)

    @Query("DELETE FROM purchases WHERE id = :purchaseId")
    suspend fun deletePurchaseById(purchaseId: String)

    @Transaction
    suspend fun savePurchase(
        purchase: Purchase,
        newAttachments: List<Attachment>,
        updatedAttachments: List<Attachment>,
        attachmentIdsToDelete: List<String>
    ) {
        insertPurchase(purchase)
        if (newAttachments.isNotEmpty()) {
            insertAttachments(newAttachments)
        }
        if (updatedAttachments.isNotEmpty()) {
            insertAttachments(updatedAttachments)
        }
        if (attachmentIdsToDelete.isNotEmpty()) {
            deleteAttachmentsById(attachmentIdsToDelete)
        }
    }

    @Query(
        """
        SELECT * FROM purchases
        WHERE warrantyEndDate IS NOT NULL
          AND warrantyEndDate BETWEEN :startDate AND :endDate
        ORDER BY warrantyEndDate ASC
        """
    )
    suspend fun getPurchasesExpiringBetween(
        startDate: LocalDate,
        endDate: LocalDate
    ): List<Purchase>

    @Query("SELECT * FROM purchases")
    suspend fun getPurchasesSnapshot(): List<Purchase>

    @Query("SELECT * FROM attachments")
    suspend fun getAttachmentsSnapshot(): List<Attachment>

    @Upsert
    suspend fun insertPurchases(purchases: List<Purchase>)

    @Query("DELETE FROM attachments")
    suspend fun clearAttachments()

    @Query("DELETE FROM purchases")
    suspend fun clearPurchases()
}
