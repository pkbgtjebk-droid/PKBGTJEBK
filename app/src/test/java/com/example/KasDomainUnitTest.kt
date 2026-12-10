package com.example

import com.example.core.i18n.AppLanguage
import com.example.core.util.Formatters
import com.example.data.model.AccountType
import com.example.data.model.Budget
import com.example.data.model.CashBankAccount
import com.example.data.model.Department
import com.example.data.model.LedgerTransaction
import com.example.data.model.OrgRole
import com.example.data.model.Organization
import com.example.data.model.PaymentRequest
import com.example.data.model.PaymentRequestStatus
import com.example.data.model.Project
import com.example.data.model.ReportType
import com.example.data.model.TransactionType
import com.example.domain.ReportEngine
import com.example.domain.ReportFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KasDomainUnitTest {

    @Test
    fun `budget remaining and utilization reflect actual and approved unpaid commitments`() {
        val budget = Budget(
            allocatedAmount = 10_000_000L,
            actualExpenseAmount = 3_000_000L,
            committedAmount = 2_500_000L
        )
        assertEquals(4_500_000L, budget.remainingAvailable)
        assertEquals(55.0f, budget.utilizationPercent, 0.01f)
    }

    @Test
    fun `role permissions match governance rules`() {
        assertTrue(OrgRole.KETUA.canApproveRequests())
        assertFalse(OrgRole.BENDAHARA.canApproveRequests())
        assertTrue(OrgRole.BENDAHARA.canManageFinance())
        assertFalse(OrgRole.KETUA.canManageFinance())
        assertFalse(OrgRole.KEPALA_BIDANG.canViewAllOrgRequests())
        assertTrue(OrgRole.KEPALA_BIDANG.canViewDepartmentRequests())
        assertFalse(OrgRole.ANGGOTA_BIDANG.canViewDepartmentRequests())
    }

    @Test
    fun `idr formatting and positive parsing work accurately`() {
        val formatted = Formatters.formatIdr(1500000L)
        assertTrue(formatted.startsWith("Rp "))
        assertTrue(formatted.contains("1"))
        assertEquals(250000L, Formatters.parsePositiveAmount("Rp 250.000"))
        assertEquals(null, Formatters.parsePositiveAmount("0"))
    }

    @Test
    fun `report engine builds all 9 reports and excludes internal transfers from income expense`() {
        val org = Organization(id = "org1", name = "Organisasi Uji", code = "UJI")
        val accounts = listOf(
            CashBankAccount(id = "a1", orgId = "org1", accountType = AccountType.CASH.name, accountName = "Kas Tunai", currentBalance = 2_000_000L),
            CashBankAccount(id = "a2", orgId = "org1", accountType = AccountType.BANK.name, accountName = "Bank BCA", currentBalance = 8_000_000L)
        )
        val projects = listOf(Project(id = "p1", orgId = "org1", name = "Program Sosial", code = "SOS", totalBudget = 15_000_000L))
        val depts = listOf(Department(id = "d1", orgId = "org1", name = "Sosial", code = "SOS"))
        val budgets = listOf(Budget(id = "b1", orgId = "org1", projectId = "p1", departmentId = "d1", period = "2026-12", allocatedAmount = 10_000_000L, actualExpenseAmount = 1_000_000L, committedAmount = 2_000_000L))
        val txs = listOf(
            LedgerTransaction(id = "t1", orgId = "org1", transactionNumber = "INC-202612-0001", type = TransactionType.INCOME.name, accountId = "a2", amount = 5_000_000L, category = "Donasi", projectId = "p1", departmentId = "d1", transactionDate = "2026-12-01"),
            LedgerTransaction(id = "t2", orgId = "org1", transactionNumber = "EXP-202612-0002", type = TransactionType.EXPENSE.name, accountId = "a1", amount = 1_000_000L, category = "Logistik", projectId = "p1", departmentId = "d1", transactionDate = "2026-12-02"),
            LedgerTransaction(id = "t3", orgId = "org1", transactionNumber = "TRF-202612-0003", type = TransactionType.INTERNAL_TRANSFER.name, accountId = "a2", destinationAccountId = "a1", amount = 2_000_000L, category = "Transfer", projectId = "p1", departmentId = "d1", transactionDate = "2026-12-03")
        )
        val reqs = listOf(
            PaymentRequest(id = "r1", orgId = "org1", requestNumber = "REQ-202612-0001", projectId = "p1", departmentId = "d1", payee = "Vendor A", amount = 2_000_000L, requestedPaymentDate = "2026-12-05", status = PaymentRequestStatus.APPROVED_AWAITING_PAYMENT.name)
        )

        val incExp = ReportEngine.buildReport(org, ReportFilter(ReportType.INCOME_EXPENSE), AppLanguage.EN, accounts, projects, depts, budgets, txs, reqs)
        // Only INCOME and EXPENSE rows, INTERNAL_TRANSFER excluded from income/expense double-counting
        assertEquals(2, incExp.rows.size)

        ReportType.entries.forEach { rt ->
            val rep = ReportEngine.buildReport(org, ReportFilter(rt), AppLanguage.ID, accounts, projects, depts, budgets, txs, reqs)
            assertTrue(rep.headers.isNotEmpty())
        }
    }
}
