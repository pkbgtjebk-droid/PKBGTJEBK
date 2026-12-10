package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.Department
import com.example.data.model.OrgInvite
import com.example.data.model.OrgMember
import com.example.data.model.OrgRole
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ExpenseRed

@Composable
fun DepartmentsScreen(
    language: AppLanguage,
    departments: List<Department>,
    canManage: Boolean,
    onCreateDepartment: (String, String, String) -> Unit,
    onUpdateDepartment: (Department, String, String, String, Boolean) -> Unit,
    onDeleteDepartment: (Department) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var editingDept by remember { mutableStateOf<Department?>(null) }
    var deletingDept by remember { mutableStateOf<Department?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(AppStrings.moduleTitle(language, "departments"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${departments.size} ${AppStrings.t(language, "bidang terdaftar", "departments registered")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (canManage) {
                        Button(onClick = { showDialog = true }, modifier = Modifier.testTag("create_dept_button")) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(AppStrings.t(language, "Bidang", "Dept"))
                        }
                    }
                }
            }
        }

        if (departments.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Apartment,
                    title = AppStrings.t(language, "Belum ada bidang", "No departments"),
                    subtitle = AppStrings.t(language, "Tambahkan bidang untuk struktur pengajuan dan anggaran.", "Add departments for request and budget scoping.")
                )
            }
        } else {
            items(departments, key = { it.id }) { dept ->
                LedgerCard(onClick = if (canManage) { { editingDept = dept } } else null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${dept.code} • ${dept.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            if (dept.description.isNotBlank()) {
                                Text(dept.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            StatusPill(
                                label = if (dept.active) AppStrings.t(language, "AKTIF", "ACTIVE") else AppStrings.t(language, "NONAKTIF", "INACTIVE"),
                                statusKey = if (dept.active) "ACTIVE" else "DRAFT"
                            )
                            if (canManage) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = { editingDept = dept },
                                        modifier = Modifier.testTag("edit_dept_${dept.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = AppStrings.t(language, "Ubah bidang ${dept.name}", "Edit department ${dept.name}"),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { deletingDept = dept },
                                        modifier = Modifier.testTag("delete_dept_${dept.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = AppStrings.t(language, "Hapus bidang ${dept.name}", "Delete department ${dept.name}"),
                                            tint = ExpenseRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(AppStrings.t(language, "Tambah Bidang", "Add Department")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(AppStrings.t(language, "Nama Bidang", "Department Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("create_dept_name_input")
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase().take(12) },
                        label = { Text(AppStrings.t(language, "Kode (cth: OPS)", "Code")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("create_dept_code_input")
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(AppStrings.t(language, "Deskripsi", "Description")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateDepartment(name, code, desc)
                        showDialog = false
                    },
                    enabled = name.trim().length >= 2 && code.trim().length >= 2,
                    modifier = Modifier.testTag("confirm_create_dept")
                ) { Text(AppStrings.t(language, "Simpan", "Save")) }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text(AppStrings.t(language, "Batal", "Cancel")) } }
        )
    }

    editingDept?.let { dept ->
        var name by remember(dept.id) { mutableStateOf(dept.name) }
        var code by remember(dept.id) { mutableStateOf(dept.code) }
        var desc by remember(dept.id) { mutableStateOf(dept.description) }
        var active by remember(dept.id) { mutableStateOf(dept.active) }

        AlertDialog(
            onDismissRequest = { editingDept = null },
            title = { Text(AppStrings.t(language, "Ubah Bidang", "Edit Department")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(AppStrings.t(language, "Nama Bidang", "Department Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_dept_name_input")
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase().take(12) },
                        label = { Text(AppStrings.t(language, "Kode (cth: OPS)", "Code")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_dept_code_input")
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(AppStrings.t(language, "Deskripsi", "Description")) },
                        modifier = Modifier.fillMaxWidth().testTag("edit_dept_desc_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(AppStrings.t(language, "Status Aktif", "Active Status"))
                        Switch(
                            checked = active,
                            onCheckedChange = { active = it },
                            modifier = Modifier.testTag("edit_dept_active_switch")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateDepartment(
                            dept,
                            name,
                            code,
                            desc,
                            active
                        )
                        editingDept = null
                    },
                    enabled = name.trim().length >= 2 && code.trim().length >= 2,
                    modifier = Modifier.testTag("confirm_edit_dept")
                ) { Text(AppStrings.t(language, "Simpan", "Save")) }
            },
            dismissButton = {
                TextButton(onClick = { editingDept = null }) {
                    Text(AppStrings.t(language, "Batal", "Cancel"))
                }
            }
        )
    }

    deletingDept?.let { dept ->
        AlertDialog(
            onDismissRequest = { deletingDept = null },
            title = { Text(AppStrings.t(language, "Hapus Bidang?", "Delete Department?")) },
            text = {
                Text(
                    AppStrings.t(
                        language,
                        "Yakin ingin menghapus bidang \"${dept.name}\" (${dept.code})? Bidang yang masih dipakai pada anggaran, pengajuan dana, atau transaksi tidak dapat dihapus.",
                        "Are you sure you want to delete department \"${dept.name}\" (${dept.code})? Departments referenced by budgets, payment requests, or transactions cannot be deleted."
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDepartment(dept)
                        deletingDept = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
                    modifier = Modifier.testTag("confirm_delete_dept")
                ) { Text(AppStrings.t(language, "Hapus", "Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { deletingDept = null }) {
                    Text(AppStrings.t(language, "Batal", "Cancel"))
                }
            }
        )
    }
}

@Composable
fun UsersRolesScreen(
    language: AppLanguage,
    currentUid: String,
    members: List<OrgMember>,
    sentInvites: List<OrgInvite>,
    departments: List<Department>,
    canManage: Boolean,
    onInviteMember: (String, OrgRole, String) -> Unit,
    onUpdateMember: (OrgMember, String, OrgRole, String, Boolean) -> Unit,
    onDeleteMember: (OrgMember) -> Unit,
    onDeleteInvite: (OrgInvite) -> Unit
) {
    var showInviteDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<OrgMember?>(null) }
    var deletingMember by remember { mutableStateOf<OrgMember?>(null) }
    var deletingInvite by remember { mutableStateOf<OrgInvite?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(AppStrings.moduleTitle(language, "users"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            AppStrings.t(language, "${members.size} anggota terdaftar • Kontrol akses 4 peran", "${members.size} members • 4-role RBAC"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canManage) {
                        Button(onClick = { showInviteDialog = true }, modifier = Modifier.testTag("invite_member_button")) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(AppStrings.t(language, "Undang", "Invite"))
                        }
                    }
                }
            }
        }

        items(members, key = { it.userId }) { member ->
            val deptName = departments.firstOrNull { it.id == member.departmentId }?.name ?: member.departmentId
            LedgerCard(onClick = if (canManage) { { editingMember = member } } else null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(member.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(member.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${AppStrings.t(language, "Bidang:", "Dept:")} $deptName", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        StatusPill(
                            label = AppStrings.roleLabel(language, member.role),
                            statusKey = if (member.active) "ACTIVE" else "REJECTED"
                        )
                        if (canManage) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = { editingMember = member },
                                    modifier = Modifier.testTag("edit_member_${member.userId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = AppStrings.t(language, "Ubah anggota ${member.displayName}", "Edit member ${member.displayName}"),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { deletingMember = member },
                                    modifier = Modifier.testTag("delete_member_${member.userId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = AppStrings.t(language, "Hapus anggota ${member.displayName}", "Delete member ${member.displayName}"),
                                        tint = ExpenseRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (canManage && sentInvites.isNotEmpty()) {
            item {
                Text(
                    AppStrings.t(language, "Undangan Menunggu Konfirmasi (${sentInvites.size})", "Pending Invitations (${sentInvites.size})"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(sentInvites, key = { "inv_${it.id}" }) { invite ->
                val deptName = departments.firstOrNull { it.id == invite.departmentId }?.name ?: invite.departmentId
                LedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(invite.inviteeEmail, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("${AppStrings.t(language, "Bidang:", "Dept:")} $deptName", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            StatusPill(
                                label = AppStrings.roleLabel(language, invite.role),
                                statusKey = "SUBMITTED_TO_TREASURER"
                            )
                            IconButton(
                                onClick = { deletingInvite = invite },
                                modifier = Modifier.testTag("delete_invite_${invite.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = AppStrings.t(language, "Hapus undangan ${invite.inviteeEmail}", "Delete invitation ${invite.inviteeEmail}"),
                                    tint = ExpenseRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        var email by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(OrgRole.ANGGOTA_BIDANG) }
        var dept by remember { mutableStateOf(departments.firstOrNull()) }

        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            title = { Text(AppStrings.t(language, "Undang Anggota via Email Google", "Invite Member via Google Email")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Google") },
                        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("invite_member_email_input")
                    )
                    DropdownSelector(
                        label = AppStrings.t(language, "Peran", "Role"),
                        items = OrgRole.entries,
                        selectedItem = role,
                        itemLabel = { AppStrings.roleLabel(language, it.name) },
                        onSelected = { role = it }
                    )
                    if (departments.isNotEmpty()) {
                        DropdownSelector(
                            label = AppStrings.t(language, "Bidang", "Department"),
                            items = departments,
                            selectedItem = dept,
                            itemLabel = { it.name },
                            onSelected = { dept = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onInviteMember(email, role, dept?.id ?: "dept_umum")
                        showInviteDialog = false
                    },
                    enabled = email.contains("@") && email.length >= 5,
                    modifier = Modifier.testTag("confirm_invite_member")
                ) { Text(AppStrings.t(language, "Kirim Undangan", "Send Invite")) }
            },
            dismissButton = { TextButton(onClick = { showInviteDialog = false }) { Text(AppStrings.t(language, "Batal", "Cancel")) } }
        )
    }

    editingMember?.let { target ->
        var displayName by remember(target.userId) { mutableStateOf(target.displayName) }
        var role by remember(target.userId) { mutableStateOf(OrgRole.safe(target.role)) }
        var dept by remember(target.userId) {
            mutableStateOf(departments.firstOrNull { it.id == target.departmentId } ?: departments.firstOrNull())
        }
        var active by remember(target.userId) { mutableStateOf(target.active) }

        AlertDialog(
            onDismissRequest = { editingMember = null },
            title = { Text(AppStrings.t(language, "Ubah Pengguna & Peran", "Edit User & Role")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text(AppStrings.t(language, "Nama Pengguna", "Member Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_member_name_input")
                    )
                    DropdownSelector(
                        label = AppStrings.t(language, "Peran", "Role"),
                        items = OrgRole.entries,
                        selectedItem = role,
                        itemLabel = { AppStrings.roleLabel(language, it.name) },
                        onSelected = { role = it },
                        testTag = "edit_member_role_selector"
                    )
                    if (departments.isNotEmpty()) {
                        DropdownSelector(
                            label = AppStrings.t(language, "Bidang", "Department"),
                            items = departments,
                            selectedItem = dept,
                            itemLabel = { it.name },
                            onSelected = { dept = it },
                            testTag = "edit_member_dept_selector"
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(AppStrings.t(language, "Status Aktif", "Active Member"))
                        Switch(
                            checked = active,
                            onCheckedChange = { active = it },
                            modifier = Modifier.testTag("edit_member_active_switch")
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (target.userId != currentUid) {
                        TextButton(
                            onClick = {
                                editingMember = null
                                deletingMember = target
                            },
                            modifier = Modifier.testTag("edit_member_delete_button")
                        ) {
                            Text(AppStrings.t(language, "Hapus", "Remove"), color = ExpenseRed)
                        }
                    }
                    Button(
                        onClick = {
                            onUpdateMember(target, displayName, role, dept?.id ?: target.departmentId, active)
                            editingMember = null
                        },
                        enabled = displayName.trim().isNotEmpty(),
                        modifier = Modifier.testTag("confirm_edit_member")
                    ) { Text(AppStrings.t(language, "Simpan", "Save")) }
                }
            },
            dismissButton = { TextButton(onClick = { editingMember = null }) { Text(AppStrings.t(language, "Batal", "Cancel")) } }
        )
    }

    deletingMember?.let { target ->
        val isSelf = target.userId == currentUid
        AlertDialog(
            onDismissRequest = { deletingMember = null },
            title = {
                Text(
                    if (isSelf) AppStrings.t(language, "Tidak Dapat Menghapus Akun Sendiri", "Cannot Remove Own Account")
                    else AppStrings.t(language, "Hapus Pengguna?", "Remove Member?")
                )
            },
            text = {
                Text(
                    if (isSelf) {
                        AppStrings.t(
                            language,
                            "Anda sedang masuk sebagai \"${target.displayName}\". Akun sendiri tidak dapat dihapus langsung agar organisasi tetap memiliki pengelola aktif.",
                            "You are currently signed in as \"${target.displayName}\". Your own active account cannot be removed directly."
                        )
                    } else {
                        AppStrings.t(
                            language,
                            "Yakin ingin menghapus \"${target.displayName}\" (${target.email}) dari organisasi ini? Akses pengguna ke data organisasi akan dicabut, sementara riwayat transaksi tetap terjaga.",
                            "Are you sure you want to remove \"${target.displayName}\" (${target.email}) from this organization? Their access will be revoked while financial history remains intact."
                        )
                    }
                )
            },
            confirmButton = {
                if (isSelf) {
                    Button(
                        onClick = { deletingMember = null },
                        modifier = Modifier.testTag("confirm_delete_self_info")
                    ) { Text(AppStrings.t(language, "Mengerti", "Got It")) }
                } else {
                    Button(
                        onClick = {
                            onDeleteMember(target)
                            deletingMember = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
                        modifier = Modifier.testTag("confirm_delete_member")
                    ) { Text(AppStrings.t(language, "Hapus", "Remove")) }
                }
            },
            dismissButton = if (isSelf) null else {
                {
                    TextButton(onClick = { deletingMember = null }) {
                        Text(AppStrings.t(language, "Batal", "Cancel"))
                    }
                }
            }
        )
    }

    deletingInvite?.let { invite ->
        AlertDialog(
            onDismissRequest = { deletingInvite = null },
            title = { Text(AppStrings.t(language, "Hapus Undangan?", "Delete Invitation?")) },
            text = {
                Text(
                    AppStrings.t(
                        language,
                        "Yakin ingin membatalkan dan menghapus undangan untuk \"${invite.inviteeEmail}\"?",
                        "Are you sure you want to cancel and delete the invitation for \"${invite.inviteeEmail}\"?"
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteInvite(invite)
                        deletingInvite = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
                    modifier = Modifier.testTag("confirm_delete_invite")
                ) { Text(AppStrings.t(language, "Hapus", "Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { deletingInvite = null }) {
                    Text(AppStrings.t(language, "Batal", "Cancel"))
                }
            }
        )
    }
}
