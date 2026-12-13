package com.mothblank.notasegura.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PurchaseSearchQueryTest {
    @Test fun literalTerms() {
        assertNull(PurchaseSearchQuery.toMatchQuery("   "))
        assertEquals("\"café*\" \"123*\"", PurchaseSearchQuery.toMatchQuery("café-123"))
        assertEquals("\"OR*\" \"test*\"", PurchaseSearchQuery.toMatchQuery("OR \"test\""))
        assertEquals("\"\"", PurchaseSearchQuery.toMatchQuery("***"))
    }
}
