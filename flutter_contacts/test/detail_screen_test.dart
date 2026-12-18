import 'package:flutter/material.dart';
import 'package:flutter_contacts/models/contact.dart';
import 'package:flutter_contacts/screens/contact_detail_screen.dart';
import 'package:flutter_contacts/services.dart';
import 'package:flutter_test/flutter_test.dart';

import 'helpers.dart';

// The details page: what it shows, and the Call / SMS / Email / Map / Share buttons.
void main() {
  late FakePhone phone;

  setUp(() => phone = FakePhone());

  final full = omar.copyWith(email: 'omar@example.com', birthday: DateTime(1995, 12, 2));

  Future<void> showDetails(WidgetTester tester, Contact contact) async {
    final book = phone.book([contact]);
    await book.load();
    await tester.pumpWidget(MaterialApp(
      home: ContactDetailScreen(book: book, contactId: contact.id, services: phone.services),
    ));
  }

  bool isEnabled(WidgetTester tester, String key) =>
      tester
          .widget<IconButton>(find.descendant(of: find.byKey(Key(key)), matching: find.byType(IconButton)))
          .onPressed !=
      null;

  testWidgets('shows the name, group, phone, email, city and birthday', (tester) async {
    await showDetails(tester, full);

    expect(find.text('Omar Khaled'), findsOneWidget);
    expect(find.byKey(const Key('detailGroup')), findsOneWidget);
    expect(find.text('Work'), findsOneWidget);
    expect(find.text('0122 555 0101'), findsOneWidget);
    expect(find.text('omar@example.com'), findsOneWidget);
    expect(find.text('Alexandria'), findsOneWidget);
    expect(find.text('Dec 2, 1995'), findsOneWidget);
  });

  testWidgets('empty details are left out', (tester) async {
    await showDetails(tester, const Contact(id: 5, name: 'Mona Ali', phone: '0111 222 3333'));

    expect(find.byKey(const Key('detailGroup')), findsNothing);
    expect(find.text('Email'), findsOneWidget); // only the button's label, no Email row
    expect(find.text('City'), findsNothing);
    expect(find.text('Birthday'), findsNothing);
  });

  testWidgets('every button opens the right link', (tester) async {
    await showDetails(tester, full);

    for (final key in ['callButton', 'smsButton', 'emailButton', 'mapButton']) {
      await tester.tap(find.byKey(Key(key)));
    }
    await tester.pump();

    expect(phone.opened, [
      Uri(scheme: 'tel', path: '0122 555 0101'),
      Uri(scheme: 'sms', path: '0122 555 0101'),
      Uri(scheme: 'mailto', path: 'omar@example.com'),
      Uri.parse('geo:0,0?q=Alexandria'),
    ]);
  });

  testWidgets('the map link encodes spaces and Arabic letters', (tester) async {
    expect(mapLink('New Cairo').toString(), 'geo:0,0?q=New%20Cairo');
    expect(Uri.decodeComponent(mapLink('القاهرة').query.substring(2)), 'القاهرة');
  });

  testWidgets('Email and Map are greyed out when there is no email or city', (tester) async {
    await showDetails(tester, const Contact(id: 5, name: 'Mona Ali', phone: '0111 222 3333'));

    expect(isEnabled(tester, 'callButton'), isTrue);
    expect(isEnabled(tester, 'smsButton'), isTrue);
    expect(isEnabled(tester, 'emailButton'), isFalse);
    expect(isEnabled(tester, 'mapButton'), isFalse);
    expect(isEnabled(tester, 'shareButton'), isTrue);

    await tester.tap(find.byKey(const Key('emailButton')));
    await tester.tap(find.byKey(const Key('mapButton')));
    await tester.pump();
    expect(phone.opened, isEmpty);
  });

  testWidgets('Share sends the contact as text', (tester) async {
    await showDetails(tester, full);

    await tester.tap(find.byKey(const Key('shareButton')));
    await tester.pump();

    expect(phone.shared, ['Omar Khaled\nPhone: 0122 555 0101\nEmail: omar@example.com\nCity: Alexandria']);
  });

  testWidgets('the share text leaves out what the contact does not have', (tester) async {
    expect(
      shareTextFor(const Contact(name: 'Mona Ali', phone: '0111 222 3333')),
      'Mona Ali\nPhone: 0111 222 3333',
    );
  });

  testWidgets('says so when no app on the phone can open the link', (tester) async {
    phone.canOpenLinks = false;
    await showDetails(tester, full);

    await tester.tap(find.byKey(const Key('callButton')));
    await tester.pump();

    expect(find.text('No app on this phone can do that.'), findsOneWidget);
  });

  testWidgets('the heart on the details page changes the favorite', (tester) async {
    final book = phone.book([omar]);
    await book.load();
    await tester.pumpWidget(MaterialApp(
      home: ContactDetailScreen(book: book, contactId: 1, services: phone.services),
    ));

    await tester.tap(find.byTooltip('Add to favorites'));
    await tester.pump();

    expect(book.find(1)!.isFavorite, isTrue);
    expect(find.byTooltip('Remove from favorites'), findsOneWidget);
  });

  testWidgets('cancelling the delete dialog keeps the contact', (tester) async {
    final book = phone.book([omar]);
    await book.load();
    await tester.pumpWidget(MaterialApp(
      home: ContactDetailScreen(book: book, contactId: 1, services: phone.services),
    ));

    await tester.tap(find.byKey(const Key('deleteContact')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Cancel'));
    await tester.pumpAndSettle();

    expect(book.find(1), isNotNull);
    expect(find.text('Omar Khaled'), findsOneWidget);
  });
}
