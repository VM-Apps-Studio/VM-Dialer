package com.vm.dialer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vm.dialer.BuildConfig
import com.vm.dialer.R
import com.vm.dialer.core.model.AccentColor
import com.vm.dialer.core.model.AppLanguage
import com.vm.dialer.core.model.AppSettings
import com.vm.dialer.core.model.SimAccountInfo
import com.vm.dialer.core.model.ThemeMode
import com.vm.dialer.core.util.PermissionStatus
import com.vm.dialer.ui.components.VmConfirmDialog
import com.vm.dialer.ui.components.VmSectionHeader
import com.vm.dialer.ui.components.VmSettingsRow
import com.vm.dialer.ui.components.VmSwitchRow
import com.vm.dialer.ui.theme.VmColors

@Composable
fun SettingsScreen(
    settings: AppSettings,
    permissionStatus: PermissionStatus,
    activeSims: List<SimAccountInfo>,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onAmoledChange: (Boolean) -> Unit,
    onAccentChange: (AccentColor) -> Unit,
    onDialTonesChange: (Boolean) -> Unit,
    onDialVibrationChange: (Boolean) -> Unit,
    onDefaultSimChange: (String?) -> Unit,
    onOpenSpeedDial: () -> Unit,
    onOpenBackupImport: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onEraseAppData: () -> Unit
) {
    var showSimMenu by remember { mutableStateOf(false) }
    var showEraseDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        // Language & Theme
        VmSectionHeader(stringResource(R.string.settings_section_general))
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                // Language selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = settings.language == AppLanguage.HINDI,
                        onClick = { onLanguageChange(AppLanguage.HINDI) },
                        label = { Text(stringResource(R.string.lang_hindi), maxLines = 1) }
                    )
                    FilterChip(
                        selected = settings.language == AppLanguage.ENGLISH,
                        onClick = { onLanguageChange(AppLanguage.ENGLISH) },
                        label = { Text(stringResource(R.string.lang_english), maxLines = 1) }
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Theme mode selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.bodyLarge)
                }
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.SYSTEM,
                        onClick = { onThemeChange(ThemeMode.SYSTEM) },
                        label = { Text(stringResource(R.string.theme_system), maxLines = 1) }
                    )
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.LIGHT,
                        onClick = { onThemeChange(ThemeMode.LIGHT) },
                        label = { Text(stringResource(R.string.theme_light), maxLines = 1) }
                    )
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.DARK,
                        onClick = { onThemeChange(ThemeMode.DARK) },
                        label = { Text(stringResource(R.string.theme_dark), maxLines = 1) }
                    )
                }

                VmSwitchRow(
                    title = stringResource(R.string.settings_amoled),
                    checked = settings.amoledBlack,
                    onCheckedChange = onAmoledChange
                )

                // Accent color swatches
                Text(
                    text = stringResource(R.string.settings_accent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AccentColor.entries.forEach { accent ->
                        val palette = VmColors.accentPalette(accent)
                        val selected = settings.accentColor == accent
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.primaryLight)
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { onAccentChange(accent) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = accent.name,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Calling & Keypad
        VmSectionHeader(stringResource(R.string.settings_section_dialing))
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column {
                VmSwitchRow(
                    title = stringResource(R.string.settings_dial_tones),
                    checked = settings.dialTonesEnabled,
                    onCheckedChange = onDialTonesChange,
                    icon = Icons.Rounded.MusicNote
                )
                VmSwitchRow(
                    title = stringResource(R.string.settings_dial_vibration),
                    checked = settings.dialVibrationEnabled,
                    onCheckedChange = onDialVibrationChange,
                    icon = Icons.Rounded.Vibration
                )
                val defaultSimLabel = activeSims.firstOrNull { it.id == settings.defaultSimId }?.displayName
                    ?: stringResource(R.string.settings_sim_ask)
                Box {
                    VmSettingsRow(
                        title = stringResource(R.string.settings_default_sim),
                        subtitle = defaultSimLabel,
                        icon = Icons.Rounded.SimCard,
                        onClick = { if (activeSims.size >= 2) showSimMenu = true },
                        trailing = {
                            if (activeSims.size >= 2) Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                        }
                    )
                    DropdownMenu(expanded = showSimMenu, onDismissRequest = { showSimMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.settings_sim_ask)) },
                            onClick = {
                                showSimMenu = false
                                onDefaultSimChange(null)
                            }
                        )
                        activeSims.forEach { sim ->
                            DropdownMenuItem(
                                text = { Text(sim.displayName) },
                                onClick = {
                                    showSimMenu = false
                                    onDefaultSimChange(sim.id)
                                }
                            )
                        }
                    }
                }
                VmSettingsRow(
                    title = stringResource(R.string.settings_speed_dial),
                    subtitle = stringResource(R.string.settings_speed_dial_desc),
                    icon = Icons.Rounded.Dialpad,
                    onClick = onOpenSpeedDial,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                )
            }
        }

        // System status
        VmSectionHeader(stringResource(R.string.settings_section_system))
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column {
                VmSettingsRow(
                    title = stringResource(R.string.settings_default_dialer_status),
                    subtitle = stringResource(
                        if (permissionStatus.isDefaultDialer) R.string.onboarding_already_default
                        else R.string.onboarding_set_default_btn
                    ),
                    icon = Icons.Rounded.PhoneAndroid,
                    onClick = {
                        if (!permissionStatus.isDefaultDialer) onRequestDefaultDialer()
                    },
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                )
                VmSettingsRow(
                    title = stringResource(R.string.settings_permissions_status),
                    subtitle = "${if (permissionStatus.hasReadContacts) "✓" else "✗"} Contacts · ${if (permissionStatus.hasReadCallLog) "✓" else "✗"} Call Log · ${if (permissionStatus.hasCallPhone) "✓" else "✗"} Phone",
                    icon = Icons.Rounded.Security,
                    onClick = onOpenOnboarding,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                )
            }
        }

        // Backup, Import & Erase
        VmSectionHeader(stringResource(R.string.settings_section_data))
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column {
                VmSettingsRow(
                    title = stringResource(R.string.update_check_btn),
                    subtitle = stringResource(R.string.update_section_title),
                    icon = Icons.Rounded.SystemUpdate,
                    onClick = onCheckForUpdates,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                )
                VmSettingsRow(
                    title = stringResource(R.string.settings_backup_import),
                    subtitle = stringResource(R.string.settings_backup_import_desc),
                    icon = Icons.Rounded.Backup,
                    onClick = onOpenBackupImport,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                )
                VmSettingsRow(
                    title = stringResource(R.string.settings_erase_app_data),
                    subtitle = stringResource(R.string.settings_erase_app_data_desc),
                    icon = Icons.Rounded.DeleteForever,
                    onClick = { showEraseDialog = true }
                )
            }
        }

        Text(
            text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
        )
    }

    if (showEraseDialog) {
        VmConfirmDialog(
            title = stringResource(R.string.settings_erase_confirm_title),
            message = stringResource(R.string.settings_erase_confirm_msg),
            confirmText = stringResource(R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                showEraseDialog = false
                onEraseAppData()
            },
            onDismiss = { showEraseDialog = false }
        )
    }
}
