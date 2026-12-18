import 'package:flutter/material.dart';
import 'package:flutter_contacts/data/contact_store.dart';
import 'package:flutter_contacts/main.dart';
import 'package:flutter_contacts/models/contact.dart';
import 'package:flutter_contacts/screens/contact_detail_screen.dart';
import 'package:flutter_test/flutter_test.dart';

import 'helpers.dart' show FakePhone;

// Widget tests: Flutter's version of the Android Compose/Espresso UI tests.
// They tap and type on the real screens, without a phone.
void main() {
  const omar = Contact(id: 1, name: 'Omar Khaled', phone: '0122 555 0101');
  const sara = Contact(id: 2, name: 'Sara Ahmed', phone: '0100 123 4567', email: 'sara@example.com');

  Future<ContactBook> startApp(WidgetTester tester, [List<Contact> contacts = const [omar, sara]]) async {
    final book = ContactBook(MemoryContactStore(contacts));
    await book.load();
    await tester.pumpWidget(ContactsApp(book: book));
    return book;
  }

  testWidgets('the list shows every contact', (tester) async {
    await startApp(tester);

    expect(find.text('Omar Khaled'), findsOneWidget);
    expect(find.text('Sara Ahmed'), findsOneWidget);
  });

  testWidgets('an empty list explains how to add a contact', (tester) async {
    await startApp(tester, const []);

    expect(find.text('No contacts yet. Tap + to add one.'), findsOneWidget);
  });

  testWidgets('typing in the search box filters the list', (tester) async {
    await startApp(tester);

    await tester.enterText(find.byKey(const Key('searchField')), 'sara');
    await tester.pump();

    expect(find.text('Sara Ahmed'), findsOneWidget);
    expect(find.text('Omar Khaled'), findsNothing);
  });

  testWidgets('a search with no match says so instead of "No contacts yet"', (tester) async {
    await startApp(tester);

    await tester.enterText(find.byKey(const Key('searchField')), 'zzz');
    await tester.pump();

    expect(find.text('No contacts match "zzz".'), findsOneWidget);
    expect(find.text('No contacts yet. Tap + to add one.'), findsNothing);
  });

  testWidgets('saving an empty form shows the errors and stays on the form', (tester) async {
    await startApp(tester);

    await tester.tap(find.byKey(const Key('addContact')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('saveButton')));
    await tester.pump();

    expect(find.text('Enter a name'), findsOneWidget);
    expect(find.text('Enter a phone number'), findsOneWidget);
    expect(find.text('New contact'), findsOneWidget);
  });

  testWidgets('a duplicate phone number is refused', (tester) async {
    await startApp(tester);

    await tester.tap(find.byKey(const Key('addContact')));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('nameField')), 'Omar 2');
    await tester.enterText(find.byKey(const Key('phoneField')), '01225550101');
    await tester.tap(find.byKey(const Key('saveButton')));
    await tester.pump();

    expect(find.text('Omar Khaled already has this number'), findsOneWidget);
  });

  testWidgets('a filled form adds the contact to the list', (tester) async {
    final book = await startApp(tester);

    await tester.tap(find.byKey(const Key('addContact')));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('nameField')), 'Mona Ali');
    await tester.enterText(find.byKey(const Key('phoneField')), '0111 222 3333');
    await tester.tap(find.byKey(const Key('saveButton')));
    await tester.pumpAndSettle();

    expect(find.text('Mona Ali'), findsOneWidget);
    expect(book.contacts, hasLength(3));
  });

  testWidgets('leaving an untouched form does not ask', (tester) async {
    await startApp(tester);

    await tester.tap(find.byKey(const Key('addContact')));
    await tester.pumpAndSettle();
    await tester.pageBack();
    await tester.pumpAndSettle();

    expect(find.text('Discard changes?'), findsNothing);
    expect(find.text('Contacts'), findsOneWidget);
  });

  testWidgets('leaving a changed form asks first; Keep editing stays, Discard leaves', (tester) async {
    final book = await startApp(tester);

    await tester.tap(find.byKey(const Key('addContact')));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('nameField')), 'Mona Ali');
    await tester.pump();
    await tester.pageBack();
    await tester.pumpAndSettle();
    expect(find.text('Discard changes?'), findsOneWidget);

    await tester.tap(find.text('Keep editing'));
    await tester.pumpAndSettle();
    expect(find.text('New contact'), findsOneWidget);
    expect(find.text('Mona Ali'), findsOneWidget);

    await tester.pageBack();
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('discardChanges')));
    await tester.pumpAndSettle();
    expect(find.text('Contacts'), findsOneWidget);
    expect(book.contacts, hasLength(2));
  });

  testWidgets('editing a contact and changing nothing leaves without asking', (tester) async {
    await startApp(tester);

    await tester.tap(find.text('Sara Ahmed'));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('editContact')));
    await tester.pumpAndSettle();
    await tester.pageBack();
    await tester.pumpAndSettle();

    expect(find.text('Discard changes?'), findsNothing);
    expect(find.text('Edit contact'), findsNothing);
  });

  testWidgets('deleting asks first, then removes the contact', (tester) async {
    final book = await startApp(tester);

    await tester.tap(find.text('Omar Khaled'));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('deleteContact')));
    await tester.pumpAndSettle();
    expect(find.text('Delete this contact?'), findsOneWidget);

    await tester.tap(find.byKey(const Key('confirmDelete')));
    await tester.pumpAndSettle();

    expect(find.text('Omar Khaled'), findsNothing);
    expect(book.find(1), isNull);
  });

  testWidgets('Call and Email open the right links', (tester) async {
    final phone = FakePhone();
    final book = phone.book([sara]);
    await book.load();
    await tester.pumpWidget(MaterialApp(
      home: ContactDetailScreen(book: book, contactId: 2, services: phone.services),
    ));

    await tester.tap(find.byKey(const Key('callButton')));
    await tester.tap(find.byKey(const Key('emailButton')));
    await tester.pump();

    expect(phone.opened, [
      Uri(scheme: 'tel', path: '0100 123 4567'),
      Uri(scheme: 'mailto', path: 'sara@example.com'),
    ]);
  });
}
