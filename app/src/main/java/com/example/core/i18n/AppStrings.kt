package com.example.core.i18n

enum class AppLanguage(val code: String, val label: String) {
    ID("id", "Bahasa Indonesia"),
    EN("en", "English");

    companion object {
        fun fromCode(code: String?): AppLanguage = entries.firstOrNull { it.code == code } ?: ID
    }
}

data class LocalizedText(
    val id: String,
    val en: String
) {
    fun get(lang: AppLanguage): String = if (lang == AppLanguage.ID) id else en
}

object AppStrings {
    fun t(lang: AppLanguage, id: String, en: String): String = if (lang == AppLanguage.ID) id else en

    // App & Auth
    fun appTitle(l: AppLanguage) = "Kas Organisasi"
    fun tagline(l: AppLanguage) = t(l, "Tata Kelola Keuangan & Persetujuan Organisasi", "Organizational Treasury & Approval Control")
    fun signInWithGoogle(l: AppLanguage) = t(l, "Masuk dengan Google", "Sign in with Google")
    fun signOut(l: AppLanguage) = t(l, "Keluar", "Sign Out")
    fun authRequiredSubtitle(l: AppLanguage) = t(
        l,
        "Masuk menggunakan akun Google untuk mengakses buku kas, anggaran proyek, dan alur persetujuan terisolasi per organisasi.",
        "Sign in with your Google account to access isolated organizational cash books, project budgets, and approval workflows."
    )

    // Roles
    fun roleLabel(l: AppLanguage, role: String): String = when (role) {
        "KETUA" -> t(l, "Ketua", "Chairperson")
        "BENDAHARA" -> t(l, "Bendahara", "Treasurer")
        "KEPALA_BIDANG" -> t(l, "Kepala Bidang", "Department Head")
        else -> t(l, "Anggota Bidang", "Department Member")
    }

    // Request Statuses
    fun statusLabel(l: AppLanguage, status: String): String = when (status) {
        "DRAFT" -> t(l, "Draf", "Draft")
        "SUBMITTED_TO_TREASURER" -> t(l, "Menunggu Bendahara", "Pending Treasurer")
        "RETURNED_FOR_CORRECTION" -> t(l, "Dikembalikan (Revisi)", "Returned for Correction")
        "FORWARDED_TO_CHAIRPERSON" -> t(l, "Menunggu Ketua", "Pending Chairperson")
        "APPROVED_AWAITING_PAYMENT" -> t(l, "Disetujui • Menunggu Pembayaran", "Approved • Awaiting Payment")
        "REJECTED" -> t(l, "Ditolak", "Rejected")
        "PAID" -> t(l, "Dibayar • Lunas", "Paid • Settled")
        else -> status
    }

    // Modules (all 16)
    fun moduleTitle(l: AppLanguage, route: String): String = when (route) {
        "dashboard" -> t(l, "Dasbor", "Dashboard")
        "organizations" -> t(l, "Organisasi", "Organizations")
        "projects" -> t(l, "Proyek", "Projects")
        "users" -> t(l, "Pengguna & Peran", "Users & Roles")
        "departments" -> t(l, "Bidang / Departemen", "Departments")
        "accounts" -> t(l, "Kas & Bank", "Cash & Bank Accounts")
        "income" -> t(l, "Pemasukan", "Income Transactions")
        "expenses" -> t(l, "Pengeluaran", "Expense Transactions")
        "requests" -> t(l, "Pengajuan Dana", "Payment Requests")
        "budgets" -> t(l, "Anggaran", "Budget Management")
        "approvals" -> t(l, "Persetujuan", "Approval Management")
        "cashbook" -> t(l, "Buku Kas", "Cash Book")
        "reports" -> t(l, "Laporan Keuangan", "Financial Reports")
        "audit" -> t(l, "Jejak Audit", "Audit Trail")
        "notifications" -> t(l, "Notifikasi", "Notifications")
        "settings" -> t(l, "Pengaturan", "Application Settings")
        else -> route
    }

    // Report Names (all 9)
    fun reportTitle(l: AppLanguage, reportKey: String): String = when (reportKey) {
        "CASH_BOOK" -> t(l, "Laporan Buku Kas", "Cash Book Report")
        "INCOME_EXPENSE" -> t(l, "Laporan Pemasukan & Pengeluaran", "Income & Expense Report")
        "ACCOUNT_BALANCES" -> t(l, "Laporan Saldo Kas & Bank", "Cash & Bank Balance Report")
        "BUDGET_VS_ACTUAL" -> t(l, "Laporan Anggaran vs Realisasi", "Budget vs Actual Report")
        "PROJECT_FINANCIAL" -> t(l, "Laporan Keuangan Proyek", "Project Financial Report")
        "DEPARTMENT_FINANCIAL" -> t(l, "Laporan Keuangan Bidang", "Department Financial Report")
        "OUTSTANDING_REQUESTS" -> t(l, "Pengajuan Dana Berjalan", "Outstanding Payment Requests")
        "APPROVED_UNPAID" -> t(l, "Disetujui Belum Dibayar", "Approved but Unpaid Requests")
        "FINANCIAL_SUMMARY" -> t(l, "Ringkasan Keuangan", "Financial Summary")
        else -> reportKey
    }
}
