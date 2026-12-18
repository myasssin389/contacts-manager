import 'package:flutter_contacts/models/contact.dart';
import 'package:flutter_contacts/shared_text_parser.dart';
import 'package:flutter_test/flutter_test.dart';

// The same cases as SharedTextParserTest.kt in the Android app.
void main() {
  test('full text gives the name, phone and email', () {
    expect(
      parseSharedText('Sara Ahmed\n+20 100 123 4567\nsara@example.com'),
      const Contact(name: 'Sara Ahmed', phone: '+20 100 123 4567', email: 'sara@example.com'),
    );
  });

  test('a missing email stays empty', () {
    final shared = parseSharedText('Omar Khaled\n0122 555 0101');

    expect(shared.name, 'Omar Khaled');
    expect(shared.phone, '0122 555 0101');
    expect(shared.email, '');
  });

  test('the name is the first line without digits or "@"', () {
    expect(parseSharedText('0100 123 4567\nsara@example.com\nSara Ahmed').name, 'Sara Ahmed');
  });

  test('Windows line breaks work too', () {
    final shared = parseSharedText('Mona Ali\r\n0111 222 3333\r\n');

    expect(shared.name, 'Mona Ali');
    expect(shared.phone, '0111 222 3333');
  });

  test('a long name is cut to 60 characters', () {
    expect(parseSharedText('A' * 100).name.length, 60);
  });

  test('empty text gives an empty contact', () {
    expect(parseSharedText(''), const Contact(name: '', phone: ''));
  });
}
