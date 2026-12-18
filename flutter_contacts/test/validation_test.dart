import 'package:flutter_contacts/validation.dart';
import 'package:flutter_test/flutter_test.dart';

// Plain unit tests (no widgets), the Dart version of the Android ContactValidatorTest.
void main() {
  group('validateName', () {
    test('empty or spaces is an error', () {
      expect(validateName(''), 'Enter a name');
      expect(validateName('   '), 'Enter a name');
      expect(validateName(null), 'Enter a name');
    });

    test('a real name is fine', () {
      expect(validateName('Sara Ahmed'), isNull);
    });
  });

  group('validatePhone', () {
    test('empty is required', () {
      expect(validatePhone(''), 'Enter a phone number');
    });

    test('normal Egyptian and international numbers are fine', () {
      for (final phone in ['0100 123 4567', '01001234567', '+20 100 123 4567', '(02) 2345-6789']) {
        expect(validatePhone(phone), isNull, reason: phone);
      }
    });

    test('letters or a single digit are not valid', () {
      for (final phone in ['call me', 'abc123', '5']) {
        expect(validatePhone(phone), 'Enter a valid phone number', reason: phone);
      }
    });
  });

  group('validateEmail', () {
    test('email is optional', () {
      expect(validateEmail(''), isNull);
    });

    test('a normal address is fine', () {
      expect(validateEmail('sara@example.com'), isNull);
    });

    test('missing @ or domain is an error', () {
      expect(validateEmail('sara.example.com'), 'Enter a valid email address');
      expect(validateEmail('sara@'), 'Enter a valid email address');
    });
  });

  test('digitsOnly drops spaces, dashes and the plus sign', () {
    expect(digitsOnly('+20 100-123 4567'), '201001234567');
  });
}
