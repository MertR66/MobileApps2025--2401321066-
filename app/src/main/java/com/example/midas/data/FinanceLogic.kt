package com.example.midas.data

import com.example.midas.data.model.Category
import com.example.midas.data.model.Goal
import com.example.midas.data.model.Transaction
import com.example.midas.data.model.TransactionType
import java.util.Locale

enum class TransactionFilter {
    ALL,
    INCOME,
    EXPENSE
}

object FinanceLogic {

    fun calculateBalance(transactions: List<Transaction>): Double {
        return transactions.sumOf { tx ->
            when (tx.type) {
                TransactionType.INCOME -> tx.amount
                TransactionType.EXPENSE -> -tx.amount
            }
        }
    }

    fun calculateTotalByType(transactions: List<Transaction>, type: TransactionType): Double {
        return transactions.filter { it.type == type }.sumOf { it.amount }
    }

    fun filterTransactions(
        transactions: List<Transaction>,
        filter: TransactionFilter
    ): List<Transaction> {
        return when (filter) {
            TransactionFilter.ALL -> transactions
            TransactionFilter.INCOME -> transactions.filter { it.type == TransactionType.INCOME }
            TransactionFilter.EXPENSE -> transactions.filter { it.type == TransactionType.EXPENSE }
        }
    }

    fun groupTotalsByCategory(
        transactions: List<Transaction>,
        type: TransactionType
    ): List<Pair<Int, Double>> {
        return transactions
            .filter { it.type == type }
            .groupBy { it.categoryId }
            .mapValues { (_, items) -> items.sumOf { it.amount } }
            .toList()
            .sortedByDescending { it.second }
    }

    fun calculatePercent(part: Double, total: Double): Int {
        if (total <= 0.0) return 0
        return ((part / total) * 100.0).toInt().coerceIn(0, 100)
    }

    fun calculateGoalProgressPercent(goal: Goal): Int {
        return calculatePercent(goal.currentAmount, goal.targetAmount)
    }

    fun isGoalCompleted(goal: Goal, currentAmount: Double, targetAmount: Double = goal.targetAmount): Boolean {
        return !goal.isAccumulative && targetAmount > 0.0 && currentAmount >= targetAmount
    }

    fun applyGoalDeposit(goal: Goal, amount: Double): Goal? {
        if (amount <= 0.0) return null
        val newAmount = goal.currentAmount + amount
        return goal.copy(
            currentAmount = newAmount,
            isCompleted = isGoalCompleted(goal, newAmount)
        )
    }

    fun applyGoalWithdrawal(goal: Goal, amount: Double): Pair<Goal, Double>? {
        if (amount <= 0.0) return null
        val safeAmount = amount.coerceAtMost(goal.currentAmount)
        if (safeAmount <= 0.0) return null

        val newAmount = goal.currentAmount - safeAmount
        val updatedGoal = goal.copy(
            currentAmount = newAmount,
            isCompleted = isGoalCompleted(goal, newAmount)
        )
        return updatedGoal to safeAmount
    }

    fun isValidNewGoal(title: String, targetAmount: Double, isAccumulative: Boolean): Boolean {
        return title.trim().isNotEmpty() && (isAccumulative || targetAmount > 0.0)
    }

    fun escapeCsvField(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun buildTransactionsCsv(
        transactions: List<Transaction>,
        categories: List<Category>,
        formatTimestamp: (Long) -> String
    ): String {
        val categoryMap = categories.associateBy { it.id }
        val sb = StringBuilder()
        sb.append("ID,Type,Category,Amount,Description,Date\n")

        transactions.forEach { tx ->
            val categoryName = categoryMap[tx.categoryId]?.name ?: "Category ${tx.categoryId}"
            val formattedDate = formatTimestamp(tx.dateTimestamp)
            val signedAmount = when (tx.type) {
                TransactionType.INCOME -> tx.amount
                TransactionType.EXPENSE -> -tx.amount
            }

            sb.append(tx.id).append(",")
                .append(tx.type.name).append(",")
                .append(escapeCsvField(categoryName)).append(",")
                .append(String.format(Locale.US, "%.2f", signedAmount)).append(",")
                .append(escapeCsvField(tx.description)).append(",")
                .append(escapeCsvField(formattedDate)).append("\n")
        }

        return sb.toString()
    }
}
