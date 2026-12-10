package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.data.model.AppModule
import com.example.data.model.OrgRole
import com.example.data.model.Organization
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.ApprovalsScreen
import com.example.ui.screens.AuditTrailScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.CashBookScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DepartmentsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OrganizationsScreen
import com.example.ui.screens.PaymentRequestsScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.UsersRolesScreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KasAppShell(
    currentUid: String,
    viewModel: KasViewModel,
    onSignOut: () -> Unit
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val language = prefs.language
    val activeModule by viewModel.activeModule.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val orgsState by viewModel.organizationsState.collectAsStateWithLifecycle()
    val orgMemberships by viewModel.orgMemberships.collectAsStateWithLifecycle()
    val activeOrg by viewModel.activeOrg.collectAsStateWithLifecycle()
    val pendingInvites by viewModel.pendingInvites.collectAsStateWithLifecycle()
    val sentInvites by viewModel.sentInvites.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val activeMember by viewModel.activeMember.collectAsStateWithLifecycle()
    val departments by viewModel.departments.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val requests by viewModel.paymentRequests.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val vouchers by viewModel.vouchers.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val offlineQueue by viewModel.offlineQueue.collectAsStateWithLifecycle()
    val backupRecords by viewModel.backupRecords.collectAsStateWithLifecycle()

    val organizations = (orgsState as? UiState.Success)?.data ?: emptyList()
    val role = OrgRole.safe(activeMember?.role)
    val unreadNotifications = notifications.count { n ->
        !n.readByUids.contains(currentUid) &&
            (n.targetUid == currentUid || n.targetRoles.contains(role.name) || (n.targetUid == null && n.targetRoles.isEmpty()))
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = activeModule != AppModule.DASHBOARD) {
        viewModel.selectModule(AppModule.DASHBOARD)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 840.dp

        val drawerContent: @Composable () -> Unit = {
            DrawerSidebarContent(
                language = language,
                activeModule = activeModule,
                activeOrg = activeOrg,
                organizations = organizations,
                unreadCount = unreadNotifications,
                onSelectOrg = { viewModel.selectOrganization(it) },
                onSelectModule = { mod ->
                    viewModel.selectModule(mod)
                    if (!isWideScreen) scope.launch { drawerState.close() }
                }
            )
        }

        val mainScaffold: @Composable () -> Unit = {
            Scaffold(
                contentWindowInsets = WindowInsets.statusBars,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        navigationIcon = {
                            if (!isWideScreen) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button")
                                ) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Menu")
                                }
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.kas_organisasi_logo),
                                    contentDescription = AppStrings.appTitle(language),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Column {
                                    Text(
                                        text = AppStrings.moduleTitle(language, activeModule.route),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (activeOrg != null) {
                                        Text(
                                            text = "${activeOrg!!.name} (${activeOrg!!.code})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            OrgQuickSwitcher(
                                language = language,
                                organizations = organizations,
                                activeOrg = activeOrg,
                                onSelectOrg = { viewModel.selectOrganization(it) },
                                onManageOrgs = { viewModel.selectModule(AppModule.ORGANIZATIONS) }
                            )
                            StatusPill(
                                label = if (isOnline) "Online" else "Offline",
                                statusKey = if (isOnline) "ACTIVE" else "CONFLICT",
                                modifier = Modifier.padding(end = 4.dp)
                            )
                            IconButton(
                                onClick = { viewModel.selectModule(AppModule.NOTIFICATIONS) },
                                modifier = Modifier.testTag("top_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadNotifications > 0) {
                                            Badge { Text("$unreadNotifications") }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.Notifications, contentDescription = AppStrings.moduleTitle(language, "notifications"))
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isWideScreen) {
                        val bottomTabs = listOf(
                            AppModule.DASHBOARD,
                            AppModule.REQUESTS,
                            AppModule.APPROVALS,
                            AppModule.REPORTS
                        )
                        NavigationBar(windowInsets = WindowInsets.navigationBars) {
                            bottomTabs.forEach { mod ->
                                NavigationBarItem(
                                    selected = activeModule == mod,
                                    onClick = { viewModel.selectModule(mod) },
                                    icon = { Icon(moduleIcon(mod), contentDescription = AppStrings.moduleTitle(language, mod.route)) },
                                    label = {
                                        Text(
                                            text = AppStrings.moduleTitle(language, mod.route),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("bottom_tab_${mod.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding)
                ) {
                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 1120.dp)
                                .fillMaxSize()
                        ) {
                            when (orgsState) {
                                is UiState.Loading -> {
                                    EmptyStatePanel(
                                        icon = Icons.Filled.AccountBalance,
                                        title = AppStrings.t(language, "Memuat data organisasi...", "Loading organizations..."),
                                        subtitle = AppStrings.t(language, "Menghubungkan ke buku kas Firestore.", "Connecting to Firestore ledger.")
                                    )
                                }

                                is UiState.Error -> {
                                    EmptyStatePanel(
                                        icon = Icons.Filled.Business,
                                        title = AppStrings.t(language, "Gagal memuat organisasi", "Failed to load organizations"),
                                        subtitle = (orgsState as UiState.Error).message
                                    )
                                }

                                is UiState.Success -> {
                                    ModuleRouter(
                                        module = activeModule,
                                        language = language,
                                        currentUid = currentUid,
                                        isWideScreen = isWideScreen,
                                        isOnline = isOnline,
                                        viewModel = viewModel,
                                        organizations = organizations,
                                        orgMemberships = orgMemberships,
                                        activeOrg = activeOrg,
                                        activeMember = activeMember,
                                        pendingInvites = pendingInvites,
                                        sentInvites = sentInvites,
                                        members = members,
                                        departments = departments,
                                        projects = projects,
                                        accounts = accounts,
                                        budgets = budgets,
                                        requests = requests,
                                        transactions = transactions,
                                        vouchers = vouchers,
                                        auditLogs = auditLogs,
                                        notifications = notifications,
                                        offlineQueue = offlineQueue,
                                        backupRecords = backupRecords,
                                        prefs = prefs,
                                        onSignOut = onSignOut
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                PermanentDrawerSheet(modifier = Modifier.width(270.dp)) {
                    drawerContent()
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    mainScaffold()
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(modifier = Modifier.width(290.dp)) {
                        drawerContent()
                    }
                }
            ) {
                mainScaffold()
            }
        }
    }
}

@Composable
private fun DrawerSidebarContent(
    language: AppLanguage,
    activeModule: AppModule,
    activeOrg: Organization?,
    organizations: List<Organization>,
    unreadCount: Int,
    onSelectOrg: (String) -> Unit,
    onSelectModule: (AppModule) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp, horizontal = 10.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.kas_organisasi_logo),
                    contentDescription = AppStrings.appTitle(language),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "KAS ORGANISASI",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        activeOrg?.name ?: AppStrings.t(language, "Belum ada organisasi", "No organization"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (organizations.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                organizations.take(3).forEach { org ->
                    TextButton(
                        onClick = { onSelectOrg(org.id) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(org.code, maxLines = 1, fontWeight = if (org.id == activeOrg?.id) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider()
        Spacer(Modifier.height(6.dp))

        AppModule.entries.forEach { mod ->
            NavigationDrawerItem(
                selected = activeModule == mod,
                onClick = { onSelectModule(mod) },
                icon = { Icon(moduleIcon(mod), contentDescription = null, modifier = Modifier.size(20.dp)) },
                label = {
                    Text(
                        text = AppStrings.moduleTitle(language, mod.route),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                badge = if (mod == AppModule.NOTIFICATIONS && unreadCount > 0) {
                    { Badge { Text("$unreadCount") } }
                } else null,
                modifier = Modifier.padding(vertical = 2.dp).testTag("drawer_item_${mod.route}")
            )
        }
    }
}

@Composable
private fun OrgQuickSwitcher(
    language: AppLanguage,
    organizations: List<Organization>,
    activeOrg: Organization?,
    onSelectOrg: (String) -> Unit,
    onManageOrgs: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, modifier = Modifier.testTag("org_switcher_button")) {
            Text(activeOrg?.code ?: "ORG", fontWeight = FontWeight.Bold)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Switch organization")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            organizations.forEach { org ->
                DropdownMenuItem(
                    text = { Text("${org.code} • ${org.name}") },
                    onClick = {
                        onSelectOrg(org.id)
                        expanded = false
                    }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(AppStrings.t(language, "Kelola Organisasi (${organizations.size}/10)", "Manage Orgs (${organizations.size}/10)")) },
                onClick = {
                    expanded = false
                    onManageOrgs()
                }
            )
        }
    }
}

@Composable
private fun ModuleRouter(
    module: AppModule,
    language: AppLanguage,
    currentUid: String,
    isWideScreen: Boolean,
    isOnline: Boolean,
    viewModel: KasViewModel,
    organizations: List<Organization>,
    orgMemberships: List<com.example.data.model.OrgMembership>,
    activeOrg: Organization?,
    activeMember: com.example.data.model.OrgMember?,
    pendingInvites: List<com.example.data.model.OrgInvite>,
    sentInvites: List<com.example.data.model.OrgInvite>,
    members: List<com.example.data.model.OrgMember>,
    departments: List<com.example.data.model.Department>,
    projects: List<com.example.data.model.Project>,
    accounts: List<com.example.data.model.CashBankAccount>,
    budgets: List<com.example.data.model.Budget>,
    requests: List<com.example.data.model.PaymentRequest>,
    transactions: List<com.example.data.model.LedgerTransaction>,
    vouchers: List<com.example.data.model.CashOutVoucher>,
    auditLogs: List<com.example.data.model.AuditLog>,
    notifications: List<com.example.data.model.AppNotification>,
    offlineQueue: List<com.example.data.local.OfflineQueueEntity>,
    backupRecords: List<com.example.data.local.BackupRecordEntity>,
    prefs: com.example.data.local.AppPreferences,
    onSignOut: () -> Unit
) {
    val role = OrgRole.safe(activeMember?.role)
    val canManageOrg = role.canManageOrgStructure()
    val canManageFinance = role.canManageFinance()
    val adminOrgIds = remember(orgMemberships, activeOrg, activeMember) {
        val base = orgMemberships
            .filter { it.role == OrgRole.KETUA.name || it.role == OrgRole.BENDAHARA.name }
            .map { it.orgId }
            .toMutableSet()
        activeOrg?.let { cur ->
            if (OrgRole.safe(activeMember?.role).canManageOrgStructure()) base.add(cur.id)
            else base.remove(cur.id)
        }
        base.toSet()
    }

    when (module) {
        AppModule.DASHBOARD -> DashboardScreen(
            language = language,
            activeOrg = activeOrg,
            activeMember = activeMember,
            accounts = accounts,
            budgets = budgets,
            transactions = transactions,
            requests = requests,
            offlineQueue = offlineQueue,
            isWideScreen = isWideScreen,
            onNavigate = { viewModel.selectModule(it) },
            onSyncNow = { viewModel.syncNow() }
        )

        AppModule.ORGANIZATIONS -> OrganizationsScreen(
            language = language,
            organizations = organizations,
            activeOrg = activeOrg,
            adminOrgIds = adminOrgIds,
            pendingInvites = pendingInvites,
            onSelectOrg = { viewModel.selectOrganization(it) },
            onCreateOrg = { n, c, d, r -> viewModel.createOrganization(n, c, d, r) },
            onUpdateOrg = { org, n, c, d -> viewModel.updateOrganizationDetails(org, n, c, d) },
            onAcceptInvite = { viewModel.acceptInvite(it) }
        )

        AppModule.PROJECTS -> ProjectsScreen(
            language = language,
            projects = projects,
            canManage = canManageOrg,
            onCreateProject = { n, c, d, s, e, b -> viewModel.createProject(n, c, d, s, e, b) },
            onUpdateProject = { p, n, c, d, s, e, st, b -> viewModel.updateProject(p, n, c, d, s, e, st, b) },
            onDeleteProject = { p -> viewModel.deleteProject(p) },
            onUpdateStatus = { p, st -> viewModel.updateProjectStatus(p, st) }
        )

        AppModule.USERS -> UsersRolesScreen(
            language = language,
            currentUid = currentUid,
            members = members,
            sentInvites = sentInvites,
            departments = departments,
            canManage = canManageOrg,
            onInviteMember = { em, r, dep -> viewModel.inviteMember(em, r, dep) },
            onUpdateMember = { m, n, r, dep, act -> viewModel.updateMemberDetails(m, n, r, dep, act) },
            onDeleteMember = { m -> viewModel.deleteMember(m) },
            onDeleteInvite = { inv -> viewModel.deleteInvite(inv) }
        )

        AppModule.DEPARTMENTS -> DepartmentsScreen(
            language = language,
            departments = departments,
            canManage = canManageOrg,
            onCreateDepartment = { n, c, d -> viewModel.createDepartment(n, c, "", d) },
            onUpdateDepartment = { dept, n, c, d, act -> viewModel.updateDepartment(dept, n, c, dept.headUid, d, act) },
            onDeleteDepartment = { dept -> viewModel.deleteDepartment(dept) }
        )

        AppModule.ACCOUNTS -> AccountsScreen(
            language = language,
            accounts = accounts,
            canManageFinance = canManageFinance,
            onCreateAccount = { t, n, num, bank, bal -> viewModel.createAccount(t, n, num, bank, bal) }
        )

        AppModule.INCOME -> TransactionsScreen(
            language = language,
            initialType = TransactionType.INCOME,
            transactions = transactions,
            accounts = accounts,
            projects = projects,
            departments = departments,
            canManageFinance = canManageFinance,
            onRecordTransaction = { t, a, da, amt, cat, p, dep, desc, dt, b64, fn ->
                viewModel.recordTransaction(t, a, da, amt, cat, p, dep, desc, dt, b64, fn)
            }
        )

        AppModule.EXPENSES -> TransactionsScreen(
            language = language,
            initialType = TransactionType.EXPENSE,
            transactions = transactions,
            accounts = accounts,
            projects = projects,
            departments = departments,
            canManageFinance = canManageFinance,
            onRecordTransaction = { t, a, da, amt, cat, p, dep, desc, dt, b64, fn ->
                viewModel.recordTransaction(t, a, da, amt, cat, p, dep, desc, dt, b64, fn)
            }
        )

        AppModule.REQUESTS -> PaymentRequestsScreen(
            language = language,
            currentUid = currentUid,
            activeMember = activeMember,
            requests = requests,
            projects = projects,
            departments = departments,
            budgets = budgets,
            accounts = accounts,
            isOnline = isOnline,
            onSubmitRequest = { p, d, pay, cat, desc, amt, dt, b64, fn, draft ->
                viewModel.submitPaymentRequest(p, d, pay, cat, desc, amt, dt, b64, fn, draft)
            },
            onResubmitRequest = { req, p, d, pay, cat, desc, amt, dt, b64, fn ->
                viewModel.resubmitRequest(req, p, d, pay, cat, desc, amt, dt, b64, fn)
            },
            onTreasurerReview = { req, fwd, cmt -> viewModel.treasurerReview(req, fwd, cmt) },
            onChairpersonDecide = { req, app, cmt -> viewModel.chairpersonDecide(req, app, cmt) },
            onConfirmPayment = { req, accId, b64, fn -> viewModel.confirmPayment(req, accId, b64, fn) }
        )

        AppModule.BUDGETS -> BudgetsScreen(
            language = language,
            budgets = budgets,
            projects = projects,
            departments = departments,
            canManage = canManageFinance,
            onSaveBudget = { id, p, d, prog, per, start, end, amt, notes ->
                viewModel.saveBudget(id, p, d, prog, per, start, end, amt, notes)
            }
        )

        AppModule.APPROVALS -> ApprovalsScreen(
            language = language,
            currentUid = currentUid,
            activeMember = activeMember,
            requests = requests,
            projects = projects,
            departments = departments,
            isOnline = isOnline,
            onChairpersonDecide = { req, app, cmt -> viewModel.chairpersonDecide(req, app, cmt) }
        )

        AppModule.CASHBOOK -> CashBookScreen(
            language = language,
            accounts = accounts,
            transactions = transactions,
            vouchers = vouchers
        )

        AppModule.REPORTS -> ReportsScreen(
            language = language,
            activeOrg = activeOrg,
            accounts = accounts,
            projects = projects,
            departments = departments,
            budgets = budgets,
            transactions = transactions,
            requests = requests,
            onMessage = { viewModel.notifyMessage(it) }
        )

        AppModule.AUDIT -> AuditTrailScreen(language = language, logs = auditLogs)

        AppModule.NOTIFICATIONS -> NotificationsScreen(
            language = language,
            currentUid = currentUid,
            activeMember = activeMember,
            notifications = notifications,
            onMarkReadAndNavigate = { notif ->
                viewModel.markNotificationRead(notif.id)
                val target = AppModule.entries.firstOrNull { it.route == notif.moduleRoute } ?: AppModule.REQUESTS
                viewModel.selectModule(target)
            }
        )

        AppModule.SETTINGS -> SettingsScreen(
            language = language,
            prefs = prefs,
            activeOrg = activeOrg,
            activeMember = activeMember,
            offlineQueue = offlineQueue,
            backupRecords = backupRecords,
            isOnline = isOnline,
            onSetLanguage = { viewModel.setLanguage(it) },
            onSetDarkTheme = { viewModel.setDarkTheme(it) },
            onSetAutoBackup = { viewModel.setAutoBackup(it) },
            onUpdateOrgSettings = { n, c, d, ab, lang -> viewModel.updateOrgSettings(n, c, d, ab, lang) },
            onSyncNow = { viewModel.syncNow() },
            onDismissOffline = { viewModel.dismissOfflineItem(it) },
            onBackupNow = { viewModel.triggerBackup(isAutomatic = false) },
            onSignOut = onSignOut
        )
    }
}

private fun moduleIcon(module: AppModule): ImageVector = when (module) {
    AppModule.DASHBOARD -> Icons.Filled.Dashboard
    AppModule.ORGANIZATIONS -> Icons.Filled.Business
    AppModule.PROJECTS -> Icons.Filled.Folder
    AppModule.USERS -> Icons.Filled.Group
    AppModule.DEPARTMENTS -> Icons.Filled.Apartment
    AppModule.ACCOUNTS -> Icons.Filled.AccountBalance
    AppModule.INCOME -> Icons.Filled.ArrowDownward
    AppModule.EXPENSES -> Icons.Filled.ArrowUpward
    AppModule.REQUESTS -> Icons.Filled.Assignment
    AppModule.BUDGETS -> Icons.Filled.PieChart
    AppModule.APPROVALS -> Icons.Filled.VerifiedUser
    AppModule.CASHBOOK -> Icons.Filled.Book
    AppModule.REPORTS -> Icons.Filled.Assessment
    AppModule.AUDIT -> Icons.Filled.History
    AppModule.NOTIFICATIONS -> Icons.Filled.Notifications
    AppModule.SETTINGS -> Icons.Filled.Settings
}
