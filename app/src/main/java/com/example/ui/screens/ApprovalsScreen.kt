package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.core.util.Formatters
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
import com.example.ui.components.ReceiptImageDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.ExpenseRedBg
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.WarningAmber

@Composable
fun ApprovalsScreen(
    language: AppLanguage,
    currentUid: String,
    activeMember: OrgMember?,
    requests: List<PaymentRequest>,
    projects: List<Project>,
    departments: List<Department>,
    isOnline: Boolean,
    onChairpersonDecide: (PaymentRequest, Boolean, String) -> Unit
) {
    val role = OrgRole.safe(activeMember?.role)
    val projMap = projects.associateBy { it.id }
    val deptMap = departments.associateBy { it.id }
    val pendingApprovals = requests.filter { it.status == PaymentRequestStatus.FORWARDED_TO_CHAIRPERSON.name }
    val awaitingPayment = requests.filter { it.status == PaymentRequestStatus.APPROVED_AWAITING_PAYMENT.name }

    var decidingRequest by remember { mutableStateOf<Pair<PaymentRequest, Boolean>?>(null) }
    var previewImage by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard {
                Text(AppStrings.moduleTitle(language, "approvals"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    AppStrings.t(
                        language,
                        "Persetujuan Ketua bersifat final tanpa mengubah nominal dan tidak otomatis mengurangi saldo kas.",
                        "Chairperson approval is server-verified with locked amount and never deducts cash balances."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!isOnline) {
                    Spacer(Modifier.height(8.dp))
                    Surface(color = ExpenseRedBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.WifiOff, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(18.dp))
                            Text(
                                AppStrings.t(language, "Mode Offline: Persetujuan Ketua dinonaktifkan hingga internet aktif.", "Offline Mode: Chairperson approvals disabled until connected."),
                                style = MaterialTheme.typography.bodySmall,
                                color = ExpenseRed
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                AppStrings.t(language, "Menunggu Keputusan Ketua (${pendingApprovals.size})", "Pending Chairperson Decision (${pendingApprovals.size})"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (pendingApprovals.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.VerifiedUser,
                    title = AppStrings.t(language, "Tidak ada antrean persetujuan", "No pending approvals"),
                    subtitle = AppStrings.t(language, "Pengajuan yang diteruskan Bendahara akan tampil di sini untuk diputuskan Ketua.", "Requests forwarded by Treasurer appear here for Chairperson review.")
                )
            }
        } else {
            items(pendingApprovals, key = { it.id }) { req ->
                LedgerCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${req.requestNumber} • ${req.payee}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${projMap[req.projectId]?.name ?: "-"} • ${deptMap[req.departmentId]?.name ?: "-"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${AppStrings.t(language, "Pemohon:", "Requester:")} ${req.requesterName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.Lock, contentDescription = "Locked", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatIdr(req.amount), style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(req.description, style = MaterialTheme.typography.bodyMedium)
                    if (!req.treasurerComment.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("${AppStrings.t(language, "Catatan Bendahara:", "Treasurer Note:")} ${req.treasurerComment}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!req.attachmentBase64.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { previewImage = (req.attachmentName ?: req.requestNumber) to req.attachmentBase64 }) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(AppStrings.t(language, "Lihat Lampiran", "View Attachment"))
                        }
                    }
                    if (role == OrgRole.KETUA && req.requesterUid != currentUid) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { decidingRequest = req to false },
                                enabled = isOnline,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed),
                                modifier = Modifier.weight(1f).testTag("approval_reject_${req.id}")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(AppStrings.t(language, "Tolak", "Reject"))
                            }
                            Button(
                                onClick = { decidingRequest = req to true },
                                enabled = isOnline,
                                modifier = Modifier.weight(1f).testTag("approval_accept_${req.id}")
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(AppStrings.t(language, "Setujui", "Approve"))
                            }
                        }
                    }
                }
            }
        }

        if (awaitingPayment.isNotEmpty()) {
            item {
                Text(
                    AppStrings.t(language, "Disetujui • Menunggu Pembayaran (${awaitingPayment.size})", "Approved • Awaiting Payment (${awaitingPayment.size})"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(awaitingPayment, key = { "await_${it.id}" }) { req ->
                LedgerCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${req.requestNumber} • ${req.payee}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(req.requestedPaymentDate, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Formatters.formatIdr(req.amount), style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            StatusPill(label = AppStrings.statusLabel(language, req.status), statusKey = req.status)
                        }
                    }
                }
            }
        }
    }

    decidingRequest?.let { (req, approve) ->
        var comment by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { decidingRequest = null },
            title = {
                Text(
                    if (approve) AppStrings.t(language, "Setujui ${req.requestNumber}?", "Approve ${req.requestNumber}?")
                    else AppStrings.t(language, "Tolak ${req.requestNumber}?", "Reject ${req.requestNumber}?")
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${AppStrings.t(language, "Nominal tetap:", "Locked amount:")} ${Formatters.formatIdr(req.amount)}", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = {
                            Text(
                                if (approve) AppStrings.t(language, "Catatan Persetujuan (opsional)", "Approval Comment (optional)")
                                else AppStrings.t(language, "Alasan Penolakan (wajib)", "Rejection Reason (required)")
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onChairpersonDecide(req, approve, comment)
                        decidingRequest = null
                    },
                    enabled = isOnline && (approve || comment.trim().isNotEmpty())
                ) {
                    Text(if (approve) AppStrings.t(language, "Konfirmasi Setuju", "Confirm Approve") else AppStrings.t(language, "Konfirmasi Tolak", "Confirm Reject"))
                }
            },
            dismissButton = { TextButton(onClick = { decidingRequest = null }) { Text(AppStrings.t(language, "Batal", "Cancel")) } }
        )
    }

    previewImage?.let { (title, b64) ->
        ReceiptImageDialog(title = title, base64 = b64, onDismiss = { previewImage = null })
    }
}

