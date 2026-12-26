package com.vm.dialer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vm.dialer.R
import com.vm.dialer.core.model.ContactSummary
import com.vm.dialer.ui.components.VmAvatar
import com.vm.dialer.ui.components.VmEmptyState
import com.vm.dialer.ui.components.VmLoadingState
import com.vm.dialer.ui.components.VmPermissionDeniedState
import com.vm.dialer.ui.components.VmSearchBar
import kotlinx.coroutines.launch

@Composable
fun ContactsScreen(
    isLoading: Boolean,
    hasPermission: Boolean,
    contacts: List<ContactSummary>,
    frequentContacts: List<ContactSummary>,
    searchQuery: String,
    onRequestPermission: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenContact: (String) -> Unit,
    onCall: (String, String?) -> Unit,
    onNewContact: () -> Unit
) {
    if (!hasPermission) {
        VmPermissionDeniedState(
            description = stringResource(R.string.contacts_permission_desc),
            onGrantClick = onRequestPermission
        )
        return
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val alphabetIndices = remember(contacts) {
        val map = LinkedHashMap<String, Int>()
        contacts.forEachIndexed { idx, c ->
            val key = c.sortKey.take(1).uppercase()
            if (!map.containsKey(key)) map[key] = idx
        }
        map
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(onClick = onNewContact) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.contacts_new))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.contacts_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = stringResource(R.string.contacts_count, contacts.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            VmSearchBar(
                query = searchQuery,
                onQueryChange = onSearchChange,
                placeholder = stringResource(R.string.contacts_search_hint),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            when {
                isLoading -> VmLoadingState()
                contacts.isEmpty() -> VmEmptyState(
                    icon = Icons.Rounded.Contacts,
                    title = stringResource(R.string.contacts_empty),
                    actionLabel = stringResource(R.string.contacts_new),
                    onAction = onNewContact
                )
                else -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(end = if (searchQuery.isBlank() && alphabetIndices.size > 4) 24.dp else 0.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (searchQuery.isBlank() && frequentContacts.isNotEmpty()) {
                                item(key = "frequent_header") {
                                    Text(
                                        text = stringResource(R.string.contacts_frequent),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                                item(key = "frequent_row") {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        items(frequentContacts, key = { "freq_${it.lookupKey}" }) { fav ->
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .width(64.dp)
                                                    .clickable { onCall(fav.primaryNumber, fav.lookupKey) }
                                            ) {
                                                VmAvatar(name = fav.displayName, size = 48.dp)
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = fav.displayName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                            }

                            items(contacts, key = { it.lookupKey }) { contact ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenContact(contact.lookupKey) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        VmAvatar(name = contact.displayName, size = 42.dp)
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
                                            onClick = { onCall(contact.primaryNumber, contact.lookupKey) },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Call,
                                                contentDescription = stringResource(R.string.action_call),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Alphabet fast-scroll index
                        if (searchQuery.isBlank() && alphabetIndices.size > 4) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxHeight()
                                    .padding(end = 2.dp, top = 8.dp, bottom = 8.dp),
                                verticalArrangement = Arrangement.SpaceEvenly,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val offset = if (frequentContacts.isNotEmpty()) 2 else 0
                                alphabetIndices.entries.take(26).forEach { (letter, idx) ->
                                    Text(
                                        text = letter,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clickable {
                                                scope.launch { listState.scrollToItem(idx + offset) }
                                            }
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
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
