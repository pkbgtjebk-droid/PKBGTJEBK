package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.i18n.AppLanguage
import com.example.data.local.KasLocalDatabase
import com.example.data.local.OfflineQueueEntity
import com.example.data.model.AccountType
import com.example.data.model.CashBankAccount
import com.example.data.model.Organization
import com.example.data.model.ReportType
import com.example.domain.BackupManager
import com.example.domain.ReportEngine
import com.example.domain.ReportExporter
import com.example.domain.ReportFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: KasLocalDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, KasLocalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name and firestore database id are configured`() {
        assertEquals("Kas Organisasi", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `offline queue prevents duplicate uuids and tracks sync status`() = runBlocking {
        val dao = db.offlineQueueDao()
        val entry = OfflineQueueEntity(
            clientUuid = "uuid-1",
            orgId = "org-1",
            userId = "user-1",
            entityKind = "TRANSACTION_DRAFT",
            title = "INCOME: Iuran",
            amount = 500_000L,
            payloadJson = "{}",
            syncStatus = "PENDING"
        )
        dao.upsert(entry)
        dao.upsert(entry) // same key replaces instead of duplicating
        val pending = dao.getPendingForOrg("org-1", "user-1")
        assertEquals(1, pending.size)

        dao.updateStatus("uuid-1", "SYNCED")
        assertTrue(dao.getPendingForOrg("org-1", "user-1").isEmpty())
    }

    @Test
    fun `report exporter generates valid pdf and xlsx files`() {
        val org = Organization(id = "org1", name = "Yayasan Nusantara", code = "YNS")
        val accounts = listOf(
            CashBankAccount(id = "acc1", orgId = "org1", accountType = AccountType.BANK.name, accountName = "Bank Mandiri", openingBalance = 10_000_000L, currentBalance = 12_000_000L)
        )
        val report = ReportEngine.buildReport(
            org = org,
            filter = ReportFilter(reportType = ReportType.ACCOUNT_BALANCES),
            language = AppLanguage.ID,
            accounts = accounts,
            projects = emptyList(),
            departments = emptyList(),
            budgets = emptyList(),
            transactions = emptyList(),
            requests = emptyList()
        )

        val pdfRes = ReportExporter.exportPdf(context, report)
        assertTrue(pdfRes.exceptionOrNull()?.stackTraceToString() ?: "", pdfRes.isSuccess)
        val pdfFile = pdfRes.getOrThrow()
        assertTrue(pdfFile.exists() && pdfFile.length() > 100 && pdfFile.readText().startsWith("%PDF-1.4"))

        val xlsxRes = ReportExporter.exportExcelXlsx(context, report)
        assertTrue(xlsxRes.isSuccess)
        val xlsxFile = xlsxRes.getOrThrow()
        assertTrue(xlsxFile.exists() && xlsxFile.length() > 100)
        ZipFile(xlsxFile).use { zip ->
            assertTrue(zip.getEntry("xl/worksheets/sheet1.xml") != null)
            assertTrue(zip.getEntry("[Content_Types].xml") != null)
        }
    }

    @Test
    fun `backup manager writes json snapshot and records metadata`() = runBlocking {
        val manager = BackupManager(context, db.backupRecordDao())
        val org = Organization(id = "org1", name = "Yayasan Nusantara", code = "YNS")
        val res = manager.createBackupSnapshot(
            org = org,
            members = emptyList(),
            departments = emptyList(),
            projects = emptyList(),
            accounts = emptyList(),
            budgets = emptyList(),
            requests = emptyList(),
            transactions = emptyList(),
            vouchers = emptyList(),
            auditLogs = emptyList(),
            backupType = "AUTO_DAILY"
        )
        assertTrue(res.isSuccess)
        val records = db.backupRecordDao().observeForOrg("org1").first()
        assertEquals(1, records.size)
        assertEquals("AUTO_DAILY", records.first().backupType)
    }
}
