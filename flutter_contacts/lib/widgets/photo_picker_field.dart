import 'package:flutter/material.dart';

import 'contact_avatar.dart';

/// The contact photo with an "Add photo" / "Change photo" button for the form.
/// Tapping either one calls [onPick]; [onRemove] takes the photo away.
class PhotoPickerField extends StatelessWidget {
  const PhotoPickerField({
    super.key,
    required this.name,
    required this.photoPath,
    required this.onPick,
    required this.onRemove,
  });

  final String name;
  final String? photoPath;
  final VoidCallback onPick;
  final VoidCallback onRemove;

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        GestureDetector(
          onTap: onPick,
          child: ContactAvatar(name: name, photoPath: photoPath, large: true),
        ),
        Row(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            TextButton(
              key: const Key('pickPhoto'),
              onPressed: onPick,
              child: Text(photoPath == null ? 'Add photo' : 'Change photo'),
            ),
            if (photoPath != null)
              TextButton(
                key: const Key('removePhoto'),
                onPressed: onRemove,
                child: const Text('Remove photo'),
              ),
          ],
        ),
      ],
    );
  }
}
