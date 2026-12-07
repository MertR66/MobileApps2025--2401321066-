package com.example.midas.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.example.midas.data.MidasRepository
import com.example.midas.data.local.MidasDatabase
import com.example.midas.data.model.Category
import com.example.midas.data.model.Goal
import com.example.midas.data.model.Transaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import com.example.midas.data.model.TransactionType

class MidasViewModel(application: Application): AndroidViewModel(application) {
    private val repository: MidasRepository;
    val allTransaction: LiveData<List<Transaction>>;
    val allGoals: LiveData<List<Goal>>

    val allCategories: LiveData<List<Category>>

    init {
        val midasDao = MidasDatabase.getDatabase(application).midasDao();
        repository = MidasRepository(midasDao);
        allTransaction = repository.allTransactions.asLiveData();
        allGoals = repository.allGoals.asLiveData();
        allCategories = repository.allCategories.asLiveData();
    }

    fun insertTransaction(transaction: Transaction) = viewModelScope.launch(Dispatchers.IO) {
        repository.insertTransaction(transaction);
    }

    fun deleteTransaction(transaction: Transaction) = viewModelScope.launch(Dispatchers.IO) {
        repository.deleteTransaction(transaction);
    }

    fun updateTransaction(transaction: Transaction) = viewModelScope.launch {
        repository.updateTransaction(transaction);
    }

    fun insertCategory(category: Category) = viewModelScope.launch(Dispatchers.IO) {
        repository.insertCategory(category);
    }

    fun insertGoal(goal: Goal) = viewModelScope.launch(Dispatchers.IO) {
        repository.insertGoal(goal);
    }

    fun updateGoal(goal: Goal) = viewModelScope.launch(Dispatchers.IO) {
        repository.updateGoal(goal);
    }

    fun getCategoriesByType(isIncome: Boolean): Flow<List<Category>> {
        return repository.getCategoriesByType(isIncome);
    }

    fun deleteGoal(goal: Goal) =
        viewModelScope.launch(Dispatchers.IO) { repository.deleteGoal(goal); }

    private suspend fun getSavingsCategoryId(isIncome: Boolean): Int {
        val categories = repository.getCategoriesByType(isIncome).first()
        return categories.firstOrNull { it.name.equals("Спестявания", ignoreCase = true) }?.id
            ?: categories.firstOrNull()?.id
            ?: 1
    }

    fun depositToGoal(goal: Goal, amount: Double) =
        viewModelScope.launch(Dispatchers.IO) {
            val newAmount = goal.currentAmount + amount;
            val completed =
                !goal.isAccumulative && goal.targetAmount > 0.0 && newAmount >= goal.targetAmount;
            repository.updateGoal(
                goal.copy(
                    currentAmount = newAmount,
                    isCompleted = completed
                )
            );


            val savingsCategoryId = getSavingsCategoryId(isIncome = false);
            repository.insertTransaction(
                Transaction(
                    amount = amount,
                    type = TransactionType.EXPENSE,
                    categoryId = savingsCategoryId,
                    description = "Заделяне за: ${goal.title}",
                    dateTimestamp = System.currentTimeMillis()
                )
            );
        }

    fun withdrawFromGoal(goal: Goal, amount: Double) =
        viewModelScope.launch(Dispatchers.IO) {

            val safeAmount = amount.coerceAtMost(goal.currentAmount)
            if (safeAmount <= 0.0) return@launch


            val newAmount = goal.currentAmount - safeAmount;
            val completed =
                !goal.isAccumulative && goal.targetAmount > 0.0 && newAmount >= goal.targetAmount;
            repository.updateGoal(
                goal.copy(
                    currentAmount = newAmount,
                    isCompleted = completed
                )
            );


            val savingsCategoryId = getSavingsCategoryId(isIncome = true);
            repository.insertTransaction(
                Transaction(
                    amount = safeAmount,
                    type = TransactionType.INCOME,
                    categoryId = savingsCategoryId,
                    description = "Теглене от: ${goal.title}",
                    dateTimestamp = System.currentTimeMillis()
                )
            );
        }

}
