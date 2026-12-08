package com.example.midas

import com.example.midas.data.MidasRepository
import com.example.midas.data.local.MidasDao
import com.example.midas.data.model.Category
import com.example.midas.data.model.Goal
import com.example.midas.data.model.Transaction
import com.example.midas.data.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class MidasRepositoryTest {

    private class FakeMidasDao : MidasDao {
        private val transactions = MutableStateFlow<List<Transaction>>(emptyList())
        private val categories = MutableStateFlow<List<Category>>(emptyList())
        private val goals = MutableStateFlow<List<Goal>>(emptyList())

        override suspend fun insertTransaction(transaction: Transaction) {
            val current = transactions.value.filterNot { it.id == transaction.id && transaction.id != 0 }
            val nextId = if (transaction.id == 0) (current.maxOfOrNull { it.id } ?: 0) + 1 else transaction.id
            transactions.value = (current + transaction.copy(id = nextId)).sortedByDescending { it.dateTimestamp }
        }

        override suspend fun updateTransaction(transaction: Transaction) {
            transactions.value = transactions.value.map {
                if (it.id == transaction.id) transaction else it
            }
        }

        override suspend fun deleteTransaction(transaction: Transaction) {
            transactions.value = transactions.value.filterNot { it.id == transaction.id }
        }

        override fun getAllTransactions(): Flow<List<Transaction>> = transactions

        override suspend fun insertCategory(category: Category) {
            val current = categories.value.filterNot { it.id == category.id && category.id != 0 }
            val nextId = if (category.id == 0) (current.maxOfOrNull { it.id } ?: 0) + 1 else category.id
            categories.value = current + category.copy(id = nextId)
        }

        override fun getCategoryByType(isIncome: Boolean): Flow<List<Category>> {
            return categories.map { list -> list.filter { it.isIncome == isIncome } }
        }

        override fun getAllCategories(): Flow<List<Category>> = categories

        override suspend fun insertGoal(goal: Goal) {
            val current = goals.value.filterNot { it.id == goal.id && goal.id != 0 }
            val nextId = if (goal.id == 0) (current.maxOfOrNull { it.id } ?: 0) + 1 else goal.id
            goals.value = current + goal.copy(id = nextId)
        }

        override suspend fun updateGoal(goal: Goal) {
            goals.value = goals.value.map {
                if (it.id == goal.id) goal else it
            }
        }

        override fun getAllGoals(): Flow<List<Goal>> = goals

        override suspend fun deleteGoal(goal: Goal) {
            goals.value = goals.value.filterNot { it.id == goal.id }
        }
    }

    private lateinit var repository: MidasRepository

    @Before
    fun setup() {
        repository = MidasRepository(FakeMidasDao())
    }

    @Test
    fun transactionCrud_insertUpdateDeleteWorks() = runBlocking {
        val tx = Transaction(
            amount = 50.0,
            type = TransactionType.EXPENSE,
            categoryId = 1,
            description = "Groceries",
            dateTimestamp = 1000L
        )

        repository.insertTransaction(tx)
        val afterInsert = repository.allTransactions.first()
        assertEquals(1, afterInsert.size)
        assertEquals("Groceries", afterInsert[0].description)

        val updated = afterInsert[0].copy(amount = 65.0, description = "Supermarket")
        repository.updateTransaction(updated)
        val afterUpdate = repository.allTransactions.first()
        assertEquals(65.0, afterUpdate[0].amount, 0.001)
        assertEquals("Supermarket", afterUpdate[0].description)

        repository.deleteTransaction(afterUpdate[0])
        assertEquals(0, repository.allTransactions.first().size)
    }

    @Test
    fun categoryOperations_insertAndFilterByType() = runBlocking {
        repository.insertCategory(Category(name = "Food", isIncome = false, colorHex = "#FF5722"))
        repository.insertCategory(Category(name = "Salary", isIncome = true, colorHex = "#4CAF50"))

        assertEquals(2, repository.allCategories.first().size)
        assertEquals(1, repository.getCategoriesByType(isIncome = true).first().size)
        assertEquals("Salary", repository.getCategoriesByType(isIncome = true).first()[0].name)
        assertEquals("Food", repository.getCategoriesByType(isIncome = false).first()[0].name)
    }

    @Test
    fun goalCrud_insertUpdateDeleteWorks() = runBlocking {
        val goal = Goal(title = "Laptop", targetAmount = 1500.0)
        repository.insertGoal(goal)

        val inserted = repository.allGoals.first()
        assertEquals(1, inserted.size)
        assertEquals("Laptop", inserted[0].title)

        repository.updateGoal(inserted[0].copy(currentAmount = 500.0))
        assertEquals(500.0, repository.allGoals.first()[0].currentAmount, 0.001)

        repository.deleteGoal(repository.allGoals.first()[0])
        assertEquals(0, repository.allGoals.first().size)
    }
}
