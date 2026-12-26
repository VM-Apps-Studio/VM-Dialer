package com.vm.dialer.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vm.dialer.R
import com.vm.dialer.core.model.BackupPayload
import com.vm.dialer.core.model.VcfContactDraft
import com.vm.dialer.core.util.BackupManager
import com.vm.dialer.core.util.VcfHelper
import com.vm.dialer.ui.components.VmConfirmDialog
import com.vm.dialer.ui.components.VmSectionHeader
import com.vm.dialer.viewmodel.DialerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupImportScreen(
    viewModel: DialerViewModel,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingVcfDrafts by remember { mutableStateOf<List<VcfContactDraft>?>(null) }
    var pendingBackup by remember { mutableStateOf<BackupPayload?>(null) }

    val exportVcfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/x-vcard")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val details = viewModel.repository.contactsRepository.loadAllContactDetailsForExport()
                val vcf = VcfHelper.exportToVcf(details)
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(vcf.toByteArray(Charsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    onShowMessage(
                        if (ok) context.getString(R.string.backup_vcf_exported, details.size)
                        else context.getString(R.string.backup_failed)
                    )
                }
            }
        }
    }

    val importVcfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val content = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
                if (content.isNullOrBlank()) {
                    withContext(Dispatchers.Main) { onShowMessage(context.getString(R.string.backup_failed)) }
                    return@launch
                }
                val existingNorm = viewModel.contacts.value
                    .flatMap { it.numbers }
                    .map { it.normalizedNumber }
                    .filter { it.isNotEmpty() }
                    .toSet()
                val drafts = VcfHelper.parseVcf(content, existingNorm)
                withContext(Dispatchers.Main) { pendingVcfDrafts = drafts }
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    val payload = viewModel.repository.buildBackupPayload()
                    val json = BackupManager.serialize(payload)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    onShowMessage(
                        if (ok) context.getString(R.string.backup_json_exported)
                        else context.getString(R.string.backup_failed)
                    )
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val content = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
                val result = content?.let { BackupManager.parseAndValidate(it) }
                withContext(Dispatchers.Main) {
                    if (result != null && result.isSuccess) {
                        pendingBackup = result.getOrNull()
                    } else {
                        onShowMessage(context.getString(R.string.backup_json_invalid))
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.backup_title)) },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VmSectionHeader(stringResource(R.string.backup_vcf_section))
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { exportVcfLauncher.launch("vm_dialer_contacts.vcf") },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null)
                        Text("  ${stringResource(R.string.backup_vcf_export)}")
                    }
                    FilledTonalButton(
                        onClick = { importVcfLauncher.launch(arrayOf("text/x-vcard", "text/vcard", "*/*")) },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null)
                        Text("  ${stringResource(R.string.backup_vcf_import)}")
                    }
                }
            }

            VmSectionHeader(stringResource(R.string.backup_json_section))
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { exportJsonLauncher.launch("vm_dialer_backup.json") },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null)
                        Text("  ${stringResource(R.string.backup_json_export)}")
                    }
                    FilledTonalButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null)
                        Text("  ${stringResource(R.string.backup_json_import)}")
                    }
                }
            }
        }
    }

    pendingVcfDrafts?.let { drafts ->
        val duplicates = drafts.count { it.isPossibleDuplicate }
        VmConfirmDialog(
            title = stringResource(R.string.backup_vcf_import),
            message = stringResource(R.string.backup_vcf_preview, drafts.size, duplicates),
            confirmText = stringResource(R.string.action_confirm),
            onConfirm = {
                pendingVcfDrafts = null
                scope.launch(Dispatchers.IO) {
                    val count = viewModel.repository.contactsRepository.importVcfDrafts(drafts)
                    viewModel.refreshAll()
                    withContext(Dispatchers.Main) {
                        onShowMessage(context.getString(R.string.backup_vcf_imported, count))
                    }
                }
            },
            onDismiss = { pendingVcfDrafts = null }
        )
    }

    pendingBackup?.let { payload ->
        VmConfirmDialog(
            title = stringResource(R.string.backup_json_import),
            message = stringResource(
                R.string.backup_json_preview,
                payload.speedDials.size,
                payload.simPreferences.size
            ),
            confirmText = stringResource(R.string.action_confirm),
            onConfirm = {
                pendingBackup = null
                scope.launch(Dispatchers.IO) {
                    viewModel.repository.restoreBackup(payload)
                    withContext(Dispatchers.Main) {
                        onShowMessage(context.getString(R.string.backup_json_restored))
                    }
                }
            },
            onDismiss = { pendingBackup = null }
        )
    }
}
