package com.example.midas.ui

import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.midas.data.model.Category
import com.example.midas.data.model.Transaction
import com.example.midas.data.model.TransactionType
import com.example.midas.databinding.ItemTransactionBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransactionAdapter(
    private val onItemClick: (Transaction) -> Unit,
    private val onItemLongClick: (Transaction) -> Unit
) : ListAdapter<Transaction, TransactionAdapter.TransactionViewHolder>(DiffCallback) {

    private var categoryMap: Map<Int, Category> = emptyMap()

    fun submitCategories(categories: List<Category>) {
        categoryMap = categories.associateBy { it.id }
        notifyDataSetChanged()
    }

    inner class TransactionViewHolder(
        private val binding: ItemTransactionBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())

        fun bind(item: Transaction) {
            val category = categoryMap[item.categoryId]
            val categoryName = category?.name ?: "Обща"
            val descText = item.description.ifBlank { "Без описание" }

            val categoryTag = "[$categoryName]"
            val fullTitle = "$categoryTag $descText"
            val spannable = SpannableString(fullTitle)

            val categoryColor = category?.colorHex?.let { hex ->
                runCatching { Color.parseColor(hex) }.getOrNull()
            } ?: binding.tvDescription.currentTextColor

            spannable.setSpan(
                ForegroundColorSpan(categoryColor),
                0,
                categoryTag.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )

            binding.tvDescription.text = spannable

            val hasPhoto = item.receiptImagePath?.let { path ->
                runCatching { File(path).exists() }.getOrDefault(false)
            } ?: false
            val photoBadge = if (hasPhoto) "  [Снимка]" else ""

            val createdText = dateFormat.format(Date(item.dateTimestamp))
            val updatedText = item.updatedAt?.let { updatedMillis ->
                "\nОбновена на ${dateFormat.format(Date(updatedMillis))}"
            } ?: ""
            binding.tvDate.text = "$createdText$photoBadge$updatedText"

            val formattedAmount = String.format(Locale.getDefault(), "%.2f EUR.", item.amount)
            if (item.type == TransactionType.INCOME) {
                binding.tvAmount.text = "+$formattedAmount"
                binding.tvAmount.setTextColor(Color.parseColor("#2E7D32"))
            } else {
                binding.tvAmount.text = "-$formattedAmount"
                binding.tvAmount.setTextColor(Color.parseColor("#C62828"))
            }

            binding.root.setOnClickListener {
                onItemClick(item)
            }

            binding.root.setOnLongClickListener {
                onItemLongClick(item)
                true
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val binding = ItemTransactionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TransactionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object {
        private val DiffCallback = object : DiffUtil.ItemCallback<Transaction>() {
            override fun areItemsTheSame(oldItem: Transaction, newItem: Transaction): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: Transaction, newItem: Transaction): Boolean {
                return oldItem == newItem
            }
        }
    }
}