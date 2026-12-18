/// One contact. The same fields as the Android app's Room entity.
///
/// Every field is final, so a contact never changes in place: [copyWith] makes an edited copy,
/// like `contact.copy(...)` in Kotlin.
class Contact {
  const Contact({
    this.id = 0,
    required this.name,
    required this.phone,
    this.email = '',
    this.city = '',
    this.birthday,
    this.photoPath,
    this.isFavorite = false,
    this.groupId,
  });

  /// 0 means "not saved yet"; [ContactBook] gives saved contacts an id from 1 up.
  final int id;
  final String name;
  final String phone;
  final String email;
  final String city;

  /// Only the day counts (no time), like LocalDate in the Android app. null = no birthday.
  final DateTime? birthday;

  /// Full path of the photo copied into the app's own folder, or null for no photo.
  final String? photoPath;
  final bool isFavorite;

  /// One of [Group.all], or null for no group (like the nullable foreign key in Room).
  final int? groupId;

  /// Makes an edited copy. birthday, photoPath and groupId can be set back to null,
  /// so for those "not passed" is told apart from "passed null" with the [_keep] marker.
  Contact copyWith({
    int? id,
    String? name,
    String? phone,
    String? email,
    String? city,
    Object? birthday = _keep,
    Object? photoPath = _keep,
    bool? isFavorite,
    Object? groupId = _keep,
  }) {
    return Contact(
      id: id ?? this.id,
      name: name ?? this.name,
      phone: phone ?? this.phone,
      email: email ?? this.email,
      city: city ?? this.city,
      birthday: identical(birthday, _keep) ? this.birthday : birthday as DateTime?,
      photoPath: identical(photoPath, _keep) ? this.photoPath : photoPath as String?,
      isFavorite: isFavorite ?? this.isFavorite,
      groupId: identical(groupId, _keep) ? this.groupId : groupId as int?,
    );
  }

  Map<String, dynamic> toJson() => {
        'id': id,
        'name': name,
        'phone': phone,
        'email': email,
        'city': city,
        'birthday': birthday == null ? null : formatIsoDate(birthday!),
        'photoPath': photoPath,
        'isFavorite': isFavorite,
        'groupId': groupId,
      };

  /// Also reads contacts saved by the first version of this app, which had no birthday, photo or group.
  factory Contact.fromJson(Map<String, dynamic> json) {
    final birthday = json['birthday'] as String?;
    return Contact(
      id: json['id'] as int? ?? 0,
      name: json['name'] as String? ?? '',
      phone: json['phone'] as String? ?? '',
      email: json['email'] as String? ?? '',
      city: json['city'] as String? ?? '',
      birthday: birthday == null ? null : DateTime.tryParse(birthday),
      photoPath: json['photoPath'] as String?,
      isFavorite: json['isFavorite'] as bool? ?? false,
      groupId: json['groupId'] as int?,
    );
  }

  /// The first letter of the name, shown in the round avatar.
  String get initial => name.trim().isEmpty ? '?' : name.trim()[0].toUpperCase();

  @override
  bool operator ==(Object other) =>
      other is Contact &&
      other.id == id &&
      other.name == name &&
      other.phone == phone &&
      other.email == email &&
      other.city == city &&
      other.birthday == birthday &&
      other.photoPath == photoPath &&
      other.isFavorite == isFavorite &&
      other.groupId == groupId;

  @override
  int get hashCode => Object.hash(id, name, phone, email, city, birthday, photoPath, isFavorite, groupId);

  @override
  String toString() => 'Contact($id, $name, $phone)';
}

const Object _keep = Object();

/// The day only, as 2001-07-24, so the JSON does not depend on the time zone.
String formatIsoDate(DateTime date) => '${date.year.toString().padLeft(4, '0')}-${_two(date.month)}-${_two(date.day)}';

const _months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

/// "Jul 24, 2001", the same medium date style as the Android app.
String formatBirthday(DateTime date) => '${_months[date.month - 1]} ${date.day}, ${date.year}';

String _two(int value) => value.toString().padLeft(2, '0');
