package com.vm.dialer.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vm.dialer.R
import com.vm.dialer.core.model.AppSettings
import com.vm.dialer.core.model.ContactSummary
import com.vm.dialer.core.model.SpeedDialSlot
import com.vm.dialer.telecom.DtmfToneHelper
import com.vm.dialer.ui.components.VmAvatar
import com.vm.dialer.ui.components.rememberDebouncedClick
import com.vm.dialer.ui.theme.VmColors
import kotlinx.coroutines.launch

private data class DialKey(val main: String, val sub: String)

private val DIAL_ROWS = listOf(
    listOf(DialKey("1", "VM"), DialKey("2", "ABC"), DialKey("3", "DEF")),
    listOf(DialKey("4", "GHI"), DialKey("5", "JKL"), DialKey("6", "MNO")),
    listOf(DialKey("7", "PQRS"), DialKey("8", "TUV"), DialKey("9", "WXYZ")),
    listOf(DialKey("*", ""), DialKey("0", "+"), DialKey("#", ""))
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialPadScreen(
    dialQuery: String,
    suggestions: List<ContactSummary>,
    speedDials: List<SpeedDialSlot>,
    settings: AppSettings,
    onQueryChange: (String) -> Unit,
    onCall: (String, String?) -> Unit,
    onAddContact: (String) -> Unit,
    onOpenContact: (String) -> Unit,
    onGetLastOutgoing: suspend () -> String?,
    onGetVoicemail: () -> String?,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val toneHelper = remember(context) { DtmfToneHelper(context) }

    DisposableEffect(Unit) {
        onDispose { toneHelper.release() }
    }

    var textState by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(dialQuery, TextRange(dialQuery.length)))
    }

    LaunchedEffect(dialQuery) {
        if (dialQuery != textState.text) {
            textState = TextFieldValue(dialQuery, TextRange(dialQuery.length))
        }
    }

    fun insertChar(ch: String) {
        val current = textState
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(0, current.text.length)
        val newText = current.text.substring(0, start) + ch + current.text.substring(end)
        val newCursor = start + ch.length
        textState = TextFieldValue(newText, TextRange(newCursor))
        onQueryChange(newText)
    }

    fun backspace() {
        val current = textState
        if (current.text.isEmpty()) return
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(0, current.text.length)
        val (newText, newCursor) = if (start != end) {
            (current.text.substring(0, start) + current.text.substring(end)) to start
        } else if (start > 0) {
            (current.text.substring(0, start - 1) + current.text.substring(start)) to (start - 1)
        } else {
            current.text to 0
        }
        textState = TextFieldValue(newText, TextRange(newCursor))
        onQueryChange(newText)
    }

    fun clearAll() {
        textState = TextFieldValue("", TextRange.Zero)
        onQueryChange("")
    }

    val onCallDebounced = rememberDebouncedClick {
        val num = textState.text.trim()
        if (num.isNotEmpty()) {
            onCall(num, null)
        } else {
            scope.launch {
                val last = onGetLastOutgoing()
                if (!last.isNullOrBlank()) {
                    textState = TextFieldValue(last, TextRange(last.length))
                    onQueryChange(last)
                } else {
                    onShowMessage(context.getString(R.string.dialpad_redial_hint))
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Live T9 Suggestions List
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (textState.text.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (suggestions.isEmpty()) {
                        item {
                            FilledTonalButton(
                                onClick = { onAddContact(textState.text.trim()) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.dialpad_add_to_contacts), maxLines = 1)
                            }
                        }
                    } else {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.dialpad_t9_matches, suggestions.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(R.string.dialpad_add_to_contacts),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onAddContact(textState.text.trim()) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        items(suggestions, key = { it.lookupKey }) { contact ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onCall(contact.primaryNumber, contact.lookupKey) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    VmAvatar(name = contact.displayName, size = 40.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.displayName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = contact.primaryNumber,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(
                                        onClick = { onOpenContact(contact.lookupKey) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Call,
                                            contentDescription = stringResource(R.string.action_call),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Editable number display field + Paste + Backspace
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text.orEmpty()
                            if (pasted.isNotBlank()) insertChar(pasted.trim())
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = stringResource(R.string.action_paste),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (textState.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.dialpad_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        BasicTextField(
                            value = textState,
                            onValueChange = {
                                textState = it
                                onQueryChange(it.text)
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = if (textState.text.length > 13) 20.sp else 26.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = { backspace() },
                                onLongClick = { clearAll() }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = stringResource(R.string.dialpad_backspace_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Numeric keypad grid
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (row in DIAL_ROWS) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            for (key in row) {
                                DialKeyButton(
                                    main = key.main,
                                    sub = key.sub,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 6.dp),
                                    onClick = {
                                        toneHelper.playKeyFeedback(
                                            key = key.main.first(),
                                            playTone = settings.dialTonesEnabled,
                                            vibrate = settings.dialVibrationEnabled
                                        )
                                        insertChar(key.main)
                                    },
                                    onLongClick = {
                                        when (key.main) {
                                            "0" -> insertChar("+")
                                            "1" -> {
                                                val vm = onGetVoicemail()
                                                if (!vm.isNullOrBlank()) {
                                                    onCall(vm, null)
                                                } else {
                                                    onShowMessage(context.getString(R.string.dialpad_voicemail_missing))
                                                }
                                            }
                                            "2", "3", "4", "5", "6", "7", "8", "9" -> {
                                                val digit = key.main.toInt()
                                                val slot = speedDials.firstOrNull { it.key == digit }
                                                if (slot != null && slot.number.isNotBlank()) {
                                                    onCall(slot.number, slot.contactLookupKey)
                                                } else {
                                                    onShowMessage(
                                                        context.getString(R.string.dialpad_speed_dial_empty, key.main)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Call button row
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        onClick = onCallDebounced,
                        shape = CircleShape,
                        color = VmColors.CallGreen,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = stringResource(R.string.dialpad_call_desc),
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DialKeyButton(
    main: String,
    sub: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = main,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (sub.isNotEmpty()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }
    }
}
