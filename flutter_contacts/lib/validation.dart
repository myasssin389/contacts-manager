// The same form rules as the Android app's ContactValidator and TextPatterns,
// so a contact that is valid in one app is valid in the other.

// The patterns without ^ and $, so they can also find a phone number or an email inside longer text
// (SharedTextParser does that). Kotlin's Regex.matches() checks the whole text; here ^...$ does.
const String _phone = r'(\+[0-9]+[\- .]*)?(\([0-9]+\)[\- .]*)?([0-9][0-9\- .]+[0-9])';
const String _email = r'[a-zA-Z0-9+._%\-]{1,256}@[a-zA-Z0-9][a-zA-Z0-9\-]{0,64}(\.[a-zA-Z0-9][a-zA-Z0-9\-]{0,25})+';

final RegExp _phonePattern = RegExp('^$_phone\$');
final RegExp _emailPattern = RegExp('^$_email\$');

/// Finds a phone number anywhere in a text.
final RegExp phoneInText = RegExp(_phone);

/// Finds an email address anywhere in a text.
final RegExp emailInText = RegExp(_email);

/// Returns an error message, or null when the name is fine. Used directly as a TextFormField validator.
String? validateName(String? value) {
  if (value == null || value.trim().isEmpty) return 'Enter a name';
  return null;
}

String? validatePhone(String? value) {
  final text = value?.trim() ?? '';
  if (text.isEmpty) return 'Enter a phone number';
  if (!_phonePattern.hasMatch(text)) return 'Enter a valid phone number';
  return null;
}

/// Email is optional, but if one is typed it must look like an email address.
String? validateEmail(String? value) {
  final text = value?.trim() ?? '';
  if (text.isNotEmpty && !_emailPattern.hasMatch(text)) return 'Enter a valid email address';
  return null;
}

/// "0100 123-4567" becomes "01001234567", so numbers compare without spaces or dashes.
String digitsOnly(String text) => text.replaceAll(RegExp(r'[^0-9]'), '');
