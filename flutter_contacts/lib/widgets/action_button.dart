import 'package:flutter/material.dart';

/// A round button with its label underneath, such as Call, SMS, Email, Map or Share.
/// It is greyed out when [onPressed] is null (for example Email for a contact with no email).
class ActionButton extends StatelessWidget {
  const ActionButton({
    super.key,
    required this.icon,
    required this.label,
    required this.onPressed,
  });

  final IconData icon;
  final String label;
  final VoidCallback? onPressed;

  @override
  Widget build(BuildContext context) {
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        IconButton.filledTonal(onPressed: onPressed, tooltip: label, icon: Icon(icon)),
        Text(label, style: Theme.of(context).textTheme.labelMedium),
      ],
    );
  }
}
