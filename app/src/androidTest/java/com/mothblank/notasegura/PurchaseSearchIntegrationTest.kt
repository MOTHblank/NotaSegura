package com.mothblank.notasegura

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mothblank.notasegura.data.local.AppDatabase
import com.mothblank.notasegura.domain.model.Attachment
import com.mothblank.notasegura.domain.model.Purchase
import com.mothblank.notasegura.util.PurchaseSearchQuery
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class PurchaseSearchIntegrationTest {
    @Test fun indexesMetadataAndOcrAndTracksEditsAndDeletes() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java
        ).build()
        try {
            val dao = db.purchaseDao()
            val today = LocalDate.of(2026, 1, 1)
            suspend fun search(text: String, limit: Int = 40, offset: Int = 0) =
                dao.observePurchasePage(PurchaseSearchQuery.toMatchQuery(text), true, emptyList(),
                    "ALL", today, today.plusDays(30), "ALL", null, null, limit, offset)
                    .first().map { it.purchase.id }
            val purchase = Purchase("a", "Café", purchaseDate = today, createdAt = 1, updatedAt = 1)
            val attachment = Attachment("doc", "a", "application/pdf", "RECEIPT", "/test",
                ocrText = "Televisão", createdAt = 1)
            dao.savePurchase(purchase, listOf(attachment), emptyList(), emptyList())
            dao.insertPurchase(purchase.copy(id = "b", productName = "Café novo"))
            assertEquals(listOf("a"), search("tele"))
            assertEquals(listOf("a"), search("cafe", 1))
            assertEquals(listOf("b"), search("cafe", 1, 1))
            assertEquals(emptyList<String>(), search("***"))
            dao.savePurchase(purchase.copy(productName = "Mesa"), emptyList(),
                listOf(attachment.copy(ocrText = "Geladeira")), emptyList())
            assertEquals(emptyList<String>(), search("tele"))
            assertEquals(listOf("a"), search("gelad"))
            assertEquals(listOf("b"), search("cafe"))
            dao.deletePurchaseById("a")
            assertEquals(emptyList<String>(), search("gelad"))
        } finally {
            db.close()
        }
    }
}
