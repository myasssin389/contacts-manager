import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

import 'helpers.dart';

// Text shared from another app ("Share" > Contacts (Flutter)) starts a new contact,
// like the ACTION_SEND intent filter of the Android app.
void main() {
  late FakePhone phone;

  setUp(() => phone = FakePhone());

  String field(WidgetTester tester, String key) => tester
      .widget<TextFormField>(find.descendant(of: find.byKey(Key(key)), matching: find.byType(TextFormField)))
      .controller!
      .text;

  testWidgets('opened by a share, the app starts a filled-in new contact', (tester) async {
    phone.sharedText = 'Mona Ali\n+20 111 222 3333\nmona@example.com';
    final (book, _, _) = await startApp(tester, phone);

    expect(find.text('New contact'), findsOneWidget);
    expect(field(tester, 'nameField'), 'Mona Ali');
    expect(field(tester, 'phoneField'), '+20 111 222 3333');
    expect(field(tester, 'emailField'), 'mona@example.com');

    await tester.tap(find.byKey(const Key('saveButton')));
    await tester.pumpAndSettle();

    expect(book.contacts.map((c) => c.name), contains('Mona Ali'));
    expect(find.text('Contacts'), findsOneWidget);
  });

  testWidgets('a share while the app is in the background opens the form when it comes back', (tester) async {
    await startApp(tester, phone);
    expect(find.text('New contact'), findsNothing);

    phone.sharedText = 'Omar Ali\n0155 000 1111';
    tester.binding.handleAppLifecycleStateChanged(AppLifecycleState.inactive);
    tester.binding.handleAppLifecycleStateChanged(AppLifecycleState.hidden);
    tester.binding.handleAppLifecycleStateChanged(AppLifecycleState.paused);
    tester.binding.handleAppLifecycleStateChanged(AppLifecycleState.hidden);
    tester.binding.handleAppLifecycleStateChanged(AppLifecycleState.inactive);
    tester.binding.handleAppLifecycleStateChanged(AppLifecycleState.resumed);
    await tester.pumpAndSettle();

    expect(find.text('New contact'), findsOneWidget);
    expect(field(tester, 'nameField'), 'Omar Ali');
  });

  testWidgets('the shared text is used once: coming back again does not reopen the form', (tester) async {
    phone.sharedText = 'Mona Ali\n0111 222 3333';
    await startApp(tester, phone);
    await tester.pageBack();
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('discardChanges')));
    await tester.pumpAndSettle();

    tester.binding.handleAppLifecycleStateChanged(AppLifecycleState.inactive);
    tester.binding.handleAppLifecycleStateChanged(AppLifecycleState.resumed);
    await tester.pumpAndSettle();

    expect(find.text('New contact'), findsNothing);
  });

  testWidgets('a normal start shows the list', (tester) async {
    await startApp(tester, phone);

    expect(find.text('New contact'), findsNothing);
    expect(find.text('Contacts'), findsOneWidget);
  });
}
