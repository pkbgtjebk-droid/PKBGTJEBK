package com.example.domain

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.core.util.Formatters
import com.example.data.model.Budget
import com.example.data.model.CashBankAccount
import com.example.data.model.Department
import com.example.data.model.LedgerTransaction
import com.example.data.model.Organization
import com.example.data.model.PaymentRequest
import com.example.data.model.PaymentRequestStatus
import com.example.data.model.Project
import com.example.data.model.ReportType
import com.example.data.model.TransactionType

data class ReportFilter(
    val reportType: ReportType = ReportType.FINANCIAL_SUMMARY,
    val startDate: String = "",
    val endDate: String = "",
    val projectId: String = "",
    val accountId: String = ""
)

data class GeneratedReport(
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val summaryCards: List<Pair<String, String>>
)

object ReportEngine {
    fun buildReport(
        org: Organization,
        filter: ReportFilter,
        language: AppLanguage,
        accounts: List<CashBankAccount>,
        projects: List<Project>,
        departments: List<Department>,
        budgets: List<Budget>,
        transactions: List<LedgerTransaction>,
        requests: List<PaymentRequest>
    ): GeneratedReport {
        val projectMap = projects.associateBy { it.id }
        val deptMap = departments.associateBy { it.id }
        val accountMap = accounts.associateBy { it.id }

        val filteredTx = transactions.filter { tx ->
            val dateOk = (filter.startDate.isBlank() || tx.transactionDate >= filter.startDate) &&
                (filter.endDate.isBlank() || tx.transactionDate <= filter.endDate)
            val projOk = filter.projectId.isBlank() || tx.projectId == filter.projectId
            val accOk = filter.accountId.isBlank() || tx.accountId == filter.accountId || tx.destinationAccountId == filter.accountId
            dateOk && projOk && accOk
        }

        val filteredReqs = requests.filter { req ->
            val dateOk = (filter.startDate.isBlank() || req.requestedPaymentDate >= filter.startDate) &&
                (filter.endDate.isBlank() || req.requestedPaymentDate <= filter.endDate)
            val projOk = filter.projectId.isBlank() || req.projectId == filter.projectId
            val accOk = filter.accountId.isBlank() || req.paidAccountId == filter.accountId
            dateOk && projOk && accOk
        }

        val totalIncome = filteredTx.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount }
        val totalExpense = filteredTx.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
        val totalBalance = accounts.filter { filter.accountId.isBlank() || it.id == filter.accountId }.sumOf { it.currentBalance }

        val title = AppStrings.reportTitle(language, filter.reportType.key)
        val subtitle = "${org.name} (${org.code}) • ${filter.startDate.ifBlank { "All" }} - ${filter.endDate.ifBlank { "All" }}"

