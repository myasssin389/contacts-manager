/// A contact group. The Android app keeps the groups in their own Room table and seeds these four;
/// here they are a fixed list with the same ids, so a contact stores only the group's id.
class Group {
  const Group(this.id, this.name);

  final int id;
  final String name;

  static const all = [
    Group(1, 'Family'),
    Group(2, 'Work'),
    Group(3, 'University'),
    Group(4, 'Other'),
  ];

  /// The group's name, or null when [id] is null or unknown (like SET_NULL after a group is deleted).
  static String? nameOf(int? id) {
    for (final group in all) {
      if (group.id == id) return group.name;
    }
    return null;
  }
}
