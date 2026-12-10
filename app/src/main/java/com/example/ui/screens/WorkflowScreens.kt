package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.data.model.Budget
import com.example.data.model.CashBankAccount
import com.example.data.model.Department
import com.example.data.model.OrgMember
import com.example.data.model.OrgRole
import com.example.data.model.PaymentRequest
import com.example.data.model.PaymentRequestStatus
import com.example.data.model.Project
import com.example.ui.components.AttachmentPickerRow
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LedgerCard
import com.example.ui.components.OverBudgetWarningBanner
import com.example.ui.components.ReceiptImageDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.InfoIndigo
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg

@Composable
fun PaymentRequestsScreen(
    language: AppLanguage,
    currentUid: String,
    activeMember: OrgMember?,
    requests: List<PaymentRequest>,
    projects: List<Project>,
    departments: List<Department>,
    budgets: List<Budget>,
    accounts: List<CashBankAccount>,
    isOnline: Boolean,
    onSubmitRequest: (String, String, String, String, String, Long, String, String?, String?, Boolean) -> Unit,
    onResubmitRequest: (PaymentRequest, String, String, String, String, String, Long, String, String?, String?) -> Unit,
    onTreasurerReview: (PaymentRequest, Boolean, String) -> Unit,
    onChairpersonDecide: (PaymentRequest, Boolean, String) -> Unit,
    onConfirmPayment: (PaymentRequest, String, String?, String?) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<PaymentRequestStatus?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingRequest by remember { mutableStateOf<PaymentRequest?>(null) }
    var detailRequestId by remember { mutableStateOf<String?>(null) }
    var payingRequest by remember { mutableStateOf<PaymentRequest?>(null) }
    var previewImage by remember { mutableStateOf<Pair<String, String>?>(null) }

    val projMap = projects.associateBy { it.id }
    val deptMap = departments.associateBy { it.id }
    val role = OrgRole.safe(activeMember?.role)
    val detailRequest = detailRequestId?.let { id -> requests.firstOrNull { it.id == id } }

    val filtered = requests.filter { req ->
        val statusOk = statusFilter == null || req.status == statusFilter!!.name
        val searchOk = search.isBlank() || req.requestNumber.contains(search, true) ||
            req.payee.contains(search, true) || req.description.contains(search, true) ||
            req.requesterName.contains(search, true)
        statusOk && searchOk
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
                        Text(AppStrings.moduleTitle(language, "requests"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            AppStrings.t(
                                language,
                                "Alur 9 langkah: Pengajuan → Verifikasi Bendahara → Persetujuan Ketua → Bayar & Voucher",
                                "9-step workflow: Request → Treasurer Review → Chairperson Approval → Pay & Voucher"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { editingRequest = null; showCreateDialog = true },
                        enabled = projects.isNotEmpty() && departments.isNotEmpty(),
                        modifier = Modifier.testTag("create_request_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.t(language, "Ajukan", "New"))
                    }
                }
                if (projects.isEmpty() || departments.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        AppStrings.t(language, "Tambahkan Proyek dan Bidang terlebih dahulu untuk membuat pengajuan.", "Create Projects and Departments first before submitting requests."),
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningAmber
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text(AppStrings.t(language, "Cari no. pengajuan, penerima, pemohon...", "Search request no., payee, requester...")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("search_requests_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text(AppStrings.t(language, "Semua (${requests.size})", "All (${requests.size})")) }
                    )
                    PaymentRequestStatus.entries.forEach { st ->
                        val count = requests.count { it.status == st.name }
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = st },
                            label = { Text("${AppStrings.statusLabel(language, st.name)} ($count)") }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Assignment,
                    title = AppStrings.t(language, "Belum ada pengajuan dana", "No payment requests found"),
                    subtitle = AppStrings.t(
                        language,
                        "Pengajuan dana yang dibuat anggota/kepala bidang akan muncul di sini sesuai hak akses peran.",
                        "Submitted payment requests appear here scoped by your organization role."
                    )
                )
            }
        } else {
            items(filtered, key = { it.id }) { req ->
                LedgerCard(
                    onClick = { detailRequestId = req.id },
                    modifier = Modifier.testTag("request_card_${req.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.requestNumber, style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(req.payee, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${projMap[req.projectId]?.name ?: "-"} • ${deptMap[req.departmentId]?.name ?: "-"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "${req.requesterName} • ${req.requestedPaymentDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                Formatters.formatIdr(req.amount),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusPill(label = AppStrings.statusLabel(language, req.status), statusKey = req.status)
                        }
                    }
                    if (req.status == PaymentRequestStatus.APPROVED_AWAITING_PAYMENT.name && role == OrgRole.BENDAHARA) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { payingRequest = req },
                            enabled = isOnline && accounts.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().testTag("pay_button_${req.id}")
                        ) {
                            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(AppStrings.t(language, "Konfirmasi Pembayaran & Buat Voucher", "Confirm Payment & Generate Voucher"))
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PaymentRequestFormDialog(
            language = language,
            existing = editingRequest,
            projects = projects,
            departments = departments,
            budgets = budgets,
            defaultDeptId = activeMember?.departmentId,
            onDismiss = { showCreateDialog = false },
            onSubmit = { pId, dId, payee, cat, desc, amt, date, b64, name, asDraft ->
                val target = editingRequest
                if (target == null) {
                    onSubmitRequest(pId, dId, payee, cat, desc, amt, date, b64, name, asDraft)
                } else {
                    onResubmitRequest(target, pId, dId, payee, cat, desc, amt, date, b64, name)
                }
                showCreateDialog = false
            }
        )
    }

    detailRequest?.let { req ->
        PaymentRequestDetailDialog(
            language = language,
            request = req,
            currentUid = currentUid,
            role = role,
            isOnline = isOnline,
            hasAccounts = accounts.isNotEmpty(),
            projectName = projMap[req.projectId]?.name ?: req.projectId,
            deptName = deptMap[req.departmentId]?.name ?: req.departmentId,
            onDismiss = { detailRequestId = null },
            onEditRevise = {
                detailRequestId = null
                editingRequest = req
                showCreateDialog = true
            },
            onTreasurerReview = { forward, comment ->
                onTreasurerReview(req, forward, comment)
                detailRequestId = null
            },
            onChairpersonDecide = { approve, comment ->
                onChairpersonDecide(req, approve, comment)
                detailRequestId = null
            },
            onOpenPayDialog = {
                detailRequestId = null
                payingRequest = req
            },
            onPreviewImage = { title, b64 -> previewImage = title to b64 }
        )
    }

    payingRequest?.let { req ->
        ConfirmPaymentDialog(
            language = language,
            request = req,
            accounts = accounts,
            isOnline = isOnline,
            onDismiss = { payingRequest = null },
            onConfirm = { accId, proofB64, proofName ->
                onConfirmPayment(req, accId, proofB64, proofName)
                payingRequest = null
            }
        )
    }

    previewImage?.let { (title, b64) ->
        ReceiptImageDialog(title = title, base64 = b64, onDismiss = { previewImage = null })
    }
}

@Composable
private fun PaymentRequestFormDialog(
    language: AppLanguage,
    existing: PaymentRequest?,
    projects: List<Project>,
    departments: List<Department>,
    budgets: List<Budget>,
    defaultDeptId: String?,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, Long, String, String?, String?, Boolean) -> Unit
) {
    var selectedProj by remember(existing) { mutableStateOf(projects.firstOrNull { it.id == existing?.projectId } ?: projects.firstOrNull()) }
    var selectedDept by remember(existing) {
        mutableStateOf(
            departments.firstOrNull { it.id == (existing?.departmentId ?: defaultDeptId) } ?: departments.firstOrNull()
        )
    }
    var payee by remember(existing) { mutableStateOf(existing?.payee ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.category ?: "Operasional Kegiatan") }
    var amountText by remember(existing) { mutableStateOf(existing?.amount?.toString() ?: "") }
    var date by remember(existing) { mutableStateOf(existing?.requestedPaymentDate ?: Formatters.formatDate()) }
    var desc by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var attachB64 by remember(existing) { mutableStateOf(existing?.attachmentBase64) }
    var attachName by remember(existing) { mutableStateOf(existing?.attachmentName) }

    val amount = amountText.toLongOrNull() ?: 0L
    val matchingBudget = budgets.firstOrNull { it.projectId == selectedProj?.id && it.departmentId == selectedDept?.id }
    val exceedsBudget = matchingBudget != null && amount > matchingBudget.remainingAvailable

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) AppStrings.t(language, "Ajukan Permintaan Pembayaran", "New Payment Request")
                else AppStrings.t(language, "Revisi ${existing.requestNumber}", "Revise ${existing.requestNumber}")
            )
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existing != null) {
                    item {
                        Surface(color = WarningAmberBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = AppStrings.t(
                                    language,
                                    "Perubahan nominal wajib melalui verifikasi ulang Bendahara dan persetujuan baru Ketua.",
                                    "Any amount change requires re-verification and fresh Chairperson approval."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = WarningAmber,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
                item {
                    DropdownSelector(
                        label = AppStrings.t(language, "Proyek", "Project"),
                        items = projects,
                        selectedItem = selectedProj,
                        itemLabel = { "${it.code} • ${it.name}" },
                        onSelected = { selectedProj = it },
                        testTag = "req_project_selector"
                    )
                }
                item {
                    DropdownSelector(
                        label = AppStrings.t(language, "Bidang / Departemen", "Department"),
                        items = departments,
                        selectedItem = selectedDept,
                        itemLabel = { "${it.code} • ${it.name}" },
                        onSelected = { selectedDept = it },
                        testTag = "req_dept_selector"
                    )
                }
                if (exceedsBudget && matchingBudget != null) {
                    item {
                        OverBudgetWarningBanner(
                            language = language,
                            requestedAmount = amount,
                            availableBudget = matchingBudget.remainingAvailable
                        )
                    }
                } else if (matchingBudget != null) {
                    item {
                        Text(
                            text = AppStrings.t(
                                language,
                                "Sisa anggaran tersedia: ${Formatters.formatIdr(matchingBudget.remainingAvailable)}",
                                "Remaining available budget: ${Formatters.formatIdr(matchingBudget.remainingAvailable)}"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = IncomeGreen
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = payee,
                        onValueChange = { payee = it },
                        label = { Text(AppStrings.t(language, "Penerima Pembayaran (Payee)", "Payee")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("req_payee_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(AppStrings.t(language, "Nominal (IDR)", "Amount (IDR)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("req_amount_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text(AppStrings.t(language, "Kategori", "Category")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text(AppStrings.t(language, "Tanggal Rencana Bayar (YYYY-MM-DD)", "Requested Payment Date")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(AppStrings.t(language, "Keterangan / Rincian", "Description")) },
                        modifier = Modifier.fillMaxWidth().testTag("req_desc_input")
                    )
                }
                item {
                    AttachmentPickerRow(
                        language = language,
                        attachmentName = attachName,
                        onPicked = { b64, name -> attachB64 = b64; attachName = name },
                        testTag = "req_attachment_picker"
                    )
                }
            }
        },
        confirmButton = {
            val valid = selectedProj != null && selectedDept != null && payee.trim().length >= 2 && amount > 0L && desc.trim().length >= 2
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existing == null) {
                    TextButton(
                        onClick = {
                            onSubmit(selectedProj!!.id, selectedDept!!.id, payee, category, desc, amount, date, attachB64, attachName, true)
                        },
                        enabled = valid
                    ) { Text(AppStrings.t(language, "Draf", "Draft")) }
                }
                Button(
                    onClick = {
                        onSubmit(selectedProj!!.id, selectedDept!!.id, payee, category, desc, amount, date, attachB64, attachName, false)
                    },
                    enabled = valid,
                    modifier = Modifier.testTag("submit_request_confirm")
                ) { Text(AppStrings.t(language, "Kirim ke Bendahara", "Submit to Treasurer")) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(AppStrings.t(language, "Batal", "Cancel")) } }
    )
}

@Composable
private fun PaymentRequestDetailDialog(
    language: AppLanguage,
    request: PaymentRequest,
    currentUid: String,
    role: OrgRole,
    isOnline: Boolean,
    hasAccounts: Boolean,
    projectName: String,
    deptName: String,
    onDismiss: () -> Unit,
    onEditRevise: () -> Unit,
    onTreasurerReview: (Boolean, String) -> Unit,
    onChairpersonDecide: (Boolean, String) -> Unit,
    onOpenPayDialog: () -> Unit,
    onPreviewImage: (String, String) -> Unit
) {
    var reviewComment by remember(request.id) { mutableStateOf("") }
    val isOwnRequest = request.requesterUid == currentUid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${request.requestNumber} • ${request.payee}") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    StatusPill(label = AppStrings.statusLabel(language, request.status), statusKey = request.status)
                }
                item {
                    WorkflowStepProgress(language = language, status = request.status)
                }
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(AppStrings.t(language, "Nominal Pengajuan", "Requested Amount"), style = MaterialTheme.typography.labelMedium)
                                Icon(Icons.Filled.Lock, contentDescription = "Locked amount", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                Formatters.formatIdr(request.amount),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text("${AppStrings.t(language, "Proyek:", "Project:")} $projectName", style = MaterialTheme.typography.bodySmall)
                            Text("${AppStrings.t(language, "Bidang:", "Dept:")} $deptName", style = MaterialTheme.typography.bodySmall)
                            Text("${AppStrings.t(language, "Pemohon:", "Requester:")} ${request.requesterName}", style = MaterialTheme.typography.bodySmall)
                            Text("${AppStrings.t(language, "Tgl Bayar:", "Pay Date:")} ${request.requestedPaymentDate}", style = MaterialTheme.typography.bodySmall)
                            Text("${AppStrings.t(language, "Kategori:", "Category:")} ${request.category}", style = MaterialTheme.typography.bodySmall)
                            Text(request.description, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (!request.treasurerComment.isNullOrBlank()) {
                    item {
                        Text("${AppStrings.t(language, "Catatan Bendahara:", "Treasurer Note:")} ${request.treasurerComment}", style = MaterialTheme.typography.bodySmall, color = InfoIndigo)
                    }
                }
                if (!request.chairpersonComment.isNullOrBlank()) {
                    item {
                        Text("${AppStrings.t(language, "Catatan Ketua:", "Chairperson Note:")} ${request.chairpersonComment}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!request.attachmentBase64.isNullOrBlank()) {
                            OutlinedButton(onClick = { onPreviewImage(request.attachmentName ?: "Dokumen Pendukung", request.attachmentBase64) }) {
                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(AppStrings.t(language, "Dokumen", "Attachment"))
                            }
                        }
                        if (!request.paymentProofBase64.isNullOrBlank()) {
                            OutlinedButton(onClick = { onPreviewImage(request.paymentProofName ?: "Bukti Pembayaran", request.paymentProofBase64) }) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(AppStrings.t(language, "Bukti Bayar", "Pay Proof"))
                            }
                        }
                    }
                }
                // Requester revision action
                if (isOwnRequest && (request.status == PaymentRequestStatus.RETURNED_FOR_CORRECTION.name || request.status == PaymentRequestStatus.DRAFT.name)) {
                    item {
                        Button(onClick = onEditRevise, modifier = Modifier.fillMaxWidth().testTag("revise_request_button")) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(AppStrings.t(language, "Revisi & Kirim Ulang", "Revise & Resubmit"))
                        }
                    }
                }
                // Treasurer review action
                if (role == OrgRole.BENDAHARA && request.status == PaymentRequestStatus.SUBMITTED_TO_TREASURER.name) {
                    item {
                        HorizontalDivider()
                        Spacer(Modifier.height(6.dp))
                        if (isOwnRequest) {
                            Text(
                                AppStrings.t(language, "Kontrol Keuangan: Bendahara tidak dapat memverifikasi pengajuan miliknya sendiri.", "Financial Control: Treasurer cannot verify/approve their own request."),
                                style = MaterialTheme.typography.bodySmall,
                                color = ExpenseRed
                            )
                        } else {
                            OutlinedTextField(
                                value = reviewComment,
                                onValueChange = { reviewComment = it },
                                label = { Text(AppStrings.t(language, "Catatan Verifikasi Bendahara", "Treasurer Review Note")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { onTreasurerReview(false, reviewComment) },
                                    enabled = reviewComment.trim().isNotEmpty(),
                                    modifier = Modifier.weight(1f).testTag("treasurer_return_button")
                                ) { Text(AppStrings.t(language, "Kembalikan", "Return")) }
                                Button(
                                    onClick = { onTreasurerReview(true, reviewComment) },
                                    modifier = Modifier.weight(1f).testTag("treasurer_forward_button")
                                ) { Text(AppStrings.t(language, "Teruskan ke Ketua", "Forward")) }
                            }
                        }
                    }
                }
                // Chairperson approval action
                if (role == OrgRole.KETUA && request.status == PaymentRequestStatus.FORWARDED_TO_CHAIRPERSON.name) {
                    item {
                        HorizontalDivider()
                        Spacer(Modifier.height(6.dp))
                        if (!isOnline) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.WifiOff, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(16.dp))
                                Text(AppStrings.t(language, "Offline: Persetujuan Ketua wajib terhubung internet.", "Offline: Chairperson approval requires server verification."), style = MaterialTheme.typography.bodySmall, color = ExpenseRed)
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                        if (isOwnRequest) {
                            Text(
                                AppStrings.t(language, "Tidak dapat menyetujui pengajuan sendiri.", "Cannot approve your own request."),
                                style = MaterialTheme.typography.bodySmall,
                                color = ExpenseRed
                            )
                        } else {
                            OutlinedTextField(
                                value = reviewComment,
                                onValueChange = { reviewComment = it },
                                label = { Text(AppStrings.t(language, "Komentar Ketua (wajib saat menolak)", "Chairperson Comment (required to reject)")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { onChairpersonDecide(false, reviewComment) },
                                    enabled = isOnline && reviewComment.trim().isNotEmpty(),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed),
                                    modifier = Modifier.weight(1f).testTag("chair_reject_button")
                                ) { Text(AppStrings.t(language, "Tolak", "Reject")) }
                                Button(
                                    onClick = { onChairpersonDecide(true, reviewComment) },
                                    enabled = isOnline,
                                    modifier = Modifier.weight(1f).testTag("chair_approve_button")
                                ) { Text(AppStrings.t(language, "Setujui", "Approve")) }
                            }
                        }
                    }
                }
                // Treasurer payment confirmation action
                if (role == OrgRole.BENDAHARA && request.status == PaymentRequestStatus.APPROVED_AWAITING_PAYMENT.name) {
                    item {
                        HorizontalDivider()
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = onOpenPayDialog,
                            enabled = isOnline && hasAccounts,
                            modifier = Modifier.fillMaxWidth().testTag("detail_confirm_payment_button")
                        ) {
                            Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(AppStrings.t(language, "Konfirmasi Pembayaran & Voucher", "Confirm Payment & Voucher"))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(AppStrings.t(language, "Tutup", "Close")) } }
    )
}

@Composable
private fun WorkflowStepProgress(language: AppLanguage, status: String) {
    val activeStep = when (status) {
        PaymentRequestStatus.DRAFT.name, PaymentRequestStatus.RETURNED_FOR_CORRECTION.name -> 1
        PaymentRequestStatus.SUBMITTED_TO_TREASURER.name -> 2
        PaymentRequestStatus.FORWARDED_TO_CHAIRPERSON.name -> 3
        PaymentRequestStatus.APPROVED_AWAITING_PAYMENT.name -> 4
        PaymentRequestStatus.PAID.name -> 5
        else -> 0
    }
    val steps = listOf(
        AppStrings.t(language, "1. Ajuan", "1. Req"),
        AppStrings.t(language, "2. Bendahara", "2. Treas"),
        AppStrings.t(language, "3. Ketua", "3. Chair"),
        AppStrings.t(language, "4. Siap Bayar", "4. Await"),
        AppStrings.t(language, "5. Lunas", "5. Paid")
    )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        steps.forEachIndexed { index, label ->
            val reached = activeStep >= index + 1
            Surface(
                color = if (reached) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                border = if (reached) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (reached) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
