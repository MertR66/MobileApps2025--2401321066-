package com.example.midas

import com.example.midas.data.FinanceLogic
import com.example.midas.data.TransactionFilter
import com.example.midas.data.model.Category
import com.example.midas.data.model.Goal
import com.example.midas.data.model.Transaction
import com.example.midas.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceLogicTest {

    private val sampleTransactions = listOf(
        Transaction(id = 1, amount = 1000.0, type = TransactionType.INCOME, categoryId = 6, description = "Salary", dateTimestamp = 1000L),
        Transaction(id = 2, amount = 45.50, type = TransactionType.EXPENSE, categoryId = 1, description = "Lunch", dateTimestamp = 2000L),
        Transaction(id = 3, amount = 120.0, type = TransactionType.EXPENSE, categoryId = 2, description = "Bus pass", dateTimestamp = 3000L),
        Transaction(id = 4, amount = 34.50, type = TransactionType.EXPENSE, categoryId = 1, description = "Coffee", dateTimestamp = 4000L),
        Transaction(id = 5, amount = 200.0, type = TransactionType.INCOME, categoryId = 7, description = "Gift", dateTimestamp = 5000L)
    )

    @Test
    fun calculateBalance_returnsIncomeMinusExpenses() {
        val balance = FinanceLogic.calculateBalance(sampleTransactions)
        assertEquals(1000.0, balance, 0.001)
    }

    @Test
    fun calculateBalance_emptyList_returnsZero() {
        assertEquals(0.0, FinanceLogic.calculateBalance(emptyList()), 0.001)
    }

    @Test
    fun calculateTotalByType_returnsCorrectSums() {
        assertEquals(1200.0, FinanceLogic.calculateTotalByType(sampleTransactions, TransactionType.INCOME), 0.001)
        assertEquals(200.0, FinanceLogic.calculateTotalByType(sampleTransactions, TransactionType.EXPENSE), 0.001)
    }

    @Test
    fun filterTransactions_filtersByAllIncomeAndExpense() {
        assertEquals(5, FinanceLogic.filterTransactions(sampleTransactions, TransactionFilter.ALL).size)

        val incomes = FinanceLogic.filterTransactions(sampleTransactions, TransactionFilter.INCOME)
        assertEquals(2, incomes.size)
        assertTrue(incomes.all { it.type == TransactionType.INCOME })

        val expenses = FinanceLogic.filterTransactions(sampleTransactions, TransactionFilter.EXPENSE)
        assertEquals(3, expenses.size)
        assertTrue(expenses.all { it.type == TransactionType.EXPENSE })
    }

    @Test
    fun groupTotalsByCategory_groupsAndSortsDescending() {
        val grouped = FinanceLogic.groupTotalsByCategory(sampleTransactions, TransactionType.EXPENSE)
        assertEquals(2, grouped.size)
        assertEquals(2 to 120.0, grouped[0])
        assertEquals(1 to 80.0, grouped[1])
    }

    @Test
    fun calculatePercent_handlesNormalZeroAndOverflowValues() {
        assertEquals(0, FinanceLogic.calculatePercent(50.0, 0.0))
        assertEquals(0, FinanceLogic.calculatePercent(50.0, -10.0))
        assertEquals(25, FinanceLogic.calculatePercent(25.0, 100.0))
        assertEquals(100, FinanceLogic.calculatePercent(150.0, 100.0))
    }

    @Test
    fun calculateGoalProgressPercent_returnsExpectedPercentage() {
        val goal = Goal(id = 1, title = "Laptop", targetAmount = 1000.0, currentAmount = 250.0)
        assertEquals(25, FinanceLogic.calculateGoalProgressPercent(goal))

        val noTargetGoal = Goal(id = 2, title = "Fund", targetAmount = 0.0, currentAmount = 300.0, isAccumulative = true)
        assertEquals(0, FinanceLogic.calculateGoalProgressPercent(noTargetGoal))
    }

    @Test
    fun applyGoalDeposit_updatesAmountAndMarksCompletedWhenTargetReached() {
        val goal = Goal(id = 1, title = "Trip", targetAmount = 500.0, currentAmount = 300.0)
        val updated = FinanceLogic.applyGoalDeposit(goal, 200.0)

        assertNotNull(updated)
        assertEquals(500.0, updated!!.currentAmount, 0.001)
        assertTrue(updated.isCompleted)
    }

    @Test
    fun applyGoalDeposit_rejectsNonPositiveAmount() {
        val goal = Goal(id = 1, title = "Trip", targetAmount = 500.0, currentAmount = 100.0)
        assertNull(FinanceLogic.applyGoalDeposit(goal, 0.0))
        assertNull(FinanceLogic.applyGoalDeposit(goal, -20.0))
    }

    @Test
    fun applyGoalDeposit_accumulativeGoalStaysUncompleted() {
        val fund = Goal(id = 1, title = "Emergency", targetAmount = 500.0, currentAmount = 400.0, isAccumulative = true)
        val updated = FinanceLogic.applyGoalDeposit(fund, 200.0)

        assertNotNull(updated)
        assertEquals(600.0, updated!!.currentAmount, 0.001)
        assertFalse(updated.isCompleted)
    }

    @Test
    fun applyGoalWithdrawal_clampsToCurrentAmountAndUpdatesCompletion() {
        val goal = Goal(id = 1, title = "Trip", targetAmount = 500.0, currentAmount = 500.0, isCompleted = true)
        val result = FinanceLogic.applyGoalWithdrawal(goal, 800.0)

        assertNotNull(result)
        val (updatedGoal, withdrawnAmount) = result!!
        assertEquals(500.0, withdrawnAmount, 0.001)
        assertEquals(0.0, updatedGoal.currentAmount, 0.001)
        assertFalse(updatedGoal.isCompleted)
    }

    @Test
    fun applyGoalWithdrawal_returnsNullWhenNothingToWithdraw() {
        val emptyGoal = Goal(id = 1, title = "Trip", targetAmount = 500.0, currentAmount = 0.0)
        assertNull(FinanceLogic.applyGoalWithdrawal(emptyGoal, 50.0))
        assertNull(FinanceLogic.applyGoalWithdrawal(emptyGoal, 0.0))
    }

    @Test
    fun isValidNewGoal_validatesTitleTargetAndAccumulativeFlag() {
        assertTrue(FinanceLogic.isValidNewGoal("Phone", 800.0, false))
        assertFalse(FinanceLogic.isValidNewGoal("   ", 800.0, false))
        assertFalse(FinanceLogic.isValidNewGoal("Phone", 0.0, false))
        assertTrue(FinanceLogic.isValidNewGoal("Reserve", 0.0, true))
    }

    @Test
    fun escapeCsvField_escapesDoubleQuotes() {
        assertEquals("\"Hello \"\"World\"\"\"", FinanceLogic.escapeCsvField("Hello \"World\""))
    }

    @Test
    fun buildTransactionsCsv_formatsHeaderAndRowsWithSignedAmounts() {
        val categories = listOf(
            Category(id = 1, name = "Food", isIncome = false, colorHex = "#FF5722"),
            Category(id = 6, name = "Salary", isIncome = true, colorHex = "#4CAF50")
        )
        val txs = listOf(
            Transaction(id = 1, amount = 100.0, type = TransactionType.INCOME, categoryId = 6, description = "Pay", dateTimestamp = 10L),
            Transaction(id = 2, amount = 12.5, type = TransactionType.EXPENSE, categoryId = 1, description = "Cafe \"A\"", dateTimestamp = 20L)
        )

        val csv = FinanceLogic.buildTransactionsCsv(txs, categories) { ts -> "T$ts" }
        val lines = csv.trimEnd('\n').split("\n")

        assertEquals(3, lines.size)
        assertEquals("ID,Type,Category,Amount,Description,Date", lines[0])
        assertEquals("1,INCOME,\"Salary\",100.00,\"Pay\",\"T10\"", lines[1])
        assertEquals("2,EXPENSE,\"Food\",-12.50,\"Cafe \"\"A\"\"\",\"T20\"", lines[2])
    }
}