@Composable
fun ConfirmPaymentDialog(
    language: AppLanguage,
    request: PaymentRequest,
    accounts: List<CashBankAccount>,
    isOnline: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String?, String?) -> Unit
) {
    var selectedAccount by remember { mutableStateOf(accounts.firstOrNull { it.currentBalance >= request.amount } ?: accounts.firstOrNull()) }
    var proofB64 by remember { mutableStateOf<String?>(null) }
    var proofName by remember { mutableStateOf<String?>(null) }

    val insufficient = selectedAccount != null && selectedAccount!!.currentBalance < request.amount

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(AppStrings.t(language, "Konfirmasi Pembayaran • ${request.requestNumber}", "Confirm Payment • ${request.requestNumber}")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${AppStrings.t(language, "Penerima:", "Payee:")} ${request.payee}", fontWeight = FontWeight.SemiBold)
                Text(
                    Formatters.formatIdr(request.amount),
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                DropdownSelector(
                    label = AppStrings.t(language, "Pilih Akun Kas / Bank", "Select Cash / Bank Account"),
                    items = accounts,
                    selectedItem = selectedAccount,
                    itemLabel = { "${it.accountName} (${Formatters.formatIdr(it.currentBalance)})" },
                    onSelected = { selectedAccount = it },
                    testTag = "payment_account_selector"
                )
                if (insufficient) {
                    Surface(
                        color = ExpenseRedBg,
                        border = BorderStroke(1.dp, ExpenseRed),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(18.dp))
                            Text(
                                AppStrings.t(language, "Saldo akun tidak mencukupi untuk nominal pembayaran ini.", "Account balance is insufficient for this payment."),
                                style = MaterialTheme.typography.bodySmall,
                                color = ExpenseRed
                            )
                        }
                    }
                }
                AttachmentPickerRow(
                    language = language,
                    attachmentName = proofName,
                    onPicked = { b64, name -> proofB64 = b64; proofName = name },
                    testTag = "payment_proof_picker"
                )
                Text(
                    AppStrings.t(
                        language,
                        "Setelah dikonfirmasi, saldo akun otomatis berkurang dan Transaksi Pengeluaran + Voucher Kas Keluar diterbitkan.",
                        "Upon confirmation, account balance deducts atomically and Expense Transaction + Cash-Out Voucher are auto-generated."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningAmber
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    selectedAccount?.let { onConfirm(it.id, proofB64, proofName) }
                },
                enabled = isOnline && selectedAccount != null && !insufficient,
                modifier = Modifier.testTag("confirm_payment_submit")
            ) {
                Text(AppStrings.t(language, "Bayar & Terbitkan Voucher", "Pay & Issue Voucher"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(AppStrings.t(language, "Batal", "Cancel")) } }
    )
}
