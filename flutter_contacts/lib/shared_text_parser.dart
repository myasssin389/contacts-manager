import 'models/contact.dart';
import 'validation.dart';

/// Reads a name, a phone number and an email address out of text another app shared, for example:
///
///     Sara Ahmed
///     +20 100 123 4567
///     sara@example.com
///
/// The same rules as SharedTextParser in the Android app. Returns a new, unsaved contact (id 0).
Contact parseSharedText(String text) {
  final email = emailInText.firstMatch(text)?.group(0) ?? '';
  final phone = phoneInText.firstMatch(text)?.group(0)?.trim() ?? '';
  // The name is the first line that has no digits and no "@".
  final name = text.split(RegExp(r'\r?\n')).map((line) => line.trim()).firstWhere(
        (line) => line.isNotEmpty && !line.contains('@') && !line.contains(RegExp(r'[0-9]')),
        orElse: () => '',
      );
  return Contact(
    name: name.length > 60 ? name.substring(0, 60) : name,
    phone: phone,
    email: email,
  );
}
