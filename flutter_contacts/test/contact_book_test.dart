import 'package:flutter_contacts/data/contact_store.dart';
import 'package:flutter_contacts/models/contact.dart';
import 'package:flutter_contacts/models/group.dart';
import 'package:flutter_test/flutter_test.dart';

// Unit tests for the contact list logic. MemoryContactStore replaces SharedPreferences,
// like the mock DAO in the Android repository tests.
void main() {
  const omar = Contact(id: 1, name: 'omar Khaled', phone: '0122 555 0101', city: 'Alexandria');
  const sara = Contact(id: 2, name: 'Sara Ahmed', phone: '0100 123 4567', email: 'sara@example.com');

  late MemoryContactStore store;
  late ContactBook book;
  late List<String> deletedPhotos;

  setUp(() async {
    store = MemoryContactStore([sara, omar]);
    deletedPhotos = [];
    book = ContactBook(store, deletePhoto: (path) async => deletedPhotos.add(path));
    await book.load();
  });

  test('contacts are sorted by name, ignoring capital letters', () {
    expect(book.contacts.map((c) => c.name), ['omar Khaled', 'Sara Ahmed']);
  });

  test('a new contact gets the next id and is saved in the store', () async {
    final saved = await book.save(const Contact(name: 'Mona Ali', phone: '0111 222 3333'));

    expect(saved.id, 3);
    expect(store.saved.map((c) => c.name), contains('Mona Ali'));
  });

  test('saving an existing contact replaces it', () async {
    await book.save(omar.copyWith(city: 'Cairo'));

    expect(book.find(1)!.city, 'Cairo');
    expect(book.contacts.length, 2);
  });

  test('search matches name, city and phone digits without spaces', () {
    expect(book.search('sara').single, sara);
    expect(book.search('alex').single, omar);
    expect(book.search('0122555').single, omar);
    expect(book.search(''), hasLength(2));
  });

  test('favorites filter shows only favorites', () async {
    await book.toggleFavorite(2);

    expect(book.search('', favoritesOnly: true).single.name, 'Sara Ahmed');
  });

  test('phoneOwner finds the same number written differently', () {
    expect(book.phoneOwner('01225550101'), omar);
    expect(book.phoneOwner('01225550101', exceptId: 1), isNull);
    expect(book.phoneOwner('0199 999 9999'), isNull);
  });

  test('delete removes the contact and saves the list', () async {
    await book.delete(1);

    expect(book.find(1), isNull);
    expect(store.saved, [sara]);
  });

  test('listeners hear about changes', () async {
    var calls = 0;
    book.addListener(() => calls++);

    await book.save(const Contact(name: 'Mona Ali', phone: '0111 222 3333'));

    expect(calls, 1);
  });

  test('a contact survives the trip to JSON and back', () {
    expect(Contact.fromJson(sara.toJson()), sara);
  });

  test('a contact with birthday, photo and group survives the trip to JSON and back', () {
    final full = sara.copyWith(birthday: DateTime(2001, 7, 24), photoPath: '/photos/sara.jpg', groupId: 2);

    expect(full.toJson()['birthday'], '2001-07-24');
    expect(Contact.fromJson(full.toJson()), full);
  });

  test('contacts saved by the first version (no birthday, photo or group) still load', () {
    final old = Contact.fromJson({'id': 7, 'name': 'Old', 'phone': '0100', 'isFavorite': true});

    expect(old, const Contact(id: 7, name: 'Old', phone: '0100', isFavorite: true));
  });

  test('copyWith can clear birthday, photo and group, and keeps them when not given', () {
    final full = sara.copyWith(birthday: DateTime(2001, 7, 24), photoPath: '/p.jpg', groupId: 1);

    expect(full.copyWith(name: 'S').birthday, DateTime(2001, 7, 24));
    final cleared = full.copyWith(birthday: null, photoPath: null, groupId: null);
    expect(cleared.birthday, isNull);
    expect(cleared.photoPath, isNull);
    expect(cleared.groupId, isNull);
  });

  test('replacing a photo deletes the old file', () async {
    await book.save(omar.copyWith(photoPath: '/photos/old.jpg'));
    await book.save(book.find(1)!.copyWith(photoPath: '/photos/new.jpg'));

    expect(deletedPhotos, ['/photos/old.jpg']);
  });

  test('saving with the same photo deletes nothing', () async {
    await book.save(omar.copyWith(photoPath: '/photos/old.jpg'));
    await book.save(book.find(1)!.copyWith(city: 'Cairo'));

    expect(deletedPhotos, isEmpty);
  });

  test('deleting a contact deletes its photo file', () async {
    await book.save(omar.copyWith(photoPath: '/photos/omar.jpg'));
    await book.delete(1);

    expect(deletedPhotos, ['/photos/omar.jpg']);
  });

  test('the four groups match the Android app, and unknown ids have no name', () {
    expect(Group.all.map((g) => g.name), ['Family', 'Work', 'University', 'Other']);
    expect(Group.nameOf(2), 'Work');
    expect(Group.nameOf(null), isNull);
    expect(Group.nameOf(99), isNull);
  });

  test('birthdays are shown as "Jul 24, 2001"', () {
    expect(formatBirthday(DateTime(2001, 7, 24)), 'Jul 24, 2001');
    expect(formatBirthday(DateTime(1999, 1, 5)), 'Jan 5, 1999');
  });
}
