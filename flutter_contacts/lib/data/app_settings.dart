import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// What [AppSettings] keeps between launches.
class SavedSettings {
  const SavedSettings({this.sortAscending = true, this.recentSearches = const []});

  final bool sortAscending;
  final List<String> recentSearches;
}

/// Where the settings are kept. The app uses [SharedPrefsSettingsStore]; tests use [MemorySettingsStore].
abstract class SettingsStore {
  Future<SavedSettings> load();

  Future<void> save(SavedSettings settings);
}

class SharedPrefsSettingsStore implements SettingsStore {
  static const _sortKey = 'sort_ascending';
  static const _recentKey = 'recent_searches';

  @override
  Future<SavedSettings> load() async {
    final prefs = await SharedPreferences.getInstance();
    return SavedSettings(
      sortAscending: prefs.getBool(_sortKey) ?? true,
      recentSearches: prefs.getStringList(_recentKey) ?? const [],
    );
  }

  @override
  Future<void> save(SavedSettings settings) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setBool(_sortKey, settings.sortAscending);
    await prefs.setStringList(_recentKey, settings.recentSearches);
  }
}

class MemorySettingsStore implements SettingsStore {
  MemorySettingsStore([this.saved = const SavedSettings()]);

  SavedSettings saved;

  @override
  Future<SavedSettings> load() async => saved;

  @override
  Future<void> save(SavedSettings settings) async => saved = settings;
}

/// Small settings that must survive closing the app: the sort order and the recent searches.
/// The same rules as SettingsRepository (DataStore) in the Android app.
class AppSettings extends ChangeNotifier {
  AppSettings(this._store);

  static const maxRecentSearches = 5;

  final SettingsStore _store;
  bool _sortAscending = true;
  List<String> _recentSearches = const [];

  /// true = A to Z (the default), false = Z to A.
  bool get sortAscending => _sortAscending;

  /// The last few searches, newest first.
  List<String> get recentSearches => List.unmodifiable(_recentSearches);

  Future<void> load() async {
    final saved = await _store.load();
    _sortAscending = saved.sortAscending;
    _recentSearches = saved.recentSearches.where((s) => s.trim().isNotEmpty).toList();
    notifyListeners();
  }

  Future<void> toggleSortOrder() async {
    _sortAscending = !_sortAscending;
    await _commit();
  }

  /// Puts [text] at the top of the recent searches. An older copy (in any letter case) is removed.
  Future<void> addRecentSearch(String text) async {
    // Kept on one line: a pasted line break would otherwise look like two searches.
    final search = text.trim().replaceAll(RegExp(r'\s+'), ' ');
    if (search.isEmpty) return;
    final older = _recentSearches.where((s) => s.toLowerCase() != search.toLowerCase());
    _recentSearches = [search, ...older].take(maxRecentSearches).toList();
    await _commit();
  }

  Future<void> removeRecentSearch(String text) async {
    _recentSearches = _recentSearches.where((s) => s != text).toList();
    await _commit();
  }

  Future<void> clearRecentSearches() async {
    _recentSearches = const [];
    await _commit();
  }

  Future<void> _commit() async {
    notifyListeners();
    await _store.save(SavedSettings(sortAscending: _sortAscending, recentSearches: _recentSearches));
  }
}
