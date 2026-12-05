package com.example.midas.ui

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.ViewParent
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.midas.data.model.Transaction
import com.example.midas.data.model.TransactionType
import com.example.midas.databinding.ItemTransactionBinding
import java.text.FieldPosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale



class TransactionAdapter(private val onItemClick: (Transaction) -> Unit,
    private val onItemLongClick: (Transaction) -> Unit) : ListAdapter<Transaction, TransactionAdapter.TransactionViewHolder>(DiffCallback) {

    inner class TransactionViewHolder(private  val binding: ItemTransactionBinding): RecyclerView.ViewHolder(binding.root){
        private val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault());
        fun bind(item: Transaction){
            binding.tvDescription.text = item.description.ifBlank { "Без описание" };
            binding.tvDate.text = dateFormat.format(Date(item.dateTimestamp));
            val formattedAmount = String.format(Locale.getDefault(), "%.2f EUR.", item.amount);

            if(item.type == TransactionType.INCOME){
                binding.tvAmount.text = "+$formattedAmount";
                binding.tvAmount.setTextColor(Color.parseColor("#2E7D32"));

            }
            else{
                binding.tvAmount.text = "-$formattedAmount";
                binding.tvAmount.setTextColor(Color.parseColor("#C62828"))
            }

            binding.root.setOnClickListener { onItemClick(item) };
            binding.root.setOnLongClickListener { onItemLongClick(item);true };
        }


    }
    override fun onCreateViewHolder(parent: ViewGroup,viewType: Int): TransactionViewHolder{
        val binding = ItemTransactionBinding.inflate(LayoutInflater.from(parent.context),parent,false);
        return TransactionViewHolder(binding);
    }

    override fun onBindViewHolder(holder: TransactionViewHolder,position: Int){
        holder.bind(getItem(position));
    }
    companion object{
        private val DiffCallback = object : DiffUtil.ItemCallback<Transaction>(){
            override fun areItemsTheSame(oldItem: Transaction, newItem: Transaction): Boolean {
                return oldItem.id == newItem.id;
            }

            override fun areContentsTheSame(oldItem: Transaction, newItem: Transaction): Boolean {
                return oldItem == newItem;
            }
        }
    }

}