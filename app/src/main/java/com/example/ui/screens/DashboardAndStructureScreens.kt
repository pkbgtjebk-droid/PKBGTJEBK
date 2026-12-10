package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.data.local.OfflineQueueEntity
import com.example.data.model.AppModule
import com.example.data.model.Budget
import com.example.data.model.CashBankAccount
import com.example.data.model.LedgerTransaction
import com.example.data.model.OrgInvite
import com.example.data.model.OrgMember
import com.example.data.model.OrgRole
import com.example.data.model.Organization
import com.example.data.model.PaymentRequest
import com.example.data.model.PaymentRequestStatus
import com.example.data.model.Project
import com.example.data.model.ProjectStatus
import com.example.data.model.TransactionType
import com.example.ui.components.BudgetUtilizationBar
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SummaryKpiCard
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.InfoIndigo
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    language: AppLanguage,
    activeOrg: Organization?,
    activeMember: OrgMember?,
    accounts: List<CashBankAccount>,
    budgets: List<Budget>,
    transactions: List<LedgerTransaction>,
    requests: List<PaymentRequest>,
    offlineQueue: List<OfflineQueueEntity>,
    isWideScreen: Boolean,
    onNavigate: (AppModule) -> Unit,
    onSyncNow: () -> Unit
) {
    if (activeOrg == null) {
        EmptyStatePanel(
            icon = Icons.Filled.Business,
            title = AppStrings.t(language, "Belum Ada Organisasi", "No Organization Selected"),
            subtitle = AppStrings.t(
                language,
                "Buat organisasi baru (maksimal 10 per akun) atau terima undangan untuk mulai mengelola kas.",
                "Create a new organization (max 10 per account) or accept an invitation to begin."
            ),
            actionLabel = AppStrings.t(language, "Kelola Organisasi", "Manage Organizations"),
            onAction = { onNavigate(AppModule.ORGANIZATIONS) }
        )
        return
    }

    val totalBalance = accounts.sumOf { it.currentBalance }
    val totalIncome = transactions.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount }
    val totalExpense = transactions.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
    val awaitingRequests = requests.filter { it.status == PaymentRequestStatus.APPROVED_AWAITING_PAYMENT.name }
    val awaitingAmount = awaitingRequests.sumOf { it.amount }
    val pendingOffline = offlineQueue.count { it.syncStatus == "PENDING" }
    val role = OrgRole.safe(activeMember?.role)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                            text = "${activeOrg.name} (${activeOrg.code})",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = AppStrings.t(
                                language,
                                "Peran aktif: ${AppStrings.roleLabel(language, role.name)} • Mata uang: IDR",
                                "Active role: ${AppStrings.roleLabel(language, role.name)} • Currency: IDR"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(label = AppStrings.roleLabel(language, role.name), statusKey = "ACTIVE")
                }
            }
        }

        if (pendingOffline > 0) {
            item {
                LedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.t(language, "$pendingOffline entri offline menunggu sinkronisasi", "$pendingOffline offline items pending sync"),
                                style = MaterialTheme.typography.titleSmall,
                                color = WarningAmber
                            )
                            Text(
                                text = AppStrings.t(language, "Disinkronkan otomatis saat online tanpa duplikasi.", "Synced safely when online with duplicate prevention."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = onSyncNow, modifier = Modifier.testTag("dashboard_sync_button")) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(AppStrings.t(language, "Sinkronkan", "Sync"))
                        }
                    }
                }
            }
        }

        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                maxItemsInEachRow = if (isWideScreen) 4 else 2
            ) {
                val cardMod = if (isWideScreen) Modifier.weight(1f) else Modifier.fillMaxWidth(0.48f)
                SummaryKpiCard(
                    title = AppStrings.t(language, "Saldo Kas & Bank", "Cash & Bank"),
                    value = Formatters.formatIdr(totalBalance),
                    subtitle = "${accounts.size} ${AppStrings.t(language, "akun aktif", "active accounts")}",
                    icon = Icons.Filled.AccountBalanceWallet,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = cardMod
                )
                SummaryKpiCard(
                    title = AppStrings.t(language, "Total Pemasukan", "Total Income"),
                    value = Formatters.formatIdr(totalIncome),
                    subtitle = AppStrings.t(language, "Transaksi terkonfirmasi", "Confirmed inflows"),
                    icon = Icons.Filled.ArrowDownward,
                    accentColor = IncomeGreen,
                    modifier = cardMod
                )
                SummaryKpiCard(
                    title = AppStrings.t(language, "Total Pengeluaran", "Total Expense"),
                    value = Formatters.formatIdr(totalExpense),
                    subtitle = AppStrings.t(language, "Setelah konfirmasi bayar", "Post-payment confirmed"),
                    icon = Icons.Filled.ArrowUpward,
                    accentColor = ExpenseRed,
                    modifier = cardMod
                )
                SummaryKpiCard(
                    title = AppStrings.t(language, "Menunggu Pembayaran", "Awaiting Payment"),
                    value = Formatters.formatIdr(awaitingAmount),
                    subtitle = "${awaitingRequests.size} ${AppStrings.t(language, "pengajuan disetujui", "approved requests")}",
                    icon = Icons.Filled.HourglassTop,
                    accentColor = InfoIndigo,
                    modifier = cardMod
                )
            }
        }

        item {
            LedgerCard {
                Text(
                    text = AppStrings.t(language, "Aksi Cepat", "Quick Actions"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onNavigate(AppModule.REQUESTS) },
                        modifier = Modifier.testTag("quick_new_request")
                    ) {
                        Icon(Icons.Filled.Assignment, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(AppStrings.t(language, "Pengajuan Dana", "Payment Request"))
                    }
                    if (role == OrgRole.KETUA) {
                        OutlinedButton(onClick = { onNavigate(AppModule.APPROVALS) }) {
                            Text(AppStrings.t(language, "Antrean Persetujuan", "Approval Queue"))
                        }
                    }
                    if (role == OrgRole.BENDAHARA) {
                        OutlinedButton(onClick = { onNavigate(AppModule.INCOME) }) {
                            Text(AppStrings.t(language, "Catat Pemasukan", "Record Income"))
                        }
                        OutlinedButton(onClick = { onNavigate(AppModule.CASHBOOK) }) {
                            Text(AppStrings.t(language, "Buku Kas & Voucher", "Cash Book & Vouchers"))
                        }
                    }
                    OutlinedButton(onClick = { onNavigate(AppModule.REPORTS) }) {
                        Text(AppStrings.t(language, "Laporan PDF/Excel", "PDF/Excel Reports"))
                    }
                }
            }
        }

        if (budgets.isNotEmpty()) {
            item {
                val allocated = budgets.sumOf { it.allocatedAmount }
                val actual = budgets.sumOf { it.actualExpenseAmount }
                val committed = budgets.sumOf { it.committedAmount }
                val util = if (allocated <= 0L) 0f else ((actual + committed).toFloat() / allocated) * 100f
                LedgerCard(onClick = { onNavigate(AppModule.BUDGETS) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = AppStrings.t(language, "Utilisasi Anggaran Organisasi", "Organization Budget Utilization"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${"%.1f".format(util)}%",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    BudgetUtilizationBar(util)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = AppStrings.t(
                            language,
                            "Pagu: ${Formatters.formatIdr(allocated)} • Realisasi: ${Formatters.formatIdr(actual)} • Sisa: ${Formatters.formatIdr(allocated - actual - committed)}",
                            "Allocated: ${Formatters.formatIdr(allocated)} • Actual: ${Formatters.formatIdr(actual)} • Remaining: ${Formatters.formatIdr(allocated - actual - committed)}"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text(
                text = AppStrings.t(language, "Pengajuan Dana Terbaru", "Recent Payment Requests"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (requests.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Assignment,
                    title = AppStrings.t(language, "Belum ada pengajuan dana", "No payment requests yet"),
                    subtitle = AppStrings.t(
                        language,
                        "Buat pengajuan dana baru untuk memulai alur verifikasi Bendahara & persetujuan Ketua.",
                        "Create a new payment request to start Treasurer review and Chairperson approval."
                    ),
                    actionLabel = AppStrings.t(language, "Buka Pengajuan Dana", "Open Requests"),
                    onAction = { onNavigate(AppModule.REQUESTS) }
                )
            }
        } else {
            items(requests.take(5), key = { it.id }) { req ->
                LedgerCard(onClick = { onNavigate(AppModule.REQUESTS) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${req.requestNumber} • ${req.payee}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = req.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.formatIdr(req.amount),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusPill(label = AppStrings.statusLabel(language, req.status), statusKey = req.status)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrganizationsScreen(
    language: AppLanguage,
    organizations: List<Organization>,
    activeOrg: Organization?,
    adminOrgIds: Set<String>,
    pendingInvites: List<OrgInvite>,
    onSelectOrg: (String) -> Unit,
    onCreateOrg: (String, String, String, OrgRole) -> Unit,
    onUpdateOrg: (Organization, String, String, String) -> Unit,
    onAcceptInvite: (OrgInvite) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingOrg by remember { mutableStateOf<Organization?>(null) }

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
                            text = AppStrings.t(language, "Manajemen Organisasi", "Organization Management"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = AppStrings.t(
                                language,
                                "${organizations.size} / 10 organisasi digunakan pada akun ini",
                                "${organizations.size} / 10 organizations used on this account"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showCreateDialog = true },
                        enabled = organizations.size < 10,
                        modifier = Modifier.testTag("create_org_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.t(language, "Buat Baru", "Create"))
                    }
                }
            }
        }

        if (pendingInvites.isNotEmpty()) {
            item {
                Text(
                    text = AppStrings.t(language, "Undangan Masuk", "Pending Invitations"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(pendingInvites, key = { it.id }) { inv ->
                LedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${inv.orgName} (${inv.orgCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${AppStrings.t(language, "Peran:", "Role:")} ${AppStrings.roleLabel(language, inv.role)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onAcceptInvite(inv) },
                            enabled = organizations.size < 10,
                            modifier = Modifier.testTag("accept_invite_${inv.id}")
                        ) {
                            Text(AppStrings.t(language, "Gabung", "Join"))
                        }
                    }
                }
            }
        }

        if (organizations.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Business,
                    title = AppStrings.t(language, "Belum Ada Organisasi", "No Organizations Yet"),
                    subtitle = AppStrings.t(
                        language,
                        "Setiap organisasi memiliki pengguna, bidang, proyek, dan buku kas yang terisolasi.",
                        "Each organization maintains isolated users, departments, projects, and ledgers."
                    ),
                    actionLabel = AppStrings.t(language, "Buat Organisasi Pertama", "Create First Organization"),
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(organizations, key = { it.id }) { org ->
                val isSelected = org.id == activeOrg?.id
                val canEditThisOrg = org.id in adminOrgIds
                LedgerCard(onClick = { onSelectOrg(org.id) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(org.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                StatusPill(label = org.code, statusKey = if (isSelected) "ACTIVE" else "DRAFT")
                            }
                            if (org.description.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(org.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = AppStrings.t(language, "${org.memberUids.size} anggota • Mata uang IDR", "${org.memberUids.size} members • Currency IDR"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (canEditThisOrg) {
                                IconButton(
                                    onClick = { editingOrg = org },
                                    modifier = Modifier.testTag("edit_org_${org.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = AppStrings.t(language, "Ubah organisasi ${org.name}", "Edit organization ${org.name}"),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(Icons.Filled.Check, contentDescription = "Active", tint = MaterialTheme.colorScheme.primary)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Switch")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(OrgRole.BENDAHARA) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(AppStrings.t(language, "Buat Organisasi Baru", "Create Organization")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(AppStrings.t(language, "Nama Organisasi", "Organization Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("org_name_input")
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase().take(12) },
                        label = { Text(AppStrings.t(language, "Kode Singkat (cth: YNS)", "Short Code (e.g., YNS)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("org_code_input")
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(AppStrings.t(language, "Deskripsi", "Description")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownSelector(
                        label = AppStrings.t(language, "Peran Awal Anda", "Your Initial Role"),
                        items = listOf(OrgRole.BENDAHARA, OrgRole.KETUA),
                        selectedItem = role,
                        itemLabel = { AppStrings.roleLabel(language, it.name) },
                        onSelected = { role = it },
                        testTag = "org_role_selector"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateOrg(name, code, desc, role)
                        showCreateDialog = false
                    },
                    enabled = name.trim().length >= 2 && code.trim().length >= 2,
                    modifier = Modifier.testTag("confirm_create_org")
                ) {
                    Text(AppStrings.t(language, "Simpan", "Save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(AppStrings.t(language, "Batal", "Cancel"))
                }
            }
        )
    }

    editingOrg?.let { org ->
        var name by remember(org.id) { mutableStateOf(org.name) }
        var code by remember(org.id) { mutableStateOf(org.code) }
        var desc by remember(org.id) { mutableStateOf(org.description) }

        AlertDialog(
            onDismissRequest = { editingOrg = null },
            title = { Text(AppStrings.t(language, "Ubah Organisasi", "Edit Organization")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(AppStrings.t(language, "Nama Organisasi", "Organization Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_org_name_input")
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase().take(12) },
                        label = { Text(AppStrings.t(language, "Kode Singkat (cth: YNS)", "Short Code")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_org_code_input")
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(AppStrings.t(language, "Deskripsi", "Description")) },
                        modifier = Modifier.fillMaxWidth().testTag("edit_org_desc_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateOrg(org, name, code, desc)
                        editingOrg = null
                    },
                    enabled = name.trim().length >= 2 && code.trim().length >= 2,
                    modifier = Modifier.testTag("confirm_edit_org")
                ) {
                    Text(AppStrings.t(language, "Simpan", "Save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingOrg = null }) {
                    Text(AppStrings.t(language, "Batal", "Cancel"))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectsScreen(
    language: AppLanguage,
    projects: List<Project>,
    canManage: Boolean,
    onCreateProject: (String, String, String, String, String, Long) -> Unit,
    onUpdateProject: (Project, String, String, String, String, String, ProjectStatus, Long) -> Unit,
    onDeleteProject: (Project) -> Unit,
    onUpdateStatus: (Project, ProjectStatus) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<Project?>(null) }
    var deletingProject by remember { mutableStateOf<Project?>(null) }
    var search by remember { mutableStateOf("") }
    val filtered = projects.filter {
        search.isBlank() || it.name.contains(search, true) || it.code.contains(search, true)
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
                        Text(AppStrings.moduleTitle(language, "projects"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${projects.size} ${AppStrings.t(language, "proyek terdaftar", "projects registered")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (canManage) {
                        Button(onClick = { showDialog = true }, modifier = Modifier.testTag("create_project_button")) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(AppStrings.t(language, "Proyek", "Project"))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text(AppStrings.t(language, "Cari proyek...", "Search projects...")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Folder,
                    title = AppStrings.t(language, "Belum ada proyek", "No projects yet"),
                    subtitle = AppStrings.t(language, "Buat proyek untuk mengelompokkan anggaran, pengajuan dana, dan laporan.", "Create projects to organize budgets, payment requests, and reports.")
                )
            }
        } else {
            items(filtered, key = { it.id }) { project ->
                LedgerCard(onClick = if (canManage) { { editingProject = project } } else null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${project.code} • ${project.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("${project.startDate} → ${project.endDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (project.description.isNotBlank()) {
                                Text(project.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Formatters.formatIdr(project.totalBudget), style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            StatusPill(label = project.status, statusKey = project.status)
                        }
                    }
                    if (canManage) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ProjectStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = project.status == st.name,
                                        onClick = { onUpdateStatus(project, st) },
                                        label = { Text(st.name) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { editingProject = project },
                                    modifier = Modifier.testTag("edit_project_${project.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = AppStrings.t(language, "Ubah proyek ${project.name}", "Edit project ${project.name}"),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { deletingProject = project },
                                    modifier = Modifier.testTag("delete_project_${project.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = AppStrings.t(language, "Hapus proyek ${project.name}", "Delete project ${project.name}"),
                                        tint = ExpenseRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var startDate by remember { mutableStateOf(Formatters.formatDate()) }
        var endDate by remember { mutableStateOf("2026-12-31") }
        var budgetText by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(AppStrings.t(language, "Tambah Proyek", "Add Project")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(AppStrings.t(language, "Nama Proyek", "Project Name")) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = code, onValueChange = { code = it.uppercase().take(12) }, label = { Text(AppStrings.t(language, "Kode (cth: PRJ-01)", "Code")) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text(AppStrings.t(language, "Tanggal Mulai (YYYY-MM-DD)", "Start Date")) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = endDate, onValueChange = { endDate = it }, label = { Text(AppStrings.t(language, "Tanggal Selesai (YYYY-MM-DD)", "End Date")) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(AppStrings.t(language, "Target Anggaran (IDR)", "Target Budget (IDR)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(AppStrings.t(language, "Deskripsi", "Description")) }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateProject(name, code, desc, startDate, endDate, budgetText.toLongOrNull() ?: 0L)
                        showDialog = false
                    },
                    enabled = name.trim().length >= 2 && code.trim().length >= 2
                ) { Text(AppStrings.t(language, "Simpan", "Save")) }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text(AppStrings.t(language, "Batal", "Cancel")) } }
        )
    }

    editingProject?.let { proj ->
        var name by remember(proj.id) { mutableStateOf(proj.name) }
        var code by remember(proj.id) { mutableStateOf(proj.code) }
        var desc by remember(proj.id) { mutableStateOf(proj.description) }
        var startDate by remember(proj.id) { mutableStateOf(proj.startDate) }
        var endDate by remember(proj.id) { mutableStateOf(proj.endDate) }
        var budgetText by remember(proj.id) { mutableStateOf(proj.totalBudget.toString()) }
        var status by remember(proj.id) {
            mutableStateOf(ProjectStatus.entries.firstOrNull { it.name == proj.status } ?: ProjectStatus.ACTIVE)
        }

        AlertDialog(
            onDismissRequest = { editingProject = null },
            title = { Text(AppStrings.t(language, "Ubah Proyek", "Edit Project")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(AppStrings.t(language, "Nama Proyek", "Project Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_project_name_input")
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase().take(12) },
                        label = { Text(AppStrings.t(language, "Kode (cth: PRJ-01)", "Code")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_project_code_input")
                    )
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text(AppStrings.t(language, "Tanggal Mulai (YYYY-MM-DD)", "Start Date")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_project_start_input")
                    )
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text(AppStrings.t(language, "Tanggal Selesai (YYYY-MM-DD)", "End Date")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_project_end_input")
                    )
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(AppStrings.t(language, "Target Anggaran (IDR)", "Target Budget (IDR)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_project_budget_input")
                    )
                    DropdownSelector(
                        label = AppStrings.t(language, "Status Proyek", "Project Status"),
                        items = ProjectStatus.entries,
                        selectedItem = status,
                        itemLabel = { it.name },
                        onSelected = { status = it },
                        testTag = "edit_project_status_selector"
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(AppStrings.t(language, "Deskripsi", "Description")) },
                        modifier = Modifier.fillMaxWidth().testTag("edit_project_desc_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProject(
                            proj,
                            name,
                            code,
                            desc,
                            startDate,
                            endDate,
                            status,
                            budgetText.toLongOrNull() ?: 0L
                        )
                        editingProject = null
                    },
                    enabled = name.trim().length >= 2 && code.trim().length >= 2 &&
                        startDate.trim().length >= 8 && endDate.trim().length >= 8,
                    modifier = Modifier.testTag("confirm_edit_project")
                ) { Text(AppStrings.t(language, "Simpan", "Save")) }
            },
            dismissButton = {
                TextButton(onClick = { editingProject = null }) {
                    Text(AppStrings.t(language, "Batal", "Cancel"))
                }
            }
        )
    }

    deletingProject?.let { proj ->
        AlertDialog(
            onDismissRequest = { deletingProject = null },
            title = { Text(AppStrings.t(language, "Hapus Proyek?", "Delete Project?")) },
            text = {
                Text(
                    AppStrings.t(
                        language,
                        "Yakin ingin menghapus proyek \"${proj.name}\" (${proj.code})? Proyek yang masih dipakai pada anggaran, pengajuan dana, atau transaksi tidak dapat dihapus.",
                        "Are you sure you want to delete project \"${proj.name}\" (${proj.code})? Projects referenced by budgets, payment requests, or transactions cannot be deleted."
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProject(proj)
                        deletingProject = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
                    modifier = Modifier.testTag("confirm_delete_project")
                ) { Text(AppStrings.t(language, "Hapus", "Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { deletingProject = null }) {
                    Text(AppStrings.t(language, "Batal", "Cancel"))
                }
            }
        )
    }
}
