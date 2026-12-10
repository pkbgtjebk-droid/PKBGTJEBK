package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class OrgRole {
    KETUA,
    BENDAHARA,
    KEPALA_BIDANG,
    ANGGOTA_BIDANG;

    fun canApproveRequests(): Boolean = this == KETUA
    fun canManageFinance(): Boolean = this == BENDAHARA
    fun canManageOrgStructure(): Boolean = this == KETUA || this == BENDAHARA
    fun canViewAllOrgRequests(): Boolean = this == KETUA || this == BENDAHARA
    fun canViewDepartmentRequests(): Boolean = this == KEPALA_BIDANG

    companion object {
        fun safe(raw: String?): OrgRole = entries.firstOrNull { it.name == raw } ?: ANGGOTA_BIDANG
    }
}

enum class ProjectStatus {
    ACTIVE, COMPLETED, ON_HOLD;

    companion object {
        fun safe(raw: String?): ProjectStatus = entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class AccountType {
    CASH, BANK;

    companion object {
        fun safe(raw: String?): AccountType = entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class PaymentRequestStatus {
    DRAFT,
    SUBMITTED_TO_TREASURER,
    RETURNED_FOR_CORRECTION,
    FORWARDED_TO_CHAIRPERSON,
    APPROVED_AWAITING_PAYMENT,
    REJECTED,
    PAID;

    companion object {
        fun safe(raw: String?): PaymentRequestStatus =
            entries.firstOrNull { it.name == raw } ?: SUBMITTED_TO_TREASURER
    }
}

enum class TransactionType {
    INCOME, EXPENSE, INTERNAL_TRANSFER;

    companion object {
        fun safe(raw: String?): TransactionType = entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class ReportType(val key: String) {
    CASH_BOOK("CASH_BOOK"),
    INCOME_EXPENSE("INCOME_EXPENSE"),
    ACCOUNT_BALANCES("ACCOUNT_BALANCES"),
    BUDGET_VS_ACTUAL("BUDGET_VS_ACTUAL"),
    PROJECT_FINANCIAL("PROJECT_FINANCIAL"),
    DEPARTMENT_FINANCIAL("DEPARTMENT_FINANCIAL"),
    OUTSTANDING_REQUESTS("OUTSTANDING_REQUESTS"),
    APPROVED_UNPAID("APPROVED_UNPAID"),
    FINANCIAL_SUMMARY("FINANCIAL_SUMMARY")
}

enum class AppModule(val route: String) {
    DASHBOARD("dashboard"),
    ORGANIZATIONS("organizations"),
    PROJECTS("projects"),
    USERS("users"),
    DEPARTMENTS("departments"),
    ACCOUNTS("accounts"),
    INCOME("income"),
    EXPENSES("expenses"),
    REQUESTS("requests"),
    BUDGETS("budgets"),
    APPROVALS("approvals"),
    CASHBOOK("cashbook"),
    REPORTS("reports"),
    AUDIT("audit"),
    NOTIFICATIONS("notifications"),
    SETTINGS("settings")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val orgCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrgMembership(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orgId: String = "",
    val orgName: String = "",
    val orgCode: String = "",
    val role: String = OrgRole.ANGGOTA_BIDANG.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrgInvite(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val orgName: String = "",
    val orgCode: String = "",
    val inviteeEmail: String = "",
    val role: String = OrgRole.ANGGOTA_BIDANG.name,
    val departmentId: String = "",
    val status: String = "PENDING",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Organization(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val description: String = "",
    val currency: String = "IDR",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val autoBackupEnabled: Boolean = true,
    val defaultLanguage: String = "id",
    val nextRequestSeq: Long = 1L,
    val nextTransactionSeq: Long = 1L,
    val nextVoucherSeq: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrgMember(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = OrgRole.ANGGOTA_BIDANG.name,
    val departmentId: String = "",
    val active: Boolean = true,
    val inviteId: String? = null,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Department(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val name: String = "",
    val code: String = "",
    val headUid: String = "",
    val description: String = "",
    val active: Boolean = true,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Project(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val name: String = "",
    val code: String = "",
    val description: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val status: String = ProjectStatus.ACTIVE.name,
    val totalBudget: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CashBankAccount(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val accountType: String = AccountType.CASH.name,
    val accountName: String = "",
    val accountNumber: String = "",
    val bankName: String = "",
    val openingBalance: Long = 0L,
    val currentBalance: Long = 0L,
    val active: Boolean = true,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Budget(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val projectId: String = "",
    val departmentId: String = "",
    val programName: String = "",
    val period: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val allocatedAmount: Long = 0L,
    val actualExpenseAmount: Long = 0L,
    val committedAmount: Long = 0L,
    val notes: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val remainingAvailable: Long
        get() = allocatedAmount - actualExpenseAmount - committedAmount

    val utilizationPercent: Float
        get() = if (allocatedAmount <= 0L) 0f else ((actualExpenseAmount + committedAmount).toFloat() / allocatedAmount.toFloat()) * 100f
}

@Keep
@IgnoreExtraProperties
data class PaymentRequest(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val requestNumber: String = "",
    val projectId: String = "",
    val departmentId: String = "",
    val requesterUid: String = "",
    val requesterName: String = "",
    val requesterRole: String = OrgRole.ANGGOTA_BIDANG.name,
    val payee: String = "",
    val category: String = "",
    val description: String = "",
    val amount: Long = 0L,
    val requestedPaymentDate: String = "",
    val attachmentBase64: String? = null,
    val attachmentName: String? = null,
    val status: String = PaymentRequestStatus.SUBMITTED_TO_TREASURER.name,
    val treasurerComment: String? = null,
    val chairpersonComment: String? = null,
    val reviewedByUid: String? = null,
    val approvedByUid: String? = null,
    val paidByUid: String? = null,
    val paidAccountId: String? = null,
    val paymentProofBase64: String? = null,
    val paymentProofName: String? = null,
    val voucherId: String? = null,
    val expenseTransactionId: String? = null,
    val revisionCount: Long = 0L,
    val idempotencyKey: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LedgerTransaction(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val transactionNumber: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val accountId: String = "",
    val destinationAccountId: String? = null,
    val amount: Long = 0L,
    val category: String = "",
    val projectId: String = "",
    val departmentId: String = "",
    val description: String = "",
    val transactionDate: String = "",
    val attachmentBase64: String? = null,
    val attachmentName: String? = null,
    val linkedRequestId: String? = null,
    val linkedVoucherId: String? = null,
    val createdByUid: String = "",
    val idempotencyKey: String = "",
    val confirmed: Boolean = true,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CashOutVoucher(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val voucherNumber: String = "",
    val paymentRequestId: String = "",
    val requestNumber: String = "",
    val expenseTransactionId: String = "",
    val accountId: String = "",
    val accountName: String = "",
    val payee: String = "",
    val amount: Long = 0L,
    val issuedByUid: String = "",
    val approvedByUid: String = "",
    val issuedDate: String = "",
    val idempotencyKey: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val previousState: String = "",
    val newState: String = "",
    val summary: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val orgId: String = "",
    val titleId: String = "",
    val titleEn: String = "",
    val bodyId: String = "",
    val bodyEn: String = "",
    val targetRoles: List<String> = emptyList(),
    val targetUid: String? = null,
    val readByUids: List<String> = emptyList(),
    val relatedEntityId: String? = null,
    val moduleRoute: String = AppModule.REQUESTS.route,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
