import 'dart:io';

import 'package:flutter/material.dart';

/// A round contact photo. Without a photo (or if its file is gone) it shows the first letter instead.
/// Small in the list; pass [large] for the details page and the form.
class ContactAvatar extends StatelessWidget {
  const ContactAvatar({
    super.key,
    required this.name,
    this.photoPath,
    this.large = false,
  });

  final String name;
  final String? photoPath;
  final bool large;

  @override
  Widget build(BuildContext context) {
    final size = large ? 120.0 : 48.0;
    final letter = _Letter(name: name, size: size);
    final path = photoPath;
    return SizedBox.square(
      dimension: size,
      child: ClipOval(
        // A file that was deleted shows the letter at once instead of a broken image.
        child: path == null || !File(path).existsSync()
            ? letter
            : Image.file(
                File(path),
                key: const Key('contactPhoto'),
                fit: BoxFit.cover,
                semanticLabel: 'Photo of $name',
                // A deleted or unreadable file falls back to the letter instead of an error.
                errorBuilder: (context, error, stackTrace) => letter,
              ),
      ),
    );
  }
}

class _Letter extends StatelessWidget {
  const _Letter({required this.name, required this.size});

  final String name;
  final double size;

  @override
  Widget build(BuildContext context) {
    final colors = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    final trimmed = name.trim();
    return ColoredBox(
      color: colors.primaryContainer,
      child: Center(
        child: Text(
          trimmed.isEmpty ? '?' : trimmed[0].toUpperCase(),
          style: (size >= 64 ? textTheme.headlineMedium : textTheme.titleMedium)
              ?.copyWith(color: colors.onPrimaryContainer),
        ),
      ),
    );
  }
}
