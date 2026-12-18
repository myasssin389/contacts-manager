package com.example.contacts_phase1.ui.detail

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.contacts_phase1.R
import com.example.contacts_phase1.data.Contact
import com.example.contacts_phase1.ui.components.BackButton
import com.example.contacts_phase1.ui.components.CenteredColumn
import com.example.contacts_phase1.ui.components.ConfirmDeleteDialog
import com.example.contacts_phase1.ui.components.ContactPhoto
import com.example.contacts_phase1.ui.components.FavoriteButton
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * One contact's details, with favorite, edit and delete in the top bar.
 * [actions] is a slot: DetailActivity fills it with Person 6's Call / SMS / Email / Map / Share buttons.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactDetailScreen(
    contact: Contact,
    groupName: String?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleFavorite: () -> Unit,
    actions: @Composable () -> Unit,
) {
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { BackButton(onClick = onBack) },
                actions = {
                    FavoriteButton(isFavorite = contact.isFavorite, onClick = onToggleFavorite)
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit))
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                    }
                },
            )
        },
    ) { innerPadding ->
        CenteredColumn(innerPadding = innerPadding, spacing = 16.dp) {
            ContactPhoto(photoPath = contact.photoPath, name = contact.name, size = 120.dp)
            Text(
                text = contact.name,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            if (groupName != null) {
                Text(
                    text = groupName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            actions()

            HorizontalDivider()
            InfoRow(label = R.string.label_phone, value = contact.phone)
            InfoRow(label = R.string.label_email, value = contact.email)
            InfoRow(label = R.string.label_city, value = contact.city)
            InfoRow(
                label = R.string.label_birthday,
                value = contact.birthday?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)).orEmpty(),
            )
        }
    }

    if (showDeleteDialog) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.delete_title),
            message = stringResource(R.string.delete_message, contact.name),
            onConfirm = {
                showDeleteDialog = false
                onDelete()
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}

/** A label above its value; nothing is shown when the value is empty. */
@Composable
private fun InfoRow(@StringRes label: Int, value: String) {
    if (value.isBlank()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}
