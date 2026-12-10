package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.core.util.Formatters
import com.example.data.model.AccountType
import com.example.data.model.Budget
import com.example.data.model.CashBankAccount
import com.example.data.model.CashOutVoucher
import com.example.data.model.Department
import com.example.data.model.LedgerTransaction
import com.example.data.model.Project
import com.example.data.model.TransactionType
import com.example.ui.components.AttachmentPickerRow
import com.example.ui.components.BudgetUtilizationBar
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LedgerCard
import com.example.ui.components.ReceiptImageDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.InfoIndigo
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WarningAmber

@Composable
fun AccountsScreen(
    language: AppLanguage,
    accounts: List<CashBankAccount>,
    canManageFinance: Boolean,
    onCreateAccount: (AccountType, String, String, String, Long) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    val totalCash = accounts.filter { it.accountType == AccountType.CASH.name }.sumOf { it.currentBalance }
    val totalBank = accounts.filter { it.accountType == AccountType.BANK.name }.sumOf { it.currentBalance }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(AppStrings.moduleTitle(language, "accounts"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Kas: ${Formatters.formatIdr(totalCash)} • Bank: ${Formatters.formatIdr(totalBank)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canManageFinance) {
                        Button(onClick = { showCreate = true }, modifier = Modifier.testTag("create_account_button")) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(AppStrings.t(language, "Akun", "Account"))
                        }
                    }
                }
            }
        }

        if (accounts.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.AccountBalance,
                    title = AppStrings.t(language, "Belum ada akun kas atau bank", "No cash or bank accounts yet"),
                    subtitle = AppStrings.t(language, "Bendahara dapat menambahkan akun kas tunai dan rekening bank organisasi.", "Treasurer can add cash registers and bank accounts.")
                )
            }
        } else {
            items(accounts, key = { it.id }) { acc ->
                LedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusPill(label = acc.accountType, statusKey = "INTERNAL_TRANSFER")
                                Text(acc.accountName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            if (acc.bankName.isNotBlank() || acc.accountNumber.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("${acc.bankName} ${acc.accountNumber}".trim(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                "${AppStrings.t(language, "Saldo Awal:", "Opening:")} ${Formatters.formatIdr(acc.openingBalance)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Formatters.formatIdr(acc.currentBalance),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        var type by remember { mutableStateOf(AccountType.BANK) }
        var name by remember { mutableStateOf("") }
        var number by remember { mutableStateOf("") }
        var bank by remember { mutableStateOf("") }
        var balanceText by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(AppStrings.t(language, "Tambah Akun Kas / Bank", "Add Cash / Bank Account")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelector(
                        label = AppStrings.t(language, "Tipe Akun", "Account Type"),
                        items = AccountType.entries,
                        selectedItem = type,
                        itemLabel = { it.name },
                        onSelected = { type = it }
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(AppStrings.t(language, "Nama Akun", "Account Name")) }, modifier = Modifier.fillMaxWidth())
                    if (type == AccountType.BANK) {
                        OutlinedTextField(value = bank, onValueChange = { bank = it }, label = { Text("Bank") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text(AppStrings.t(language, "Nomor Rekening", "Account Number")) }, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = { balanceText = it.filter { c -> c.isDigit() } },
                        label = { Text(AppStrings.t(language, "Saldo Awal (IDR)", "Opening Balance (IDR)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateAccount(type, name, number, bank, balanceText.toLongOrNull() ?: 0L)
                        showCreate = false
                    },
                    enabled = name.trim().length >= 2
                ) { Text(AppStrings.t(language, "Simpan", "Save")) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(AppStrings.t(language, "Batal", "Cancel")) } }
        )
    }
}

@Composable
fun TransactionsScreen(
    language: AppLanguage,
    initialType: TransactionType,
    transactions: List<LedgerTransaction>,
    accounts: List<CashBankAccount>,
    projects: List<Project>,
    departments: List<Department>,
    canManageFinance: Boolean,
    onRecordTransaction: (TransactionType, String, String?, Long, String, String, String, String, String, String?, String?) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var selectedTypeFilter by remember(initialType) { mutableStateOf<TransactionType?>(initialType) }
    var search by remember { mutableStateOf("") }
    var previewAttachment by remember { mutableStateOf<Pair<String, String>?>(null) }

    val accountMap = accounts.associateBy { it.id }
    val filtered = transactions.filter { tx ->
        val typeOk = selectedTypeFilter == null || tx.type == selectedTypeFilter!!.name
        val searchOk = search.isBlank() || tx.description.contains(search, true) ||
            tx.transactionNumber.contains(search, true) || tx.category.contains(search, true)
        typeOk && searchOk
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (initialType == TransactionType.INCOME) AppStrings.moduleTitle(language, "income")
                            else AppStrings.moduleTitle(language, "expenses"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            AppStrings.t(language, "Termasuk transfer antar akun tanpa hitung ganda", "Includes internal transfers without double-counting"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canManageFinance && accounts.isNotEmpty()) {
                        Button(onClick = { showCreate = true }, modifier = Modifier.testTag("record_transaction_button")) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(AppStrings.t(language, "Catat", "Record"))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text(AppStrings.t(language, "Cari nomor, kategori, deskripsi...", "Search number, category, description...")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedTypeFilter == null, onClick = { selectedTypeFilter = null }, label = { Text(AppStrings.t(language, "Semua", "All")) })
                    FilterChip(selected = selectedTypeFilter == TransactionType.INCOME, onClick = { selectedTypeFilter = TransactionType.INCOME }, label = { Text("INCOME") })
                    FilterChip(selected = selectedTypeFilter == TransactionType.EXPENSE, onClick = { selectedTypeFilter = TransactionType.EXPENSE }, label = { Text("EXPENSE") })
                    FilterChip(selected = selectedTypeFilter == TransactionType.INTERNAL_TRANSFER, onClick = { selectedTypeFilter = TransactionType.INTERNAL_TRANSFER }, label = { Text("TRANSFER") })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.SwapHoriz,
                    title = AppStrings.t(language, "Belum ada transaksi", "No transactions yet"),
                    subtitle = AppStrings.t(language, "Catat pemasukan, pengeluaran, atau transfer internal antar akun.", "Record income, expenses, or internal transfers between accounts.")
                )
            }
        } else {
            items(filtered, key = { it.id }) { tx ->
                val color = when (tx.type) {
                    TransactionType.INCOME.name -> IncomeGreen
                    TransactionType.EXPENSE.name -> ExpenseRed
                    else -> InfoIndigo
                }
                LedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tx.transactionNumber, style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
                                StatusPill(label = tx.type, statusKey = tx.type)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(tx.description, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            val accLabel = if (tx.type == TransactionType.INTERNAL_TRANSFER.name) {
                                "${accountMap[tx.accountId]?.accountName ?: tx.accountId} → ${accountMap[tx.destinationAccountId]?.accountName ?: tx.destinationAccountId}"
                            } else {
                                accountMap[tx.accountId]?.accountName ?: tx.accountId
                            }
                            Text("${tx.transactionDate} • ${tx.category} • $accLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!tx.attachmentBase64.isNullOrBlank()) {
                                IconButton(onClick = { previewAttachment = (tx.attachmentName ?: tx.transactionNumber) to tx.attachmentBase64 }) {
                                    Icon(Icons.Filled.Image, contentDescription = "View attachment")
                                }
                            }
                            Text(
                                text = Formatters.formatIdr(tx.amount),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = color
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var txType by remember { mutableStateOf(initialType) }
        var srcAccount by remember { mutableStateOf(accounts.firstOrNull()) }
        var dstAccount by remember { mutableStateOf(accounts.getOrNull(1)) }
        var project by remember { mutableStateOf(projects.firstOrNull()) }
        var dept by remember { mutableStateOf(departments.firstOrNull()) }
        var amountText by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(if (initialType == TransactionType.INCOME) "Donasi / Iuran" else "Operasional") }
        var desc by remember { mutableStateOf("") }
        var date by remember { mutableStateOf(Formatters.formatDate()) }
        var attachB64 by remember { mutableStateOf<String?>(null) }
        var attachName by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(AppStrings.t(language, "Catat Transaksi Keuangan", "Record Financial Transaction")) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        DropdownSelector(
                            label = AppStrings.t(language, "Jenis Transaksi", "Transaction Type"),
                            items = TransactionType.entries,
                            selectedItem = txType,
                            itemLabel = { it.name },
                            onSelected = { txType = it }
                        )
                    }
                    item {
                        DropdownSelector(
                            label = AppStrings.t(language, "Akun Sumber", "Source Account"),
                            items = accounts,
                            selectedItem = srcAccount,
                            itemLabel = { "${it.accountName} (${Formatters.formatIdr(it.currentBalance)})" },
                            onSelected = { srcAccount = it }
                        )
                    }
                    if (txType == TransactionType.INTERNAL_TRANSFER) {
                        item {
                            DropdownSelector(
                                label = AppStrings.t(language, "Akun Tujuan", "Destination Account"),
                                items = accounts.filter { it.id != srcAccount?.id },
                                selectedItem = dstAccount,
                                itemLabel = { "${it.accountName} (${Formatters.formatIdr(it.currentBalance)})" },
                                onSelected = { dstAccount = it }
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                            label = { Text(AppStrings.t(language, "Nominal (IDR)", "Amount (IDR)")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(AppStrings.t(language, "Kategori", "Category")) }, modifier = Modifier.fillMaxWidth())
                    }
                    if (projects.isNotEmpty()) {
                        item {
                            DropdownSelector(label = AppStrings.t(language, "Proyek", "Project"), items = projects, selectedItem = project, itemLabel = { it.name }, onSelected = { project = it })
                        }
                    }
                    if (departments.isNotEmpty()) {
                        item {
                            DropdownSelector(label = AppStrings.t(language, "Bidang", "Department"), items = departments, selectedItem = dept, itemLabel = { it.name }, onSelected = { dept = it })
                        }
                    }
                    item { OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text(AppStrings.t(language, "Tanggal (YYYY-MM-DD)", "Date")) }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(AppStrings.t(language, "Keterangan", "Description")) }, modifier = Modifier.fillMaxWidth()) }
                    item {
                        AttachmentPickerRow(language = language, attachmentName = attachName, onPicked = { b64, n -> attachB64 = b64; attachName = n })
                    }
                }
            },
            confirmButton = {
                val amt = amountText.toLongOrNull() ?: 0L
                val transferValid = txType != TransactionType.INTERNAL_TRANSFER || (dstAccount != null && dstAccount?.id != srcAccount?.id)
                Button(
                    onClick = {
                        onRecordTransaction(
                            txType,
                            srcAccount?.id ?: "",
                            if (txType == TransactionType.INTERNAL_TRANSFER) dstAccount?.id else null,
                            amt,
                            category,
                            project?.id ?: "",
                            dept?.id ?: "",
                            desc,
                            date,
                            attachB64,
                            attachName
                        )
                        showCreate = false
                    },
                    enabled = srcAccount != null && amt > 0L && desc.trim().length >= 2 && transferValid
                ) { Text(AppStrings.t(language, "Simpan", "Save")) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(AppStrings.t(language, "Batal", "Cancel")) } }
        )
    }

    previewAttachment?.let { (t, b64) ->
        ReceiptImageDialog(title = t, base64 = b64, onDismiss = { previewAttachment = null })
    }
}

@Composable
fun BudgetsScreen(
    language: AppLanguage,
    budgets: List<Budget>,
    projects: List<Project>,
    departments: List<Department>,
    canManage: Boolean,
    onSaveBudget: (String?, String, String, String, String, String, String, Long, String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<Budget?>(null) }
    val projMap = projects.associateBy { it.id }
    val deptMap = departments.associateBy { it.id }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(AppStrings.moduleTitle(language, "budgets"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            AppStrings.t(language, "Pantau pagu, realisasi, komitmen disetujui, & sisa anggaran", "Track allocation, actuals, unpaid commitments & remaining"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canManage && projects.isNotEmpty() && departments.isNotEmpty()) {
                        Button(onClick = { editingBudget = null; showDialog = true }, modifier = Modifier.testTag("create_budget_button")) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(AppStrings.t(language, "Anggaran", "Budget"))
                        }
                    }
                }
            }
        }

        if (budgets.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.PieChart,
                    title = AppStrings.t(language, "Belum ada anggaran", "No budgets configured"),
                    subtitle = AppStrings.t(language, "Buat proyek & bidang terlebih dahulu lalu tetapkan pagu anggaran per program kerja.", "Create projects & departments first, then allocate budgets per work program.")
                )
            }
        } else {
            items(budgets, key = { it.id }) { b ->
                val projDeptLabel = "${projMap[b.projectId]?.name ?: b.projectId} • ${deptMap[b.departmentId]?.name ?: b.departmentId}"
                val dateRangeLabel = if (b.startDate.isNotBlank() || b.endDate.isNotBlank()) {
                    "${b.startDate.ifBlank { "-" }} → ${b.endDate.ifBlank { "-" }} • "
                } else ""
                LedgerCard(onClick = if (canManage) { { editingBudget = b; showDialog = true } } else null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = b.programName.ifBlank { projDeptLabel },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (b.programName.isNotBlank()) {
                                Text(
                                    text = projDeptLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "$dateRangeLabel${AppStrings.t(language, "Periode:", "Period:")} ${b.period}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (b.notes.isNotBlank()) {
                                Text(
                                    text = b.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "${"%.1f".format(b.utilizationPercent)}%",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = if (b.utilizationPercent >= 100f) ExpenseRed else if (b.utilizationPercent >= 75f) WarningAmber else IncomeGreen
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    BudgetUtilizationBar(b.utilizationPercent)
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(AppStrings.t(language, "Pagu", "Allocated"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatIdr(b.allocatedAmount), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.SemiBold)
                        }
                        Column {
                            Text(AppStrings.t(language, "Realisasi", "Actual"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatIdr(b.actualExpenseAmount), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.SemiBold)
                        }
                        Column {
                            Text(AppStrings.t(language, "Komitmen", "Committed"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatIdr(b.committedAmount), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.SemiBold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(AppStrings.t(language, "Sisa", "Available"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                Formatters.formatIdr(b.remainingAvailable),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = if (b.remainingAvailable < 0L) ExpenseRed else IncomeGreen
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var proj by remember(editingBudget) { mutableStateOf(projects.firstOrNull { it.id == editingBudget?.projectId } ?: projects.firstOrNull()) }
        var dept by remember(editingBudget) { mutableStateOf(departments.firstOrNull { it.id == editingBudget?.departmentId } ?: departments.firstOrNull()) }
        var programName by remember(editingBudget) { mutableStateOf(editingBudget?.programName ?: "") }
        var period by remember(editingBudget) { mutableStateOf(editingBudget?.period ?: Formatters.currentPeriod()) }
        var startDate by remember(editingBudget) {
            mutableStateOf(
                editingBudget?.startDate?.takeIf { it.isNotBlank() }
                    ?: proj?.startDate?.takeIf { it.isNotBlank() }
                    ?: Formatters.formatDate()
            )
        }
        var endDate by remember(editingBudget) {
            mutableStateOf(
                editingBudget?.endDate?.takeIf { it.isNotBlank() }
                    ?: proj?.endDate?.takeIf { it.isNotBlank() }
                    ?: "2026-12-31"
            )
        }
        var amountText by remember(editingBudget) { mutableStateOf(editingBudget?.allocatedAmount?.toString() ?: "") }
        var notes by remember(editingBudget) { mutableStateOf(editingBudget?.notes ?: "") }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(AppStrings.t(language, if (editingBudget == null) "Alokasi Anggaran Baru" else "Ubah Anggaran", if (editingBudget == null) "Allocate Budget" else "Update Budget")) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = programName,
                        onValueChange = { programName = it },
                        label = { Text(AppStrings.t(language, "Nama Program Kerja", "Work Program Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("budget_program_name_input")
                    )
                    if (editingBudget == null) {
                        DropdownSelector(label = AppStrings.t(language, "Proyek", "Project"), items = projects, selectedItem = proj, itemLabel = { it.name }, onSelected = { proj = it })
                        DropdownSelector(label = AppStrings.t(language, "Bidang", "Department"), items = departments, selectedItem = dept, itemLabel = { it.name }, onSelected = { dept = it })
                    }
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text(AppStrings.t(language, "Tanggal Mulai (YYYY-MM-DD)", "Start Date (YYYY-MM-DD)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("budget_start_date_input")
                    )
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text(AppStrings.t(language, "Tanggal Selesai (YYYY-MM-DD)", "End Date (YYYY-MM-DD)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("budget_end_date_input")
                    )
                    OutlinedTextField(
                        value = period,
                        onValueChange = { period = it },
                        label = { Text(AppStrings.t(language, "Periode (cth: 2026-12)", "Period (e.g. 2026-12)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("budget_period_input")
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                        label = { Text(AppStrings.t(language, "Jumlah Pagu (IDR)", "Allocated Amount (IDR)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("budget_amount_input")
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(AppStrings.t(language, "Catatan", "Notes")) },
                        modifier = Modifier.fillMaxWidth().testTag("budget_notes_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveBudget(
                            editingBudget?.id,
                            proj?.id ?: "",
                            dept?.id ?: "",
                            programName,
                            period,
                            startDate,
                            endDate,
                            amountText.toLongOrNull() ?: 0L,
                            notes
                        )
                        showDialog = false
                    },
                    enabled = proj != null &&
                        dept != null &&
                        programName.trim().length >= 2 &&
                        startDate.trim().length >= 8 &&
                        endDate.trim().length >= 8 &&
                        period.trim().length >= 4 &&
                        (amountText.toLongOrNull() ?: 0L) > 0L,
                    modifier = Modifier.testTag("confirm_save_budget")
                ) { Text(AppStrings.t(language, "Simpan", "Save")) }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text(AppStrings.t(language, "Batal", "Cancel")) } }
        )
    }
}

@Composable
fun CashBookScreen(
    language: AppLanguage,
    accounts: List<CashBankAccount>,
    transactions: List<LedgerTransaction>,
    vouchers: List<CashOutVoucher>
) {
    var selectedAccount by remember { mutableStateOf<CashBankAccount?>(null) }
    var showVouchersTab by remember { mutableStateOf(false) }
    var selectedVoucher by remember { mutableStateOf<CashOutVoucher?>(null) }
    val accountMap = accounts.associateBy { it.id }

    val filteredTx = transactions.filter { tx ->
        selectedAccount == null || tx.accountId == selectedAccount!!.id || tx.destinationAccountId == selectedAccount!!.id
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard {
                Text(AppStrings.moduleTitle(language, "cashbook"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showVouchersTab,
                        onClick = { showVouchersTab = false },
                        label = { Text(AppStrings.t(language, "Mutasi Kas (${filteredTx.size})", "Ledger (${filteredTx.size})")) }
                    )
                    FilterChip(
                        selected = showVouchersTab,
                        onClick = { showVouchersTab = true },
                        label = { Text(AppStrings.t(language, "Voucher Kas Keluar (${vouchers.size})", "Cash-Out Vouchers (${vouchers.size})")) }
                    )
                }
                if (!showVouchersTab && accounts.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    DropdownSelector(
                        label = AppStrings.t(language, "Filter Akun", "Filter Account"),
                        items = listOf<CashBankAccount?>(null) + accounts,
                        selectedItem = selectedAccount,
                        itemLabel = { it?.accountName ?: AppStrings.t(language, "Semua Akun", "All Accounts") },
                        onSelected = { selectedAccount = it }
                    )
                }
            }
        }

        if (!showVouchersTab) {
            if (filteredTx.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.Book,
                        title = AppStrings.t(language, "Buku Kas kosong", "Cash Book is empty"),
                        subtitle = AppStrings.t(language, "Mutasi pemasukan, pengeluaran, dan pembayaran voucher akan tercatat di sini.", "Income, expenses, and voucher disbursements appear here.")
                    )
                }
            } else {
                items(filteredTx, key = { it.id }) { tx ->
                    val sign = if (tx.type == TransactionType.INCOME.name) "+" else if (tx.type == TransactionType.EXPENSE.name) "-" else "⇄"
                    val color = if (tx.type == TransactionType.INCOME.name) IncomeGreen else if (tx.type == TransactionType.EXPENSE.name) ExpenseRed else InfoIndigo
                    LedgerCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${tx.transactionNumber} • ${tx.transactionDate}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
                                Text(tx.description, style = MaterialTheme.typography.bodyMedium)
                                Text(accountMap[tx.accountId]?.accountName ?: tx.accountId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "$sign ${Formatters.formatIdr(tx.amount)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = color
                            )
                        }
                    }
                }
            }
        } else {
            if (vouchers.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.Receipt,
                        title = AppStrings.t(language, "Belum ada Voucher Kas Keluar", "No Cash-Out Vouchers yet"),
                        subtitle = AppStrings.t(language, "Voucher diterbitkan otomatis setelah Bendahara mengonfirmasi pembayaran pengajuan yang disetujui.", "Vouchers are generated automatically after Treasurer confirms payment.")
                    )
                }
            } else {
                items(vouchers, key = { it.id }) { vcr ->
                    LedgerCard(onClick = { selectedVoucher = vcr }) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(vcr.voucherNumber, style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
                                Text("${vcr.payee} • ${vcr.requestNumber}", style = MaterialTheme.typography.bodyMedium)
                                Text("${vcr.issuedDate} • ${vcr.accountName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(Formatters.formatIdr(vcr.amount), style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold, color = ExpenseRed)
                        }
                    }
                }
            }
        }
    }

    selectedVoucher?.let { vcr ->
        AlertDialog(
            onDismissRequest = { selectedVoucher = null },
            title = { Text("Voucher Kas Keluar • ${vcr.voucherNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${AppStrings.t(language, "No. Pengajuan:", "Request No:")} ${vcr.requestNumber}")
                    Text("${AppStrings.t(language, "Penerima:", "Payee:")} ${vcr.payee}")
                    Text("${AppStrings.t(language, "Akun Sumber:", "Account:")} ${vcr.accountName}")
                    Text("${AppStrings.t(language, "Tanggal Terbit:", "Issued Date:")} ${vcr.issuedDate}")
                    Text("${AppStrings.t(language, "Nominal:", "Amount:")} ${Formatters.formatIdr(vcr.amount)}", fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = { TextButton(onClick = { selectedVoucher = null }) { Text("OK") } }
        )
    }
}
