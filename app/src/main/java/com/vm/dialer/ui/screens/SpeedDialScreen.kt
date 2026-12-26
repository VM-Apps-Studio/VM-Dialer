package com.vm.dialer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vm.dialer.R
import com.vm.dialer.core.model.ContactSummary
import com.vm.dialer.core.model.SpeedDialSlot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedDialScreen(
    slots: List<SpeedDialSlot>,
    contacts: List<ContactSummary>,
    onAssign: (key: Int, lookupKey: String?, number: String) -> Unit,
    onRemove: (key: Int) -> Unit,
    onBack: () -> Unit
) {
    var editingSlot by remember { mutableStateOf<SpeedDialSlot?>(null) }
    var numberInput by remember { mutableStateOf("") }
    var showContactPicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.speed_dial_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.speed_dial_voicemail_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            items(slots, key = { it.key }) { slot ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            editingSlot = slot
                            numberInput = slot.number
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = slot.key.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = slot.displayName?.takeIf { it.isNotBlank() }
                                    ?: slot.number.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.speed_dial_empty),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            if (!slot.displayName.isNullOrBlank() && slot.number.isNotBlank()) {
                                Text(
                                    text = slot.number,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (slot.number.isNotBlank()) {
                            IconButton(onClick = { onRemove(slot.key) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.speed_dial_remove))
                            }
                        } else {
                            IconButton(onClick = {
                                editingSlot = slot
                                numberInput = slot.number
                            }) {
                                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.speed_dial_assign))
                            }
                        }
                    }
                }
            }
        }
    }

    editingSlot?.let { slot ->
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text(stringResource(R.string.speed_dial_key, slot.key)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = numberInput,
                        onValueChange = { numberInput = it },
                        label = { Text(stringResource(R.string.speed_dial_enter_number)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (contacts.isNotEmpty()) {
                        TextButton(onClick = { showContactPicker = true }) {
                            Text(stringResource(R.string.speed_dial_pick_contact))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onAssign(slot.key, null, numberInput.trim())
                    editingSlot = null
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { editingSlot = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showContactPicker && editingSlot != null) {
        val targetSlot = editingSlot!!
        AlertDialog(
            onDismissRequest = { showContactPicker = false },
            title = { Text(stringResource(R.string.speed_dial_pick_contact)) },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(contacts.take(100), key = { it.lookupKey }) { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAssign(targetSlot.key, c.lookupKey, c.primaryNumber)
                                    showContactPicker = false
                                    editingSlot = null
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(c.displayName, style = MaterialTheme.typography.bodyLarge)
                            Text(c.primaryNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showContactPicker = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
}
