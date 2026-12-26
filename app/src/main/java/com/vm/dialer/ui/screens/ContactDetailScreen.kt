package com.vm.dialer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vm.dialer.R
import com.vm.dialer.core.model.CallLogEntry
import com.vm.dialer.core.model.ContactDetail
import com.vm.dialer.core.model.SimAccountInfo
import com.vm.dialer.core.util.DateTimeUtils
import com.vm.dialer.ui.components.VmAvatar
import com.vm.dialer.ui.components.VmConfirmDialog
import com.vm.dialer.ui.components.VmEmptyState
import com.vm.dialer.ui.components.VmLoadingState
import com.vm.dialer.ui.components.VmSectionHeader
import com.vm.dialer.viewmodel.DialerViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactDetailScreen(
    lookupKey: String,
    viewModel: DialerViewModel,
    activeSims: List<SimAccountInfo>,
    simPreferences: Map<String, String>,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onCall: (String, String?) -> Unit,
    onSms: (String) -> Unit,
    onShare: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var detail by remember { mutableStateOf<ContactDetail?>(null) }
    var history by remember { mutableStateOf<List<CallLogEntry>>(emptyList()) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showSimMenu by remember { mutableStateOf(false) }

    suspend fun loadDetail() {
        loading = true
        val loaded = viewModel.repository.contactsRepository.getContactDetail(lookupKey)
        detail = loaded
        if (loaded != null) {
            history = loaded.numbers.flatMap { viewModel.getCallsForNumber(it.number) }
                .distinctBy { it.id }
                .sortedByDescending { it.timestamp }
                .take(30)
        }
        loading = false
    }

    LaunchedEffect(lookupKey) { loadDetail() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.contact_detail_title), maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    detail?.let { d ->
                        IconButton(onClick = {
                            val next = !d.starred
                            viewModel.toggleStarred(d.lookupKey, next)
                            detail = d.copy(starred = next)
                        }) {
                            Icon(
                                imageVector = if (d.starred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = stringResource(if (d.starred) R.string.favourite_remove else R.string.favourite_add),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onEdit(d.lookupKey) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        when {
            loading -> VmLoadingState(Modifier.padding(padding))
            detail == null -> VmEmptyState(
                icon = Icons.Rounded.Call,
                title = stringResource(R.string.contact_not_found),
                modifier = Modifier.padding(padding)
            )
            else -> {
                val d = detail!!
                val primaryNum = d.numbers.firstOrNull { it.isDefault }?.number
                    ?: d.numbers.firstOrNull()?.number.orEmpty()
                val preferredSimId = simPreferences[d.lookupKey]
                val preferredSimLabel = activeSims.firstOrNull { it.id == preferredSimId }?.displayName
                    ?: stringResource(R.string.contact_sim_ask)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header Avatar & Quick Actions
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        VmAvatar(name = d.displayName, size = 80.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(d.displayName, style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            ActionIconCircle(Icons.Rounded.Call, stringResource(R.string.action_call)) {
                                if (primaryNum.isNotBlank()) onCall(primaryNum, d.lookupKey)
                            }
                            ActionIconCircle(Icons.Rounded.Message, stringResource(R.string.action_sms)) {
                                if (primaryNum.isNotBlank()) onSms(primaryNum)
                            }
                            ActionIconCircle(Icons.Rounded.Share, stringResource(R.string.action_share)) {
                                val text = buildString {
                                    append(d.displayName)
                                    d.numbers.forEach { append("\n${it.number}") }
                                }
                                onShare(text)
                            }
                        }
                    }

                    // Phone numbers
                    VmSectionHeader(stringResource(R.string.contact_numbers))
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            d.numbers.forEach { phone ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onCall(phone.number, d.lookupKey) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(phone.number, style = MaterialTheme.typography.bodyLarge)
                                        val label = buildString {
                                            append(
                                                when (phone.labelType) {
                                                    1 -> stringResource(R.string.label_home)
                                                    3 -> stringResource(R.string.label_work)
                                                    2 -> stringResource(R.string.label_mobile)
                                                    else -> phone.customLabel ?: stringResource(R.string.label_other)
                                                }
                                            )
                                            if (phone.isDefault) append(" · ${stringResource(R.string.contact_default_number)}")
                                        }
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!phone.isDefault && d.numbers.size > 1) {
                                        TextButton(onClick = {
                                            scope.launch {
                                                viewModel.repository.contactsRepository.setDefaultNumber(d.id, phone.id)
                                                loadDetail()
                                            }
                                        }) {
                                            Text(stringResource(R.string.contact_set_default))
                                        }
                                    }
                                    IconButton(onClick = { onCall(phone.number, d.lookupKey) }) {
                                        Icon(Icons.Rounded.Call, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    // Preferred SIM (shown when Dual SIM present)
                    if (activeSims.size >= 2) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showSimMenu = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Rounded.SimCard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stringResource(R.string.contact_preferred_sim), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = preferredSimLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DropdownMenu(expanded = showSimMenu, onDismissRequest = { showSimMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.contact_sim_ask)) },
                                        onClick = {
                                            showSimMenu = false
                                            viewModel.setContactPreferredSim(d.lookupKey, null)
                                        }
                                    )
                                    activeSims.forEach { sim ->
                                        DropdownMenuItem(
                                            text = { Text(sim.displayName) },
                                            onClick = {
                                                showSimMenu = false
                                                viewModel.setContactPreferredSim(d.lookupKey, sim.id)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Emails
                    if (d.emails.isNotEmpty()) {
                        VmSectionHeader(stringResource(R.string.contact_emails))
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                d.emails.forEach { email ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                        Text(email.address, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                    }

                    // Notes
                    if (!d.note.isNullOrBlank()) {
                        VmSectionHeader(stringResource(R.string.contact_notes))
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Rounded.Notes, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Text(d.note, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    // Call history with this person
                    VmSectionHeader(stringResource(R.string.contact_history))
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (history.isEmpty()) {
                            Text(
                                text = stringResource(R.string.contact_history_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                history.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${DateTimeUtils.formatDate(item.timestamp)} · ${DateTimeUtils.formatTime(context, item.timestamp)}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = DateTimeUtils.formatDuration(context, item.durationSeconds)
                                                .ifBlank { item.callType.name },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    if (showDeleteDialog && detail != null) {
        VmConfirmDialog(
            title = stringResource(R.string.contact_delete_title),
            message = stringResource(R.string.contact_delete_msg, detail!!.displayName),
            confirmText = stringResource(R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                viewModel.deleteContact(detail!!.lookupKey) { ok ->
                    showDeleteDialog = false
                    if (ok) onBack()
                }
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@Composable
private fun ActionIconCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(
            onClick = onClick,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Icon(icon, contentDescription = label)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
