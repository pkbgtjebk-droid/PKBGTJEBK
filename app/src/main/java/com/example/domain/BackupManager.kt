package com.example.domain

import android.content.Context
import com.example.data.local.BackupRecordDao
import com.example.data.local.BackupRecordEntity
import com.example.data.model.AuditLog
import com.example.data.model.Budget
import com.example.data.model.CashBankAccount
import com.example.data.model.CashOutVoucher
import com.example.data.model.Department
import com.example.data.model.LedgerTransaction
import com.example.data.model.OrgMember
import com.example.data.model.Organization
import com.example.data.model.PaymentRequest
import com.example.data.model.Project
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class BackupManager(
    private val context: Context,
    private val backupDao: BackupRecordDao
) {
    suspend fun createBackupSnapshot(
        org: Organization,
        members: List<OrgMember>,
        departments: List<Department>,
        projects: List<Project>,
        accounts: List<CashBankAccount>,
        budgets: List<Budget>,
        requests: List<PaymentRequest>,
        transactions: List<LedgerTransaction>,
        vouchers: List<CashOutVoucher>,
        auditLogs: List<AuditLog>,
        backupType: String
    ): Result<BackupRecordEntity> {
        return try {
            val backupDir = File(context.filesDir, "backups").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "kas_backup_${org.code}_${stamp}.json"
            val outFile = File(backupDir, fileName)

            val root = JSONObject().apply {
                put("backupVersion", 1)
                put("backupType", backupType)
                put("createdAtIso", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
                put("organization", JSONObject().apply {
                    put("id", org.id)
                    put("name", org.name)
                    put("code", org.code)
                    put("currency", org.currency)
                })
                put("membersCount", members.size)
                put("departmentsCount", departments.size)
                put("projectsCount", projects.size)
                put("accounts", JSONArray().apply {
                    accounts.forEach { a ->
                        put(JSONObject().apply {
                            put("id", a.id)
                            put("name", a.accountName)
                            put("type", a.accountType)
                            put("balance", a.currentBalance)
                        })
                    }
                })
                put("budgets", JSONArray().apply {
                    budgets.forEach { b ->
                        put(JSONObject().apply {
                            put("id", b.id)
                            put("projectId", b.projectId)
                            put("departmentId", b.departmentId)
                            put("programName", b.programName)
                            put("period", b.period)
                            put("startDate", b.startDate)
                            put("endDate", b.endDate)
                            put("allocated", b.allocatedAmount)
                            put("actual", b.actualExpenseAmount)
                            put("committed", b.committedAmount)
                        })
                    }
                })
                put("paymentRequests", JSONArray().apply {
                    requests.forEach { r ->
                        put(JSONObject().apply {
                            put("id", r.id)
                            put("number", r.requestNumber)
                            put("payee", r.payee)
                            put("amount", r.amount)
                            put("status", r.status)
                        })
                    }
                })
                put("transactions", JSONArray().apply {
                    transactions.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id)
                            put("number", t.transactionNumber)
                            put("type", t.type)
                            put("amount", t.amount)
                            put("date", t.transactionDate)
                            put("description", t.description)
                        })
                    }
                })
                put("vouchers", JSONArray().apply {
                    vouchers.forEach { v ->
                        put(JSONObject().apply {
                            put("id", v.id)
                            put("number", v.voucherNumber)
                            put("payee", v.payee)
                            put("amount", v.amount)
                        })
                    }
                })
                put("auditLogsCount", auditLogs.size)
            }

            outFile.writeText(root.toString(2))
            val totalItems = accounts.size + budgets.size + requests.size + transactions.size + vouchers.size + auditLogs.size
            val record = BackupRecordEntity(
                backupId = UUID.randomUUID().toString(),
                orgId = org.id,
                orgName = org.name,
                fileName = fileName,
                filePath = outFile.absolutePath,
                itemCount = totalItems,
                backupType = backupType
            )
            backupDao.insert(record)
            Result.success(record)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
