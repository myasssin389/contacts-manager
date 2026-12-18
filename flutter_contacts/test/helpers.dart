import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter_contacts/data/app_settings.dart';
import 'package:flutter_contacts/data/contact_store.dart';
import 'package:flutter_contacts/main.dart';
import 'package:flutter_contacts/models/contact.dart';
import 'package:flutter_contacts/services.dart';
import 'package:flutter_test/flutter_test.dart';

/// Stands in for the phone in widget tests: it writes down every link, share and photo request
/// instead of opening another app, the way a Mockito mock records calls in the Android tests.
class FakePhone {
  final opened = <Uri>[];
  final shared = <String>[];
  final deletedPhotos = <String>[];

  /// What the next tap on "Add photo" returns (null = the user closed the picker).
  final photosToPick = <String?>[];
  int _photoCount = 0;

  /// Text that "another app" shared; given to the app once, like MainActivity.kt does.
  String? sharedText;

  /// true makes the photo picker fail, as when the phone is full.
  bool photoFails = false;

  /// false makes the link opener answer "no app can open that".
  bool canOpenLinks = true;

  AppServices get services => AppServices(
        openLink: (uri) async {
          opened.add(uri);
          return canOpenLinks;
        },
        shareText: (text) async => shared.add(text),
        pickPhoto: () async {
          if (photoFails) throw const FileSystemException('No space left on device');
          return photosToPick.isNotEmpty ? photosToPick.removeAt(0) : '/photos/picked${++_photoCount}.jpg';
        },
        takeSharedText: () async {
          final text = sharedText;
          sharedText = null;
          return text;
        },
      );

  ContactBook book(List<Contact> contacts) =>
      ContactBook(MemoryContactStore(contacts), deletePhoto: (path) async => deletedPhotos.add(path));
}

const omar = Contact(id: 1, name: 'Omar Khaled', phone: '0122 555 0101', city: 'Alexandria', groupId: 2);
const sara = Contact(
  id: 2,
  name: 'Sara Ahmed',
  phone: '0100 123 4567',
  email: 'sara@example.com',
  isFavorite: true,
);

/// Starts the whole app with [contacts] and returns its pieces, so a test can check what was saved.
Future<(ContactBook, AppSettings, MemorySettingsStore)> startApp(
  WidgetTester tester,
  FakePhone phone, {
  List<Contact> contacts = const [omar, sara],
  SavedSettings saved = const SavedSettings(),
}) async {
  final book = phone.book(contacts);
  await book.load();
  final store = MemorySettingsStore(saved);
  final settings = AppSettings(store);
  await settings.load();
  await tester.pumpWidget(ContactsApp(book: book, settings: settings, services: phone.services));
  await tester.pumpAndSettle();
  return (book, settings, store);
}

/// The names in the list, top to bottom.
List<String> shownNames(WidgetTester tester) => tester
    .widgetList<ListTile>(find.byWidgetPredicate((w) => w is ListTile && w.key is ValueKey<String>))
    .where((tile) => (tile.key! as ValueKey<String>).value.startsWith('contact:'))
    .map((tile) => (tile.title! as Text).data!)
    .toList();
