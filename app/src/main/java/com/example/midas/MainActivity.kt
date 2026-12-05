package com.example.midas

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.asLiveData
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.midas.data.model.Transaction
import com.example.midas.data.model.TransactionType
import com.example.midas.databinding.ActivityMainBinding
import com.example.midas.ui.MidasViewModel
import com.example.midas.ui.TransactionAdapter
import java.util.Locale
import com.example.midas.data.model.Category;


class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding;
    private val viewModel: MidasViewModel by viewModels();
    private lateinit var adapter: TransactionAdapter;

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        //-----------------
        binding = ActivityMainBinding.inflate(layoutInflater);
        setContentView(binding.root);


        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        setupRecycleView();
        setupObservers();
        setupButtons();
    }
    private fun setupRecycleView(){
        adapter = TransactionAdapter({transaction ->  showEditTransactionDialog(transaction)}
        , onItemLongClick = {transaction -> showDeleteConfirmationDialog(transaction)});
        binding.rvTransactions.layoutManager = LinearLayoutManager(this);
        binding.rvTransactions.adapter = adapter
    }

    private fun setupObservers(){
        viewModel.allTransaction.observe(this) {transactions -> adapter.submitList(transactions)
        val balance = transactions.sumOf { tx -> when(tx.type){
            TransactionType.INCOME -> tx.amount;
            TransactionType.EXPENSE -> -tx.amount
            }
        }
            binding.tvBalanceAmount.text = String.format(Locale.getDefault(),"%.2f EUR.", balance)
        }
    }
    private fun setupButtons(){
        binding.btnAddIncome.setOnClickListener { showAddTransactionDialog(TransactionType.INCOME) }


        binding.btnAddExpense.setOnClickListener { showAddTransactionDialog(TransactionType.EXPENSE) }
    }


    private fun showAddTransactionDialog(type: TransactionType) {
        val isIncome = type == TransactionType.INCOME;
        val title = if(isIncome) "Нов приход" else "Нов разход"
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL;
            setPadding(48, 24, 48, 8)
        }
        val etAmount = EditText(this).apply{
            hint = "Сума (напр. 25.50)";
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL;

        }
        val etDescription = EditText(this).apply {
            hint = "Описание (напр. обяд)";
            inputType = InputType.TYPE_CLASS_TEXT;
        }
        val spinnerCategory = Spinner(this);
        val spinnerAdapter = ArrayAdapter<String>(
            this,
            android.R.layout.simple_spinner_item,
            mutableListOf()
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        spinnerCategory.adapter = spinnerAdapter;
        var categoriesList: List<Category> = emptyList();
        viewModel.getCategoriesByType(isIncome).asLiveData()
            .observe(this){categories ->
                categoriesList = categories
                spinnerAdapter.clear()
                spinnerAdapter.addAll(categories.map { it.name })
                spinnerAdapter.notifyDataSetChanged()
            }
        container.addView(etAmount);
        container.addView(etDescription);
        container.addView(spinnerCategory);

        AlertDialog.Builder(this).setTitle(title)
            .setView(container)
            .setPositiveButton("Запази") {_, _ ->
                val amount = etAmount.text.toString().toDoubleOrNull();
                val description = etDescription.text.toString().trim();
                val selectedCategoryId = categoriesList.getOrNull(spinnerCategory.selectedItemPosition)?.id ?: 1;
                if(amount != null && amount > 0.0){
                    val newTransaction = Transaction(
                        amount = amount,
                        type = type,
                        categoryId = selectedCategoryId,
                        description = description,
                        dateTimestamp = System.currentTimeMillis()
                    )
                    viewModel.insertTransaction(newTransaction);
                }
            }
            .setNegativeButton("Отказ", null)
            .show();

    }

    private fun showEditTransactionDialog(transaction: Transaction){
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL;
            setPadding(48,24,48,8);
        }
        val etAmount = EditText(this).apply{
            hint = "Сума";
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL;
            setText(transaction.amount.toString());

        }
        val etDescription = EditText(this).apply {
            hint = "Описание";
            inputType = InputType.TYPE_CLASS_TEXT;
            setText(transaction.description);
        }
        container.addView(etAmount);
        container.addView(etDescription);

        AlertDialog.Builder(this).setTitle("Редакция на транзакция")
            .setView(container).setPositiveButton("Обнови") {_, _ ->
                val newAmount = etAmount.text.toString().toDoubleOrNull();
                val newDescription = etDescription.text.toString().trim();
                if(newAmount != null && newAmount > 0.0){
                    val updated = transaction.copy(amount = newAmount, description = newDescription)
                    viewModel.updateTransaction(updated);
                }
            }
            .setNegativeButton("Отказ",null).show();

    }

    private fun showDeleteConfirmationDialog(transaction: Transaction){
        AlertDialog.Builder(this).setTitle("Изтриване")
            .setMessage("Сигурни ли сте, че искате да изтриете тази транзакция?")
            .setPositiveButton("Изтрий") {_, _ -> viewModel.deleteTransaction(transaction)
            }
            .setNegativeButton("Отказ,",null)
            .show();

    }
}