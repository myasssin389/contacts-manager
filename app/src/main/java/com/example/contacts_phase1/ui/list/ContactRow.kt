package com.example.contacts_phase1.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.contacts_phase1.data.Contact
import com.example.contacts_phase1.ui.components.ContactPhoto
import com.example.contacts_phase1.ui.components.FavoriteButton
import com.example.contacts_phase1.ui.theme.ContactsTheme

/** One compact line of the contact list: photo, name, phone and group, and a favorite heart. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactRow(
    contact: Contact,
    groupName: String?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListItem(
        headlineContent = {
            Text(text = contact.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            Text(
                text = listOfNotNull(contact.phone, groupName).joinToString(" · "),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = {
            ContactPhoto(photoPath = contact.photoPath, name = contact.name, size = 48.dp)
        },
        trailingContent = {
            FavoriteButton(isFavorite = contact.isFavorite, onClick = onToggleFavorite)
        },
        modifier = modifier.clickable(onClick = onClick),
    )
}

// Lab 5: @Preview shows the row in Android Studio's Split view, without running the app.
@Preview(showBackground = true)
@Composable
private fun ContactRowPreview() {
    ContactsTheme {
        ContactRow(
            contact = Contact(id = 1, name = "Sara Ahmed", phone = "0100 123 4567", isFavorite = true),
            groupName = "Work",
            onClick = {},
            onToggleFavorite = {},
        )
    }
}
