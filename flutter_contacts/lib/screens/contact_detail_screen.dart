import 'package:flutter/material.dart';

import '../data/contact_store.dart';
import '../models/contact.dart';
import '../models/group.dart';
import '../services.dart';
import '../widgets/action_button.dart';
import '../widgets/contact_avatar.dart';
import '../widgets/favorite_button.dart';
import '../widgets/info_row.dart';
import 'contact_form_screen.dart';

/// One contact's page, with Call / SMS / Email / Map / Share buttons (the implicit Intents of the Android app).
class ContactDetailScreen extends StatelessWidget {
  const ContactDetailScreen({
    super.key,
    required this.book,
    required this.contactId,
    this.services = const AppServices(),
  });

  final ContactBook book;
  final int contactId;
  final AppServices services;

  Future<void> _open(BuildContext context, Uri uri) async {
    final messenger = ScaffoldMessenger.of(context);
    final opened = await services.openLink(uri);
    if (!opened) {
      messenger.showSnackBar(const SnackBar(content: Text('No app on this phone can do that.')));
    }
  }

  Future<void> _confirmDelete(BuildContext context, Contact contact) async {
    final navigator = Navigator.of(context);
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Delete this contact?'),
        content: Text('${contact.name} will be removed from your contacts.'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: const Text('Cancel'),
          ),
          TextButton(
            key: const Key('confirmDelete'),
            onPressed: () => Navigator.of(dialogContext).pop(true),
            child: const Text('Delete'),
          ),
        ],
      ),
    );
    if (confirmed == true) {
      await book.delete(contact.id);
      navigator.pop();
    }
  }

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: book,
      builder: (context, _) {
        final contact = book.find(contactId);
        if (contact == null) {
          // The contact was deleted; this page is about to close.
          return const Scaffold(body: SizedBox.shrink());
        }
        final groupName = Group.nameOf(contact.groupId);
        final theme = Theme.of(context);
        return Scaffold(
          appBar: AppBar(
            actions: [
              FavoriteButton(
                isFavorite: contact.isFavorite,
                onPressed: () => book.toggleFavorite(contact.id),
              ),
              IconButton(
                key: const Key('editContact'),
                tooltip: 'Edit',
                icon: const Icon(Icons.edit),
                onPressed: () => Navigator.of(context).push(
                  MaterialPageRoute<void>(
                    builder: (_) => ContactFormScreen(book: book, existing: contact, services: services),
                  ),
                ),
              ),
              IconButton(
                key: const Key('deleteContact'),
                tooltip: 'Delete',
                icon: const Icon(Icons.delete),
                onPressed: () => _confirmDelete(context, contact),
              ),
            ],
          ),
          body: Center(
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 600),
              child: ListView(
                padding: const EdgeInsets.all(16),
                children: [
                  Center(
                    child: ContactAvatar(name: contact.name, photoPath: contact.photoPath, large: true),
                  ),
                  const SizedBox(height: 16),
                  Text(contact.name, textAlign: TextAlign.center, style: theme.textTheme.headlineSmall),
                  if (groupName != null)
                    Padding(
                      padding: const EdgeInsets.only(top: 4),
                      child: Text(
                        groupName,
                        key: const Key('detailGroup'),
                        textAlign: TextAlign.center,
                        style: theme.textTheme.labelLarge?.copyWith(color: theme.colorScheme.primary),
                      ),
                    ),
                  const SizedBox(height: 16),
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                    children: [
                      ActionButton(
                        key: const Key('callButton'),
                        icon: Icons.call,
                        label: 'Call',
                        onPressed: () => _open(context, callLink(contact.phone)),
                      ),
                      ActionButton(
                        key: const Key('smsButton'),
                        icon: Icons.message,
                        label: 'SMS',
                        onPressed: () => _open(context, smsLink(contact.phone)),
                      ),
                      ActionButton(
                        key: const Key('emailButton'),
                        icon: Icons.email,
                        label: 'Email',
                        onPressed: contact.email.isEmpty ? null : () => _open(context, emailLink(contact.email)),
                      ),
                      ActionButton(
                        key: const Key('mapButton'),
                        icon: Icons.place,
                        label: 'Map',
                        onPressed: contact.city.isEmpty ? null : () => _open(context, mapLink(contact.city)),
                      ),
                      ActionButton(
                        key: const Key('shareButton'),
                        icon: Icons.share,
                        label: 'Share',
                        onPressed: () => services.shareText(shareTextFor(contact)),
                      ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  const Divider(),
                  InfoRow(icon: Icons.phone, label: 'Phone', text: contact.phone),
                  InfoRow(icon: Icons.email, label: 'Email', text: contact.email),
                  InfoRow(icon: Icons.location_city, label: 'City', text: contact.city),
                  InfoRow(
                    icon: Icons.cake,
                    label: 'Birthday',
                    text: contact.birthday == null ? '' : formatBirthday(contact.birthday!),
                  ),
                ],
              ),
            ),
          ),
        );
      },
    );
  }
}
