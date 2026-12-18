import 'package:flutter/material.dart';
import 'package:flutter_contacts/data/contact_store.dart';
import 'package:flutter_contacts/models/contact.dart';
import 'package:flutter_test/flutter_test.dart';

import 'helpers.dart';

// The add/edit form: group, birthday (no future dates) and photo, with photo files cleaned up.
void main() {
  late FakePhone phone;

  setUp(() => phone = FakePhone());

  Future<void> openNewForm(WidgetTester tester) async {
    await tester.tap(find.byKey(const Key('addContact')));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('nameField')), 'Mona Ali');
    await tester.enterText(find.byKey(const Key('phoneField')), '0111 222 3333');
  }

  /// Scrolls the control into view (the form is taller than the test screen), then taps it.
  Future<void> tapKey(WidgetTester tester, String key) async {
    await tester.ensureVisible(find.byKey(Key(key)));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(Key(key)));
  }

  Future<void> save(WidgetTester tester) async {
    await tester.tap(find.byKey(const Key('saveButton')));
    await tester.pumpAndSettle();
  }

  Contact mona(ContactBook book) => book.contacts.firstWhere((c) => c.name == 'Mona Ali');

  testWidgets('a new contact has no group until one is chosen', (tester) async {
    final (book, _, _) = await startApp(tester, phone);
    await openNewForm(tester);

    expect(tester.widget<ChoiceChip>(find.byKey(const Key('group:none'))).selected, isTrue);
    await tapKey(tester, 'group:University');
    await tester.pump();
    expect(tester.widget<ChoiceChip>(find.byKey(const Key('group:University'))).selected, isTrue);
    expect(tester.widget<ChoiceChip>(find.byKey(const Key('group:none'))).selected, isFalse);
    await save(tester);

    expect(mona(book).groupId, 3);
    expect(find.text('0111 222 3333 · University'), findsOneWidget);
  });

  testWidgets('editing can move a contact out of its group', (tester) async {
    final (book, _, _) = await startApp(tester, phone);

    await tester.tap(find.text('Omar Khaled'));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('editContact')));
    await tester.pumpAndSettle();
    expect(tester.widget<ChoiceChip>(find.byKey(const Key('group:Work'))).selected, isTrue);

    await tapKey(tester, 'group:none');
    await tester.pump();
    await save(tester);

    expect(book.find(1)!.groupId, isNull);
  });

  testWidgets('a birthday is picked from the calendar and saved', (tester) async {
    final (book, _, _) = await startApp(tester, phone);
    await openNewForm(tester);
    expect(find.text('Choose birthday'), findsOneWidget);

    await tapKey(tester, 'birthdayButton');
    await tester.pumpAndSettle();
    await tester.tap(find.text('1')); // the 1st of this month, never in the future
    await tester.tap(find.text('OK'));
    await tester.pumpAndSettle();

    final now = DateTime.now();
    final first = DateTime(now.year, now.month, 1);
    expect(find.text(formatBirthday(first)), findsOneWidget);
    await save(tester);
    expect(mona(book).birthday, first);
  });

  testWidgets('the calendar does not let you pick a day after today', (tester) async {
    final now = DateTime.now();
    final today = DateTime(now.year, now.month, now.day);
    final (book, _, _) = await startApp(tester, phone);
    await openNewForm(tester);

    await tapKey(tester, 'birthdayButton');
    await tester.pumpAndSettle();
    final picker = tester.widget<DatePickerDialog>(find.byType(DatePickerDialog));
    expect(picker.lastDate, today);

    // On days before the 28th, the 28th is in the future: tapping it changes nothing.
    if (today.day < 28) {
      await tester.tap(find.text('28'));
      await tester.tap(find.text('OK'));
      await tester.pumpAndSettle();
      await save(tester);
      expect(mona(book).birthday, today);
    }
  });

  testWidgets('Clear removes the birthday', (tester) async {
    final (book, _, _) = await startApp(
      tester,
      phone,
      contacts: [omar.copyWith(birthday: DateTime(1990, 3, 9))],
    );
    await tester.tap(find.text('Omar Khaled'));
    await tester.pumpAndSettle();
    expect(find.text('Mar 9, 1990'), findsOneWidget); // on the details page

    await tester.tap(find.byKey(const Key('editContact')));
    await tester.pumpAndSettle();
    expect(find.text('Mar 9, 1990'), findsOneWidget); // on the form's button
    await tapKey(tester, 'clearBirthday');
    await tester.pump();
    expect(find.text('Choose birthday'), findsOneWidget);
    await save(tester);

    expect(book.find(1)!.birthday, isNull);
  });

  testWidgets('a picked photo is saved with the contact', (tester) async {
    final (book, _, _) = await startApp(tester, phone);
    await openNewForm(tester);
    expect(find.text('Add photo'), findsOneWidget);

    await tapKey(tester, 'pickPhoto');
    await tester.pumpAndSettle();
    expect(find.text('Change photo'), findsOneWidget);
    await save(tester);

    expect(mona(book).photoPath, '/photos/picked1.jpg');
    expect(phone.deletedPhotos, isEmpty);
  });

  testWidgets('closing the photo picker without a choice changes nothing', (tester) async {
    await startApp(tester, phone);
    await openNewForm(tester);
    phone.photosToPick.add(null);

    await tapKey(tester, 'pickPhoto');
    await tester.pumpAndSettle();

    expect(find.text('Add photo'), findsOneWidget);
  });

  testWidgets('a photo that could not be copied shows a message', (tester) async {
    await startApp(tester, phone);
    await openNewForm(tester);
    phone.photoFails = true;

    await tapKey(tester, 'pickPhoto');
    await tester.pump();

    expect(find.text('Could not use that photo.'), findsOneWidget);
    expect(find.text('Add photo'), findsOneWidget);
  });

  testWidgets('picking a second photo deletes the first one once the form closes', (tester) async {
    final (book, _, _) = await startApp(tester, phone);
    await openNewForm(tester);

    await tapKey(tester, 'pickPhoto');
    await tester.pumpAndSettle();
    await tapKey(tester, 'pickPhoto');
    await tester.pumpAndSettle();
    await save(tester);

    expect(mona(book).photoPath, '/photos/picked2.jpg');
    expect(phone.deletedPhotos, ['/photos/picked1.jpg']);
  });

  testWidgets('discarding the form deletes the photo it picked', (tester) async {
    final (book, _, _) = await startApp(tester, phone);
    await openNewForm(tester);
    await tapKey(tester, 'pickPhoto');
    await tester.pumpAndSettle();

    await tester.pageBack();
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('discardChanges')));
    await tester.pumpAndSettle();

    expect(book.contacts, hasLength(2));
    expect(phone.deletedPhotos, ['/photos/picked1.jpg']);
  });

  testWidgets('removing a saved photo deletes its file when saved', (tester) async {
    final (book, _, _) = await startApp(
      tester,
      phone,
      contacts: [omar.copyWith(photoPath: '/photos/omar.jpg')],
    );
    await tester.tap(find.text('Omar Khaled'));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('editContact')));
    await tester.pumpAndSettle();
    expect(find.text('Change photo'), findsOneWidget);

    await tapKey(tester, 'removePhoto');
    await tester.pump();
    expect(find.text('Add photo'), findsOneWidget);
    await save(tester);

    expect(book.find(1)!.photoPath, isNull);
    expect(phone.deletedPhotos, ['/photos/omar.jpg']);
  });

  testWidgets('changing only the group or birthday still asks before leaving', (tester) async {
    await startApp(tester, phone);
    await tester.tap(find.byKey(const Key('addContact')));
    await tester.pumpAndSettle();

    await tapKey(tester, 'group:Family');
    await tester.pump();
    await tester.pageBack();
    await tester.pumpAndSettle();

    expect(find.text('Discard changes?'), findsOneWidget);
  });
}
