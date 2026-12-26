package com.vm.dialer.ui.screens

import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.vm.dialer.viewmodel.DialerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactEditorScreen(
    lookupKey: String?,
    prefillPhone: String?,
    viewModel: DialerViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEditing = !lookupKey.isNullOrBlank()

    var existingContactId by remember { mutableStateOf<Long?>(null) }
    var name by remember { mutableStateOf("") }
    val numbers = remember { mutableStateListOf(Pair(prefillPhone.orEmpty(), ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)) }
    var email by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val accounts = remember { viewModel.repository.contactsRepository.getAvailableAccounts() }
    var selectedAccount by remember { mutableStateOf(accounts.firstOrNull()) }
    var showAccountMenu by remember { mutableStateOf(false) }

    val photoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bytes = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
                withContext(Dispatchers.Main) { photoBytes = bytes }
            }
        }
    }

    LaunchedEffect(lookupKey) {
        if (!lookupKey.isNullOrBlank()) {
            val detail = viewModel.repository.contactsRepository.getContactDetail(lookupKey)
            if (detail != null) {
                existingContactId = detail.id
                name = detail.displayName
                numbers.clear()
                if (detail.numbers.isNotEmpty()) {
                    detail.numbers.forEach { numbers.add(it.number to it.labelType) }
                } else {
                    numbers.add("" to ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                }
                email = detail.emails.firstOrNull()?.address.orEmpty()
                note = detail.note.orEmpty()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(if (isEditing) R.string.editor_edit_title else R.string.editor_new_title),
                        maxLines = 1
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isEditing && accounts.size > 1) {
                FilledTonalButton(
                    onClick = { showAccountMenu = true },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("${stringResource(R.string.editor_account)}: ${selectedAccount?.displayLabel.orEmpty()}", maxLines = 1)
                    DropdownMenu(expanded = showAccountMenu, onDismissRequest = { showAccountMenu = false }) {
                        accounts.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt.displayLabel) },
                                onClick = {
                                    selectedAccount = opt
                                    showAccountMenu = false
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                label = { Text(stringResource(R.string.editor_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            numbers.forEachIndexed { index, (num, type) ->
                var showTypeMenu by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = num,
                        onValueChange = {
                            numbers[index] = it to type
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.editor_phone)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { showTypeMenu = true }) {
                        val label = when (type) {
                            ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> stringResource(R.string.label_home)
                            ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> stringResource(R.string.label_work)
                            ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE -> stringResource(R.string.label_mobile)
                            else -> stringResource(R.string.label_other)
                        }
                        Text(label)
                        DropdownMenu(expanded = showTypeMenu, onDismissRequest = { showTypeMenu = false }) {
                            listOf(
                                ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE to R.string.label_mobile,
                                ContactsContract.CommonDataKinds.Phone.TYPE_HOME to R.string.label_home,
                                ContactsContract.CommonDataKinds.Phone.TYPE_WORK to R.string.label_work,
                                ContactsContract.CommonDataKinds.Phone.TYPE_OTHER to R.string.label_other
                            ).forEach { (t, resId) ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(resId)) },
                                    onClick = {
                                        numbers[index] = num to t
                                        showTypeMenu = false
                                    }
                                )
                            }
                        }
                    }
                    if (numbers.size > 1) {
                        IconButton(onClick = { numbers.removeAt(index) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                }
            }

            TextButton(onClick = {
                numbers.add("" to ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
            }) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Text(stringResource(R.string.editor_add_number))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(stringResource(R.string.editor_email)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.editor_note)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            FilledTonalButton(
                onClick = { photoLauncher.launch("image/*") },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Rounded.Image, contentDescription = null)
                Spacer(Modifier.padding(4.dp))
                Text(
                    if (photoBytes != null) stringResource(R.string.state_saved)
                    else stringResource(R.string.editor_pick_photo)
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(8.dp))
            Button(
                enabled = !saving,
                onClick = {
                    val hasAny = name.isNotBlank() || numbers.any { it.first.isNotBlank() }
                    if (!hasAny) {
                        errorMessage = context.getString(R.string.editor_error_empty)
                        return@Button
                    }
                    saving = true
                    scope.launch {
                        val ok = viewModel.repository.contactsRepository.saveContact(
                            existingContactId = existingContactId,
                            displayName = name,
                            numbers = numbers.toList(),
                            email = email,
                            note = note,
                            accountName = selectedAccount?.name,
                            accountType = selectedAccount?.type,
                            photoBytes = photoBytes
                        )
                        saving = false
                        if (ok) onSaved()
                        else errorMessage = context.getString(R.string.editor_save_failed)
                    }
                },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp)
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}