        return when (filter.reportType) {
            ReportType.CASH_BOOK -> {
                var running = 0L
                val asc = filteredTx.sortedBy { it.transactionDate }
                val rows = asc.map { tx ->
                    val delta = when (tx.type) {
                        TransactionType.INCOME.name -> tx.amount
                        TransactionType.EXPENSE.name -> -tx.amount
                        else -> 0L
                    }
                    running += delta
                    listOf(
                        tx.transactionDate,
                        tx.transactionNumber,
                        tx.type,
                        accountMap[tx.accountId]?.accountName ?: tx.accountId,
                        tx.description,
                        Formatters.formatIdr(tx.amount),
                        Formatters.formatIdr(running)
                    )
                }
                GeneratedReport(
                    title = title,
                    subtitle = subtitle,
                    headers = listOf(
                        AppStrings.t(language, "Tanggal", "Date"),
                        AppStrings.t(language, "Nomor", "Number"),
                        AppStrings.t(language, "Jenis", "Type"),
                        AppStrings.t(language, "Akun", "Account"),
                        AppStrings.t(language, "Keterangan", "Description"),
                        AppStrings.t(language, "Nominal", "Amount"),
                        AppStrings.t(language, "Mutasi Bersih", "Net Flow")
                    ),
                    rows = rows,
                    summaryCards = listOf(
                        AppStrings.t(language, "Total Pemasukan", "Total Income") to Formatters.formatIdr(totalIncome),
                        AppStrings.t(language, "Total Pengeluaran", "Total Expense") to Formatters.formatIdr(totalExpense),
                        AppStrings.t(language, "Surplus/Defisit", "Net Surplus") to Formatters.formatIdr(totalIncome - totalExpense)
                    )
                )
            }

            ReportType.INCOME_EXPENSE -> {
                val rows = filteredTx.filter { it.type != TransactionType.INTERNAL_TRANSFER.name }.map { tx ->
                    listOf(
                        tx.transactionDate,
                        tx.transactionNumber,
                        if (tx.type == TransactionType.INCOME.name) AppStrings.t(language, "Pemasukan", "Income") else AppStrings.t(language, "Pengeluaran", "Expense"),
                        tx.category,
                        projectMap[tx.projectId]?.name ?: "-",
                        Formatters.formatIdr(tx.amount)
                    )
                }
                GeneratedReport(
                    title = title,
                    subtitle = subtitle,
                    headers = listOf(
                        AppStrings.t(language, "Tanggal", "Date"),
                        AppStrings.t(language, "No. Transaksi", "Tx Number"),
                        AppStrings.t(language, "Arus", "Flow"),
                        AppStrings.t(language, "Kategori", "Category"),
                        AppStrings.t(language, "Proyek", "Project"),
                        AppStrings.t(language, "Jumlah", "Amount")
                    ),
                    rows = rows,
                    summaryCards = listOf(
                        AppStrings.t(language, "Total Pemasukan", "Total Income") to Formatters.formatIdr(totalIncome),
                        AppStrings.t(language, "Total Pengeluaran", "Total Expense") to Formatters.formatIdr(totalExpense),
                        AppStrings.t(language, "Saldo Bersih Periode", "Period Net") to Formatters.formatIdr(totalIncome - totalExpense)
                    )
                )
            }

            ReportType.ACCOUNT_BALANCES -> {
                val targetAccounts = accounts.filter { filter.accountId.isBlank() || it.id == filter.accountId }
                val rows = targetAccounts.map { acc ->
                    listOf(
                        acc.accountType,
                        acc.accountName,
                        acc.bankName.ifBlank { "-" },
                        acc.accountNumber.ifBlank { "-" },
                        Formatters.formatIdr(acc.openingBalance),
                        Formatters.formatIdr(acc.currentBalance)
                    )
                }
                GeneratedReport(
                    title = title,
                    subtitle = subtitle,
                    headers = listOf(
                        AppStrings.t(language, "Tipe", "Type"),
                        AppStrings.t(language, "Nama Akun", "Account Name"),
                        "Bank",
                        AppStrings.t(language, "No. Rekening", "Account No."),
                        AppStrings.t(language, "Saldo Awal", "Opening"),
                        AppStrings.t(language, "Saldo Kini", "Current Balance")
                    ),
                    rows = rows,
                    summaryCards = listOf(
                        AppStrings.t(language, "Total Kas", "Total Cash") to Formatters.formatIdr(targetAccounts.filter { it.accountType == "CASH" }.sumOf { it.currentBalance }),
                        AppStrings.t(language, "Total Bank", "Total Bank") to Formatters.formatIdr(targetAccounts.filter { it.accountType == "BANK" }.sumOf { it.currentBalance }),
                        AppStrings.t(language, "Total Saldo", "Total Balance") to Formatters.formatIdr(totalBalance)
                    )
                )
            }

            ReportType.BUDGET_VS_ACTUAL -> {
                val filteredBudgets = budgets.filter { filter.projectId.isBlank() || it.projectId == filter.projectId }
                val rows = filteredBudgets.map { b ->
                    val dateRange = if (b.startDate.isNotBlank() || b.endDate.isNotBlank()) {
                        "${b.startDate.ifBlank { "-" }} - ${b.endDate.ifBlank { "-" }}"
                    } else {
                        b.period
                    }
                    listOf(
                        b.programName.ifBlank { "-" },
                        dateRange,
                        projectMap[b.projectId]?.name ?: b.projectId,
                        deptMap[b.departmentId]?.name ?: b.departmentId,
                        Formatters.formatIdr(b.allocatedAmount),
                        Formatters.formatIdr(b.actualExpenseAmount),
                        Formatters.formatIdr(b.committedAmount),
                        Formatters.formatIdr(b.remainingAvailable),
                        "${"%.1f".format(b.utilizationPercent)}%"
                    )
                }
                val allocated = filteredBudgets.sumOf { it.allocatedAmount }
                val actual = filteredBudgets.sumOf { it.actualExpenseAmount }
                val committed = filteredBudgets.sumOf { it.committedAmount }
                GeneratedReport(
                    title = title,
                    subtitle = subtitle,
                    headers = listOf(
                        AppStrings.t(language, "Program Kerja", "Work Program"),
                        AppStrings.t(language, "Tanggal", "Dates"),
                        AppStrings.t(language, "Proyek", "Project"),
                        AppStrings.t(language, "Bidang", "Dept"),
                        AppStrings.t(language, "Pagu", "Allocated"),
                        AppStrings.t(language, "Realisasi", "Actual"),
                        AppStrings.t(language, "Komitmen", "Committed"),
                        AppStrings.t(language, "Sisa", "Remaining"),
                        "%"
                    ),
                    rows = rows,
                    summaryCards = listOf(
                        AppStrings.t(language, "Total Pagu", "Allocated") to Formatters.formatIdr(allocated),
                        AppStrings.t(language, "Total Realisasi", "Actual") to Formatters.formatIdr(actual),
                        AppStrings.t(language, "Sisa Anggaran", "Available") to Formatters.formatIdr(allocated - actual - committed)
                    )
                )
            }

            ReportType.PROJECT_FINANCIAL -> {
                val targetProjects = projects.filter { filter.projectId.isBlank() || it.id == filter.projectId }
                val rows = targetProjects.map { p ->
                    val pInc = filteredTx.filter { it.projectId == p.id && it.type == TransactionType.INCOME.name }.sumOf { it.amount }
                    val pExp = filteredTx.filter { it.projectId == p.id && it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
                    val pComm = requests.filter { it.projectId == p.id && it.status == PaymentRequestStatus.APPROVED_AWAITING_PAYMENT.name }.sumOf { it.amount }
                    listOf(
                        p.code,
                        p.name,
                        p.status,
                        Formatters.formatIdr(p.totalBudget),
                        Formatters.formatIdr(pInc),
                        Formatters.formatIdr(pExp),
                        Formatters.formatIdr(pComm)
                    )
                }
                GeneratedReport(
                    title = title,
                    subtitle = subtitle,
                    headers = listOf(
                        AppStrings.t(language, "Kode", "Code"),
                        AppStrings.t(language, "Nama Proyek", "Project"),
                        "Status",
                        AppStrings.t(language, "Target Anggaran", "Budget"),
                        AppStrings.t(language, "Pemasukan", "Income"),
                        AppStrings.t(language, "Pengeluaran", "Expense"),
                        AppStrings.t(language, "Komitmen", "Committed")
                    ),
                    rows = rows,
                    summaryCards = listOf(
                        AppStrings.t(language, "Jumlah Proyek", "Projects") to "${targetProjects.size}",
                        AppStrings.t(language, "Total Pengeluaran", "Project Expense") to Formatters.formatIdr(totalExpense)
                    )
                )
            }

            ReportType.DEPARTMENT_FINANCIAL -> {
                val rows = departments.map { d ->
                    val dBudget = budgets.filter { it.departmentId == d.id }.sumOf { it.allocatedAmount }
                    val dExp = filteredTx.filter { it.departmentId == d.id && it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
                    val dReqCount = filteredReqs.count { it.departmentId == d.id }
                    listOf(
                        d.code,
                        d.name,
                        Formatters.formatIdr(dBudget),
                        Formatters.formatIdr(dExp),
                        "$dReqCount"
                    )
                }
                GeneratedReport(
                    title = title,
                    subtitle = subtitle,
                    headers = listOf(
                        AppStrings.t(language, "Kode", "Code"),
                        AppStrings.t(language, "Bidang", "Department"),
                        AppStrings.t(language, "Anggaran", "Allocated"),
                        AppStrings.t(language, "Realisasi", "Actual Expense"),
                        AppStrings.t(language, "Pengajuan", "Requests")
                    ),
                    rows = rows,
                    summaryCards = listOf(
                        AppStrings.t(language, "Total Bidang", "Departments") to "${departments.size}",
                        AppStrings.t(language, "Total Pengeluaran", "Total Expense") to Formatters.formatIdr(totalExpense)
                    )
                )
            }

            ReportType.OUTSTANDING_REQUESTS -> {
                val outstanding = filteredReqs.filter {
                    it.status != PaymentRequestStatus.PAID.name && it.status != PaymentRequestStatus.REJECTED.name
                }
                val rows = outstanding.map { r ->
                    listOf(
                        r.requestNumber,
                        r.requestedPaymentDate,
                        r.payee,
                        deptMap[r.departmentId]?.name ?: "-",
                        AppStrings.statusLabel(language, r.status),
                        Formatters.formatIdr(r.amount)
                    )
                }
                GeneratedReport(
                    title = title,
                    subtitle = subtitle,
                    headers = listOf(
                        AppStrings.t(language, "No. Pengajuan", "Request No."),
                        AppStrings.t(language, "Tgl Bayar", "Due Date"),
                        AppStrings.t(language, "Penerima", "Payee"),
                        AppStrings.t(language, "Bidang", "Dept"),
                        "Status",
                        AppStrings.t(language, "Nominal", "Amount")
                    ),
                    rows = rows,
                    summaryCards = listOf(
                        AppStrings.t(language, "Jumlah Berjalan", "Open Count") to "${outstanding.size}",
                        AppStrings.t(language, "Total Nilai", "Total Value") to Formatters.formatIdr(outstanding.sumOf { it.amount })
                    )
                )
            }

            ReportType.APPROVED_UNPAID -> {
                val awaiting = filteredReqs.filter { it.status == PaymentRequestStatus.APPROVED_AWAITING_PAYMENT.name }
                val rows = awaiting.map { r ->
                    listOf(
                        r.requestNumber,
                        r.requestedPaymentDate,
                        r.payee,
                        projectMap[r.projectId]?.name ?: "-",
                        r.requesterName,
                        Formatters.formatIdr(r.amount)
                    )
                }
                GeneratedReport(
                    title = title,
                    subtitle = subtitle,
                    headers = listOf(
                        AppStrings.t(language, "No. Pengajuan", "Request No."),
                        AppStrings.t(language, "Tgl Bayar", "Pay Date"),
                        AppStrings.t(language, "Penerima", "Payee"),
                        AppStrings.t(language, "Proyek", "Project"),
                        AppStrings.t(language, "Pemohon", "Requester"),
                        AppStrings.t(language, "Nominal", "Amount")
                    ),
                    rows = rows,
                    summaryCards = listOf(
                        AppStrings.t(language, "Siap Bayar", "Awaiting Payment") to "${awaiting.size}",
                        AppStrings.t(language, "Total Kewajiban", "Total Payable") to Formatters.formatIdr(awaiting.sumOf { it.amount })
                    )
                )
            }

            ReportType.FINANCIAL_SUMMARY -> {
                val awaitingTotal = filteredReqs.filter { it.status == PaymentRequestStatus.APPROVED_AWAITING_PAYMENT.name }.sumOf { it.amount }
                val rows = listOf(
                    listOf(AppStrings.t(language, "Total Saldo Kas & Bank", "Total Cash & Bank Balance"), Formatters.formatIdr(totalBalance)),
                    listOf(AppStrings.t(language, "Total Pemasukan Terkonfirmasi", "Confirmed Income"), Formatters.formatIdr(totalIncome)),
                    listOf(AppStrings.t(language, "Total Pengeluaran Terkonfirmasi", "Confirmed Expense"), Formatters.formatIdr(totalExpense)),
                    listOf(AppStrings.t(language, "Surplus / Defisit Operasional", "Operating Net Surplus"), Formatters.formatIdr(totalIncome - totalExpense)),
                    listOf(AppStrings.t(language, "Komitmen Disetujui Belum Dibayar", "Approved Unpaid Commitments"), Formatters.formatIdr(awaitingTotal)),
                    listOf(AppStrings.t(language, "Proyeksi Saldo Setelah Komitmen", "Projected Balance After Commitments"), Formatters.formatIdr(totalBalance - awaitingTotal))
                )
                GeneratedReport(
                    title = title,
                    subtitle = subtitle,
                    headers = listOf(
                        AppStrings.t(language, "Indikator Keuangan", "Financial Metric"),
                        AppStrings.t(language, "Nilai (IDR)", "Value (IDR)")
                    ),
                    rows = rows,
                    summaryCards = listOf(
                        AppStrings.t(language, "Saldo Kas & Bank", "Cash & Bank") to Formatters.formatIdr(totalBalance),
                        AppStrings.t(language, "Kewajiban Siap Bayar", "Approved Unpaid") to Formatters.formatIdr(awaitingTotal),
                        AppStrings.t(language, "Proyeksi Saldo", "Projected") to Formatters.formatIdr(totalBalance - awaitingTotal)
                    )
                )
            }
        }
    }
}
