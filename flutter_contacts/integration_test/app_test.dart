import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_contacts/data/app_settings.dart';
import 'package:flutter_contacts/data/contact_store.dart';
import 'package:flutter_contacts/main.dart';
import 'package:flutter_contacts/models/contact.dart';
import 'package:flutter_contacts/services.dart' show AppServices;
import 'package:flutter_test/flutter_test.dart';
import 'package:integration_test/integration_test.dart';
import 'package:path_provider/path_provider.dart';
import 'package:shared_preferences/shared_preferences.dart';

// Runs inside the real app on a phone: real SharedPreferences, real photo files, the real share channel.
//   flutter test integration_test -d <device id>
// Only the photo picker and the other apps (dialer, maps, Share sheet) are left out, because a test
// cannot tap inside them; the picker is replaced by one that writes a real file, like a picked photo.
void main() {
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();

  late Directory photos;
  var photoCount = 0;

  /// Puts a small real file where pickAndCopyPhoto puts its copies.
  Future<String?> fakePick() async {
    final file = File('${photos.path}/test_${++photoCount}.jpg');
    await file.writeAsBytes(List.filled(64, 7));
    return file.path;
  }

  Future<(ContactBook, AppSettings)> startApp(WidgetTester tester) async {
    final book = ContactBook(SharedPrefsContactStore());
    final settings = AppSettings(SharedPrefsSettingsStore());
    await Future.wait([book.load(), settings.load()]);
    await tester.pumpWidget(ContactsApp(
      book: book,
      settings: settings,
      services: AppServices(pickPhoto: fakePick, openLink: (_) async => true, shareText: (_) async {}),
    ));
    await tester.pumpAndSettle();
    return (book, settings);
  }

  Future<void> tapKey(WidgetTester tester, String key) async {
    await tester.ensureVisible(find.byKey(Key(key)));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(Key(key)));
    await tester.pumpAndSettle();
  }

  /// Closes the phone's real keyboard, so the controls under it can be tapped.
  Future<void> closeKeyboard(WidgetTester tester) async {
    FocusManager.instance.primaryFocus?.unfocus();
    await tester.pumpAndSettle();
  }

  Future<void> type(WidgetTester tester, String key, String text) async {
    await tester.enterText(find.byKey(Key(key)), text);
    await tester.pump();
  }

  setUpAll(() async {
    photos = Directory('${(await getApplicationDocumentsDirectory()).path}/photos');
    await photos.create(recursive: true);
  });

  setUp(() async {
    // Each test starts with an empty app.
    final prefs = await SharedPreferences.getInstance();
    await prefs.clear();
  });

  testWidgets('a full contact is saved on the phone and still there after a restart', (tester) async {
    await startApp(tester);
    expect(find.text('No contacts yet. Tap + to add one.'), findsOneWidget);

    await tapKey(tester, 'addContact');
    await type(tester, 'nameField', 'Mona Ali');
    await type(tester, 'phoneField', '0111 222 3333');
    await type(tester, 'emailField', 'mona@example.com');
    await type(tester, 'cityField', 'Cairo');
    await closeKeyboard(tester);
    await tapKey(tester, 'pickPhoto');
    await tapKey(tester, 'birthdayButton');
    await tester.tap(find.text('1'));
    await tester.tap(find.text('OK'));
    await tester.pumpAndSettle();
    await tapKey(tester, 'group:Work');
    await tapKey(tester, 'saveButton');

    expect(find.text('0111 222 3333 · Work'), findsOneWidget);
    expect(find.byKey(const Key('contactPhoto')), findsOneWidget); // the real file is shown

    // "Restart": read everything again from SharedPreferences.
    final reloaded = ContactBook(SharedPrefsContactStore());
    await reloaded.load();
    final mona = reloaded.contacts.single;
    final now = DateTime.now();
    expect(mona.name, 'Mona Ali');
    expect(mona.email, 'mona@example.com');
    expect(mona.city, 'Cairo');
    expect(mona.groupId, 2);
    expect(mona.birthday, DateTime(now.year, now.month, 1));
    expect(File(mona.photoPath!).existsSync(), isTrue);
  });

  testWidgets('replacing and deleting a photo removes the files from the phone', (tester) async {
    final (book, _) = await startApp(tester);
    await tapKey(tester, 'addContact');
    await type(tester, 'nameField', 'Omar Khaled');
    await type(tester, 'phoneField', '0122 555 0101');
    await closeKeyboard(tester);
    await tapKey(tester, 'pickPhoto');
    await tapKey(tester, 'saveButton');
    final first = book.contacts.single.photoPath!;
    expect(File(first).existsSync(), isTrue);

    // Change the photo: the old file goes.
    await tester.tap(find.text('Omar Khaled'));
    await tester.pumpAndSettle();
    await tapKey(tester, 'editContact');
    await tapKey(tester, 'pickPhoto');
    await tapKey(tester, 'saveButton');
    final second = book.contacts.single.photoPath!;
    expect(second, isNot(first));
    expect(File(first).existsSync(), isFalse);
    expect(File(second).existsSync(), isTrue);

    // Delete the contact: its photo goes too.
    await tapKey(tester, 'deleteContact');
    await tapKey(tester, 'confirmDelete');
    expect(book.contacts, isEmpty);
    expect(File(second).existsSync(), isFalse);
  });

  testWidgets('the sort order and recent searches survive a restart', (tester) async {
    final (book, _) = await startApp(tester);
    await book.save(const Contact(name: 'Amr', phone: '0100 000 0001'));
    await book.save(const Contact(name: 'Zeina', phone: '0100 000 0002'));
    await tester.pumpAndSettle();

    await tapKey(tester, 'sortButton');
    await type(tester, 'searchField', 'zei');
    await tester.testTextInput.receiveAction(TextInputAction.search);
    await tester.pumpAndSettle();

    final reopened = AppSettings(SharedPrefsSettingsStore());
    await reopened.load();
    expect(reopened.sortAscending, isFalse);
    expect(reopened.recentSearches, ['zei']);
  });

  testWidgets('the share channel to MainActivity.kt answers (no shared text on a normal start)', (tester) async {
    // Called directly, so a missing handler fails here instead of being treated as "nothing shared".
    const channel = MethodChannel('flutter_contacts/share');
    expect(await channel.invokeMethod<String>('takeSharedText'), isNull);
  });
}
