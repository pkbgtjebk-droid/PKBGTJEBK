package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.data.model.AppModule
import com.example.data.model.AppNotification
import com.example.data.model.AuditLog
import com.example.data.model.Budget
import com.example.data.model.CashBankAccount
import com.example.data.model.Department
import com.example.data.model.LedgerTransaction
import com.example.data.model.OrgMember
import com.example.data.model.Organization
import com.example.data.model.PaymentRequest
import com.example.data.model.Project
import com.example.data.model.ReportType
import com.example.domain.ReportEngine
import com.example.domain.ReportExporter
import com.example.domain.ReportFilter
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    language: AppLanguage,
    activeOrg: Organization?,
    accounts: List<CashBankAccount>,
    projects: List<Project>,
    departments: List<Department>,
    budgets: List<Budget>,
    transactions: List<LedgerTransaction>,
    requests: List<PaymentRequest>,
    onMessage: (String) -> Unit
) {
    if (activeOrg == null) {
        EmptyStatePanel(
            icon = Icons.Filled.Assessment,
            title = AppStrings.t(language, "Pilih Organisasi", "Select an Organization"),
            subtitle = AppStrings.t(language, "Laporan keuangan tersedia per organisasi.", "Financial reports are generated per organization.")
        )
        return
    }

    val context = LocalContext.current
    var reportType by remember { mutableStateOf(ReportType.FINANCIAL_SUMMARY) }
    var startDate by remember { mutableStateOf("") }
    var endDate by remember { mutableStateOf("") }
    var selectedProj by remember { mutableStateOf<Project?>(null) }
    var selectedAcc by remember { mutableStateOf<CashBankAccount?>(null) }

    val filter = remember(reportType, startDate, endDate, selectedProj, selectedAcc) {
        ReportFilter(
            reportType = reportType,
            startDate = startDate.trim(),
            endDate = endDate.trim(),
            projectId = selectedProj?.id ?: "",
            accountId = selectedAcc?.id ?: ""
        )
    }

    val generated = remember(activeOrg, filter, language, accounts, projects, departments, budgets, transactions, requests) {
        ReportEngine.buildReport(
            org = activeOrg,
            filter = filter,
            language = language,
            accounts = accounts,
            projects = projects,
            departments = departments,
            budgets = budgets,
            transactions = transactions,
            requests = requests
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard {
                Text(AppStrings.moduleTitle(language, "reports"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportType.entries.forEach { rt ->
                        FilterChip(
                            selected = reportType == rt,
                            onClick = { reportType = rt },
                            label = { Text(AppStrings.reportTitle(language, rt.key)) },
                            modifier = Modifier.testTag("report_chip_${rt.key.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text(AppStrings.t(language, "Dari (YYYY-MM-DD)", "From")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text(AppStrings.t(language, "Sampai (YYYY-MM-DD)", "To")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    DropdownSelector(
                        label = AppStrings.t(language, "Proyek", "Project"),
                        items = listOf<Project?>(null) + projects,
                        selectedItem = selectedProj,
                        itemLabel = { it?.name ?: AppStrings.t(language, "Semua Proyek", "All Projects") },
                        onSelected = { selectedProj = it },
                        modifier = Modifier.weight(1f)
                    )
                    DropdownSelector(
                        label = AppStrings.t(language, "Akun", "Account"),
                        items = listOf<CashBankAccount?>(null) + accounts,
                        selectedItem = selectedAcc,
                        itemLabel = { it?.accountName ?: AppStrings.t(language, "Semua Akun", "All Accounts") },
                        onSelected = { selectedAcc = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val res = ReportExporter.exportPdf(context, generated)
                            if (res.isSuccess) {
                                ReportExporter.shareFile(
                                    context,
                                    res.getOrThrow(),
                                    "application/pdf",
                                    AppStrings.t(language, "Bagikan Laporan PDF", "Share PDF Report")
                                )
                            } else {
                                onMessage(res.exceptionOrNull()?.message ?: "PDF export failed")
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(AppStrings.t(language, "Ekspor PDF", "Export PDF"))
                    }
                    OutlinedButton(
                        onClick = {
                            val res = ReportExporter.exportExcelXlsx(context, generated)
                            if (res.isSuccess) {
                                ReportExporter.shareFile(
                                    context,
                                    res.getOrThrow(),
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    AppStrings.t(language, "Bagikan Laporan Excel", "Share Excel Report")
                                )
                            } else {
                                onMessage(res.exceptionOrNull()?.message ?: "Excel export failed")
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("export_excel_button")
                    ) {
                        Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(AppStrings.t(language, "Ekspor Excel", "Export Excel"))
                    }
                }
            }
        }

        if (generated.summaryCards.isNotEmpty()) {
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    generated.summaryCards.forEach { (k, v) ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(v, style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
            }
        }

        item {
            LedgerCard {
                Text(generated.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(generated.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                if (generated.rows.isEmpty()) {
                    Text(AppStrings.t(language, "Tidak ada data pada filter yang dipilih.", "No records match the selected filters."), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        Row(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(vertical = 8.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            generated.headers.forEach { h ->
                                Text(
                                    text = h,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(120.dp)
                                )
                            }
                        }
                        generated.rows.forEachIndexed { idx, row ->
                            Row(
                                modifier = Modifier
                                    .background(
                                        if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                row.forEach { cell ->
                                    Text(
                                        text = cell,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(120.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AuditTrailScreen(
    language: AppLanguage,
    logs: List<AuditLog>
) {
    var search by remember { mutableStateOf("") }
    val filtered = logs.filter {
        search.isBlank() || it.action.contains(search, true) || it.actorName.contains(search, true) || it.summary.contains(search, true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LedgerCard {
                Text(AppStrings.moduleTitle(language, "audit"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    AppStrings.t(language, "Rekam jejak permanen seluruh perubahan, verifikasi, dan pembayaran.", "Immutable record of every change, approval, and payment."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text(AppStrings.t(language, "Cari aksi, aktor, ringkasan...", "Search action, actor, summary...")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.History,
                    title = AppStrings.t(language, "Belum ada catatan audit", "No audit trail entries"),
                    subtitle = AppStrings.t(language, "Aktivitas organisasi tercatat otomatis di sini.", "Organization activity is recorded here automatically.")
                )
            }
        } else {
            items(filtered, key = { it.id }) { log ->
                LedgerCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(label = log.action, statusKey = "INTERNAL_TRANSFER")
                        Text(
                            log.createdAt?.toDate()?.let { com.example.core.util.Formatters.formatDateTime(it) } ?: "-",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(log.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        "${log.actorName} (${AppStrings.roleLabel(language, log.actorRole)}) • ${log.entityType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (log.previousState.isNotBlank() || log.newState.isNotBlank()) {
                        Text(
                            "${log.previousState.ifBlank { "INIT" }} → ${log.newState}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    language: AppLanguage,
    currentUid: String,
    activeMember: OrgMember?,
    notifications: List<AppNotification>,
    onMarkReadAndNavigate: (AppNotification) -> Unit
) {
    val myRole = activeMember?.role ?: ""
    val relevant = notifications.filter { notif ->
        notif.targetUid == currentUid || notif.targetRoles.contains(myRole) || (notif.targetUid == null && notif.targetRoles.isEmpty())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LedgerCard {
                Text(AppStrings.moduleTitle(language, "notifications"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    AppStrings.t(language, "Pemberitahuan pengajuan, persetujuan, dan pembayaran kas.", "Updates on payment requests, approvals, and disbursements."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (relevant.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Notifications,
                    title = AppStrings.t(language, "Tidak ada notifikasi", "No notifications"),
                    subtitle = AppStrings.t(language, "Semua informasi alur kas Anda sudah terbaca.", "You're all caught up on cash flow updates.")
                )
            }
        } else {
            items(relevant, key = { it.id }) { notif ->
                val unread = !notif.readByUids.contains(currentUid)
                LedgerCard(onClick = { onMarkReadAndNavigate(notif) }) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (unread) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (language == AppLanguage.ID) notif.titleId else notif.titleEn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (language == AppLanguage.ID) notif.bodyId else notif.bodyEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
