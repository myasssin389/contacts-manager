import 'package:flutter/material.dart';

/// One line of contact information: an icon, a small label and the value, for example "Phone".
/// Nothing is shown when the value is empty, like the Android details screen.
class InfoRow extends StatelessWidget {
  const InfoRow({super.key, required this.icon, required this.label, required this.text});

  final IconData icon;
  final String label;
  final String text;

  @override
  Widget build(BuildContext context) {
    if (text.trim().isEmpty) return const SizedBox.shrink();
    return ListTile(
      leading: Icon(icon),
      title: Text(label, style: Theme.of(context).textTheme.labelMedium),
      subtitle: Text(text, style: Theme.of(context).textTheme.bodyLarge),
    );
  }
}
