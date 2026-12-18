import 'package:flutter/material.dart';

import '../data/app_settings.dart';
import '../data/contact_store.dart';
import '../models/contact.dart';
import '../models/group.dart';
import '../services.dart';
import '../widgets/app_text_field.dart';
import '../widgets/contact_avatar.dart';
import '../widgets/favorite_button.dart';
import '../widgets/recent_searches.dart';
import 'contact_detail_screen.dart';
import 'contact_form_screen.dart';

/// The first screen: search box with recent searches, favorites filter, A–Z / Z–A sort and the list.
class ContactListScreen extends StatefulWidget {
  const ContactListScreen({
    super.key,
    required this.book,
    required this.settings,
    this.services = const AppServices(),
  });

  final ContactBook book;
  final AppSettings settings;
  final AppServices services;

  @override
  State<ContactListScreen> createState() => _ContactListScreenState();
}

class _ContactListScreenState extends State<ContactListScreen> {
  /// A phone shows one column; every 320 more pixels of width (landscape, tablets) adds one.
  static const columnWidth = 320.0;

  final _searchController = TextEditingController();
  final _searchFocus = FocusNode();
  bool _favoritesOnly = false;
  bool _keyboardWasOpen = false;

  @override
  void initState() {
    super.initState();
    _searchFocus.addListener(_onSearchFocusChange);
  }

  @override
  void dispose() {
    _searchFocus.dispose();
    _searchController.dispose();
    super.dispose();
  }

  /// Leaving the search box (tap outside, Search key, scrolling, opening a contact)
  /// adds what was typed to the recent searches.
  void _onSearchFocusChange() {
    if (!_searchFocus.hasFocus) widget.settings.addRecentSearch(_searchController.text);
    setState(() {}); // The recent searches show only while the box is selected.
  }

  void _leaveSearch() => _searchFocus.unfocus();

  void _setQuery(String text) {
    _searchController.text = text;
    setState(() {});
  }

