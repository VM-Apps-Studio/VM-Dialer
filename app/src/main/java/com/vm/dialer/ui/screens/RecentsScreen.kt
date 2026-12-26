package com.vm.dialer.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vm.dialer.R
import com.vm.dialer.core.model.CallFilter
import com.vm.dialer.core.model.CallLogEntry
import com.vm.dialer.core.model.CallType
import com.vm.dialer.core.model.GroupedCallLogItem
import com.vm.dialer.core.util.DateTimeUtils
import com.vm.dialer.ui.components.VmAvatar
import com.vm.dialer.ui.components.VmConfirmDialog
import com.vm.dialer.ui.components.VmEmptyState
import com.vm.dialer.ui.components.VmLoadingState
import com.vm.dialer.ui.components.VmPermissionDeniedState
import com.vm.dialer.ui.components.VmSearchBar
import com.vm.dialer.ui.theme.VmColors
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RecentsScreen(
    isLoading: Boolean,
    hasPermission: Boolean,
    groupedLogs: List<GroupedCallLogItem>,
    flatFilteredLogs: List<CallLogEntry>,
    activeFilter: CallFilter,
    searchQuery: String,
    dateFrom: LocalDate?,
    dateTo: LocalDate?,
    onRequestPermission: () -> Unit,
    onFilterChange: (CallFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onDateRangeChange: (LocalDate?, LocalDate?) -> Unit,
    onCall: (String, String?) -> Unit,
    onOpenContact: (String) -> Unit,
    onAddContact: (String) -> Unit,
    onDeleteIds: (List<Long>) -> Unit,
    onDeleteAll: () -> Unit,
    onExportCsv: (List<CallLogEntry>) -> Unit,
    onMarkMissedRead: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val inSelectionMode = selectedIds.isNotEmpty()

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var showDeleteSelectedDialog by remember { mutableStateOf(false) }
    var pendingDeleteOne by remember { mutableStateOf<GroupedCallLogItem?>(null) }
    var showDateRangeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onMarkMissedRead()
    }

    if (!hasPermission) {
        VmPermissionDeniedState(
            description = stringResource(R.string.recents_permission_desc),
            onGrantClick = onRequestPermission
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (inSelectionMode) {
                IconButton(onClick = { selectedIds = emptySet() }) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_cancel))
                }
                Text(
                    text = stringResource(R.string.recents_selected_count, selectedIds.size),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showDeleteSelectedDialog = true }) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_delete_selected),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.recents_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showDateRangeDialog = true }) {
                    Icon(
                        Icons.Rounded.DateRange,
                        contentDescription = stringResource(R.string.filter_date_range),
                        tint = if (dateFrom != null || dateTo != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = { showOverflowMenu = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = null)
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.recents_export_csv)) },
                            leadingIcon = { Icon(Icons.Rounded.FileDownload, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onExportCsv(flatFilteredLogs)
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.action_delete_all),
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                showDeleteAllDialog = true
                            }
                        )
                    }
                }
            }
        }

        // Search bar
        VmSearchBar(
            query = searchQuery,
            onQueryChange = onSearchChange,
            placeholder = stringResource(R.string.recents_search_hint),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf(
                CallFilter.ALL to R.string.filter_all,
                CallFilter.INCOMING to R.string.filter_incoming,
                CallFilter.OUTGOING to R.string.filter_outgoing,
                CallFilter.MISSED to R.string.filter_missed,
                CallFilter.REJECTED to R.string.filter_rejected
            )
            for ((filter, labelRes) in filters) {
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text(stringResource(labelRes), maxLines = 1) }
                )
            }
        }

        if (dateFrom != null || dateTo != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val rangeLabel = "${dateFrom?.let(DateTimeUtils::formatLocalDate) ?: "…"} – ${dateTo?.let(DateTimeUtils::formatLocalDate) ?: "…"}"
                Text(
                    text = rangeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = { onDateRangeChange(null, null) }) {
                    Text(stringResource(R.string.filter_date_clear))
                }
            }
        }

        when {
            isLoading -> VmLoadingState()
            groupedLogs.isEmpty() -> VmEmptyState(
                icon = Icons.Rounded.History,
                title = stringResource(
                    if (activeFilter == CallFilter.ALL && searchQuery.isBlank() && dateFrom == null && dateTo == null) {
                        R.string.recents_empty
                    } else {
                        R.string.recents_empty_filtered
                    }
                )
            )
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    var lastHeader: String? = null
                    for (group in groupedLogs) {
                        val headerKey = group.dateHeaderKey
                        if (headerKey != lastHeader) {
                            lastHeader = headerKey
                            item(key = "hdr_$headerKey") {
                                Text(
                                    text = DateTimeUtils.formatHeaderLabel(context, headerKey),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                )
                            }
                        }
                        item(key = "grp_${group.primaryEntry.id}") {
                            val isSelected = group.groupedIds.any { it in selectedIds }
                            CallLogRow(
                                group = group,
                                isSelected = isSelected,
                                onClick = {
                                    if (inSelectionMode) {
                                        selectedIds = if (isSelected) {
                                            selectedIds - group.groupedIds.toSet()
                                        } else {
                                            selectedIds + group.groupedIds
                                        }
                                    } else {
                                        val lk = group.primaryEntry.contactLookupKey
                                        if (!lk.isNullOrBlank()) onOpenContact(lk)
                                        else onCall(group.primaryEntry.number, null)
                                    }
                                },
                                onLongClick = {
                                    selectedIds = if (isSelected) {
                                        selectedIds - group.groupedIds.toSet()
                                    } else {
                                        selectedIds + group.groupedIds
                                    }
                                },
                                onCallBack = {
                                    onCall(group.primaryEntry.number, group.primaryEntry.contactLookupKey)
                                },
                                onCopyNumber = {
                                    clipboard.setText(AnnotatedString(group.primaryEntry.number))
                                    onShowMessage(context.getString(R.string.state_copied))
                                },
                                onAddToContact = { onAddContact(group.primaryEntry.number) },
                                onDelete = { pendingDeleteOne = group }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDeleteOne?.let { item ->
        VmConfirmDialog(
            title = stringResource(R.string.recents_delete_one_title),
            message = stringResource(R.string.recents_delete_one_msg),
            confirmText = stringResource(R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                onDeleteIds(item.groupedIds)
                pendingDeleteOne = null
            },
            onDismiss = { pendingDeleteOne = null }
        )
    }

    if (showDeleteSelectedDialog) {
        VmConfirmDialog(
            title = stringResource(R.string.recents_delete_selected_title, selectedIds.size),
            message = stringResource(R.string.recents_delete_one_msg),
            confirmText = stringResource(R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                onDeleteIds(selectedIds.toList())
                selectedIds = emptySet()
                showDeleteSelectedDialog = false
            },
            onDismiss = { showDeleteSelectedDialog = false }
        )
    }

    if (showDeleteAllDialog) {
        VmConfirmDialog(
            title = stringResource(R.string.recents_delete_all_title),
            message = stringResource(R.string.recents_delete_all_msg),
            confirmText = stringResource(R.string.action_delete_all),
            isDestructive = true,
            onConfirm = {
                onDeleteAll()
                showDeleteAllDialog = false
            },
            onDismiss = { showDeleteAllDialog = false }
        )
    }

    if (showDateRangeDialog) {
        SimpleDateRangeDialog(
            initialFrom = dateFrom,
            initialTo = dateTo,
            onApply = { from, to ->
                onDateRangeChange(from, to)
                showDateRangeDialog = false
            },
            onDismiss = { showDateRangeDialog = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CallLogRow(
    group: GroupedCallLogItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCallBack: () -> Unit,
    onCopyNumber: () -> Unit,
    onAddToContact: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val entry = group.primaryEntry
    var menuExpanded by remember { mutableStateOf(false) }

    val displayName = when {
        !entry.cachedName.isNullOrBlank() -> entry.cachedName
        entry.number.isBlank() -> stringResource(R.string.private_number)
        else -> entry.number
    }
    val typeIcon = when (entry.callType) {
        CallType.INCOMING -> Icons.AutoMirrored.Rounded.CallReceived
        CallType.OUTGOING -> Icons.AutoMirrored.Rounded.CallMade
        CallType.MISSED -> Icons.AutoMirrored.Rounded.CallMissed
        CallType.REJECTED, CallType.BLOCKED -> Icons.Rounded.Block
        else -> Icons.Rounded.Call
    }
    val typeLabel = when (entry.callType) {
        CallType.INCOMING -> stringResource(R.string.call_type_incoming)
        CallType.OUTGOING -> stringResource(R.string.call_type_outgoing)
        CallType.MISSED -> stringResource(R.string.call_type_missed)
        CallType.REJECTED -> stringResource(R.string.call_type_rejected)
        CallType.BLOCKED -> stringResource(R.string.call_type_blocked)
        CallType.VOICEMAIL -> stringResource(R.string.call_type_voicemail)
        CallType.UNKNOWN -> stringResource(R.string.unknown_number)
    }
    val typeColor = when (entry.callType) {
        CallType.MISSED -> VmColors.CallRed
        CallType.REJECTED, CallType.BLOCKED -> VmColors.CallAmber
        CallType.OUTGOING -> VmColors.CallBlue
        else -> VmColors.CallGreen
    }
    val timeText = DateTimeUtils.formatTime(context, entry.timestamp)
    val durText = DateTimeUtils.formatDuration(context, entry.durationSeconds)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
            } else {
                VmAvatar(name = displayName, size = 44.dp)
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (entry.callType == CallType.MISSED) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (entry.callType == CallType.MISSED) VmColors.CallRed else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (group.count > 1) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "(${group.count})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = typeIcon,
                        contentDescription = typeLabel,
                        tint = typeColor,
                        modifier = Modifier.size(14.dp)
                    )
                    val metaParts = buildList {
                        add(typeLabel)
                        add(timeText)
                        if (durText.isNotEmpty()) add(durText)
                        if (!entry.simLabel.isNullOrBlank()) add(entry.simLabel)
                    }.joinToString(" · ")
                    Text(
                        text = metaParts,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onCallBack,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = stringResource(R.string.action_call),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (entry.number.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_copy_number)) },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onCopyNumber()
                            }
                        )
                    }
                    if (entry.contactLookupKey == null && entry.number.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_add_contact)) },
                            leadingIcon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onAddToContact()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(R.string.action_delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleDateRangeDialog(
    initialFrom: LocalDate?,
    initialTo: LocalDate?,
    onApply: (LocalDate?, LocalDate?) -> Unit,
    onDismiss: () -> Unit
) {
    var fromDate by remember { mutableStateOf(initialFrom) }
    var toDate by remember { mutableStateOf(initialTo) }
    var pickingFrom by remember { mutableStateOf(false) }
    var pickingTo by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.filter_date_range)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = { pickingFrom = true },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("${stringResource(R.string.date_from)}: ${fromDate?.let(DateTimeUtils::formatLocalDate) ?: "—"}")
                }
                TextButton(
                    onClick = { pickingTo = true },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("${stringResource(R.string.date_to)}: ${toDate?.let(DateTimeUtils::formatLocalDate) ?: "—"}")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(fromDate, toDate) }) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )

    if (pickingFrom) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { pickingFrom = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        fromDate = Instant.ofEpochMilli(millis).atZone(DateTimeUtils.defaultZoneId()).toLocalDate()
                    }
                    pickingFrom = false
                }) { Text(stringResource(R.string.action_done)) }
            },
            dismissButton = {
                TextButton(onClick = { pickingFrom = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) { DatePicker(state = state) }
    }

    if (pickingTo) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { pickingTo = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        toDate = Instant.ofEpochMilli(millis).atZone(DateTimeUtils.defaultZoneId()).toLocalDate()
                    }
                    pickingTo = false
                }) { Text(stringResource(R.string.action_done)) }
            },
            dismissButton = {
                TextButton(onClick = { pickingTo = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) { DatePicker(state = state) }
    }
}
