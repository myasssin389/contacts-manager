import 'package:flutter/material.dart';

/// The last few searches, shown under the search box while it is selected and empty.
/// Tapping a search runs it again, the X removes it, and "Clear all" removes every one.
class RecentSearches extends StatelessWidget {
  const RecentSearches({
    super.key,
    required this.searches,
    required this.onSearchTap,
    required this.onRemove,
    required this.onClearAll,
  });

  final List<String> searches;
  final ValueChanged<String> onSearchTap;
  final ValueChanged<String> onRemove;
  final VoidCallback onClearAll;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return ListView(
      key: const Key('recentSearches'),
      children: [
        Padding(
          padding: const EdgeInsets.only(left: 16, right: 8),
          child: Row(
            children: [
              Expanded(
                child: Text(
                  'Recent searches',
                  style: theme.textTheme.titleSmall?.copyWith(color: theme.colorScheme.onSurfaceVariant),
                ),
              ),
              TextButton(
                key: const Key('clearRecentSearches'),
                onPressed: onClearAll,
                child: const Text('Clear all'),
              ),
            ],
          ),
        ),
        for (final search in searches)
          ListTile(
            key: ValueKey('recent:$search'),
            leading: const Icon(Icons.search),
            title: Text(search, maxLines: 1, overflow: TextOverflow.ellipsis),
            onTap: () => onSearchTap(search),
            trailing: IconButton(
              tooltip: 'Remove $search from recent searches',
              icon: const Icon(Icons.close),
              onPressed: () => onRemove(search),
            ),
          ),
      ],
    );
  }
}