  void _openForm() {
    _leaveSearch();
    Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => ContactFormScreen(book: widget.book, services: widget.services),
      ),
    );
  }

  void _openDetail(Contact contact) {
    _leaveSearch();
    Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => ContactDetailScreen(
          book: widget.book,
          contactId: contact.id,
          services: widget.services,
        ),
      ),
    );
  }

  /// Closing the keyboard with the Back button also leaves the search box.
  void _watchKeyboard(BuildContext context) {
    final keyboardOpen = MediaQuery.viewInsetsOf(context).bottom > 0;
    if (_keyboardWasOpen && !keyboardOpen && _searchFocus.hasFocus) {
      WidgetsBinding.instance.addPostFrameCallback((_) => _leaveSearch());
    }
    _keyboardWasOpen = keyboardOpen;
  }

  @override
  Widget build(BuildContext context) {
    _watchKeyboard(context);
    return ListenableBuilder(
      listenable: Listenable.merge([widget.book, widget.settings]),
      builder: (context, _) {
        final settings = widget.settings;
        final query = _searchController.text;
        final showRecent = _searchFocus.hasFocus && query.trim().isEmpty && settings.recentSearches.isNotEmpty;
        return Scaffold(
          appBar: AppBar(
            title: const Text('Contacts'),
            actions: [
              // Shows the current order; tapping switches it.
              TextButton(
                key: const Key('sortButton'),
                onPressed: () {
                  _leaveSearch();
                  settings.toggleSortOrder();
                },
                child: Text(settings.sortAscending ? 'A–Z' : 'Z–A'),
              ),
            ],
          ),
          floatingActionButton: FloatingActionButton(
            key: const Key('addContact'),
            tooltip: 'Add contact',
            onPressed: _openForm,
            child: const Icon(Icons.add),
          ),
          // A tap on any empty part of the screen leaves the search box.
          body: GestureDetector(
            behavior: HitTestBehavior.translucent,
            onTap: _leaveSearch,
            child: Column(
              children: [
                AppTextField(
                  key: const Key('searchField'),
                  controller: _searchController,
                  focusNode: _searchFocus,
                  hint: 'Search by name or phone',
                  icon: Icons.search,
                  onChanged: (_) => setState(() {}),
                  // The keyboard shows a Search key; pressing it leaves the box, which saves the search.
                  onSubmitted: (_) => _leaveSearch(),
                  textInputAction: TextInputAction.search,
                  suffix: query.isEmpty
                      ? null
                      : IconButton(
                          key: const Key('clearSearch'),
                          tooltip: 'Clear search',
                          icon: const Icon(Icons.clear),
                          onPressed: () => _setQuery(''),
                        ),
                  padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
                ),
                if (showRecent)
                  Expanded(
                    child: RecentSearches(
                      searches: settings.recentSearches,
                      onSearchTap: (search) {
                        _setQuery(search);
                        // Leaving the box saves the search again, which moves it to the top.
                        _leaveSearch();
                      },
                      onRemove: settings.removeRecentSearch,
                      onClearAll: settings.clearRecentSearches,
                    ),
                  )
                else ...[
                  Align(
                    alignment: Alignment.centerLeft,
                    child: Padding(
                      padding: const EdgeInsets.symmetric(horizontal: 16),
                      child: _FavoritesChip(
                        selected: _favoritesOnly,
                        onSelected: (selected) {
                          _leaveSearch();
                          setState(() => _favoritesOnly = selected);
                        },
                      ),
                    ),
                  ),
                  Expanded(child: _buildList(query, settings.sortAscending)),
                ],
              ],
            ),
          ),
        );
      },
    );
  }

  Widget _buildList(String query, bool ascending) {
    final found = widget.book.search(query, favoritesOnly: _favoritesOnly);
    // The book keeps A to Z; reverse it for Z to A.
    final contacts = ascending ? found : found.reversed.toList();
    if (contacts.isEmpty) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Text(
            // A search with no match is not the same as an empty list.
            query.trim().isNotEmpty
                ? 'No contacts match "${query.trim()}".'
                : _favoritesOnly
                    ? 'No favorites yet. Tap the heart next to a contact to add one.'
                    : 'No contacts yet. Tap + to add one.',
            textAlign: TextAlign.center,
          ),
        ),
      );
    }
    Widget row(int index) {
      final contact = contacts[index];
      return _ContactRow(
        contact: contact,
        onTap: () => _openDetail(contact),
        onToggleFavorite: () {
          _leaveSearch();
          widget.book.toggleFavorite(contact.id);
        },
      );
    }

    // Scrolling the list also leaves the search box.
    return NotificationListener<ScrollStartNotification>(
      onNotification: (notification) {
        if (notification.dragDetails != null) _leaveSearch();
        return false;
      },
      child: LayoutBuilder(
        builder: (context, constraints) {
          final columns = (constraints.maxWidth ~/ columnWidth).clamp(1, 6);
          // Room under the last row, so the + button does not cover it.
          const padding = EdgeInsets.only(bottom: 88);
          if (columns == 1) {
            return ListView.builder(
              key: const Key('contactList'),
              padding: padding,
              itemCount: contacts.length,
              itemBuilder: (context, index) => row(index),
            );
          }
          return GridView.builder(
            key: const Key('contactGrid'),
            padding: padding,
            gridDelegate: SliverGridDelegateWithFixedCrossAxisCount(
              crossAxisCount: columns,
              mainAxisExtent: 72,
            ),
            itemCount: contacts.length,
            itemBuilder: (context, index) => row(index),
          );
        },
      ),
    );
  }
}

/// One line of the list: photo, name, phone and group, and a favorite heart.
class _ContactRow extends StatelessWidget {
  const _ContactRow({required this.contact, required this.onTap, required this.onToggleFavorite});

  final Contact contact;
  final VoidCallback onTap;
  final VoidCallback onToggleFavorite;

  @override
  Widget build(BuildContext context) {
    final group = Group.nameOf(contact.groupId);
    return ListTile(
      key: ValueKey('contact:${contact.id}'),
      leading: ContactAvatar(name: contact.name, photoPath: contact.photoPath),
      title: Text(contact.name, maxLines: 1, overflow: TextOverflow.ellipsis),
      subtitle: Text(
        [contact.phone, if (group != null) group].join(' · '),
        maxLines: 1,
        overflow: TextOverflow.ellipsis,
      ),
      onTap: onTap,
      trailing: FavoriteButton(isFavorite: contact.isFavorite, onPressed: onToggleFavorite),
    );
  }
}

/// The "Favorites" filter. Its heart is grey while off and colored while on.
class _FavoritesChip extends StatelessWidget {
  const _FavoritesChip({required this.selected, required this.onSelected});

  final bool selected;
  final ValueChanged<bool> onSelected;

  @override
  Widget build(BuildContext context) {
    final colors = Theme.of(context).colorScheme;
    return FilterChip(
      key: const Key('favoritesFilter'),
      selected: selected,
      showCheckmark: false,
      avatar: Icon(Icons.favorite, color: selected ? colors.tertiary : colors.onSurfaceVariant),
      label: const Text('Favorites'),
      onSelected: onSelected,
    );
  }
}
