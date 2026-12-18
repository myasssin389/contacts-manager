import 'dart:convert';
import 'dart:io';

import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../models/contact.dart';
import '../validation.dart';

/// Where the contacts are kept. The app uses [SharedPrefsContactStore]; tests use [MemoryContactStore],
/// the same idea as passing a mock DAO to the repository in the Android tests.
abstract class ContactStore {
  Future<List<Contact>> load();

  Future<void> save(List<Contact> contacts);
}

/// Saves the whole list as one JSON text in SharedPreferences.
class SharedPrefsContactStore implements ContactStore {
  static const _key = 'contacts';

  @override
  Future<List<Contact>> load() async {
    final prefs = await SharedPreferences.getInstance();
    final text = prefs.getString(_key);
    if (text == null) return [];
    final list = jsonDecode(text) as List<dynamic>;
    return list.map((item) => Contact.fromJson(item as Map<String, dynamic>)).toList();
  }

  @override
  Future<void> save(List<Contact> contacts) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_key, jsonEncode(contacts.map((c) => c.toJson()).toList()));
  }
}

/// Keeps the list in memory only. Used by the tests.
class MemoryContactStore implements ContactStore {
  MemoryContactStore([List<Contact> initial = const []]) : saved = List.of(initial);

  List<Contact> saved;

  @override
  Future<List<Contact>> load() async => List.of(saved);

  @override
  Future<void> save(List<Contact> contacts) async => saved = List.of(contacts);
}

/// The contacts the screens show, like the ViewModel + repository in the Android app.
/// Screens listen to it (ChangeNotifier) and rebuild when the list changes.
class ContactBook extends ChangeNotifier {
  ContactBook(this._store, {this.deletePhoto = deletePhotoFile});

  final ContactStore _store;

  /// Removes a photo file that no contact uses any more. Tests pass a fake that records the paths.
  final Future<void> Function(String path) deletePhoto;
  List<Contact> _contacts = [];

  /// All contacts, sorted by name without caring about capital letters.
  List<Contact> get contacts => List.unmodifiable(_contacts);

  Future<void> load() async {
    _contacts = await _store.load();
    _sort();
    notifyListeners();
  }

  Contact? find(int id) {
    for (final contact in _contacts) {
      if (contact.id == id) return contact;
    }
    return null;
  }

  /// Contacts whose name, email or city contains [query], or whose phone contains its digits.
  List<Contact> search(String query, {bool favoritesOnly = false}) {
    final text = query.trim().toLowerCase();
    final digits = digitsOnly(text);
    return _contacts.where((contact) {
      final matchesText = text.isEmpty ||
          contact.name.toLowerCase().contains(text) ||
          contact.email.toLowerCase().contains(text) ||
          contact.city.toLowerCase().contains(text) ||
          (digits.isNotEmpty && digitsOnly(contact.phone).contains(digits));
      return matchesText && (!favoritesOnly || contact.isFavorite);
    }).toList();
  }

  /// The contact that already has this phone number (ignoring spaces), other than [exceptId].
  Contact? phoneOwner(String phone, {int exceptId = 0}) {
    final digits = digitsOnly(phone);
    if (digits.isEmpty) return null;
    for (final contact in _contacts) {
      if (contact.id != exceptId && digitsOnly(contact.phone) == digits) return contact;
    }
    return null;
  }

  /// Adds a new contact (id 0) or replaces the saved one with the same id. Returns the saved contact.
  /// If the photo was changed, the old photo file is deleted so it does not keep using storage.
  Future<Contact> save(Contact contact) async {
    final Contact saved;
    String? oldPhoto;
    if (contact.id == 0) {
      final nextId = _contacts.fold<int>(0, (max, c) => c.id > max ? c.id : max) + 1;
      saved = contact.copyWith(id: nextId);
      _contacts = [..._contacts, saved];
    } else {
      saved = contact;
      oldPhoto = find(contact.id)?.photoPath;
      _contacts = [for (final c in _contacts) c.id == contact.id ? contact : c];
    }
    await _commit();
    if (oldPhoto != null && oldPhoto != saved.photoPath) await deletePhoto(oldPhoto);
    return saved;
  }

  Future<void> toggleFavorite(int id) async {
    final contact = find(id);
    if (contact == null) return;
    await save(contact.copyWith(isFavorite: !contact.isFavorite));
  }

  /// Deletes the contact and its photo file.
  Future<void> delete(int id) async {
    final photo = find(id)?.photoPath;
    _contacts = _contacts.where((c) => c.id != id).toList();
    await _commit();
    if (photo != null) await deletePhoto(photo);
  }

  Future<void> _commit() async {
    _sort();
    notifyListeners();
    await _store.save(_contacts);
  }

  void _sort() {
    _contacts.sort((a, b) => a.name.toLowerCase().compareTo(b.name.toLowerCase()));
  }
}

/// Deletes the file if it is still there. A photo that cannot be deleted is not worth an error.
Future<void> deletePhotoFile(String path) async {
  try {
    final file = File(path);
    if (await file.exists()) await file.delete();
  } on FileSystemException {
    // Nothing to do: the contact is saved either way.
  }
}
