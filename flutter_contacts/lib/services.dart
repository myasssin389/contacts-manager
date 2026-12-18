import 'dart:io';
import 'dart:math';

import 'package:flutter/services.dart';
import 'package:image_picker/image_picker.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';
import 'package:url_launcher/url_launcher.dart';

import 'models/contact.dart';

/// Opens a tel:, sms:, mailto: or geo: link in another app. Returns false when no app can open it.
typedef LinkOpener = Future<bool> Function(Uri uri);

/// Shows the system "Share" sheet with [text].
typedef TextSharer = Future<void> Function(String text);

/// Lets the user pick a photo and returns the path of the app's own copy, or null when cancelled.
typedef PhotoPicker = Future<String?> Function();

/// Returns text another app shared with this one (once), or null when there is none.
typedef SharedTextReader = Future<String?> Function();

/// Everything the screens need from the phone outside Flutter: the Android app's implicit Intents,
/// photo picker and ACTION_SEND intent filter. The widget tests pass fakes, so no other app opens.
class AppServices {
  const AppServices({
    this.openLink = openWithSystem,
    this.shareText = shareWithSystem,
    this.pickPhoto = pickAndCopyPhoto,
    this.takeSharedText = takeSharedTextFromAndroid,
  });

  final LinkOpener openLink;
  final TextSharer shareText;
  final PhotoPicker pickPhoto;
  final SharedTextReader takeSharedText;
}

Future<bool> openWithSystem(Uri uri) async {
  try {
    return await launchUrl(uri);
  } on PlatformException {
    return false;
  }
}

Future<void> shareWithSystem(String text) async {
  await SharePlus.instance.share(ShareParams(text: text, title: 'Share contact'));
}

/// Opens the system photo picker, then copies the picture into the app's own folder (photos/),
/// because the picker's file can disappear later. A half-copied file is deleted, not left behind.
Future<String?> pickAndCopyPhoto() async {
  final picked = await ImagePicker().pickImage(source: ImageSource.gallery, maxWidth: 1080);
  if (picked == null) return null;
  final folder = Directory('${(await getApplicationDocumentsDirectory()).path}/photos');
  await folder.create(recursive: true);
  final name = '${DateTime.now().microsecondsSinceEpoch}_${Random().nextInt(1 << 32)}.jpg';
  final target = File('${folder.path}/$name');
  try {
    await File(picked.path).copy(target.path);
    return target.path;
  } on FileSystemException {
    if (await target.exists()) await target.delete();
    return null;
  }
}

/// MainActivity.kt keeps the text of an ACTION_SEND Intent until Dart asks for it here.
const _shareChannel = MethodChannel('flutter_contacts/share');

Future<String?> takeSharedTextFromAndroid() async {
  try {
    return await _shareChannel.invokeMethod<String>('takeSharedText');
  } on MissingPluginException {
    return null; // Not on Android (or in a test without the channel).
  }
}

/// The links for the details page buttons, the same schemes as ContactIntents.kt.
Uri callLink(String phone) => Uri(scheme: 'tel', path: phone);

Uri smsLink(String phone) => Uri(scheme: 'sms', path: phone);

Uri emailLink(String email) => Uri(scheme: 'mailto', path: email);

/// Opens a map app searching for the place, like geo:0,0?q=coffee in Lecture 3.
Uri mapLink(String place) => Uri.parse('geo:0,0?q=${Uri.encodeComponent(place)}');

/// The contact as plain text for the Share sheet, the same lines as the Android app.
String shareTextFor(Contact contact) {
  return [
    contact.name,
    'Phone: ${contact.phone}',
    if (contact.email.isNotEmpty) 'Email: ${contact.email}',
    if (contact.city.isNotEmpty) 'City: ${contact.city}',
  ].join('\n');
}
