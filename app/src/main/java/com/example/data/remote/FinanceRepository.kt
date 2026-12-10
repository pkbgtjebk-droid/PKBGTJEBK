package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.util.Formatters
import com.example.data.local.OfflineQueueDao
import com.example.data.local.OfflineQueueEntity
import com.example.data.model.AccountType
import com.example.data.model.AppModule
import com.example.data.model.AppNotification
import com.example.data.model.AuditLog
import com.example.data.model.Budget
import com.example.data.model.CashBankAccount
import com.example.data.model.CashOutVoucher
import com.example.data.model.LedgerTransaction
import com.example.data.model.OrgMember
import com.example.data.model.OrgRole
import com.example.data.model.Organization
import com.example.data.model.PaymentRequest
import com.example.data.model.PaymentRequestStatus
import com.example.data.model.TransactionType
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.util.UUID

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val offlineQueueDao: OfflineQueueDao,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context, offlineQueueDao: OfflineQueueDao) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        offlineQueueDao
    )

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    private fun orgDoc(orgId: String) = db.collection("organizations").document(orgId)

    // --- REALTIME OBSERVERS ---
    fun observeAccounts(orgId: String, uid: String): Flow<List<CashBankAccount>> =
        orgDoc(orgId).collection("accounts")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { it.toObjects(CashBankAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).sortedBy { a -> a.accountName } }
            .catch { err -> unwrapAndLog(err, OperationType.LIST, "organizations/$orgId/accounts", uid); throw err }

    fun observeBudgets(orgId: String, uid: String): Flow<List<Budget>> =
        orgDoc(orgId).collection("budgets")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { it.toObjects(Budget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { err -> unwrapAndLog(err, OperationType.LIST, "organizations/$orgId/budgets", uid); throw err }

    fun observePaymentRequests(orgId: String, member: OrgMember): Flow<List<PaymentRequest>> {
        val uid = member.userId
        val role = OrgRole.safe(member.role)
        val baseQuery: Query = orgDoc(orgId).collection("paymentRequests")
            .whereArrayContains("memberUids", uid)
        val scopedQuery = when (role) {
            OrgRole.KETUA, OrgRole.BENDAHARA -> baseQuery
            OrgRole.KEPALA_BIDANG -> baseQuery.whereEqualTo("departmentId", member.departmentId)
            OrgRole.ANGGOTA_BIDANG -> baseQuery.whereEqualTo("requesterUid", uid)
        }
        return scopedQuery.snapshots()
            .map { snap ->
                snap.toObjects(PaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { err -> unwrapAndLog(err, OperationType.LIST, "organizations/$orgId/paymentRequests", uid); throw err }
    }

    fun observeTransactions(orgId: String, uid: String): Flow<List<LedgerTransaction>> =
        orgDoc(orgId).collection("transactions")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(LedgerTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { err -> unwrapAndLog(err, OperationType.LIST, "organizations/$orgId/transactions", uid); throw err }

    fun observeVouchers(orgId: String, uid: String): Flow<List<CashOutVoucher>> =
        orgDoc(orgId).collection("vouchers")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(CashOutVoucher::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { err -> unwrapAndLog(err, OperationType.LIST, "organizations/$orgId/vouchers", uid); throw err }

    fun observeAuditLogs(orgId: String, uid: String): Flow<List<AuditLog>> =
        orgDoc(orgId).collection("auditLogs")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { err -> unwrapAndLog(err, OperationType.LIST, "organizations/$orgId/auditLogs", uid); throw err }

    fun observeNotifications(orgId: String, uid: String): Flow<List<AppNotification>> =
        orgDoc(orgId).collection("notifications")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { err -> unwrapAndLog(err, OperationType.LIST, "organizations/$orgId/notifications", uid); throw err }

    fun observeOfflineQueue(orgId: String, uid: String): Flow<List<OfflineQueueEntity>> =
        offlineQueueDao.observeForOrg(orgId, uid)

    // --- CASH & BANK ACCOUNTS ---
    suspend fun createAccount(
        org: Organization,
        accountType: AccountType,
        accountName: String,
        accountNumber: String,
        bankName: String,
        openingBalance: Long,
        actor: OrgMember
    ): Result<Unit> {
        val accId = "acc_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "organizations/${org.id}/accounts/$accId"
        return try {
            requireUid()
            require(openingBalance >= 0L) { "Opening balance cannot be negative." }
            orgDoc(org.id).collection("accounts").document(accId).set(
                mapOf(
                    "orgId" to org.id,
                    "accountType" to accountType.name,
                    "accountName" to accountName.trim(),
                    "accountNumber" to accountNumber.trim(),
                    "bankName" to bankName.trim(),
                    "openingBalance" to openingBalance,
                    "currentBalance" to openingBalance,
                    "active" to true,
                    "memberUids" to org.memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            recordAudit(org, actor, "CREATE_ACCOUNT", "ACCOUNT", accId, "", accountName.trim(), "Created ${accountType.name} account ${accountName.trim()} (${Formatters.formatIdr(openingBalance)})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- BUDGET MANAGEMENT ---
    suspend fun createOrUpdateBudget(
        org: Organization,
        existingBudgetId: String?,
        projectId: String,
        departmentId: String,
        programName: String,
        period: String,
        startDate: String,
        endDate: String,
        allocatedAmount: Long,
        notes: String,
        actor: OrgMember
    ): Result<Unit> {
        val budgetId = existingBudgetId ?: "bdg_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "organizations/${org.id}/budgets/$budgetId"
        return try {
            requireUid()
            val cleanProgram = programName.trim().take(120)
            val cleanStart = startDate.trim().take(20)
            val cleanEnd = endDate.trim().take(20)
            require(cleanProgram.length >= 2) { "Work program name must be at least 2 characters." }
            require(cleanStart.length >= 8 && cleanEnd.length >= 8) { "Start and end dates are required." }
            require(allocatedAmount >= 0L) { "Allocated budget must be >= 0." }
            val ref = orgDoc(org.id).collection("budgets").document(budgetId)
            if (existingBudgetId == null) {
                ref.set(
                    mapOf(
                        "orgId" to org.id,
                        "projectId" to projectId,
                        "departmentId" to departmentId,
                        "programName" to cleanProgram,
                        "period" to period.trim(),
                        "startDate" to cleanStart,
                        "endDate" to cleanEnd,
                        "allocatedAmount" to allocatedAmount,
                        "actualExpenseAmount" to 0L,
                        "committedAmount" to 0L,
                        "notes" to notes.trim(),
                        "memberUids" to org.memberUids,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                recordAudit(org, actor, "CREATE_BUDGET", "BUDGET", budgetId, "", Formatters.formatIdr(allocatedAmount), "Allocated budget $cleanProgram ($cleanStart - $cleanEnd): ${Formatters.formatIdr(allocatedAmount)}")
            } else {
                ref.update(
                    mapOf(
                        "programName" to cleanProgram,
                        "period" to period.trim(),
                        "startDate" to cleanStart,
                        "endDate" to cleanEnd,
                        "allocatedAmount" to allocatedAmount,
                        "notes" to notes.trim(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                recordAudit(org, actor, "UPDATE_BUDGET", "BUDGET", budgetId, "", Formatters.formatIdr(allocatedAmount), "Updated budget $cleanProgram ($cleanStart - $cleanEnd) to ${Formatters.formatIdr(allocatedAmount)}")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- 9-STEP PAYMENT REQUEST WORKFLOW ---
    suspend fun submitPaymentRequest(
        org: Organization,
        projectId: String,
        departmentId: String,
        payee: String,
        category: String,
        description: String,
        amount: Long,
        requestedPaymentDate: String,
        attachmentBase64: String?,
        attachmentName: String?,
        asDraft: Boolean,
        actor: OrgMember,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): Result<String> {
        val uid = try { requireUid() } catch (e: Exception) { return Result.failure(e) }
        val reqId = "req_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "organizations/${org.id}/paymentRequests/$reqId"
        return try {
            require(amount > 0L) { "Amount must be greater than zero." }
            val existingDup = orgDoc(org.id).collection("paymentRequests")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("idempotencyKey", idempotencyKey)
                .get().await()
            if (!existingDup.isEmpty) {
                return Result.success(existingDup.documents.first().id)
            }

            val reqNumber = db.runTransaction { tx ->
                val orgSnap = tx.get(orgDoc(org.id))
                val seq = orgSnap.getLong("nextRequestSeq") ?: 1L
                val number = "REQ-${Formatters.currentYearMonth()}-${seq.toString().padStart(4, '0')}"
                tx.update(
                    orgDoc(org.id),
                    mapOf(
                        "nextRequestSeq" to seq + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val status = if (asDraft) PaymentRequestStatus.DRAFT.name else PaymentRequestStatus.SUBMITTED_TO_TREASURER.name
                val payload = mutableMapOf<String, Any?>(
                    "orgId" to org.id,
                    "requestNumber" to number,
                    "projectId" to projectId,
                    "departmentId" to departmentId,
                    "requesterUid" to uid,
                    "requesterName" to actor.displayName,
                    "requesterRole" to actor.role,
                    "payee" to payee.trim(),
                    "category" to category.trim(),
                    "description" to description.trim(),
                    "amount" to amount,
                    "requestedPaymentDate" to requestedPaymentDate,
                    "attachmentBase64" to attachmentBase64,
                    "attachmentName" to attachmentName,
                    "status" to status,
                    "revisionCount" to 0L,
                    "idempotencyKey" to idempotencyKey,
                    "memberUids" to org.memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                tx.set(orgDoc(org.id).collection("paymentRequests").document(reqId), payload)
                number
            }.await()

            recordAudit(
                org, actor,
                if (asDraft) "CREATE_REQUEST_DRAFT" else "SUBMIT_PAYMENT_REQUEST",
                "PAYMENT_REQUEST", reqId, "", reqNumber,
                "Submitted request $reqNumber to ${payee.trim()} (${Formatters.formatIdr(amount)})"
            )
            if (!asDraft) {
                sendNotification(
                    org = org,
                    titleId = "Pengajuan Dana Baru: $reqNumber",
                    titleEn = "New Payment Request: $reqNumber",
                    bodyId = "${actor.displayName} mengajukan ${Formatters.formatIdr(amount)} untuk ${payee.trim()}.",
                    bodyEn = "${actor.displayName} requested ${Formatters.formatIdr(amount)} for ${payee.trim()}.",
                    targetRoles = listOf(OrgRole.BENDAHARA.name),
                    relatedEntityId = reqId,
                    moduleRoute = AppModule.REQUESTS.route
                )
            }
            Result.success(reqNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun resubmitCorrectedRequest(
        org: Organization,
        request: PaymentRequest,
        projectId: String,
        departmentId: String,
        payee: String,
        category: String,
        description: String,
        amount: Long,
        requestedPaymentDate: String,
        attachmentBase64: String?,
        attachmentName: String?,
        actor: OrgMember
    ): Result<Unit> {
        val path = "organizations/${org.id}/paymentRequests/${request.id}"
        return try {
            val uid = requireUid()
            require(request.requesterUid == uid) { "Only requester can revise this request." }
            require(amount > 0L) { "Amount must be greater than zero." }
            val updates = mutableMapOf<String, Any?>(
                "projectId" to projectId,
                "departmentId" to departmentId,
                "payee" to payee.trim(),
                "category" to category.trim(),
                "description" to description.trim(),
                "amount" to amount,
                "requestedPaymentDate" to requestedPaymentDate,
                "attachmentBase64" to attachmentBase64,
                "attachmentName" to attachmentName,
                "status" to PaymentRequestStatus.SUBMITTED_TO_TREASURER.name,
                "revisionCount" to request.revisionCount + 1L,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            orgDoc(org.id).collection("paymentRequests").document(request.id).update(updates).await()
            recordAudit(
                org, actor, "RESUBMIT_PAYMENT_REQUEST", "PAYMENT_REQUEST", request.id,
                request.status, PaymentRequestStatus.SUBMITTED_TO_TREASURER.name,
                "Resubmitted ${request.requestNumber} (${Formatters.formatIdr(amount)})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun treasurerReviewRequest(
        org: Organization,
        request: PaymentRequest,
        forwardToChairperson: Boolean,
        comment: String,
        actor: OrgMember
    ): Result<Unit> {
        val path = "organizations/${org.id}/paymentRequests/${request.id}"
        return try {
            val uid = requireUid()
            if (request.requesterUid == uid) {
                return Result.failure(IllegalStateException("SELF_APPROVAL_BLOCKED"))
            }
            if (!forwardToChairperson && comment.trim().isEmpty()) {
                return Result.failure(IllegalArgumentException("COMMENT_REQUIRED"))
            }
            val nextStatus = if (forwardToChairperson) {
                PaymentRequestStatus.FORWARDED_TO_CHAIRPERSON.name
            } else {
                PaymentRequestStatus.RETURNED_FOR_CORRECTION.name
            }
            orgDoc(org.id).collection("paymentRequests").document(request.id).update(
                mapOf(
                    "status" to nextStatus,
                    "treasurerComment" to comment.trim(),
                    "reviewedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            recordAudit(
                org, actor,
                if (forwardToChairperson) "FORWARD_TO_CHAIRPERSON" else "RETURN_FOR_CORRECTION",
                "PAYMENT_REQUEST", request.id, request.status, nextStatus,
                "${request.requestNumber}: $nextStatus (${comment.trim()})"
            )

            sendNotification(
                org = org,
                titleId = if (forwardToChairperson) "Menunggu Persetujuan Ketua: ${request.requestNumber}" else "Pengajuan Dikembalikan: ${request.requestNumber}",
                titleEn = if (forwardToChairperson) "Awaiting Chairperson Approval: ${request.requestNumber}" else "Request Returned: ${request.requestNumber}",
                bodyId = if (forwardToChairperson) "Bendahara meneruskan pengajuan ${Formatters.formatIdr(request.amount)}." else "Catatan Bendahara: ${comment.trim()}",
                bodyEn = if (forwardToChairperson) "Treasurer forwarded ${Formatters.formatIdr(request.amount)}." else "Treasurer note: ${comment.trim()}",
                targetRoles = if (forwardToChairperson) listOf(OrgRole.KETUA.name) else emptyList(),
                targetUid = if (forwardToChairperson) null else request.requesterUid,
                relatedEntityId = request.id,
                moduleRoute = if (forwardToChairperson) AppModule.APPROVALS.route else AppModule.REQUESTS.route
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Step 5-6: Chairperson approves or rejects.
     * MUST ONLY run when online (never finalized offline).
     * Approval NEVER deducts cash/bank balances; status becomes APPROVED_AWAITING_PAYMENT.
     */
    suspend fun chairpersonDecision(
        org: Organization,
        request: PaymentRequest,
        approve: Boolean,
        comment: String,
        isOnline: Boolean,
        matchingBudget: Budget?,
        actor: OrgMember
    ): Result<Unit> {
        val path = "organizations/${org.id}/paymentRequests/${request.id}"
        return try {
            if (!isOnline) {
                return Result.failure(IllegalStateException("OFFLINE_APPROVAL_BLOCKED"))
            }
            val uid = requireUid()
            if (request.requesterUid == uid) {
                return Result.failure(IllegalStateException("SELF_APPROVAL_BLOCKED"))
            }
            if (!approve && comment.trim().isEmpty()) {
                return Result.failure(IllegalArgumentException("COMMENT_REQUIRED"))
            }

            val nextStatus = if (approve) {
                PaymentRequestStatus.APPROVED_AWAITING_PAYMENT.name
            } else {
                PaymentRequestStatus.REJECTED.name
            }

            db.runTransaction { tx ->
                val reqRef = orgDoc(org.id).collection("paymentRequests").document(request.id)
                val freshReq = tx.get(reqRef)
                val currentStatus = freshReq.getString("status")
                if (currentStatus != PaymentRequestStatus.FORWARDED_TO_CHAIRPERSON.name) {
                    throw IllegalStateException("INVALID_STATE_TRANSITION")
                }

                if (approve && matchingBudget != null) {
                    val bdgRef = orgDoc(org.id).collection("budgets").document(matchingBudget.id)
                    val bdgSnap = tx.get(bdgRef)
                    val curCommitted = bdgSnap.getLong("committedAmount") ?: 0L
                    tx.update(
                        bdgRef,
                        mapOf(
                            "committedAmount" to curCommitted + request.amount,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    reqRef,
                    mapOf(
                        "status" to nextStatus,
                        "chairpersonComment" to comment.trim(),
                        "approvedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            recordAudit(
                org, actor,
                if (approve) "CHAIRPERSON_APPROVE" else "CHAIRPERSON_REJECT",
                "PAYMENT_REQUEST", request.id, request.status, nextStatus,
                "${request.requestNumber} ${if (approve) "approved (Awaiting Payment)" else "rejected"}: ${comment.trim()}"
            )

            sendNotification(
                org = org,
                titleId = if (approve) "Disetujui Ketua • Siap Bayar: ${request.requestNumber}" else "Pengajuan Ditolak: ${request.requestNumber}",
                titleEn = if (approve) "Approved • Awaiting Payment: ${request.requestNumber}" else "Request Rejected: ${request.requestNumber}",
                bodyId = if (approve) "Silakan Bendahara lakukan pembayaran ${Formatters.formatIdr(request.amount)}." else "Alasan penolakan: ${comment.trim()}",
                bodyEn = if (approve) "Treasurer may disburse ${Formatters.formatIdr(request.amount)}." else "Rejection reason: ${comment.trim()}",
                targetRoles = listOf(OrgRole.BENDAHARA.name),
                targetUid = request.requesterUid,
                relatedEntityId = request.id,
                moduleRoute = AppModule.REQUESTS.route
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Step 7-9: Treasurer confirms actual payment, attaches proof, selects account,
     * deducts balance atomically, and generates Expense Transaction + Cash-Out Voucher.
     */
    suspend fun confirmActualPayment(
        org: Organization,
        request: PaymentRequest,
        accountId: String,
        paymentProofBase64: String?,
        paymentProofName: String?,
        isOnline: Boolean,
        matchingBudget: Budget?,
        actor: OrgMember
    ): Result<String> {
        val path = "organizations/${org.id}/paymentRequests/${request.id}"
        return try {
            if (!isOnline) return Result.failure(IllegalStateException("OFFLINE_PAYMENT_BLOCKED"))
            val uid = requireUid()
            val txId = "tx_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val voucherId = "vcr_${UUID.randomUUID().toString().replace("-", "").take(12)}"

            val voucherNumber = db.runTransaction { tx ->
                val orgSnap = tx.get(orgDoc(org.id))
                val reqRef = orgDoc(org.id).collection("paymentRequests").document(request.id)
                val reqSnap = tx.get(reqRef)
                val reqStatus = reqSnap.getString("status")
                if (reqStatus != PaymentRequestStatus.APPROVED_AWAITING_PAYMENT.name) {
                    throw IllegalStateException("DUPLICATE_OR_UNAPPROVED_PAYMENT")
                }

                val accRef = orgDoc(org.id).collection("accounts").document(accountId)
                val accSnap = tx.get(accRef)
                val currentBalance = accSnap.getLong("currentBalance") ?: 0L
                val accountName = accSnap.getString("accountName") ?: "Account"
                if (currentBalance < request.amount) {
                    throw IllegalStateException("INSUFFICIENT_BALANCE")
                }

                val txSeq = orgSnap.getLong("nextTransactionSeq") ?: 1L
                val vcrSeq = orgSnap.getLong("nextVoucherSeq") ?: 1L
                val txNumber = "EXP-${Formatters.currentYearMonth()}-${txSeq.toString().padStart(4, '0')}"
                val vcrNumber = "VCR-${Formatters.currentYearMonth()}-${vcrSeq.toString().padStart(4, '0')}"
                val today = Formatters.formatDate()

                // 1. Update organization sequence counters
                tx.update(
                    orgDoc(org.id),
                    mapOf(
                        "nextTransactionSeq" to txSeq + 1L,
                        "nextVoucherSeq" to vcrSeq + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                // 2. Deduct cash/bank account balance ONLY upon actual payment confirmation
                tx.update(
                    accRef,
                    mapOf(
                        "currentBalance" to currentBalance - request.amount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                // 3. Move budget commitment -> actual expense
                if (matchingBudget != null) {
                    val bdgRef = orgDoc(org.id).collection("budgets").document(matchingBudget.id)
                    val bdgSnap = tx.get(bdgRef)
                    val curActual = bdgSnap.getLong("actualExpenseAmount") ?: 0L
                    val curCommitted = bdgSnap.getLong("committedAmount") ?: 0L
                    tx.update(
                        bdgRef,
                        mapOf(
                            "actualExpenseAmount" to curActual + request.amount,
                            "committedAmount" to (curCommitted - request.amount).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                // 4. Mark request PAID
                val reqUpdates = mutableMapOf<String, Any?>(
                    "status" to PaymentRequestStatus.PAID.name,
                    "paidByUid" to uid,
                    "paidAccountId" to accountId,
                    "paymentProofBase64" to paymentProofBase64,
                    "paymentProofName" to paymentProofName,
                    "voucherId" to voucherId,
                    "expenseTransactionId" to txId,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                tx.update(reqRef, reqUpdates)

                // 5. Auto-generate Expense Transaction
                val txPayload = mutableMapOf<String, Any?>(
                    "orgId" to org.id,
                    "transactionNumber" to txNumber,
                    "type" to TransactionType.EXPENSE.name,
                    "accountId" to accountId,
                    "amount" to request.amount,
                    "category" to request.category,
                    "projectId" to request.projectId,
                    "departmentId" to request.departmentId,
                    "description" to "${request.requestNumber} - ${request.payee}: ${request.description}",
                    "transactionDate" to today,
                    "attachmentBase64" to paymentProofBase64,
                    "attachmentName" to paymentProofName,
                    "linkedRequestId" to request.id,
                    "linkedVoucherId" to voucherId,
                    "createdByUid" to uid,
                    "idempotencyKey" to "pay_${request.id}_${request.idempotencyKey}",
                    "confirmed" to true,
                    "memberUids" to org.memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                tx.set(orgDoc(org.id).collection("transactions").document(txId), txPayload)

                // 6. Auto-generate Cash-Out Voucher
                val vcrPayload = mapOf(
                    "orgId" to org.id,
                    "voucherNumber" to vcrNumber,
                    "paymentRequestId" to request.id,
                    "requestNumber" to request.requestNumber,
                    "expenseTransactionId" to txId,
                    "accountId" to accountId,
                    "accountName" to accountName,
                    "payee" to request.payee,
                    "amount" to request.amount,
                    "issuedByUid" to uid,
                    "approvedByUid" to (request.approvedByUid ?: uid),
                    "issuedDate" to today,
                    "idempotencyKey" to "vcr_${request.id}_${request.idempotencyKey}",
                    "memberUids" to org.memberUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                tx.set(orgDoc(org.id).collection("vouchers").document(voucherId), vcrPayload)

                vcrNumber
            }.await()

            recordAudit(
                org, actor, "CONFIRM_PAYMENT_AND_VOUCHER", "PAYMENT_REQUEST", request.id,
                request.status, PaymentRequestStatus.PAID.name,
                "Confirmed payment for ${request.requestNumber} (${Formatters.formatIdr(request.amount)}), generated $voucherNumber"
            )
            sendNotification(
                org = org,
                titleId = "Pembayaran Selesai • $voucherNumber",
                titleEn = "Payment Settled • $voucherNumber",
                bodyId = "Dana ${Formatters.formatIdr(request.amount)} untuk ${request.payee} telah dibayarkan.",
                bodyEn = "${Formatters.formatIdr(request.amount)} to ${request.payee} has been disbursed.",
                targetRoles = listOf(OrgRole.KETUA.name),
                targetUid = request.requesterUid,
                relatedEntityId = request.id,
                moduleRoute = AppModule.CASHBOOK.route
            )
            Result.success(voucherNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- INCOME / EXPENSE / INTERNAL TRANSFER ---
    suspend fun recordLedgerTransaction(
        org: Organization,
        type: TransactionType,
        accountId: String,
        destinationAccountId: String?,
        amount: Long,
        category: String,
        projectId: String,
        departmentId: String,
        description: String,
        transactionDate: String,
        attachmentBase64: String?,
        attachmentName: String?,
        actor: OrgMember,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): Result<String> {
        val uid = try { requireUid() } catch (e: Exception) { return Result.failure(e) }
        val txId = "tx_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "organizations/${org.id}/transactions/$txId"
        return try {
            require(amount > 0L) { "Amount must be greater than zero." }
            if (type == TransactionType.INTERNAL_TRANSFER) {
                require(!destinationAccountId.isNullOrBlank() && destinationAccountId != accountId) {
                    "Destination account must differ from source account."
                }
            }

            // Duplicate prevention check
            val existingDup = orgDoc(org.id).collection("transactions")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("idempotencyKey", idempotencyKey)
                .get().await()
            if (!existingDup.isEmpty) {
                return Result.success(existingDup.documents.first().getString("transactionNumber") ?: txId)
            }

            val txNumber = db.runTransaction { tx ->
                val orgSnap = tx.get(orgDoc(org.id))
                val seq = orgSnap.getLong("nextTransactionSeq") ?: 1L
                val prefix = when (type) {
                    TransactionType.INCOME -> "INC"
                    TransactionType.EXPENSE -> "EXP"
                    TransactionType.INTERNAL_TRANSFER -> "TRF"
                }
                val number = "$prefix-${Formatters.currentYearMonth()}-${seq.toString().padStart(4, '0')}"

                val srcRef = orgDoc(org.id).collection("accounts").document(accountId)
                val srcSnap = tx.get(srcRef)
                val srcBalance = srcSnap.getLong("currentBalance") ?: 0L

                when (type) {
                    TransactionType.INCOME -> {
                        tx.update(srcRef, mapOf("currentBalance" to srcBalance + amount, "updatedAt" to FieldValue.serverTimestamp()))
                    }
                    TransactionType.EXPENSE -> {
                        if (srcBalance < amount) throw IllegalStateException("INSUFFICIENT_BALANCE")
                        tx.update(srcRef, mapOf("currentBalance" to srcBalance - amount, "updatedAt" to FieldValue.serverTimestamp()))
                    }
                    TransactionType.INTERNAL_TRANSFER -> {
                        if (srcBalance < amount) throw IllegalStateException("INSUFFICIENT_BALANCE")
                        val dstRef = orgDoc(org.id).collection("accounts").document(destinationAccountId!!)
                        val dstSnap = tx.get(dstRef)
                        val dstBalance = dstSnap.getLong("currentBalance") ?: 0L
                        tx.update(srcRef, mapOf("currentBalance" to srcBalance - amount, "updatedAt" to FieldValue.serverTimestamp()))
                        tx.update(dstRef, mapOf("currentBalance" to dstBalance + amount, "updatedAt" to FieldValue.serverTimestamp()))
                    }
                }

                tx.update(orgDoc(org.id), mapOf("nextTransactionSeq" to seq + 1L, "updatedAt" to FieldValue.serverTimestamp()))

                val payload = mutableMapOf<String, Any?>(
                    "orgId" to org.id,
                    "transactionNumber" to number,
                    "type" to type.name,
                    "accountId" to accountId,
                    "destinationAccountId" to destinationAccountId,
                    "amount" to amount,
                    "category" to category.trim(),
                    "projectId" to projectId,
                    "departmentId" to departmentId,
                    "description" to description.trim(),
                    "transactionDate" to transactionDate,
                    "attachmentBase64" to attachmentBase64,
                    "attachmentName" to attachmentName,
                    "createdByUid" to uid,
                    "idempotencyKey" to idempotencyKey,
                    "confirmed" to true,
                    "memberUids" to org.memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                tx.set(orgDoc(org.id).collection("transactions").document(txId), payload)
                number
            }.await()

            recordAudit(
                org, actor, "RECORD_${type.name}", "TRANSACTION", txId, "", txNumber,
                "Recorded $txNumber (${Formatters.formatIdr(amount)}): ${description.trim()}"
            )
            Result.success(txNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- OFFLINE QUEUE & CONFLICT-SAFE SYNCHRONIZATION ---
    suspend fun enqueueOfflineTransaction(
        orgId: String,
        uid: String,
        type: TransactionType,
        accountId: String,
        destinationAccountId: String?,
        amount: Long,
        category: String,
        projectId: String,
        departmentId: String,
        description: String,
        transactionDate: String
    ): String {
        val uuid = UUID.randomUUID().toString()
        val json = JSONObject().apply {
            put("type", type.name)
            put("accountId", accountId)
            put("destinationAccountId", destinationAccountId ?: "")
            put("amount", amount)
            put("category", category)
            put("projectId", projectId)
            put("departmentId", departmentId)
            put("description", description)
            put("transactionDate", transactionDate)
        }.toString()
        offlineQueueDao.upsert(
            OfflineQueueEntity(
                clientUuid = uuid,
                orgId = orgId,
                userId = uid,
                entityKind = "TRANSACTION_DRAFT",
                title = "${type.name}: ${description.take(40)}",
                amount = amount,
                payloadJson = json,
                syncStatus = "PENDING"
            )
        )
        return uuid
    }

    suspend fun enqueueOfflineRequestDraft(
        orgId: String,
        uid: String,
        projectId: String,
        departmentId: String,
        payee: String,
        category: String,
        description: String,
        amount: Long,
        requestedPaymentDate: String
    ): String {
        val uuid = UUID.randomUUID().toString()
        val json = JSONObject().apply {
            put("projectId", projectId)
            put("departmentId", departmentId)
            put("payee", payee)
            put("category", category)
            put("description", description)
            put("amount", amount)
            put("requestedPaymentDate", requestedPaymentDate)
        }.toString()
        offlineQueueDao.upsert(
            OfflineQueueEntity(
                clientUuid = uuid,
                orgId = orgId,
                userId = uid,
                entityKind = "REQUEST_DRAFT",
                title = "REQ: $payee",
                amount = amount,
                payloadJson = json,
                syncStatus = "PENDING"
            )
        )
        return uuid
    }

    suspend fun syncOfflineQueue(org: Organization, actor: OrgMember): Pair<Int, Int> {
        val pending = offlineQueueDao.getPendingForOrg(org.id, actor.userId)
        var synced = 0
        var conflicts = 0
        for (entry in pending) {
            try {
                val json = JSONObject(entry.payloadJson)
                if (entry.entityKind == "TRANSACTION_DRAFT") {
                    val result = recordLedgerTransaction(
                        org = org,
                        type = TransactionType.safe(json.optString("type")),
                        accountId = json.optString("accountId"),
                        destinationAccountId = json.optString("destinationAccountId").takeIf { it.isNotBlank() },
                        amount = json.optLong("amount"),
                        category = json.optString("category"),
                        projectId = json.optString("projectId"),
                        departmentId = json.optString("departmentId"),
                        description = json.optString("description"),
                        transactionDate = json.optString("transactionDate"),
                        attachmentBase64 = null,
                        attachmentName = null,
                        actor = actor,
                        idempotencyKey = entry.clientUuid
                    )
                    if (result.isSuccess) {
                        offlineQueueDao.updateStatus(entry.clientUuid, "SYNCED")
                        synced++
                    } else {
                        offlineQueueDao.updateStatus(entry.clientUuid, "CONFLICT", result.exceptionOrNull()?.message ?: "Sync conflict")
                        conflicts++
                    }
                } else {
                    val result = submitPaymentRequest(
                        org = org,
                        projectId = json.optString("projectId"),
                        departmentId = json.optString("departmentId"),
                        payee = json.optString("payee"),
                        category = json.optString("category"),
                        description = json.optString("description"),
                        amount = json.optLong("amount"),
                        requestedPaymentDate = json.optString("requestedPaymentDate"),
                        attachmentBase64 = null,
                        attachmentName = null,
                        asDraft = false,
                        actor = actor,
                        idempotencyKey = entry.clientUuid
                    )
                    if (result.isSuccess) {
                        offlineQueueDao.updateStatus(entry.clientUuid, "SYNCED")
                        synced++
                    } else {
                        offlineQueueDao.updateStatus(entry.clientUuid, "CONFLICT", result.exceptionOrNull()?.message ?: "Sync conflict")
                        conflicts++
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                offlineQueueDao.updateStatus(entry.clientUuid, "CONFLICT", e.message ?: "Sync error")
                conflicts++
            }
        }
        return synced to conflicts
    }

    suspend fun dismissOfflineEntry(clientUuid: String) {
        offlineQueueDao.deleteById(clientUuid)
    }

    suspend fun markNotificationRead(orgId: String, notificationId: String): Result<Unit> {
        val path = "organizations/$orgId/notifications/$notificationId"
        return try {
            val uid = requireUid()
            orgDoc(orgId).collection("notifications").document(notificationId).update(
                mapOf(
                    "readByUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun recordAudit(
        org: Organization,
        actor: OrgMember,
        action: String,
        entityType: String,
        entityId: String,
        previousState: String,
        newState: String,
        summary: String
    ) {
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        orgDoc(org.id).collection("auditLogs").document(logId).set(
            mapOf(
                "orgId" to org.id,
                "actorUid" to actor.userId,
                "actorName" to actor.displayName,
                "actorRole" to actor.role,
                "action" to action,
                "entityType" to entityType,
                "entityId" to entityId,
                "previousState" to previousState,
                "newState" to newState,
                "summary" to summary.take(500),
                "memberUids" to org.memberUids,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private suspend fun sendNotification(
        org: Organization,
        titleId: String,
        titleEn: String,
        bodyId: String,
        bodyEn: String,
        targetRoles: List<String>,
        targetUid: String? = null,
        relatedEntityId: String? = null,
        moduleRoute: String
    ) {
        val notifId = "notif_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val payload = mutableMapOf<String, Any?>(
            "orgId" to org.id,
            "titleId" to titleId.take(120),
            "titleEn" to titleEn.take(120),
            "bodyId" to bodyId.take(400),
            "bodyEn" to bodyEn.take(400),
            "targetRoles" to targetRoles,
            "targetUid" to targetUid,
            "readByUids" to emptyList<String>(),
            "relatedEntityId" to relatedEntityId,
            "moduleRoute" to moduleRoute,
            "memberUids" to org.memberUids,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        orgDoc(org.id).collection("notifications").document(notifId).set(payload).await()
    }

    private fun unwrapAndLog(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
