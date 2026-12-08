package com.example.midas

import com.example.midas.data.local.Converters
import com.example.midas.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class ConvertersTest {

    private val converters = Converters()

    @Test
    fun fromTransactionType_convertsEnumToString() {
        assertEquals("INCOME", converters.fromTransactionType(TransactionType.INCOME))
        assertEquals("EXPENSE", converters.fromTransactionType(TransactionType.EXPENSE))
    }

    @Test
    fun toTransactionType_convertsStringToEnum() {
        assertEquals(TransactionType.INCOME, converters.toTransactionType("INCOME"))
        assertEquals(TransactionType.EXPENSE, converters.toTransactionType("EXPENSE"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun toTransactionType_invalidValueThrows() {
        converters.toTransactionType("UNKNOWN")
    }
}
