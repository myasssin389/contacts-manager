import 'package:flutter/material.dart';
import 'package:flutter_contacts/data/app_settings.dart';
import 'package:flutter_contacts/models/contact.dart';
import 'package:flutter_test/flutter_test.dart';

import 'helpers.dart';

// The contact list: groups, sort order, clear button, favorites chip, recent searches and the grid.
void main() {
  late FakePhone phone;

  setUp(() => phone = FakePhone());

  /// Runs the test on a phone-sized screen held upright.
  void usePhoneScreen(WidgetTester tester) {
    tester.view.physicalSize = const Size(400, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
  }

  testWidgets('each row shows the phone and the group', (tester) async {
    await startApp(tester, phone);

    expect(find.text('0122 555 0101 · Work'), findsOneWidget);
    expect(find.text('0100 123 4567'), findsOneWidget); // Sara has no group.
  });

  testWidgets('the sort button switches A–Z and Z–A and remembers it', (tester) async {
    final (_, settings, store) = await startApp(tester, phone);
    expect(shownNames(tester), ['Omar Khaled', 'Sara Ahmed']);
    expect(find.text('A–Z'), findsOneWidget);

    await tester.tap(find.byKey(const Key('sortButton')));
    await tester.pumpAndSettle();

    expect(find.text('Z–A'), findsOneWidget);
    expect(shownNames(tester), ['Sara Ahmed', 'Omar Khaled']);
    expect(store.saved.sortAscending, isFalse);
    expect(settings.sortAscending, isFalse);
  });

  testWidgets('a saved Z–A order is used from the start', (tester) async {
    await startApp(tester, phone, saved: const SavedSettings(sortAscending: false));

    expect(find.text('Z–A'), findsOneWidget);
    expect(shownNames(tester), ['Sara Ahmed', 'Omar Khaled']);
  });

  testWidgets('the X button clears the search', (tester) async {
    await startApp(tester, phone);
    expect(find.byKey(const Key('clearSearch')), findsNothing);

    await tester.enterText(find.byKey(const Key('searchField')), 'sara');
    await tester.pump();
    expect(shownNames(tester), ['Sara Ahmed']);

    await tester.tap(find.byKey(const Key('clearSearch')));
    await tester.pump();

    expect(shownNames(tester), ['Omar Khaled', 'Sara Ahmed']);
    expect(find.byKey(const Key('clearSearch')), findsNothing);
  });

  testWidgets('the Favorites chip shows only favorites', (tester) async {
    await startApp(tester, phone);

    await tester.tap(find.byKey(const Key('favoritesFilter')));
    await tester.pumpAndSettle();
    expect(shownNames(tester), ['Sara Ahmed']);

    await tester.tap(find.byKey(const Key('favoritesFilter')));
    await tester.pumpAndSettle();
    expect(shownNames(tester), ['Omar Khaled', 'Sara Ahmed']);
  });

  testWidgets('with no favorites the chip explains how to add one', (tester) async {
    await startApp(tester, phone, contacts: const [omar]);

    await tester.tap(find.byKey(const Key('favoritesFilter')));
    await tester.pumpAndSettle();

    expect(find.text('No favorites yet. Tap the heart next to a contact to add one.'), findsOneWidget);
  });

  testWidgets('the heart in a row makes the contact a favorite', (tester) async {
    final (book, _, _) = await startApp(tester, phone);

    await tester.tap(find.descendant(
      of: find.byKey(const ValueKey('contact:1')),
      matching: find.byTooltip('Add to favorites'),
    ));
    await tester.pump();

    expect(book.find(1)!.isFavorite, isTrue);
  });

  testWidgets('pressing Search saves the search, and it shows when the box is empty again', (tester) async {
    final (_, settings, _) = await startApp(tester, phone);
    expect(find.byKey(const Key('recentSearches')), findsNothing);

    await tester.enterText(find.byKey(const Key('searchField')), 'omar');
    await tester.testTextInput.receiveAction(TextInputAction.search);
    await tester.pump();
    expect(settings.recentSearches, ['omar']);

    // Empty the box and select it again: the recent searches replace the list.
    await tester.tap(find.byKey(const Key('clearSearch')));
    await tester.tap(find.byKey(const Key('searchField')));
    await tester.pump();
    expect(find.byKey(const Key('recentSearches')), findsOneWidget);
    expect(find.byKey(const ValueKey('recent:omar')), findsOneWidget);

    // Typing hides them again.
    await tester.enterText(find.byKey(const Key('searchField')), 's');
    await tester.pump();
    expect(find.byKey(const Key('recentSearches')), findsNothing);
  });

  testWidgets('tapping a recent search runs it', (tester) async {
    await startApp(tester, phone, saved: const SavedSettings(recentSearches: ['sara', 'omar']));

    await tester.tap(find.byKey(const Key('searchField')));
    await tester.pump();
    await tester.tap(find.byKey(const ValueKey('recent:omar')));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('recentSearches')), findsNothing);
    expect(shownNames(tester), ['Omar Khaled']);
  });

  testWidgets('leaving the search box by tapping elsewhere saves the search', (tester) async {
    final (_, settings, _) = await startApp(tester, phone);

    await tester.enterText(find.byKey(const Key('searchField')), 'alex');
    await tester.pump();
    await tester.tapAt(const Offset(200, 500)); // an empty part of the screen
    await tester.pump();

    expect(settings.recentSearches, ['alex']);
  });

  testWidgets('one recent search can be removed, or all of them', (tester) async {
    final (_, settings, _) = await startApp(
      tester,
      phone,
      saved: const SavedSettings(recentSearches: ['sara', 'omar']),
    );

    await tester.tap(find.byKey(const Key('searchField')));
    await tester.pump();
    await tester.tap(find.byTooltip('Remove sara from recent searches'));
    await tester.pump();
    expect(settings.recentSearches, ['omar']);
    expect(find.byKey(const ValueKey('recent:sara')), findsNothing);

    await tester.tap(find.byKey(const Key('clearRecentSearches')));
    await tester.pump();
    expect(settings.recentSearches, isEmpty);
    // With nothing left to show, the list comes back.
    expect(find.byKey(const Key('recentSearches')), findsNothing);
    expect(shownNames(tester), ['Omar Khaled', 'Sara Ahmed']);
  });

  testWidgets('a phone held upright shows one column', (tester) async {
    usePhoneScreen(tester);
    await startApp(tester, phone);

    expect(find.byKey(const Key('contactList')), findsOneWidget);
    expect(find.byKey(const Key('contactGrid')), findsNothing);
  });

  testWidgets('a wide screen (landscape or tablet) shows a grid', (tester) async {
    tester.view.physicalSize = const Size(1280, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await startApp(tester, phone);

    final grid = tester.widget<GridView>(find.byKey(const Key('contactGrid')));
    final delegate = grid.gridDelegate as SliverGridDelegateWithFixedCrossAxisCount;
    expect(delegate.crossAxisCount, 4);
    expect(shownNames(tester), ['Omar Khaled', 'Sara Ahmed']);
  });

  testWidgets('a contact with a photo whose file is gone shows the first letter', (tester) async {
    usePhoneScreen(tester);
    await startApp(tester, phone, contacts: [omar.copyWith(photoPath: '/no/such/file.jpg')]);
    await tester.pumpAndSettle();

    expect(find.descendant(of: find.byKey(const ValueKey('contact:1')), matching: find.text('O')), findsOneWidget);
  });

  testWidgets('a long list scrolls, and scrolling leaves the search box', (tester) async {
    usePhoneScreen(tester);
    final many = [
      for (var i = 1; i <= 30; i++)
        Contact(id: i, name: 'Person ${i.toString().padLeft(2, '0')}', phone: '0100 000 00$i'),
    ];
    await startApp(tester, phone, contacts: many);
    await tester.tap(find.byKey(const Key('searchField')));
    await tester.pump();
    expect(tester.testTextInput.isVisible, isTrue);

    await tester.drag(find.byKey(const Key('contactList')), const Offset(0, -600));
    await tester.pumpAndSettle();

    expect(find.text('Person 01'), findsNothing);
    expect(tester.testTextInput.isVisible, isFalse);
  });
}
