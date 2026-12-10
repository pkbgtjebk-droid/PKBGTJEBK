package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.Department
import com.example.data.model.OrgInvite
import com.example.data.model.OrgMember
import com.example.data.model.OrgMembership
import com.example.data.model.OrgRole
import com.example.data.model.Organization
import com.example.data.model.Project
import com.example.data.model.ProjectStatus
import com.example.data.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AuthOrgRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    suspend fun ensureUserProfile(user: FirebaseUser): Result<UserProfile> {
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to user.uid,
                    "email" to (user.email ?: "${user.uid}@google.local"),
                    "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore("@") ?: "Pengguna"),
                    "orgCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                val created = docRef.get().await().toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                Result.success(created ?: UserProfile(id = user.uid, userId = user.uid, email = user.email ?: "", displayName = user.displayName ?: ""))
            } else {
                val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = user.uid, userId = user.uid)
                Result.success(profile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, "users/$uid", uid)
                throw error
            }

    fun observeOrganizations(uid: String): Flow<List<Organization>> =
        db.collection("organizations")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Organization::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase() }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "organizations", uid)
                throw error
            }

    fun observeOrgMemberships(uid: String): Flow<List<OrgMembership>> =
        db.collection("users").document(uid).collection("orgMemberships")
            .snapshots()
            .map { snap ->
                snap.toObjects(OrgMembership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "users/$uid/orgMemberships", uid)
                throw error
            }

    fun observePendingInvites(email: String, uid: String): Flow<List<OrgInvite>> {
        if (email.isBlank()) return flow { emit(emptyList()) }
        return db.collection("orgInvites")
            .whereEqualTo("inviteeEmail", email.trim().lowercase())
            .snapshots()
            .map { snap ->
                snap.toObjects(OrgInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status == "PENDING" }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "orgInvites", uid)
                throw error
            }
    }

    fun observeOrgSentInvites(orgId: String, uid: String): Flow<List<OrgInvite>> =
        db.collection("orgInvites")
            .whereEqualTo("createdBy", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(OrgInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.orgId == orgId && it.status == "PENDING" }
                    .sortedBy { it.inviteeEmail.lowercase() }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "orgInvites", uid)
                throw error
            }

    fun observeMembers(orgId: String, uid: String): Flow<List<OrgMember>> =
        db.collection("organizations").document(orgId).collection("members")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(OrgMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.displayName.lowercase() }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "organizations/$orgId/members", uid)
                throw error
            }

    fun observeDepartments(orgId: String, uid: String): Flow<List<Department>> =
        db.collection("organizations").document(orgId).collection("departments")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Department::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase() }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "organizations/$orgId/departments", uid)
                throw error
            }

    fun observeProjects(orgId: String, uid: String): Flow<List<Project>> =
        db.collection("organizations").document(orgId).collection("projects")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase() }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "organizations/$orgId/projects", uid)
                throw error
            }

    suspend fun createOrganization(
        name: String,
        code: String,
        description: String,
        creatorRole: OrgRole,
        defaultLanguage: String
    ): Result<String> {
        val uid = try { requireUid() } catch (e: Exception) { return Result.failure(e) }
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val orgId = "org_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "organizations/$orgId"
        return try {
            require(name.trim().length in 2..120) { "Organization name must be 2-120 characters." }
            require(code.trim().length in 2..20) { "Organization code must be 2-20 characters." }
            val effectiveRole = if (creatorRole == OrgRole.KETUA || creatorRole == OrgRole.BENDAHARA) creatorRole else OrgRole.BENDAHARA

            val userDoc = db.collection("users").document(uid).get().await()
            val currentOrgCount = (userDoc.getLong("orgCount") ?: 0L)
            if (currentOrgCount >= 10L) {
                return Result.failure(IllegalStateException("MAX_ORGS_REACHED"))
            }

            val deptId = "dept_umum"
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val memberUids = listOf(uid)
            val cleanCode = code.trim().uppercase()
            val cleanName = name.trim()
            val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore("@") ?: "User"
            val email = user.email ?: "${uid}@google.local"

            val batch = db.batch()
            val orgRef = db.collection("organizations").document(orgId)
            batch.set(
                orgRef,
                mapOf(
                    "name" to cleanName,
                    "code" to cleanCode,
                    "description" to description.trim().take(500),
                    "currency" to "IDR",
                    "createdBy" to uid,
                    "memberUids" to memberUids,
                    "autoBackupEnabled" to true,
                    "defaultLanguage" to defaultLanguage,
                    "nextRequestSeq" to 1L,
                    "nextTransactionSeq" to 1L,
                    "nextVoucherSeq" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            )

            batch.set(
                orgRef.collection("members").document(uid),
                mapOf(
                    "orgId" to orgId,
                    "userId" to uid,
                    "email" to email,
                    "displayName" to displayName,
                    "role" to effectiveRole.name,
                    "departmentId" to deptId,
                    "active" to true,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                db.collection("users").document(uid).collection("orgMemberships").document(orgId),
                mapOf(
                    "userId" to uid,
                    "orgId" to orgId,
                    "orgName" to cleanName,
                    "orgCode" to cleanCode,
                    "role" to effectiveRole.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "orgCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()

            // Create default department & audit log now that member doc exists
            val followUpBatch = db.batch()
            followUpBatch.set(
                orgRef.collection("departments").document(deptId),
                mapOf(
                    "orgId" to orgId,
                    "name" to "Sekretariat & Umum",
                    "code" to "UMUM",
                    "headUid" to uid,
                    "description" to "Bidang default organisasi",
                    "active" to true,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            followUpBatch.set(
                orgRef.collection("auditLogs").document(logId),
                mapOf(
                    "orgId" to orgId,
                    "actorUid" to uid,
                    "actorName" to displayName,
                    "actorRole" to effectiveRole.name,
                    "action" to "CREATE_ORGANIZATION",
                    "entityType" to "ORGANIZATION",
                    "entityId" to orgId,
                    "previousState" to "",
                    "newState" to cleanCode,
                    "summary" to "Created organization $cleanName ($cleanCode)",
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            followUpBatch.commit().await()
            Result.success(orgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrganizationSettings(
        org: Organization,
        newName: String,
        newCode: String,
        newDesc: String,
        autoBackupEnabled: Boolean,
        defaultLanguage: String,
        actor: OrgMember? = null
    ): Result<Unit> {
        val path = "organizations/${org.id}"
        return try {
            val uid = requireUid()
            val cleanName = newName.trim()
            val cleanCode = newCode.trim().uppercase()
            val cleanDesc = newDesc.trim().take(500)
            require(cleanName.length in 2..120) { "Organization name must be 2-120 characters." }
            require(cleanCode.length in 2..20) { "Organization code must be 2-20 characters." }

            val resolvedActor = actor ?: db.collection("organizations").document(org.id)
                .collection("members").document(uid).get().await()
                .toObject(OrgMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Actor membership not found"))

            db.collection("organizations").document(org.id).update(
                mapOf(
                    "name" to cleanName,
                    "code" to cleanCode,
                    "description" to cleanDesc,
                    "autoBackupEnabled" to autoBackupEnabled,
                    "defaultLanguage" to defaultLanguage,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            try {
                val membershipRef = db.collection("users").document(uid)
                    .collection("orgMemberships").document(org.id)
                if (membershipRef.get().await().exists()) {
                    membershipRef.update(
                        mapOf(
                            "orgName" to cleanName,
                            "orgCode" to cleanCode,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (_: Exception) {
            }

            writeAuditLog(
                orgId = org.id,
                actor = resolvedActor,
                action = "UPDATE_ORG_SETTINGS",
                entityType = "ORGANIZATION",
                entityId = org.id,
                previousState = "${org.code}:${org.name}",
                newState = "$cleanCode:$cleanName",
                summary = "Updated organization $cleanName ($cleanCode)",
                memberUids = org.memberUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun inviteMember(
        org: Organization,
        inviteeEmail: String,
        role: OrgRole,
        departmentId: String,
        actor: OrgMember
    ): Result<Unit> {
        val inviteId = "inv_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val path = "orgInvites/$inviteId"
        return try {
            val uid = requireUid()
            val cleanEmail = inviteeEmail.trim().lowercase()
            require(cleanEmail.contains("@") && cleanEmail.length >= 5) { "Valid email required." }

            db.collection("orgInvites").document(inviteId).set(
                mapOf(
                    "orgId" to org.id,
                    "orgName" to org.name,
                    "orgCode" to org.code,
                    "inviteeEmail" to cleanEmail,
                    "role" to role.name,
                    "departmentId" to departmentId.ifBlank { "dept_umum" },
                    "status" to "PENDING",
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            writeAuditLog(
                orgId = org.id,
                actor = actor,
                action = "INVITE_MEMBER",
                entityType = "ORG_INVITE",
                entityId = inviteId,
                previousState = "",
                newState = "${role.name}:$cleanEmail",
                summary = "Invited $cleanEmail as ${role.name}",
                memberUids = org.memberUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteInvite(
        org: Organization,
        invite: OrgInvite,
        actor: OrgMember
    ): Result<Unit> {
        val path = "orgInvites/${invite.id}"
        return try {
            requireUid()
            db.collection("orgInvites").document(invite.id).delete().await()
            writeAuditLog(
                orgId = org.id,
                actor = actor,
                action = "DELETE_INVITE",
                entityType = "ORG_INVITE",
                entityId = invite.id,
                previousState = "${invite.role}:${invite.inviteeEmail}",
                newState = "DELETED",
                summary = "Deleted invitation for ${invite.inviteeEmail}",
                memberUids = org.memberUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptInvite(invite: OrgInvite): Result<Unit> {
        val uid = try { requireUid() } catch (e: Exception) { return Result.failure(e) }
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "orgInvites/${invite.id}"
        return try {
            val userSnap = db.collection("users").document(uid).get().await()
            val orgCount = userSnap.getLong("orgCount") ?: 0L
            if (orgCount >= 10L) return Result.failure(IllegalStateException("MAX_ORGS_REACHED"))

            val orgRef = db.collection("organizations").document(invite.orgId)
            val orgSnap = orgRef.get().await()
            val existingUids = (orgSnap.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val updatedUids = (existingUids + uid).distinct()

            val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore("@") ?: "Anggota"
            val email = user.email ?: invite.inviteeEmail

            val batch = db.batch()
            batch.set(
                orgRef.collection("members").document(uid),
                mapOf(
                    "orgId" to invite.orgId,
                    "userId" to uid,
                    "email" to email,
                    "displayName" to displayName,
                    "role" to invite.role,
                    "departmentId" to invite.departmentId,
                    "active" to true,
                    "inviteId" to invite.id,
                    "memberUids" to updatedUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                orgRef,
                mapOf(
                    "memberUids" to updatedUids,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(uid).collection("orgMemberships").document(invite.orgId),
                mapOf(
                    "userId" to uid,
                    "orgId" to invite.orgId,
                    "orgName" to invite.orgName,
                    "orgCode" to invite.orgCode,
                    "role" to invite.role,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "orgCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("orgInvites").document(invite.id),
                mapOf(
                    "status" to "ACCEPTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            // Propagate updated memberUids to org subcollections
            propagateMemberUids(invite.orgId, uid, updatedUids)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun propagateMemberUids(orgId: String, uid: String, updatedUids: List<String>) {
        val collections = listOf(
            "members", "departments", "projects", "accounts", "budgets",
            "paymentRequests", "transactions", "vouchers", "auditLogs", "notifications"
        )
        val orgRef = db.collection("organizations").document(orgId)
        for (col in collections) {
            try {
                val snap = orgRef.collection(col)
                    .whereArrayContains("memberUids", uid)
                    .get().await()
                if (snap.isEmpty) continue
                val batch = db.batch()
                var count = 0
                for (doc in snap.documents) {
                    val data = mutableMapOf<String, Any>("memberUids" to updatedUids)
                    if (col != "vouchers" && col != "auditLogs") {
                        data["updatedAt"] = FieldValue.serverTimestamp()
                    }
                    batch.update(doc.reference, data)
                    count++
                    if (count >= 400) break
                }
                if (count > 0) batch.commit().await()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun updateMemberDetails(
        org: Organization,
        allMembers: List<OrgMember>,
        targetMember: OrgMember,
        displayName: String,
        newRole: OrgRole,
        newDepartmentId: String,
        active: Boolean,
        actor: OrgMember
    ): Result<Unit> {
        val path = "organizations/${org.id}/members/${targetMember.userId}"
        return try {
            requireUid()
            val cleanName = displayName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Display name must not be empty." }

            val targetWasAdmin = targetMember.active &&
                (targetMember.role == OrgRole.KETUA.name || targetMember.role == OrgRole.BENDAHARA.name)
            val willRemainAdmin = active && (newRole == OrgRole.KETUA || newRole == OrgRole.BENDAHARA)
            if (targetWasAdmin && !willRemainAdmin) {
                val hasOtherAdmin = allMembers.any {
                    it.userId != targetMember.userId &&
                        it.active &&
                        (it.role == OrgRole.KETUA.name || it.role == OrgRole.BENDAHARA.name)
                }
                if (!hasOtherAdmin) {
                    return Result.failure(IllegalStateException("LAST_ADMIN_PROTECTED"))
                }
            }

            db.collection("organizations").document(org.id)
                .collection("members").document(targetMember.userId)
                .update(
                    mapOf(
                        "displayName" to cleanName,
                        "role" to newRole.name,
                        "departmentId" to newDepartmentId,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            writeAuditLog(
                orgId = org.id,
                actor = actor,
                action = "UPDATE_MEMBER",
                entityType = "ORG_MEMBER",
                entityId = targetMember.userId,
                previousState = "${targetMember.role}:${targetMember.departmentId}:${targetMember.active}",
                newState = "${newRole.name}:$newDepartmentId:$active",
                summary = "Updated member $cleanName (${newRole.name})",
                memberUids = org.memberUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMember(
        org: Organization,
        allMembers: List<OrgMember>,
        targetMember: OrgMember,
        actor: OrgMember
    ): Result<Unit> {
        val path = "organizations/${org.id}/members/${targetMember.userId}"
        return try {
            val uid = requireUid()
            if (targetMember.userId == uid) {
                return Result.failure(IllegalStateException("CANNOT_DELETE_SELF"))
            }
            val targetWasAdmin = targetMember.active &&
                (targetMember.role == OrgRole.KETUA.name || targetMember.role == OrgRole.BENDAHARA.name)
            if (targetWasAdmin) {
                val hasOtherAdmin = allMembers.any {
                    it.userId != targetMember.userId &&
                        it.active &&
                        (it.role == OrgRole.KETUA.name || it.role == OrgRole.BENDAHARA.name)
                }
                if (!hasOtherAdmin) {
                    return Result.failure(IllegalStateException("LAST_ADMIN_PROTECTED"))
                }
            }

            val orgRef = db.collection("organizations").document(org.id)
            orgRef.collection("members").document(targetMember.userId).delete().await()

            val updatedUids = (org.memberUids - targetMember.userId).distinct().ifEmpty { listOf(uid) }
            orgRef.update(
                mapOf(
                    "memberUids" to updatedUids,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            propagateMemberUids(org.id, uid, updatedUids)

            writeAuditLog(
                orgId = org.id,
                actor = actor,
                action = "DELETE_MEMBER",
                entityType = "ORG_MEMBER",
                entityId = targetMember.userId,
                previousState = "${targetMember.role}:${targetMember.email}",
                newState = "REMOVED",
                summary = "Removed member ${targetMember.displayName} (${targetMember.email})",
                memberUids = updatedUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createDepartment(
        org: Organization,
        name: String,
        code: String,
        headUid: String,
        description: String,
        actor: OrgMember
    ): Result<Unit> {
        val deptId = "dept_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "organizations/${org.id}/departments/$deptId"
        return try {
            requireUid()
            db.collection("organizations").document(org.id)
                .collection("departments").document(deptId)
                .set(
                    mapOf(
                        "orgId" to org.id,
                        "name" to name.trim(),
                        "code" to code.trim().uppercase(),
                        "headUid" to headUid,
                        "description" to description.trim(),
                        "active" to true,
                        "memberUids" to org.memberUids,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            writeAuditLog(
                orgId = org.id,
                actor = actor,
                action = "CREATE_DEPARTMENT",
                entityType = "DEPARTMENT",
                entityId = deptId,
                previousState = "",
                newState = code.trim().uppercase(),
                summary = "Created department ${name.trim()}",
                memberUids = org.memberUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDepartment(
        org: Organization,
        department: Department,
        name: String,
        code: String,
        headUid: String,
        description: String,
        active: Boolean,
        actor: OrgMember
    ): Result<Unit> {
        val path = "organizations/${org.id}/departments/${department.id}"
        return try {
            requireUid()
            val cleanName = name.trim()
            val cleanCode = code.trim().uppercase()
            require(cleanName.length in 2..100) { "Department name must be 2-100 characters." }
            require(cleanCode.length in 2..20) { "Department code must be 2-20 characters." }

            db.collection("organizations").document(org.id)
                .collection("departments").document(department.id)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "code" to cleanCode,
                        "headUid" to headUid,
                        "description" to description.trim(),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            writeAuditLog(
                orgId = org.id,
                actor = actor,
                action = "UPDATE_DEPARTMENT",
                entityType = "DEPARTMENT",
                entityId = department.id,
                previousState = "${department.code}:${department.name}",
                newState = "$cleanCode:$cleanName",
                summary = "Updated department $cleanName ($cleanCode)",
                memberUids = org.memberUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDepartment(
        org: Organization,
        department: Department,
        actor: OrgMember
    ): Result<Unit> {
        val path = "organizations/${org.id}/departments/${department.id}"
        return try {
            val uid = requireUid()
            val orgRef = db.collection("organizations").document(org.id)

            // Guard referential integrity before deleting department (single-field query avoids composite index errors)
            val budgetsUsed = orgRef.collection("budgets")
                .whereArrayContains("memberUids", uid)
                .get().await()
                .documents.any { it.getString("departmentId") == department.id }
            val requestsUsed = orgRef.collection("paymentRequests")
                .whereArrayContains("memberUids", uid)
                .get().await()
                .documents.any { it.getString("departmentId") == department.id }
            val txUsed = orgRef.collection("transactions")
                .whereArrayContains("memberUids", uid)
                .get().await()
                .documents.any { it.getString("departmentId") == department.id }

            if (budgetsUsed || requestsUsed || txUsed) {
                return Result.failure(IllegalStateException("DEPT_IN_USE"))
            }

            orgRef.collection("departments").document(department.id).delete().await()

            writeAuditLog(
                orgId = org.id,
                actor = actor,
                action = "DELETE_DEPARTMENT",
                entityType = "DEPARTMENT",
                entityId = department.id,
                previousState = "${department.code}:${department.name}",
                newState = "DELETED",
                summary = "Deleted department ${department.name} (${department.code})",
                memberUids = org.memberUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createProject(
        org: Organization,
        name: String,
        code: String,
        description: String,
        startDate: String,
        endDate: String,
        totalBudget: Long,
        actor: OrgMember
    ): Result<Unit> {
        val projId = "proj_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "organizations/${org.id}/projects/$projId"
        return try {
            requireUid()
            db.collection("organizations").document(org.id)
                .collection("projects").document(projId)
                .set(
                    mapOf(
                        "orgId" to org.id,
                        "name" to name.trim(),
                        "code" to code.trim().uppercase(),
                        "description" to description.trim(),
                        "startDate" to startDate,
                        "endDate" to endDate,
                        "status" to ProjectStatus.ACTIVE.name,
                        "totalBudget" to totalBudget.coerceAtLeast(0L),
                        "memberUids" to org.memberUids,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            writeAuditLog(
                orgId = org.id,
                actor = actor,
                action = "CREATE_PROJECT",
                entityType = "PROJECT",
                entityId = projId,
                previousState = "",
                newState = code.trim().uppercase(),
                summary = "Created project ${name.trim()} with budget $totalBudget",
                memberUids = org.memberUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProjectStatus(
        org: Organization,
        project: Project,
        newStatus: ProjectStatus,
        actor: OrgMember
    ): Result<Unit> {
        val path = "organizations/${org.id}/projects/${project.id}"
        return try {
            requireUid()
            db.collection("organizations").document(org.id)
                .collection("projects").document(project.id)
                .update(
                    mapOf(
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            writeAuditLog(
                orgId = org.id,
                actor = actor,
                action = "UPDATE_PROJECT_STATUS",
                entityType = "PROJECT",
                entityId = project.id,
                previousState = project.status,
                newState = newStatus.name,
                summary = "Updated project ${project.name} status to ${newStatus.name}",
                memberUids = org.memberUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProject(
        org: Organization,
        project: Project,
        name: String,
        code: String,
        description: String,
        startDate: String,
        endDate: String,
        status: ProjectStatus,
        totalBudget: Long,
        actor: OrgMember
    ): Result<Unit> {
        val path = "organizations/${org.id}/projects/${project.id}"
        return try {
            requireUid()
            val cleanName = name.trim()
            val cleanCode = code.trim().uppercase()
            val cleanDesc = description.trim().take(500)
            val cleanStart = startDate.trim()
            val cleanEnd = endDate.trim()
            require(cleanName.length in 2..120) { "Project name must be 2-120 characters." }
            require(cleanCode.length in 2..20) { "Project code must be 2-20 characters." }
            require(cleanStart.length in 8..20 && cleanEnd.length in 8..20) { "Valid dates required." }

            db.collection("organizations").document(org.id)
                .collection("projects").document(project.id)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "code" to cleanCode,
                        "description" to cleanDesc,
                        "startDate" to cleanStart,
                        "endDate" to cleanEnd,
                        "status" to status.name,
                        "totalBudget" to totalBudget.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            writeAuditLog(
                orgId = org.id,
                actor = actor,
                action = "UPDATE_PROJECT",
                entityType = "PROJECT",
                entityId = project.id,
                previousState = "${project.code}:${project.name}",
                newState = "$cleanCode:$cleanName",
                summary = "Updated project $cleanName ($cleanCode)",
                memberUids = org.memberUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(
        org: Organization,
        project: Project,
        actor: OrgMember
    ): Result<Unit> {
        val path = "organizations/${org.id}/projects/${project.id}"
        return try {
            val uid = requireUid()
            val orgRef = db.collection("organizations").document(org.id)

            val budgetsUsed = orgRef.collection("budgets")
                .whereArrayContains("memberUids", uid)
                .get().await()
                .documents.any { it.getString("projectId") == project.id }
            val requestsUsed = orgRef.collection("paymentRequests")
                .whereArrayContains("memberUids", uid)
                .get().await()
                .documents.any { it.getString("projectId") == project.id }
            val txUsed = orgRef.collection("transactions")
                .whereArrayContains("memberUids", uid)
                .get().await()
                .documents.any { it.getString("projectId") == project.id }

            if (budgetsUsed || requestsUsed || txUsed) {
                return Result.failure(IllegalStateException("PROJECT_IN_USE"))
            }

            orgRef.collection("projects").document(project.id).delete().await()

            writeAuditLog(
                orgId = org.id,
                actor = actor,
                action = "DELETE_PROJECT",
                entityType = "PROJECT",
                entityId = project.id,
                previousState = "${project.code}:${project.name}",
                newState = "DELETED",
                summary = "Deleted project ${project.name} (${project.code})",
                memberUids = org.memberUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun writeAuditLog(
        orgId: String,
        actor: OrgMember,
        action: String,
        entityType: String,
        entityId: String,
        previousState: String,
        newState: String,
        summary: String,
        memberUids: List<String>
    ) {
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        db.collection("organizations").document(orgId)
            .collection("auditLogs").document(logId)
            .set(
                mapOf(
                    "orgId" to orgId,
                    "actorUid" to actor.userId,
                    "actorName" to actor.displayName,
                    "actorRole" to actor.role,
                    "action" to action,
                    "entityType" to entityType,
                    "entityId" to entityId,
                    "previousState" to previousState,
                    "newState" to newState,
                    "summary" to summary.take(500),
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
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
