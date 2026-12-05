package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.ContactEntity
import com.example.data.repository.ContactSourceAccount
import com.example.data.repository.ContactSourceCategory
import com.example.ui.components.ContactAvatar
import com.example.ui.components.HyperCard
import com.example.ui.theme.HyperAmber
import com.example.ui.theme.HyperBlue
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.HyperRed
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactsScreen(
  contacts: List<ContactEntity>,
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  onSyncDeviceContacts: () -> Unit,
  onSelectContact: (Long) -> Unit,
  onCallContact: (String) -> Unit,
  onSaveContact: (ContactEntity) -> Unit,
  contactSources: List<ContactSourceAccount> = emptyList(),
  activeSourceKey: String? = null,
  selectedSyncAccountKeys: Set<String> = emptySet(),
  onSelectSourceFilter: (String?) -> Unit = {},
  onApplySyncAccounts: (Set<String>) -> Unit = {},
  onOpenSourcesSheet: () -> Unit = {},
) {
  var showCreateDialog by remember { mutableStateOf(false) }
  var showSourcesSheet by remember { mutableStateOf(false) }

  val favorites = remember(contacts) { contacts.filter { it.isFavorite && !it.isBlocked } }
  val grouped =
    remember(contacts) {
      contacts.groupBy { contact ->
        val first = contact.name.trim().firstOrNull()?.uppercaseChar() ?: '#'
        if (first.isLetter()) first.toString() else "#"
      }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("contacts_screen"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Text(
            text = stringResource(R.string.contacts_title),
            style = MaterialTheme.typography.displaySmall,
          )
          Text(
            text = pluralStringResource(R.plurals.contacts_count_subtitle, contacts.size, contacts.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = {
              onOpenSourcesSheet()
              showSourcesSheet = true
            },
            modifier = Modifier.testTag("contacts_sources_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.FilterList,
              contentDescription = stringResource(R.string.contacts_sources_btn),
              tint =
                if (activeSourceKey != null || selectedSyncAccountKeys.isNotEmpty()) HyperBlue
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          FilledTonalButton(
            onClick = onSyncDeviceContacts,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.testTag("sync_contacts_button"),
          ) {
            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.contacts_sync))
          }
          IconButton(
            onClick = { showCreateDialog = true },
            modifier = Modifier.testTag("add_contact_header_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription = stringResource(R.string.contacts_new),
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }

    if (contactSources.isNotEmpty()) {
      item {
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().testTag("contacts_sources_chip_row"),
        ) {
          item {
            FilterChip(
              selected = activeSourceKey == null,
              onClick = { onSelectSourceFilter(null) },
              label = { Text(stringResource(R.string.contacts_source_all)) },
              modifier = Modifier.testTag("source_chip_all"),
            )
          }
          items(contactSources, key = { it.accountKey }) { source ->
            val label = formatContactSourceLabel(source)
            FilterChip(
              selected = activeSourceKey == source.accountKey,
              onClick = { onSelectSourceFilter(source.accountKey) },
              label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              modifier = Modifier.testTag("source_chip_${source.accountKey}"),
            )
          }
        }
      }
    }

    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = { Text(stringResource(R.string.search_contacts_hint)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchQueryChange("") }) {
              Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(R.string.cd_clear_search),
              )
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().testTag("contacts_search_input"),
      )
    }

    if (favorites.isNotEmpty() && searchQuery.isBlank()) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.contacts_favorites_vip),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(favorites, key = { "fav_${it.id}" }) { contact ->
              Column(
                modifier =
                  Modifier.width(72.dp)
                    .clickable { onSelectContact(contact.id) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                ContactAvatar(
                  name = contact.name,
                  avatarUri = contact.avatarUri,
                  accentIndex = contact.avatarAccentIndex,
                  size = 56.dp,
                  isVip = contact.isVipBypassDnd,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                  text = contact.name.substringBefore(" "),
                  style = MaterialTheme.typography.labelSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }

    if (contacts.isEmpty()) {
      item {
        HyperCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Filled.Contacts,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
              text =
                if (searchQuery.isBlank()) stringResource(R.string.contacts_empty_title)
                else stringResource(R.string.contacts_no_matches),
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(6.dp))
            Text(
              text =
                if (searchQuery.isBlank()) stringResource(R.string.contacts_empty_desc)
                else stringResource(R.string.contacts_no_matches_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (searchQuery.isBlank()) {
              Spacer(Modifier.height(14.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onSyncDeviceContacts) {
                  Text(stringResource(R.string.contacts_import_device))
                }
                Button(
                  onClick = { showCreateDialog = true },
                  modifier = Modifier.testTag("empty_add_contact_button"),
                ) {
                  Text(stringResource(R.string.contacts_create_first))
                }
              }
            }
          }
        }
      }
    } else {
      grouped.forEach { (letter, list) ->
        stickyHeader(key = "header_$letter") {
          Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = letter,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
            )
          }
        }
        items(list, key = { it.id }) { contact ->
          HyperCard(
            modifier = Modifier.fillMaxWidth().testTag("contact_card_${contact.id}"),
            onClick = { onSelectContact(contact.id) },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              ContactAvatar(
                name = contact.name,
                avatarUri = contact.avatarUri,
                accentIndex = contact.avatarAccentIndex,
                size = 46.dp,
                isVip = contact.isVipBypassDnd,
              )
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (contact.isBlocked) {
                    Icon(
                      imageVector = Icons.Filled.Block,
                      contentDescription = stringResource(R.string.cd_blocked),
                      tint = HyperRed,
                      modifier = Modifier.size(15.dp),
                    )
                  }
                  if (contact.autoRecord) {
                    Icon(
                      imageVector = Icons.Filled.GraphicEq,
                      contentDescription = stringResource(R.string.cd_auto_record),
                      tint = HyperBlue,
                      modifier = Modifier.size(15.dp),
                    )
                  }
                }
                Text(
                  text =
                    if (contact.company.isNotBlank()) "${contact.phoneNumber} • ${contact.company}"
                    else contact.phoneNumber,
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(
                onClick = { onCallContact(contact.phoneNumber) },
                modifier = Modifier.size(44.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Call,
                  contentDescription = stringResource(R.string.cd_call_number, contact.name),
                  tint = if (contact.isBlocked) HyperAmber else HyperEmerald,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    ContactEditorDialog(
      initial = null,
      onDismiss = { showCreateDialog = false },
      onSave = { contact ->
        onSaveContact(contact)
        showCreateDialog = false
      },
    )
  }

  if (showSourcesSheet) {
    ContactSourcesSheet(
      sources = contactSources,
      activeSourceKey = activeSourceKey,
      selectedSyncAccountKeys = selectedSyncAccountKeys,
      onSelectSourceFilter = { key ->
        onSelectSourceFilter(key)
        showSourcesSheet = false
      },
      onApplySyncAccounts = { keys ->
        onApplySyncAccounts(keys)
        showSourcesSheet = false
      },
      onDismiss = { showSourcesSheet = false },
    )
  }
}

@Composable
internal fun formatContactSourceLabel(source: ContactSourceAccount): String {
  val categoryLabel =
    when (source.category) {
      ContactSourceCategory.GOOGLE -> stringResource(R.string.contacts_source_google)
      ContactSourceCategory.WHATSAPP -> stringResource(R.string.contacts_source_whatsapp)
      ContactSourceCategory.SIM -> stringResource(R.string.contacts_source_sim)
      ContactSourceCategory.PHONE_LOCAL -> stringResource(R.string.contacts_source_phone_local)
      ContactSourceCategory.OTHER -> stringResource(R.string.contacts_source_other)
    }
  return if (!source.accountName.isNullOrBlank() && source.category != ContactSourceCategory.PHONE_LOCAL) {
    stringResource(R.string.contacts_source_badge_format, categoryLabel, source.accountName)
  } else {
    categoryLabel
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContactSourcesSheet(
  sources: List<ContactSourceAccount>,
  activeSourceKey: String?,
  selectedSyncAccountKeys: Set<String>,
  onSelectSourceFilter: (String?) -> Unit,
  onApplySyncAccounts: (Set<String>) -> Unit,
  onDismiss: () -> Unit,
) {
  var syncAll by remember(selectedSyncAccountKeys) { mutableStateOf(selectedSyncAccountKeys.isEmpty()) }
  var draftSyncKeys by remember(selectedSyncAccountKeys, sources) {
    mutableStateOf(
      if (selectedSyncAccountKeys.isEmpty()) sources.map { it.accountKey }.toSet()
      else selectedSyncAccountKeys
    )
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
    modifier = Modifier.testTag("contact_sources_sheet"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp)
          .heightIn(max = 520.dp)
          .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(R.string.contacts_sources_sheet_title),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = stringResource(R.string.contacts_sources_sheet_desc),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (sources.isEmpty()) {
        Text(
          text = stringResource(R.string.contacts_sources_empty),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Text(
          text = stringResource(R.string.contacts_sources_filter_section),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            FilterChip(
              selected = activeSourceKey == null,
              onClick = { onSelectSourceFilter(null) },
              label = { Text(stringResource(R.string.contacts_source_all)) },
              modifier = Modifier.testTag("sheet_filter_all"),
            )
          }
          items(sources, key = { "sheet_${it.accountKey}" }) { source ->
            FilterChip(
              selected = activeSourceKey == source.accountKey,
              onClick = { onSelectSourceFilter(source.accountKey) },
              label = { Text(formatContactSourceLabel(source), maxLines = 1, overflow = TextOverflow.Ellipsis) },
              modifier = Modifier.testTag("sheet_filter_${source.accountKey}"),
            )
          }
        }

        HorizontalDivider()

        Text(
          text = stringResource(R.string.contacts_sources_sync_section),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.contacts_sources_sync_all_toggle),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
          )
          Switch(
            checked = syncAll,
            onCheckedChange = { all ->
              syncAll = all
              if (all) {
                draftSyncKeys = sources.map { it.accountKey }.toSet()
              }
            },
            modifier = Modifier.testTag("sources_sync_all_switch"),
          )
        }

        sources.forEach { source ->
          val checked = syncAll || source.accountKey in draftSyncKeys
          val icon =
            when (source.category) {
              ContactSourceCategory.SIM -> Icons.Filled.SimCard
              ContactSourceCategory.PHONE_LOCAL -> Icons.Filled.PhoneAndroid
              else -> Icons.Filled.AccountCircle
            }
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clickable {
                  syncAll = false
                  draftSyncKeys =
                    if (source.accountKey in draftSyncKeys) draftSyncKeys - source.accountKey
                    else draftSyncKeys + source.accountKey
                }
                .padding(vertical = 4.dp)
                .testTag("source_sync_row_${source.accountKey}"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = HyperBlue,
              modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = formatContactSourceLabel(source),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  pluralStringResource(
                    R.plurals.contacts_source_count,
                    source.contactCount,
                    source.contactCount,
                  ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Checkbox(
              checked = checked,
              onCheckedChange = { isChecked ->
                syncAll = false
                draftSyncKeys =
                  if (isChecked) draftSyncKeys + source.accountKey
                  else draftSyncKeys - source.accountKey
              },
            )
          }
        }

        Spacer(Modifier.height(4.dp))
        Button(
          onClick = {
            val keysToApply = if (syncAll || draftSyncKeys.size >= sources.size) emptySet() else draftSyncKeys
            onApplySyncAccounts(keysToApply)
          },
          enabled = syncAll || draftSyncKeys.isNotEmpty(),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("sources_apply_sync_button"),
        ) {
          Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.contacts_sources_apply_sync))
        }
      }
    }
  }
}

@Composable
fun ContactEditorDialog(
  initial: ContactEntity?,
  onDismiss: () -> Unit,
  onSave: (ContactEntity) -> Unit,
) {
  val editorKey = initial?.id ?: -1L
  var name by remember(editorKey) { mutableStateOf(initial?.name.orEmpty()) }
  var phone by remember(editorKey) { mutableStateOf(initial?.phoneNumber.orEmpty()) }
  var secondaryPhone by remember(editorKey) { mutableStateOf(initial?.secondaryPhone.orEmpty()) }
  var email by remember(editorKey) { mutableStateOf(initial?.email.orEmpty()) }
  var company by remember(editorKey) { mutableStateOf(initial?.company.orEmpty()) }
  var notes by remember(editorKey) { mutableStateOf(initial?.notes.orEmpty()) }
  var avatarUri by remember(editorKey) { mutableStateOf(initial?.avatarUri) }
  var isVip by remember(editorKey) { mutableStateOf(initial?.isVipBypassDnd ?: false) }
  var autoRecord by remember(editorKey) { mutableStateOf(initial?.autoRecord ?: false) }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
      if (uri != null) {
        avatarUri = uri.toString()
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
    title = {
      Text(
        if (initial == null) stringResource(R.string.editor_new_title)
        else stringResource(R.string.editor_edit_title)
      )
    },
    text = {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(max = 440.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          ContactAvatar(
            name = name.ifBlank { "?" },
            avatarUri = avatarUri,
            size = 54.dp,
            isVip = isVip,
          )
          OutlinedButton(
            onClick = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            }
          ) {
            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.editor_choose_photo))
          }
        }
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(stringResource(R.string.editor_full_name)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("editor_name_input"),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text(stringResource(R.string.editor_primary_phone)) },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
          modifier = Modifier.fillMaxWidth().testTag("editor_phone_input"),
        )
        OutlinedTextField(
          value = secondaryPhone,
          onValueChange = { secondaryPhone = it },
          label = { Text(stringResource(R.string.editor_secondary_phone)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = company,
          onValueChange = { company = it },
          label = { Text(stringResource(R.string.editor_company)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = email,
          onValueChange = { email = it },
          label = { Text(stringResource(R.string.editor_email)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text(stringResource(R.string.editor_notes)) },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            stringResource(R.string.editor_vip_bypass),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          )
          Switch(checked = isVip, onCheckedChange = { isVip = it })
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            stringResource(R.string.editor_auto_record),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          )
          Switch(checked = autoRecord, onCheckedChange = { autoRecord = it })
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.isNotBlank() && phone.isNotBlank()) {
            onSave(
              (initial ?: ContactEntity(name = name, phoneNumber = phone)).copy(
                name = name.trim(),
                phoneNumber = phone.trim(),
                secondaryPhone = secondaryPhone.trim(),
                email = email.trim(),
                company = company.trim(),
                notes = notes.trim(),
                avatarUri = avatarUri,
                avatarAccentIndex =
                  initial?.avatarAccentIndex
                    ?: (name.hashCode().let { if (it < 0) -it else it }) % 6,
                isVipBypassDnd = isVip,
                autoRecord = autoRecord,
              )
            )
          }
        },
        enabled = name.isNotBlank() && phone.isNotBlank(),
        modifier = Modifier.testTag("editor_save_button"),
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}
