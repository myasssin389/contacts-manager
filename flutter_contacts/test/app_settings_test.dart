import 'package:flutter_contacts/data/app_settings.dart';
import 'package:flutter_test/flutter_test.dart';

// The sort order and recent-search rules of SettingsRepository in the Android app.
void main() {
  late MemorySettingsStore store;
  late AppSettings settings;

  setUp(() async {
    store = MemorySettingsStore();
    settings = AppSettings(store);
    await settings.load();
  });

  test('A to Z is the default and toggling flips it and saves it', () async {
    expect(settings.sortAscending, isTrue);

    await settings.toggleSortOrder();
    expect(settings.sortAscending, isFalse);
    expect(store.saved.sortAscending, isFalse);

    await settings.toggleSortOrder();
    expect(settings.sortAscending, isTrue);
  });

  test('saved settings come back after a restart', () async {
    await settings.toggleSortOrder();
    await settings.addRecentSearch('sara');

    final reopened = AppSettings(store);
    await reopened.load();

    expect(reopened.sortAscending, isFalse);
    expect(reopened.recentSearches, ['sara']);
  });

  test('the newest search comes first', () async {
    await settings.addRecentSearch('omar');
    await settings.addRecentSearch('sara');

    expect(settings.recentSearches, ['sara', 'omar']);
  });

  test('only the last five searches are kept', () async {
    for (final search in ['a', 'b', 'c', 'd', 'e', 'f']) {
      await settings.addRecentSearch(search);
    }

    expect(settings.recentSearches, ['f', 'e', 'd', 'c', 'b']);
  });

  test('searching again moves it to the top, ignoring capital letters', () async {
    await settings.addRecentSearch('Sara');
    await settings.addRecentSearch('omar');
    await settings.addRecentSearch('sara');

    expect(settings.recentSearches, ['sara', 'omar']);
  });

  test('spaces are trimmed, line breaks joined, and empty searches ignored', () async {
    await settings.addRecentSearch('  sara\n  ahmed ');
    await settings.addRecentSearch('   ');

    expect(settings.recentSearches, ['sara ahmed']);
  });

  test('one search can be removed, or all of them', () async {
    await settings.addRecentSearch('omar');
    await settings.addRecentSearch('sara');

    await settings.removeRecentSearch('omar');
    expect(settings.recentSearches, ['sara']);

    await settings.clearRecentSearches();
    expect(settings.recentSearches, isEmpty);
    expect(store.saved.recentSearches, isEmpty);
  });

  test('listeners hear about changes', () async {
    var calls = 0;
    settings.addListener(() => calls++);

    await settings.toggleSortOrder();
    await settings.addRecentSearch('sara');

    expect(calls, 2);
  });
}
