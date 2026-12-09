package com.example.midas

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.LocaleList
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatEditText
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.asLiveData
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.midas.data.FinanceLogic
import com.example.midas.data.TransactionFilter
import com.example.midas.data.model.Category
import com.example.midas.data.model.Goal
import com.example.midas.data.model.Transaction
import com.example.midas.data.model.TransactionType
import com.example.midas.databinding.ActivityMainBinding
import com.example.midas.ui.MidasViewModel
import com.example.midas.ui.StatisticsFragment
import com.example.midas.ui.TransactionAdapter
import com.google.android.material.tabs.TabLayout
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MidasViewModel by viewModels()
    private lateinit var adapter: TransactionAdapter

    private var currentFilter = TransactionFilter.ALL
    private var latestTransactions: List<Transaction> = emptyList()
    private var latestCategories: List<Category> = emptyList()

    private var pendingPhotoCallback: ((String?) -> Unit)? = null
    private var pendingCameraFilePath: String? = null

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val callback = pendingPhotoCallback
        pendingPhotoCallback = null
        if (uri == null) {
            callback?.invoke(null)
            return@registerForActivityResult
        }
        val savedPath = copyUriToReceiptsDir(uri)
        callback?.invoke(savedPath)
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val callback = pendingPhotoCallback
        val filePath = pendingCameraFilePath
        pendingPhotoCallback = null
        pendingCameraFilePath = null
        if (success && filePath != null) {
            callback?.invoke(filePath)
        } else {
            filePath?.let { runCatching { File(it).delete() } }
            callback?.invoke(null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        setupRecycleView()
        setupTabs()
        setupStatisticsFragment()
        setupBottomNav()
        setupObservers()
        setupButtons()
    }

    private fun setupRecycleView() {
        adapter = TransactionAdapter(
            { transaction -> showEditTransactionDialog(transaction) },
            onItemLongClick = { transaction -> showDeleteConfirmationDialog(transaction) }
        )
        binding.rvTransactions.layoutManager = LinearLayoutManager(this)
        binding.rvTransactions.adapter = adapter
    }

    private fun setupTabs() {
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                when (tab?.position) {
                    0 -> {
                        binding.tabTransactionsContainer.visibility = View.VISIBLE
                        binding.tabGoalsContainer.visibility = View.GONE
                    }
                    1 -> {
                        binding.tabTransactionsContainer.visibility = View.GONE
                        binding.tabGoalsContainer.visibility = View.VISIBLE
                    }
                }
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })
    }

    private fun setupStatisticsFragment() {
        val existing = supportFragmentManager.findFragmentById(R.id.statsSectionContainer)
        if (existing == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.statsSectionContainer, StatisticsFragment())
                .commit()
        }
    }

    private fun setupBottomNav() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    binding.homeSectionContainer.visibility = View.VISIBLE
                    binding.statsSectionContainer.visibility = View.GONE
                    binding.categoriesSectionContainer.visibility = View.GONE
                    binding.moreSectionContainer.visibility = View.GONE
                    true
                }
                R.id.nav_stats -> {
                    binding.homeSectionContainer.visibility = View.GONE
                    binding.statsSectionContainer.visibility = View.VISIBLE
                    binding.categoriesSectionContainer.visibility = View.GONE
                    binding.moreSectionContainer.visibility = View.GONE
                    true
                }
                R.id.nav_categories -> {
                    binding.homeSectionContainer.visibility = View.GONE
                    binding.statsSectionContainer.visibility = View.GONE
                    binding.categoriesSectionContainer.visibility = View.VISIBLE
                    binding.moreSectionContainer.visibility = View.GONE
                    true
                }
                R.id.nav_more -> {
                    binding.homeSectionContainer.visibility = View.GONE
                    binding.statsSectionContainer.visibility = View.GONE
                    binding.categoriesSectionContainer.visibility = View.GONE
                    binding.moreSectionContainer.visibility = View.VISIBLE
                    true
                }
                else -> false
            }
        }
    }

    private fun setupObservers() {
        viewModel.allTransaction.observe(this) { transactions ->
            latestTransactions = transactions
            applyTransactionFilter()

            val balance = FinanceLogic.calculateBalance(transactions)
            binding.tvBalanceAmount.text = String.format(Locale.getDefault(), "%.2f EUR.", balance)
        }
        viewModel.allGoals.observe(this) { goals -> renderGoals(goals) }
        viewModel.allCategories.observe(this) { categories ->
            latestCategories = categories
            adapter.submitCategories(categories)
            renderCategories(categories)
        }
    }

    private fun setupButtons() {
        binding.btnAddIncome.setOnClickListener { showAddTransactionDialog(TransactionType.INCOME) }
        binding.btnAddExpense.setOnClickListener { showAddTransactionDialog(TransactionType.EXPENSE) }
        binding.btnAddGoal.setOnClickListener { showAddGoalDialog() }
        binding.btnAddCategory.setOnClickListener { showAddCategoryDialog() }
        binding.btnExportCsv.setOnClickListener { exportTransactionsToCsv() }
        binding.btnFilterAll.setOnClickListener {
            currentFilter = TransactionFilter.ALL
            applyTransactionFilter()
        }
        binding.btnFilterIncome.setOnClickListener {
            currentFilter = TransactionFilter.INCOME
            applyTransactionFilter()
        }
        binding.btnFilterExpense.setOnClickListener {
            currentFilter = TransactionFilter.EXPENSE
            applyTransactionFilter()
        }
    }

    private fun createBulgarianTextInput(hintText: String, initialText: String = ""): AppCompatEditText {
        return AppCompatEditText(this).apply {
            hint = hintText
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                InputType.TYPE_TEXT_VARIATION_NORMAL
            imeOptions = EditorInfo.IME_ACTION_DONE
            imeHintLocales = LocaleList.forLanguageTags("bg-BG")
            if (initialText.isNotEmpty()) {
                setText(initialText)
            }
        }
    }

    private fun createReceiptImageFile(): File {
        val receiptsDir = File(filesDir, "receipts").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return File(receiptsDir, "receipt_$stamp.jpg")
    }

    private fun copyUriToReceiptsDir(uri: Uri): String? {
        return runCatching {
            val destFile = createReceiptImageFile()
            contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            destFile.absolutePath
        }.getOrNull()
    }

    private fun showPhotoSourceDialog(onPhotoReady: (String?) -> Unit) {
        val options = arrayOf("Направи снимка", "Избери от галерия")
        AlertDialog.Builder(this)
            .setTitle("Снимка към транзакция")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        val file = createReceiptImageFile()
                        pendingCameraFilePath = file.absolutePath
                        pendingPhotoCallback = onPhotoReady
                        val photoUri = FileProvider.getUriForFile(
                            this,
                            "${applicationContext.packageName}.fileprovider",
                            file
                        )
                        takePictureLauncher.launch(photoUri)
                    }
                    1 -> {
                        pendingPhotoCallback = onPhotoReady
                        pickImageLauncher.launch("image/*")
                    }
                }
            }
            .setNegativeButton("Отказ", null)
            .show()
    }

    private fun exportTransactionsToCsv() {
        if (latestTransactions.isEmpty()) {
            Toast.makeText(this, "Няма транзакции за експорт.", Toast.LENGTH_SHORT).show()
            return
        }

        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val csvContent = FinanceLogic.buildTransactionsCsv(
            transactions = latestTransactions,
            categories = latestCategories,
            formatTimestamp = { timestamp -> dateFormat.format(Date(timestamp)) }
        )

        val exportDir = File(cacheDir, "exports").apply { mkdirs() }
        val fileStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val csvFile = File(exportDir, "midas_transactions_$fileStamp.csv")
        csvFile.writeText("\uFEFF$csvContent", Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            this,
            "${applicationContext.packageName}.fileprovider",
            csvFile
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        startActivity(Intent.createChooser(shareIntent, "Експортирай CSV"))
    }

    private fun renderCategories(categories: List<Category>) {
        binding.categoriesListContainer.removeAllViews()
        if (categories.isEmpty()) {
            val tvEmpty = TextView(this).apply {
                text = "Няма добавени категории."
                setPadding(0, 12, 0, 12)
            }
            binding.categoriesListContainer.addView(tvEmpty)
            return
        }

        categories.forEach { category ->
            val typeLabel = if (category.isIncome) "Приход" else "Разход"
            val tvItem = TextView(this).apply {
                text = "• ${category.name} ($typeLabel)"
                textSize = 15f
                setPadding(16, 12, 16, 12)
                runCatching { Color.parseColor(category.colorHex) }.getOrNull()?.let {
                    setTextColor(it)
                }
            }
            binding.categoriesListContainer.addView(tvItem)
        }
    }

    private fun showAddCategoryDialog() {
        val colorOptions = listOf(
            "Червен" to "#E53935",
            "Зелен" to "#43A047",
            "Син" to "#1E88E5",
            "Оранжев" to "#FB8C00",
            "Лилав" to "#8E24AA",
            "Тюркоазен" to "#00897B"
        )

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }

        val etName = createBulgarianTextInput("Име на категория (напр. Спорт)")

        val rgType = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            setPadding(0, 16, 0, 8)
        }
        val rbExpense = RadioButton(this).apply {
            id = View.generateViewId()
            text = "Разход"
            isChecked = true
        }
        val rbIncome = RadioButton(this).apply {
            id = View.generateViewId()
            text = "Приход"
        }
        rgType.addView(rbExpense)
        rgType.addView(rbIncome)

        val tvColorLabel = TextView(this).apply {
            text = "Цвят на категорията:"
            setPadding(0, 12, 0, 4)
        }

        val spinnerColors = Spinner(this)
        val colorAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            colorOptions.map { it.first }
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerColors.adapter = colorAdapter

        container.addView(etName)
        container.addView(rgType)
        container.addView(tvColorLabel)
        container.addView(spinnerColors)

        AlertDialog.Builder(this)
            .setTitle("Нова категория")
            .setView(container)
            .setPositiveButton("Запази") { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isNotEmpty()) {
                    val isIncome = rgType.checkedRadioButtonId == rbIncome.id
                    val selectedHex = colorOptions.getOrNull(spinnerColors.selectedItemPosition)?.second ?: "#1E88E5"
                    viewModel.insertCategory(
                        Category(
                            name = name,
                            isIncome = isIncome,
                            colorHex = selectedHex
                        )
                    )
                }
            }
            .setNegativeButton("Отказ", null)
            .show()
    }

    private fun showAddTransactionDialog(type: TransactionType) {
        val isIncome = type == TransactionType.INCOME
        val title = if (isIncome) "Нов приход" else "Нов разход"
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etAmount = EditText(this).apply {
            hint = "Сума (напр. 25.50)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etDescription = createBulgarianTextInput("Описание (напр. обяд)")
        val spinnerCategory = Spinner(this)
        val spinnerAdapter = ArrayAdapter<String>(
            this,
            android.R.layout.simple_spinner_item,
            mutableListOf()
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        spinnerCategory.adapter = spinnerAdapter
        var categoriesList: List<Category> = emptyList()
        viewModel.getCategoriesByType(isIncome).asLiveData()
            .observe(this) { categories ->
                categoriesList = categories
                spinnerAdapter.clear()
                spinnerAdapter.addAll(categories.map { it.name })
                spinnerAdapter.notifyDataSetChanged()
            }

        var selectedPhotoPath: String? = null
        val tvPhotoStatus = TextView(this).apply {
            text = "Снимка: няма"
            setPadding(0, 12, 0, 4)
        }
        val btnAttachPhoto = Button(this).apply {
            text = "Добави снимка"
            setOnClickListener {
                showPhotoSourceDialog { path ->
                    if (path != null) {
                        selectedPhotoPath = path
                        tvPhotoStatus.text = "Снимка: прикачена"
                    }
                }
            }
        }

        container.addView(etAmount)
        container.addView(etDescription)
        container.addView(spinnerCategory)
        container.addView(btnAttachPhoto)
        container.addView(tvPhotoStatus)

        AlertDialog.Builder(this).setTitle(title)
            .setView(container)
            .setPositiveButton("Запази") { _, _ ->
                val amount = etAmount.text.toString().toDoubleOrNull()
                val description = etDescription.text.toString().trim()
                val selectedCategoryId =
                    categoriesList.getOrNull(spinnerCategory.selectedItemPosition)?.id ?: 1
                if (amount != null && amount > 0.0) {
                    val newTransaction = Transaction(
                        amount = amount,
                        type = type,
                        categoryId = selectedCategoryId,
                        description = description,
                        dateTimestamp = System.currentTimeMillis(),
                        receiptImagePath = selectedPhotoPath
                    )
                    viewModel.insertTransaction(newTransaction)
                }
            }
            .setNegativeButton("Отказ", null)
            .show()
    }

    private fun applyTransactionFilter() {
        val filtered = FinanceLogic.filterTransactions(latestTransactions, currentFilter)
        adapter.submitList(filtered)
    }

    private fun showEditTransactionDialog(transaction: Transaction) {
        val isIncome = transaction.type == TransactionType.INCOME
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etAmount = EditText(this).apply {
            hint = "Сума"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(transaction.amount.toString())
        }
        val etDescription = createBulgarianTextInput("Описание", transaction.description)
        val spinnerCategory = Spinner(this)
        val spinnerAdapter = ArrayAdapter<String>(
            this,
            android.R.layout.simple_spinner_item,
            mutableListOf()
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        spinnerCategory.adapter = spinnerAdapter

        var categoriesList: List<Category> = emptyList()
        viewModel.getCategoriesByType(isIncome).asLiveData()
            .observe(this) { categories ->
                categoriesList = categories
                spinnerAdapter.clear()
                spinnerAdapter.addAll(categories.map { it.name })
                spinnerAdapter.notifyDataSetChanged()
                val currentIndex = categories.indexOfFirst { it.id == transaction.categoryId }
                if (currentIndex >= 0) {
                    spinnerCategory.setSelection(currentIndex)
                }
            }


        var currentPhotoPath: String? = transaction.receiptImagePath
        val ivPreview = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                320
            ).apply { topMargin = 12 }
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
        }

        fun refreshPhotoPreview() {
            val path = currentPhotoPath
            if (path != null && File(path).exists()) {
                ivPreview.setImageBitmap(BitmapFactory.decodeFile(path))
                ivPreview.visibility = View.VISIBLE
            } else {
                ivPreview.setImageDrawable(null)
                ivPreview.visibility = View.GONE
            }
        }
        refreshPhotoPreview()

        val btnChangePhoto = Button(this).apply {
            text = if (currentPhotoPath != null) "Смени снимката" else "Добави снимка"
            setOnClickListener {
                showPhotoSourceDialog { newPath ->
                    if (newPath != null) {
                        currentPhotoPath = newPath
                        text = "Смени снимката"
                        refreshPhotoPreview()
                    }
                }
            }
        }

        container.addView(etAmount)
        container.addView(etDescription)
        container.addView(spinnerCategory)
        container.addView(btnChangePhoto)

        container.addView(ivPreview)

        AlertDialog.Builder(this).setTitle("Редакция на транзакция")
            .setView(container).setPositiveButton("Обнови") { _, _ ->
                val newAmount = etAmount.text.toString().toDoubleOrNull()
                val newDescription = etDescription.text.toString().trim()
                val selectedCategoryId =
                    categoriesList.getOrNull(spinnerCategory.selectedItemPosition)?.id ?: transaction.categoryId
                if (newAmount != null && newAmount > 0.0) {
                    val updated = transaction.copy(
                        amount = newAmount,
                        description = newDescription,
                        categoryId = selectedCategoryId,
                        receiptImagePath = currentPhotoPath,
                        updatedAt = System.currentTimeMillis()
                    )
                    viewModel.updateTransaction(updated)
                }
            }
            .setNegativeButton("Отказ", null).show()
    }

    private fun showDeleteConfirmationDialog(transaction: Transaction) {
        AlertDialog.Builder(this).setTitle("Изтриване")
            .setMessage("Сигурни ли сте, че искате да изтриете тази транзакция?")
            .setPositiveButton("Изтрий") { _, _ ->
                viewModel.deleteTransaction(transaction)
            }
            .setNegativeButton("Отказ", null)
            .show()
    }

    private fun renderGoals(goals: List<Goal>) {
        binding.goalsListContainer.removeAllViews()
        if (goals.isEmpty()) {
            val tvEmpty = TextView(this).apply {
                text = "Няма добавени спестовни цели или фондове."
                setPadding(0, 12, 0, 12)
            }
            binding.goalsListContainer.addView(tvEmpty)
            return

        }

        goals.forEach { goal ->
            val currentFormatted = String.format(Locale.getDefault(), "%.2f", goal.currentAmount)
            val targetFormatted = String.format(Locale.getDefault(), "%.2f EUR.", goal.targetAmount)
            val hasTarget = goal.targetAmount > 0.0
            val percent = FinanceLogic.calculateGoalProgressPercent(goal)


            val badge = when {
                goal.isAccumulative -> " [Фонд]"
                goal.isCompleted -> " [Изпълнена]"
                else -> ""
            }


            val infoText = if (hasTarget) {
                "${goal.title}: $currentFormatted / $targetFormatted ($percent%)$badge"
            } else {
                "${goal.title}: $currentFormatted EUR.$badge"
            }

            val itemContainer = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(24, 20, 24, 20)
                isClickable = true
                isFocusable = true
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = 16
                }
                layoutParams = params
                setOnClickListener { showGoalTransferDialog(goal) }
                setOnLongClickListener {
                    showGoalOptionsDialog(goal)
                    true;
                }
            }

            val tvGoalInfo = TextView(this).apply {
                text = infoText
                textSize = 15f
            }

            itemContainer.addView(tvGoalInfo)

            if (hasTarget) {
                val progressBar = ProgressBar(
                    this,
                    null,
                    android.R.attr.progressBarStyleHorizontal
                ).apply {
                    max = 100
                    progress = percent
                    val pbParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = 8
                    }
                    layoutParams = pbParams
                }
                itemContainer.addView(progressBar)
            }

            binding.goalsListContainer.addView(itemContainer)
        }
    }

    private fun showAddGoalDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etTitle = createBulgarianTextInput("Име на цел (напр. Нов лаптоп)")
        val cbAccumulative = CheckBox(this).apply {
            text = "Натрупващ фонд(без задължителна крайна цел)"
        }
        val etTarget = EditText(this).apply {
            hint = "Целева сума (напр. 1200.00)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        cbAccumulative.setOnCheckedChangeListener { _, isChecked ->
            etTarget.hint = if (isChecked) {
                "Ориентировъчна цел (по желание)"
            } else {
                "Целева сума (напр. 1200.00)"
            }
        }
        container.addView(etTitle)
        container.addView(cbAccumulative)
        container.addView(etTarget)

        AlertDialog.Builder(this)
            .setTitle("Нова цел / фонд")
            .setView(container)
            .setPositiveButton("Запази") { _, _ ->
                val title = etTitle.text.toString().trim()
                val isAccumulative = cbAccumulative.isChecked
                val target = etTarget.text.toString().toDoubleOrNull() ?: 0.0

                val isValid = FinanceLogic.isValidNewGoal(title, target, isAccumulative)
                if (isValid) {
                    viewModel.insertGoal(
                        Goal(
                            title = title,
                            targetAmount = target,
                            currentAmount = 0.0,
                            isCompleted = false,
                            isAccumulative = isAccumulative
                        )
                    )
                }
            }
            .setNegativeButton("Отказ", null)
            .show()
    }

    private fun showDeleteGoalConfirmationDialog(goal: Goal) {
        AlertDialog.Builder(this)
            .setTitle("Изтриване на цел")
            .setMessage("Сигурни ли сте, че искате да изтриете „${goal.title}“?")
            .setPositiveButton("Изтрий") { _, _ -> viewModel.deleteGoal(goal) }
            .setNegativeButton("Отказ", null)
            .show()
    }

    private fun showGoalOptionsDialog(goal: Goal) {
        val options = arrayOf(
            "Промени целевата сума",
            "Нулирай натрупаната сума",
            "Изтрий"
        )

        AlertDialog.Builder(this)
            .setTitle(goal.title)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showUpdateGoalTargetDialog(goal)
                    1 -> viewModel.updateGoal(goal.copy(currentAmount = 0.0, isCompleted = false))
                    2 -> showDeleteGoalConfirmationDialog(goal)
                }
            }
            .setNegativeButton("Отказ", null)
            .show()
    }

    private fun showUpdateGoalTargetDialog(goal: Goal) {
        val etNewTarget = EditText(this).apply {
            hint = "Нова целева сума (0 за без цел)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(goal.targetAmount.toString())
            setPadding(48, 24, 48, 8)
        }

        AlertDialog.Builder(this)
            .setTitle("Целева сума за ${goal.title}")
            .setView(etNewTarget)
            .setPositiveButton("Запази") { _, _ ->
                val newTarget = etNewTarget.text.toString().toDoubleOrNull()
                if (newTarget != null && newTarget >= 0.0) {
                    val completed = FinanceLogic.isGoalCompleted(goal, goal.currentAmount, newTarget)
                    viewModel.updateGoal(goal.copy(targetAmount = newTarget, isCompleted = completed))
                }
            }
            .setNegativeButton("Отказ", null)
            .show()
    }

    private fun showGoalTransferDialog(goal: Goal) {
        val etAmount = EditText(this).apply {
            hint = "Сума (напр. 100.00)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setPadding(48, 24, 48, 8)
        }

        val currentText = String.format(Locale.getDefault(), "%.2f EUR.", goal.currentAmount)

        val message = if (goal.targetAmount > 0.0) {
            val targetText = String.format(Locale.getDefault(), "%.2f EUR.", goal.targetAmount)
            "Налични във фонда: $currentText (Цел: $targetText)"
        } else {
            "Налични във фонда: $currentText"
        }

        val builder = AlertDialog.Builder(this)
            .setTitle(goal.title)
            .setMessage(message)
            .setView(etAmount)
            .setPositiveButton("Внеси (от баланс)") { _, _ ->
                val amount = etAmount.text.toString().toDoubleOrNull()
                if (amount != null && amount > 0.0) {
                    viewModel.depositToGoal(goal, amount)
                }
            }
            .setNeutralButton("Отказ", null)

        if (goal.currentAmount > 0.0) {
            builder.setNegativeButton("Изтегли (към баланс)") { _, _ ->
                val amount = etAmount.text.toString().toDoubleOrNull()
                if (amount != null && amount > 0.0) {
                    viewModel.withdrawFromGoal(goal, amount)
                }
            }
        }

        builder.show()
    }
}