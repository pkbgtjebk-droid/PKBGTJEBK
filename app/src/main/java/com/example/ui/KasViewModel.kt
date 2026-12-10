package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.core.util.Formatters
import com.example.core.util.NetworkMonitor
import com.example.data.local.AppPreferences
import com.example.data.local.BackupRecordDao
import com.example.data.local.BackupRecordEntity
import com.example.data.local.OfflineQueueEntity
import com.example.data.local.UserPrefsStore
import com.example.data.model.AccountType
import com.example.data.model.AppModule
import com.example.data.model.AppNotification
import com.example.data.model.AuditLog
import com.example.data.model.Budget
import com.example.data.model.CashBankAccount
import com.example.data.model.CashOutVoucher
import com.example.data.model.Department
import com.example.data.model.LedgerTransaction
import com.example.data.model.OrgInvite
import com.example.data.model.OrgMember
import com.example.data.model.OrgMembership
import com.example.data.model.OrgRole
import com.example.data.model.Organization
import com.example.data.model.PaymentRequest
import com.example.data.model.Project
import com.example.data.model.ProjectStatus
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.remote.AuthOrgRepository
import com.example.data.remote.FinanceRepository
import com.example.domain.BackupManager
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class KasViewModel(
    private val currentUserId: String,
    private val currentUserEmail: String,
    private val firebaseUser: FirebaseUser,
    private val authOrgRepo: AuthOrgRepository,
    private val financeRepo: FinanceRepository,
    private val prefsStore: UserPrefsStore,
    private val backupDao: BackupRecordDao,
    private val backupManager: BackupManager,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val prefs: StateFlow<AppPreferences> = prefsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppPreferences())

    private val _activeModule = MutableStateFlow(AppModule.DASHBOARD)
    val activeModule: StateFlow<AppModule> = _activeModule.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    val userProfile: StateFlow<UserProfile?> = authOrgRepo.observeUserProfile(currentUserId)
        .catch { err ->
            if (isPureCancellation(err)) throw err
            Log.w(TAG, "Profile observe error", err)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val organizationsState: StateFlow<UiState<List<Organization>>> =
        authOrgRepo.observeOrganizations(currentUserId)
            .toUiState("Failed to load organizations")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val orgMemberships: StateFlow<List<OrgMembership>> =
        authOrgRepo.observeOrgMemberships(currentUserId)
            .catch { err ->
                if (isPureCancellation(err)) throw err
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingInvites: StateFlow<List<OrgInvite>> =
        authOrgRepo.observePendingInvites(currentUserEmail, currentUserId)
            .catch { err ->
                if (isPureCancellation(err)) throw err
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeOrg: StateFlow<Organization?> =
        combine(organizationsState, prefs) { orgsState, appPrefs ->
            val orgs = (orgsState as? UiState.Success)?.data ?: emptyList()
            orgs.firstOrNull { it.id == appPrefs.selectedOrgId } ?: orgs.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val members: StateFlow<List<OrgMember>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else authOrgRepo.observeMembers(org.id, currentUserId).catch { err ->
                if (isPureCancellation(err)) throw err; emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sentInvites: StateFlow<List<OrgInvite>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else authOrgRepo.observeOrgSentInvites(org.id, currentUserId).catch { err ->
                if (isPureCancellation(err)) throw err; emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeMember: StateFlow<OrgMember?> = members
        .map { list -> list.firstOrNull { it.userId == currentUserId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val departments: StateFlow<List<Department>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else authOrgRepo.observeDepartments(org.id, currentUserId).catch { err ->
                if (isPureCancellation(err)) throw err; emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val projects: StateFlow<List<Project>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else authOrgRepo.observeProjects(org.id, currentUserId).catch { err ->
                if (isPureCancellation(err)) throw err; emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val accounts: StateFlow<List<CashBankAccount>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else financeRepo.observeAccounts(org.id, currentUserId).catch { err ->
                if (isPureCancellation(err)) throw err; emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val budgets: StateFlow<List<Budget>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else financeRepo.observeBudgets(org.id, currentUserId).catch { err ->
                if (isPureCancellation(err)) throw err; emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val paymentRequests: StateFlow<List<PaymentRequest>> =
        combine(activeOrg, activeMember) { org, member -> org to member }
            .flatMapLatest { (org, member) ->
                if (org == null || member == null) flowOf(emptyList())
                else financeRepo.observePaymentRequests(org.id, member).catch { err ->
                    if (isPureCancellation(err)) throw err; emit(emptyList())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val transactions: StateFlow<List<LedgerTransaction>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else financeRepo.observeTransactions(org.id, currentUserId).catch { err ->
                if (isPureCancellation(err)) throw err; emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val vouchers: StateFlow<List<CashOutVoucher>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else financeRepo.observeVouchers(org.id, currentUserId).catch { err ->
                if (isPureCancellation(err)) throw err; emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else financeRepo.observeAuditLogs(org.id, currentUserId).catch { err ->
                if (isPureCancellation(err)) throw err; emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<AppNotification>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else financeRepo.observeNotifications(org.id, currentUserId).catch { err ->
                if (isPureCancellation(err)) throw err; emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val offlineQueue: StateFlow<List<OfflineQueueEntity>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else financeRepo.observeOfflineQueue(org.id, currentUserId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val backupRecords: StateFlow<List<BackupRecordEntity>> = activeOrg
        .flatMapLatest { org ->
            if (org == null) flowOf(emptyList())
            else backupDao.observeForOrg(org.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            authOrgRepo.ensureUserProfile(firebaseUser)
        }
        // Auto-sync offline queue when online
        viewModelScope.launch {
            combine(isOnline, activeOrg, activeMember, offlineQueue) { online, org, member, queue ->
                Triple(online, org to member, queue.any { it.syncStatus == "PENDING" })
            }.collect { (online, orgMember, hasPending) ->
                val (org, member) = orgMember
                if (online && org != null && member != null && hasPending) {
                    val (synced, conflicts) = financeRepo.syncOfflineQueue(org, member)
                    if (synced > 0 || conflicts > 0) {
                        val lang = prefs.value.language
                        _messages.tryEmit(
                            AppStrings.t(
                                lang,
                                "Sinkronisasi offline: $synced berhasil, $conflicts konflik",
                                "Offline sync: $synced synced, $conflicts conflicts"
                            )
                        )
                    }
                }
            }
        }
        // Auto daily backup check (every 24h)
        viewModelScope.launch {
            combine(activeOrg, prefs, accounts) { org, appPrefs, accs ->
                Triple(org, appPrefs, accs.isNotEmpty())
            }.collect { (org, appPrefs, _) ->
                if (org != null && appPrefs.autoBackupEnabled && org.autoBackupEnabled) {
                    val now = System.currentTimeMillis()
                    if (now - appPrefs.lastAutoBackupMillis >= DAY_MILLIS) {
                        triggerBackup(isAutomatic = true)
                    }
                }
            }
        }
    }

    fun selectModule(module: AppModule) {
        _activeModule.value = module
    }

    fun selectOrganization(orgId: String) {
        viewModelScope.launch { prefsStore.setSelectedOrgId(orgId) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsStore.setLanguage(language) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setDarkTheme(enabled) }
    }

    fun setAutoBackup(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setAutoBackupEnabled(enabled) }
    }

    fun createOrganization(
        name: String,
        code: String,
        description: String,
        creatorRole: OrgRole
    ) = launchAction { lang ->
        val res = authOrgRepo.createOrganization(name, code, description, creatorRole, lang.code)
        if (res.isSuccess) {
            res.getOrNull()?.let { prefsStore.setSelectedOrgId(it) }
            AppStrings.t(lang, "Organisasi berhasil dibuat", "Organization created successfully")
        } else {
            val err = res.exceptionOrNull()?.message
            if (err == "MAX_ORGS_REACHED") {
                AppStrings.t(lang, "Maksimal 10 organisasi per akun telah tercapai", "Maximum 10 organizations per account reached")
            } else {
                err ?: AppStrings.t(lang, "Gagal membuat organisasi", "Failed to create organization")
            }
        }
    }

    fun acceptInvite(invite: OrgInvite) = launchAction { lang ->
        val res = authOrgRepo.acceptInvite(invite)
        if (res.isSuccess) {
            prefsStore.setSelectedOrgId(invite.orgId)
            AppStrings.t(lang, "Berhasil bergabung ke ${invite.orgName}", "Joined ${invite.orgName}")
        } else {
            res.exceptionOrNull()?.message ?: "Failed to accept invite"
        }
    }

    fun updateOrganizationDetails(org: Organization, name: String, code: String, description: String) = launchAction { lang ->
        val actorIfSame = if (org.id == activeOrg.value?.id) activeMember.value else null
        val res = authOrgRepo.updateOrganizationSettings(
            org = org,
            newName = name,
            newCode = code,
            newDesc = description,
            autoBackupEnabled = org.autoBackupEnabled,
            defaultLanguage = org.defaultLanguage,
            actor = actorIfSame
        )
        if (res.isSuccess) AppStrings.t(lang, "Organisasi diperbarui", "Organization updated")
        else res.exceptionOrNull()?.message ?: AppStrings.t(lang, "Gagal memperbarui organisasi", "Failed to update organization")
    }

    fun inviteMember(email: String, role: OrgRole, departmentId: String) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = authOrgRepo.inviteMember(org, email, role, departmentId, actor)
        if (res.isSuccess) AppStrings.t(lang, "Undangan dikirim ke $email", "Invitation sent to $email")
        else res.exceptionOrNull()?.message ?: "Failed"
    }

    fun deleteInvite(invite: OrgInvite) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = authOrgRepo.deleteInvite(org, invite, actor)
        if (res.isSuccess) AppStrings.t(lang, "Undangan untuk ${invite.inviteeEmail} dihapus", "Invitation for ${invite.inviteeEmail} deleted")
        else res.exceptionOrNull()?.message ?: AppStrings.t(lang, "Gagal menghapus undangan", "Failed to delete invitation")
    }

    fun updateMemberDetails(target: OrgMember, displayName: String, role: OrgRole, deptId: String, active: Boolean) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = authOrgRepo.updateMemberDetails(org, members.value, target, displayName, role, deptId, active, actor)
        if (res.isSuccess) AppStrings.t(lang, "Data anggota diperbarui", "Member details updated")
        else when (res.exceptionOrNull()?.message) {
            "LAST_ADMIN_PROTECTED" -> AppStrings.t(lang, "Organisasi harus memiliki minimal satu admin aktif (Ketua/Bendahara)", "Organization must keep at least one active admin")
            else -> res.exceptionOrNull()?.message ?: "Failed"
        }
    }

    fun deleteMember(target: OrgMember) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = authOrgRepo.deleteMember(org, members.value, target, actor)
        if (res.isSuccess) AppStrings.t(lang, "Anggota dihapus dari organisasi", "Member removed from organization")
        else when (res.exceptionOrNull()?.message) {
            "CANNOT_DELETE_SELF" -> AppStrings.t(lang, "Tidak dapat menghapus akun sendiri dari organisasi", "Cannot remove your own account")
            "LAST_ADMIN_PROTECTED" -> AppStrings.t(lang, "Admin aktif terakhir tidak dapat dihapus", "Cannot remove the last active admin")
            else -> res.exceptionOrNull()?.message ?: "Failed"
        }
    }

    fun createDepartment(name: String, code: String, headUid: String, desc: String) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = authOrgRepo.createDepartment(org, name, code, headUid, desc, actor)
        if (res.isSuccess) AppStrings.t(lang, "Bidang ditambahkan", "Department added")
        else res.exceptionOrNull()?.message ?: "Failed"
    }

    fun updateDepartment(dept: Department, name: String, code: String, headUid: String, desc: String, active: Boolean) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = authOrgRepo.updateDepartment(org, dept, name, code, headUid, desc, active, actor)
        if (res.isSuccess) AppStrings.t(lang, "Bidang diperbarui", "Department updated")
        else res.exceptionOrNull()?.message ?: "Failed"
    }

    fun deleteDepartment(dept: Department) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = authOrgRepo.deleteDepartment(org, dept, actor)
        if (res.isSuccess) {
            AppStrings.t(lang, "Bidang dihapus", "Department deleted")
        } else {
            if (res.exceptionOrNull()?.message == "DEPT_IN_USE") {
                AppStrings.t(
                    lang,
                    "Bidang masih dipakai di anggaran, pengajuan, atau transaksi",
                    "Cannot delete department referenced by budgets, requests, or transactions"
                )
            } else {
                res.exceptionOrNull()?.message ?: "Failed"
            }
        }
    }

    fun createProject(name: String, code: String, desc: String, startDate: String, endDate: String, budget: Long) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = authOrgRepo.createProject(org, name, code, desc, startDate, endDate, budget, actor)
        if (res.isSuccess) AppStrings.t(lang, "Proyek berhasil dibuat", "Project created")
        else res.exceptionOrNull()?.message ?: "Failed"
    }

    fun updateProjectStatus(project: Project, status: ProjectStatus) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = authOrgRepo.updateProjectStatus(org, project, status, actor)
        if (res.isSuccess) AppStrings.t(lang, "Status proyek diperbarui", "Project status updated")
        else res.exceptionOrNull()?.message ?: "Failed"
    }

    fun updateProject(
        project: Project,
        name: String,
        code: String,
        desc: String,
        startDate: String,
        endDate: String,
        status: ProjectStatus,
        budget: Long
    ) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = authOrgRepo.updateProject(org, project, name, code, desc, startDate, endDate, status, budget, actor)
        if (res.isSuccess) AppStrings.t(lang, "Proyek diperbarui", "Project updated")
        else res.exceptionOrNull()?.message ?: "Failed"
    }

    fun deleteProject(project: Project) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = authOrgRepo.deleteProject(org, project, actor)
        if (res.isSuccess) {
            AppStrings.t(lang, "Proyek dihapus", "Project deleted")
        } else {
            if (res.exceptionOrNull()?.message == "PROJECT_IN_USE") {
                AppStrings.t(
                    lang,
                    "Proyek masih dipakai pada anggaran, pengajuan dana, atau transaksi",
                    "Cannot delete project referenced by budgets, requests, or transactions"
                )
            } else {
                res.exceptionOrNull()?.message ?: "Failed"
            }
        }
    }

    fun createAccount(type: AccountType, name: String, number: String, bank: String, openingBalance: Long) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = financeRepo.createAccount(org, type, name, number, bank, openingBalance, actor)
        if (res.isSuccess) AppStrings.t(lang, "Akun kas/bank ditambahkan", "Cash/Bank account created")
        else res.exceptionOrNull()?.message ?: "Failed"
    }

    fun saveBudget(
        existingId: String?,
        projectId: String,
        deptId: String,
        programName: String,
        period: String,
        startDate: String,
        endDate: String,
        amount: Long,
        notes: String
    ) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = financeRepo.createOrUpdateBudget(org, existingId, projectId, deptId, programName, period, startDate, endDate, amount, notes, actor)
        if (res.isSuccess) AppStrings.t(lang, "Anggaran tersimpan", "Budget saved")
        else res.exceptionOrNull()?.message ?: "Failed"
    }

    fun submitPaymentRequest(
        projectId: String,
        deptId: String,
        payee: String,
        category: String,
        description: String,
        amount: Long,
        requestedPaymentDate: String,
        attachmentBase64: String?,
        attachmentName: String?,
        asDraft: Boolean
    ) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        if (!isOnline.value && !asDraft) {
            financeRepo.enqueueOfflineRequestDraft(org.id, actor.userId, projectId, deptId, payee, category, description, amount, requestedPaymentDate)
            return@launchAction AppStrings.t(lang, "Offline: Pengajuan masuk antrean sinkronisasi", "Offline: Request queued for sync")
        }
        val res = financeRepo.submitPaymentRequest(org, projectId, deptId, payee, category, description, amount, requestedPaymentDate, attachmentBase64, attachmentName, asDraft, actor)
        if (res.isSuccess) AppStrings.t(lang, "Pengajuan ${res.getOrNull()} tersimpan", "Request ${res.getOrNull()} saved")
        else res.exceptionOrNull()?.message ?: "Failed"
    }

    fun resubmitRequest(
        request: PaymentRequest,
        projectId: String,
        deptId: String,
        payee: String,
        category: String,
        description: String,
        amount: Long,
        requestedPaymentDate: String,
        attachmentBase64: String?,
        attachmentName: String?
    ) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = financeRepo.resubmitCorrectedRequest(org, request, projectId, deptId, payee, category, description, amount, requestedPaymentDate, attachmentBase64, attachmentName, actor)
        if (res.isSuccess) AppStrings.t(lang, "Revisi dikirim ulang ke Bendahara", "Revised request resubmitted to Treasurer")
        else res.exceptionOrNull()?.message ?: "Failed"
    }

    fun treasurerReview(request: PaymentRequest, forward: Boolean, comment: String) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = financeRepo.treasurerReviewRequest(org, request, forward, comment, actor)
        if (res.isSuccess) {
            AppStrings.t(
                lang,
                if (forward) "Diteruskan ke Ketua untuk persetujuan" else "Dikembalikan untuk koreksi",
                if (forward) "Forwarded to Chairperson for approval" else "Returned for correction"
            )
        } else {
            when (res.exceptionOrNull()?.message) {
                "SELF_APPROVAL_BLOCKED" -> AppStrings.t(lang, "Bendahara tidak dapat memverifikasi pengajuan sendiri", "Treasurer cannot approve/forward their own request")
                "COMMENT_REQUIRED" -> AppStrings.t(lang, "Komentar wajib diisi saat mengembalikan", "Comment required when returning")
                else -> res.exceptionOrNull()?.message ?: "Failed"
            }
        }
    }

    fun chairpersonDecide(request: PaymentRequest, approve: Boolean, comment: String) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val matchingBudget = budgets.value.firstOrNull { it.projectId == request.projectId && it.departmentId == request.departmentId }
        val res = financeRepo.chairpersonDecision(org, request, approve, comment, isOnline.value, matchingBudget, actor)
        if (res.isSuccess) {
            AppStrings.t(
                lang,
                if (approve) "Disetujui • Status: Menunggu Pembayaran" else "Pengajuan ditolak",
                if (approve) "Approved • Status: Awaiting Payment" else "Request rejected"
            )
        } else {
            when (res.exceptionOrNull()?.message) {
                "OFFLINE_APPROVAL_BLOCKED" -> AppStrings.t(lang, "Persetujuan Ketua wajib terhubung ke internet (server-verified)", "Chairperson approval requires internet connectivity")
                "SELF_APPROVAL_BLOCKED" -> AppStrings.t(lang, "Tidak dapat menyetujui pengajuan sendiri", "Cannot approve your own request")
                "COMMENT_REQUIRED" -> AppStrings.t(lang, "Komentar wajib diisi saat menolak", "Comment is required when rejecting")
                else -> res.exceptionOrNull()?.message ?: "Failed"
            }
        }
    }

    fun confirmPayment(request: PaymentRequest, accountId: String, proofBase64: String?, proofName: String?) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val matchingBudget = budgets.value.firstOrNull { it.projectId == request.projectId && it.departmentId == request.departmentId }
        val res = financeRepo.confirmActualPayment(org, request, accountId, proofBase64, proofName, isOnline.value, matchingBudget, actor)
        if (res.isSuccess) {
            AppStrings.t(
                lang,
                "Pembayaran dikonfirmasi & Voucher ${res.getOrNull()} dibuat",
                "Payment confirmed & Voucher ${res.getOrNull()} generated"
            )
        } else {
            when (res.exceptionOrNull()?.message) {
                "OFFLINE_PAYMENT_BLOCKED" -> AppStrings.t(lang, "Konfirmasi pembayaran wajib online", "Payment confirmation requires online connection")
                "INSUFFICIENT_BALANCE" -> AppStrings.t(lang, "Saldo kas/bank tidak mencukupi", "Insufficient account balance")
                "DUPLICATE_OR_UNAPPROVED_PAYMENT" -> AppStrings.t(lang, "Cegah duplikasi: pengajuan sudah dibayar atau belum disetujui", "Duplicate prevented: already paid or unapproved")
                else -> res.exceptionOrNull()?.message ?: "Failed"
            }
        }
    }

    fun recordTransaction(
        type: TransactionType,
        accountId: String,
        destAccountId: String?,
        amount: Long,
        category: String,
        projectId: String,
        deptId: String,
        description: String,
        date: String,
        attachmentBase64: String?,
        attachmentName: String?
    ) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        if (!isOnline.value) {
            financeRepo.enqueueOfflineTransaction(org.id, actor.userId, type, accountId, destAccountId, amount, category, projectId, deptId, description, date)
            return@launchAction AppStrings.t(lang, "Offline: Transaksi disimpan ke antrean sinkronisasi", "Offline: Transaction queued for sync")
        }
        val res = financeRepo.recordLedgerTransaction(org, type, accountId, destAccountId, amount, category, projectId, deptId, description, date, attachmentBase64, attachmentName, actor)
        if (res.isSuccess) AppStrings.t(lang, "Transaksi ${res.getOrNull()} tercatat", "Transaction ${res.getOrNull()} recorded")
        else {
            if (res.exceptionOrNull()?.message == "INSUFFICIENT_BALANCE") {
                AppStrings.t(lang, "Saldo akun sumber tidak mencukupi", "Insufficient source account balance")
            } else {
                res.exceptionOrNull()?.message ?: "Failed"
            }
        }
    }

    fun syncNow() = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        if (!isOnline.value) return@launchAction AppStrings.t(lang, "Perangkat masih offline", "Device is offline")
        val (synced, conflicts) = financeRepo.syncOfflineQueue(org, actor)
        AppStrings.t(lang, "Sinkronisasi selesai: $synced sukses, $conflicts konflik", "Sync complete: $synced synced, $conflicts conflicts")
    }

    fun dismissOfflineItem(uuid: String) {
        viewModelScope.launch { financeRepo.dismissOfflineEntry(uuid) }
    }

    fun markNotificationRead(notificationId: String) {
        val org = activeOrg.value ?: return
        viewModelScope.launch { financeRepo.markNotificationRead(org.id, notificationId) }
    }

    fun updateOrgSettings(name: String, code: String, desc: String, autoBackup: Boolean, defaultLang: AppLanguage) = launchAction { lang ->
        val org = activeOrg.value ?: return@launchAction "No organization"
        val actor = activeMember.value ?: return@launchAction "No member"
        val res = authOrgRepo.updateOrganizationSettings(org, name, code, desc, autoBackup, defaultLang.code, actor)
        if (res.isSuccess) AppStrings.t(lang, "Pengaturan organisasi disimpan", "Organization settings saved")
        else res.exceptionOrNull()?.message ?: "Failed"
    }

    fun triggerBackup(isAutomatic: Boolean = false) {
        val org = activeOrg.value ?: return
        viewModelScope.launch {
            val res = backupManager.createBackupSnapshot(
                org = org,
                members = members.value,
                departments = departments.value,
                projects = projects.value,
                accounts = accounts.value,
                budgets = budgets.value,
                requests = paymentRequests.value,
                transactions = transactions.value,
                vouchers = vouchers.value,
                auditLogs = auditLogs.value,
                backupType = if (isAutomatic) "AUTO_DAILY" else "MANUAL"
            )
            if (res.isSuccess) {
                prefsStore.setLastAutoBackupMillis(System.currentTimeMillis())
                if (!isAutomatic) {
                    _messages.tryEmit(
                        AppStrings.t(prefs.value.language, "Backup berhasil disimpan: ${res.getOrNull()?.fileName}", "Backup saved: ${res.getOrNull()?.fileName}")
                    )
                }
            }
        }
    }

    fun notifyMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    private fun launchAction(block: suspend (AppLanguage) -> String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val msg = block(prefs.value.language)
                _messages.tryEmit(msg)
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun <T> Flow<T>.toUiState(defaultError: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, defaultError, root)
                emit(UiState.Error(root.message ?: defaultError))
            }

    private fun isPureCancellation(error: Throwable): Boolean {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return firestoreError == null && error is CancellationException
    }

    private companion object {
        const val TAG = "KasViewModel"
        const val DAY_MILLIS = 24L * 60L * 60L * 1000L
    }
}
