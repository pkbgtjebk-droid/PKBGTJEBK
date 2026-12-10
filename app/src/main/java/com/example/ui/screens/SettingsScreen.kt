package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.data.local.AppPreferences
import com.example.data.local.BackupRecordEntity
import com.example.data.local.OfflineQueueEntity
import com.example.data.model.OrgMember
import com.example.data.model.OrgRole
import com.example.data.model.Organization
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.MonoFontFamily
import java.util.Date

@Composable
fun SettingsScreen(
    language: AppLanguage,
    prefs: AppPreferences,
    activeOrg: Organization?,
    activeMember: OrgMember?,
    offlineQueue: List<OfflineQueueEntity>,
    backupRecords: List<BackupRecordEntity>,
    isOnline: Boolean,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetAutoBackup: (Boolean) -> Unit,
    onUpdateOrgSettings: (String, String, String, Boolean, AppLanguage) -> Unit,
    onSyncNow: () -> Unit,
    onDismissOffline: (String) -> Unit,
    onBackupNow: () -> Unit,
    onSignOut: () -> Unit
) {
    val canManageOrg = OrgRole.safe(activeMember?.role).canManageOrgStructure()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard {
                Text(AppStrings.moduleTitle(language, "settings"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text(AppStrings.t(language, "Bahasa Aplikasi", "Application Language"), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = language == AppLanguage.ID,
                        onClick = { onSetLanguage(AppLanguage.ID) },
                        label = { Text("Bahasa Indonesia") },
                        modifier = Modifier.testTag("settings_lang_id")
                    )
                    FilterChip(
                        selected = language == AppLanguage.EN,
                        onClick = { onSetLanguage(AppLanguage.EN) },
                        label = { Text("English") },
                        modifier = Modifier.testTag("settings_lang_en")
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(AppStrings.t(language, "Mode Gelap", "Dark Theme"), style = MaterialTheme.typography.titleSmall)
                        Text(AppStrings.t(language, "Tema Clean Emerald Ledger", "Clean Emerald Ledger theme"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = prefs.darkTheme,
                        onCheckedChange = onSetDarkTheme,
                        modifier = Modifier.testTag("settings_dark_switch")
                    )
                }
            }
        }

        if (activeOrg != null) {
            item {
                var orgName by remember(activeOrg.id) { mutableStateOf(activeOrg.name) }
                var orgCode by remember(activeOrg.id) { mutableStateOf(activeOrg.code) }
                var orgDesc by remember(activeOrg.id) { mutableStateOf(activeOrg.description) }
                var orgAutoBackup by remember(activeOrg.id) { mutableStateOf(activeOrg.autoBackupEnabled) }

                LedgerCard {
                    Text(AppStrings.t(language, "Profil & Pengaturan Organisasi", "Organization Profile & Settings"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = orgName, onValueChange = { orgName = it }, enabled = canManageOrg, label = { Text(AppStrings.t(language, "Nama Organisasi", "Organization Name")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = orgCode, onValueChange = { orgCode = it.uppercase().take(12) }, enabled = canManageOrg, label = { Text(AppStrings.t(language, "Kode", "Code")) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = orgDesc, onValueChange = { orgDesc = it }, enabled = canManageOrg, label = { Text(AppStrings.t(language, "Deskripsi", "Description")) }, modifier = Modifier.fillMaxWidth())
                    if (canManageOrg) {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onUpdateOrgSettings(orgName, orgCode, orgDesc, orgAutoBackup, language) },
                            enabled = orgName.trim().length >= 2 && orgCode.trim().length >= 2,
                            modifier = Modifier.fillMaxWidth().testTag("save_org_settings_button")
                        ) {
                            Text(AppStrings.t(language, "Simpan Pengaturan Organisasi", "Save Organization Settings"))
                        }
                    }
                }
            }
        }

        // Offline Queue Management
        item {
            LedgerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(AppStrings.t(language, "Sinkronisasi Offline", "Offline Sync Queue"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            AppStrings.t(
                                language,
                                "Status jaringan: ${if (isOnline) "Online" else "Offline"} • ${offlineQueue.size} entri tersimpan",
                                "Network: ${if (isOnline) "Online" else "Offline"} • ${offlineQueue.size} queued items"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = onSyncNow, enabled = isOnline, modifier = Modifier.testTag("settings_sync_button")) {
                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.t(language, "Sinkronkan", "Sync"))
                    }
                }
            }
        }

        if (offlineQueue.isNotEmpty()) {
            items(offlineQueue, key = { it.clientUuid }) { item ->
                LedgerCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(Formatters.formatIdr(item.amount), style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                            if (item.conflictReason.isNotBlank()) {
                                Text(item.conflictReason, style = MaterialTheme.typography.bodySmall, color = ExpenseRed)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(label = item.syncStatus, statusKey = item.syncStatus)
                            IconButton(onClick = { onDismissOffline(item.clientUuid) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete queue entry")
                            }
                        }
                    }
                }
            }
        }

        // Daily Backup & Restore Archive
        item {
            LedgerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(AppStrings.t(language, "Backup Harian Otomatis", "Automatic Daily Backup"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            AppStrings.t(language, "Snapshot JSON lokal otomatis tiap 24 jam", "Automatic local JSON snapshot every 24 hours"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = prefs.autoBackupEnabled, onCheckedChange = onSetAutoBackup)
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onBackupNow,
                    enabled = activeOrg != null,
                    modifier = Modifier.fillMaxWidth().testTag("backup_now_button")
                ) {
                    Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(AppStrings.t(language, "Buat Backup Sekarang", "Create Backup Snapshot Now"))
                }
            }
        }

        if (backupRecords.isNotEmpty()) {
            items(backupRecords, key = { it.backupId }) { rec ->
                LedgerCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.fileName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${rec.backupType} • ${rec.itemCount} items • ${Formatters.formatDateTime(Date(rec.createdAtMillis))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(label = rec.backupType, statusKey = "SYNCED")
                    }
                }
            }
        }

        // Account Sign Out
        item {
            LedgerCard {
                Text(activeMember?.email ?: "", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed),
                    modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(AppStrings.signOut(language))
                }
            }
        }
    }
}
