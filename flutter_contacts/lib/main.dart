import 'package:flutter/material.dart';

import 'data/app_settings.dart';
import 'data/contact_store.dart';
import 'screens/contact_form_screen.dart';
import 'screens/contact_list_screen.dart';
import 'services.dart';
import 'shared_text_parser.dart';

Future<void> main() async {
  // Needed before SharedPreferences is used outside runApp.
  WidgetsFlutterBinding.ensureInitialized();
  final book = ContactBook(SharedPrefsContactStore());
  final settings = AppSettings(SharedPrefsSettingsStore());
  // Both are read before the first frame, so "No contacts yet" never flashes at start-up.
  await Future.wait([book.load(), settings.load()]);
  runApp(ContactsApp(book: book, settings: settings));
}

class ContactsApp extends StatefulWidget {
  const ContactsApp({
    super.key,
    required this.book,
    this.settings,
    this.services = const AppServices(),
  });

  final ContactBook book;

  /// Sort order and recent searches. Tests may leave it out; it then lives in memory only.
  final AppSettings? settings;
  final AppServices services;

  @override
  State<ContactsApp> createState() => _ContactsAppState();
}

class _ContactsAppState extends State<ContactsApp> with WidgetsBindingObserver {
  final _navigatorKey = GlobalKey<NavigatorState>();
  late final AppSettings _settings = widget.settings ?? AppSettings(MemorySettingsStore());

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    // The app may have been opened by another app's "Share" (ACTION_SEND).
    WidgetsBinding.instance.addPostFrameCallback((_) => _openSharedText());
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  /// Text can also be shared while the app is already open in the background.
  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) _openSharedText();
  }

  /// Starts a new contact with the name, phone and email found in the shared text.
  Future<void> _openSharedText() async {
    final text = await widget.services.takeSharedText();
    final navigator = _navigatorKey.currentState;
    if (text == null || text.trim().isEmpty || navigator == null) return;
    navigator.push(
      MaterialPageRoute<void>(
        builder: (_) => ContactFormScreen(
          book: widget.book,
          prefill: parseSharedText(text),
          services: widget.services,
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    ThemeData theme(Brightness brightness) {
      final scheme = ColorScheme.fromSeed(seedColor: Colors.indigo, brightness: brightness);
      return ThemeData(
        // Amber hearts, like the Android app's tertiary color.
        colorScheme: scheme.copyWith(
          tertiary: brightness == Brightness.light ? const Color(0xFF7A5900) : const Color(0xFFF5BF48),
        ),
        useMaterial3: true,
      );
    }

    return MaterialApp(
      navigatorKey: _navigatorKey,
      title: 'Contacts (Flutter)',
      debugShowCheckedModeBanner: false,
      theme: theme(Brightness.light),
      darkTheme: theme(Brightness.dark),
      home: ContactListScreen(book: widget.book, settings: _settings, services: widget.services),
    );
  }
}
