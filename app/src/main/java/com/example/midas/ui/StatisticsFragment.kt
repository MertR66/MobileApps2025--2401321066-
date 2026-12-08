package com.example.midas.ui

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.midas.R
import com.example.midas.data.FinanceLogic
import com.example.midas.data.model.Category
import com.example.midas.data.model.Transaction
import com.example.midas.data.model.TransactionType
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class StatisticsFragment : Fragment() {

    private val viewModel: MidasViewModel by activityViewModels()

    private lateinit var tvStatsTotals: TextView
    private lateinit var pieChartExpenses: PieChart
    private lateinit var statsBreakdownContainer: LinearLayout
    private lateinit var weeklyHistoryContainer: LinearLayout

    private var transactions: List<Transaction> = emptyList()
    private var categories: List<Category> = emptyList()

    private data class WeekKey(val year: Int, val week: Int, val startMillis: Long)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_statistics, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        tvStatsTotals = view.findViewById(R.id.tvStatsTotals)
        pieChartExpenses = view.findViewById(R.id.pieChartExpenses)
        statsBreakdownContainer = view.findViewById(R.id.statsBreakdownContainer)
        weeklyHistoryContainer = view.findViewById(R.id.weeklyHistoryContainer)

        setupPieChart()

        viewModel.allTransaction.observe(viewLifecycleOwner) { list ->
            transactions = list
            renderStats()
        }

        viewModel.allCategories.observe(viewLifecycleOwner) { list ->
            categories = list
            renderStats()
        }
    }

    private fun setupPieChart() {
        pieChartExpenses.description.isEnabled = false
        pieChartExpenses.setUsePercentValues(true)
        pieChartExpenses.isDrawHoleEnabled = true
        pieChartExpenses.holeRadius = 45f
        pieChartExpenses.transparentCircleRadius = 50f
        pieChartExpenses.setEntryLabelColor(Color.BLACK)
        pieChartExpenses.setEntryLabelTextSize(11f)
        pieChartExpenses.legend.isEnabled = true
        pieChartExpenses.setNoDataText("Няма разходи за графика.")
    }

    private fun renderStats() {
        if (!isAdded) return
        statsBreakdownContainer.removeAllViews()
        weeklyHistoryContainer.removeAllViews()

        val totalIncome = FinanceLogic.calculateTotalByType(transactions, TransactionType.INCOME)
        val totalExpense = FinanceLogic.calculateTotalByType(transactions, TransactionType.EXPENSE)

        tvStatsTotals.text = String.format(
            Locale.getDefault(),
            "Приходи: +%.2f EUR.  |  Разходи: -%.2f EUR.",
            totalIncome,
            totalExpense
        )

        val categoryMap = categories.associateBy { it.id }

        val groupedExpenses = FinanceLogic.groupTotalsByCategory(transactions, TransactionType.EXPENSE)

        renderExpenseChart(groupedExpenses, categoryMap)

        addSection("Разходи по категории", TransactionType.EXPENSE, totalExpense, categoryMap)
        addSection("Приходи по категории", TransactionType.INCOME, totalIncome, categoryMap)
        renderWeeklyHistory(categoryMap)
    }

    private fun renderWeeklyHistory(categoryMap: Map<Int, Category>) {
        val ctx = requireContext()
        if (transactions.isEmpty()) {
            val tvEmpty = TextView(ctx).apply {
                text = "Няма транзакции за седмична история."
                setPadding(0, 4, 0, 12)
            }
            weeklyHistoryContainer.addView(tvEmpty)
            return
        }

        val dayFmt = SimpleDateFormat("dd.MM", Locale.getDefault())
        val txDateFmt = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())

        val groupedByWeek = transactions
            .sortedByDescending { it.dateTimestamp }
            .groupBy { tx -> weekKeyForTimestamp(tx.dateTimestamp) }
            .toList()
            .sortedByDescending { (weekKey, _) -> weekKey.startMillis }

        groupedByWeek.forEach { (weekKey, weekTransactions) ->
            val weekNet = weekTransactions.sumOf { tx ->
                when (tx.type) {
                    TransactionType.INCOME -> tx.amount
                    TransactionType.EXPENSE -> -tx.amount
                }
            }

            val endMillis = weekKey.startMillis + 6L * 24L * 60L * 60L * 1000L
            val weekLabel = String.format(
                Locale.getDefault(),
                "Седмица %02d (%s - %s)  |  Нето: %s%.2f EUR.",
                weekKey.week,
                dayFmt.format(Date(weekKey.startMillis)),
                dayFmt.format(Date(endMillis)),
                if (weekNet >= 0.0) "+" else "",
                weekNet
            )

            val weekBlock = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(12, 12, 12, 16)
            }

            val tvWeekHeader = TextView(ctx).apply {
                text = weekLabel
                textSize = 15f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            weekBlock.addView(tvWeekHeader)

            val itemsContainer = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                visibility = View.VISIBLE
                setPadding(16, 6, 0, 0)
            }

            tvWeekHeader.setOnClickListener {
                itemsContainer.visibility = if (itemsContainer.visibility == View.VISIBLE) {
                    View.GONE
                } else {
                    View.VISIBLE
                }
            }

            weekTransactions.forEach { tx ->
                val catName = categoryMap[tx.categoryId]?.name ?: "Обща"
                val sign = if (tx.type == TransactionType.INCOME) "+" else "-"
                val descPart = if (tx.description.isNotBlank()) " — ${tx.description}" else ""
                val line = String.format(
                    Locale.getDefault(),
                    "• %s [%s]$descPart: %s%.2f EUR.",
                    txDateFmt.format(Date(tx.dateTimestamp)),
                    catName,
                    sign,
                    tx.amount
                )

                val tvTx = TextView(ctx).apply {
                    text = line
                    textSize = 14f
                    setPadding(0, 4, 0, 4)
                }
                itemsContainer.addView(tvTx)
            }

            weekBlock.addView(itemsContainer)
            weeklyHistoryContainer.addView(weekBlock)
        }
    }

    private fun weekKeyForTimestamp(timestamp: Long): WeekKey {
        val cal = Calendar.getInstance(Locale.getDefault()).apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            while (get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
                add(Calendar.DAY_OF_MONTH, -1)
            }
        }
        val startMillis = cal.timeInMillis
        val year = cal.get(Calendar.YEAR)
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return WeekKey(year = year, week = week, startMillis = startMillis)
    }

    private fun renderExpenseChart(
        groupedExpenses: List<Pair<Int, Double>>,
        categoryMap: Map<Int, Category>
    ) {
        if (groupedExpenses.isEmpty()) {
            pieChartExpenses.clear()
            pieChartExpenses.invalidate()
            return
        }

        val entries = ArrayList<PieEntry>()
        val colors = ArrayList<Int>()

        groupedExpenses.forEach { (categoryId, sum) ->
            val category = categoryMap[categoryId]
            val label = category?.name ?: "Обща"
            entries.add(PieEntry(sum.toFloat(), label))

            val parsedColor = category?.colorHex?.let { hex ->
                runCatching { Color.parseColor(hex) }.getOrNull()
            } ?: Color.parseColor("#607D8B")
            colors.add(parsedColor)
        }

        val dataSet = PieDataSet(entries, "Разходи").apply {
            this.colors = colors
            valueTextSize = 12f
            valueTextColor = Color.BLACK
            sliceSpace = 2f
        }

        pieChartExpenses.data = PieData(dataSet)
        pieChartExpenses.invalidate()
    }

    private fun addSection(
        title: String,
        type: TransactionType,
        totalForType: Double,
        categoryMap: Map<Int, Category>
    ) {
        val ctx = requireContext()

        val tvSectionTitle = TextView(ctx).apply {
            text = title
            textSize = 16f
            setPadding(0, 16, 0, 8)
        }
        statsBreakdownContainer.addView(tvSectionTitle)

        val grouped = FinanceLogic.groupTotalsByCategory(transactions, type)

        if (grouped.isEmpty()) {
            val tvEmpty = TextView(ctx).apply {
                text = "Няма транзакции."
                setPadding(0, 4, 0, 12)
            }
            statsBreakdownContainer.addView(tvEmpty)
            return
        }

        grouped.forEach { (categoryId, sum) ->
            val category = categoryMap[categoryId]
            val name = category?.name ?: "Обща"
            val percent = FinanceLogic.calculatePercent(sum, totalForType)

            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, 8, 0, 12)
            }

            val tvCategoryRow = TextView(ctx).apply {
                text = String.format(
                    Locale.getDefault(),
                    "%s: %.2f EUR. (%d%%)",
                    name,
                    sum,
                    percent
                )
                textSize = 15f
                category?.colorHex?.let { hex ->
                    runCatching { Color.parseColor(hex) }.getOrNull()?.let { setTextColor(it) }
                }
            }

            val progressBar = ProgressBar(
                ctx,
                null,
                android.R.attr.progressBarStyleHorizontal
            ).apply {
                max = 100
                progress = percent
            }

            row.addView(tvCategoryRow)
            row.addView(progressBar)
            statsBreakdownContainer.addView(row)
        }
    }
}