import 'package:flutter/material.dart';

import '../data/contact_store.dart';
import '../models/contact.dart';
import '../models/group.dart';
import '../services.dart';
import '../validation.dart';
import '../widgets/app_text_field.dart';
import '../widgets/photo_picker_field.dart';

/// Add a new contact, or edit [existing]. The errors show under each field, like the Android form.
/// [prefill] starts a new contact with some fields filled in (text shared from another app).
class ContactFormScreen extends StatefulWidget {
  const ContactFormScreen({
    super.key,
    required this.book,
    this.existing,
    this.prefill,
    this.services = const AppServices(),
  });

  final ContactBook book;
  final Contact? existing;
  final Contact? prefill;
  final AppServices services;

  @override
  State<ContactFormScreen> createState() => _ContactFormScreenState();
}

class _ContactFormScreenState extends State<ContactFormScreen> {
  static const _empty = Contact(name: '', phone: '');

  final _formKey = GlobalKey<FormState>();
  late final Contact _start;
  late final TextEditingController _name;
  late final TextEditingController _phone;
  late final TextEditingController _email;
  late final TextEditingController _city;
  DateTime? _birthday;
  String? _photoPath;
  int? _groupId;
  bool _saving = false;
  bool _saved = false;

  /// Photos picked while this form was open. The ones that end up unused are deleted when it closes.
  final _pickedPhotos = <String>{};

  @override
  void initState() {
    super.initState();
    _start = widget.existing ?? widget.prefill ?? _empty;
    _name = TextEditingController(text: _start.name);
    _phone = TextEditingController(text: _start.phone);
    _email = TextEditingController(text: _start.email);
    _city = TextEditingController(text: _start.city);
    _birthday = _start.birthday;
    _photoPath = _start.photoPath;
    _groupId = _start.groupId;
  }

  @override
  void dispose() {
    for (final controller in [_name, _phone, _email, _city]) {
      controller.dispose();
    }
    // A photo picked and then replaced, removed or not saved is not used by any contact.
    final kept = _saved ? _photoPath : null;
    for (final path in _pickedPhotos) {
      if (path != kept) widget.book.deletePhoto(path);
    }
    super.dispose();
  }

  /// true when any field differs from what an untouched form would save.
  bool get _hasChanges {
    final original = widget.existing ?? _empty;
    return _name.text != original.name ||
        _phone.text != original.phone ||
        _email.text != original.email ||
        _city.text != original.city ||
        _birthday != original.birthday ||
        _photoPath != original.photoPath ||
        _groupId != original.groupId;
  }

  /// Asks before leaving a form with unsaved changes. Returns true when the user chooses Discard.
  Future<bool> _confirmDiscard() async {
    final discard = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Discard changes?'),
        content: const Text('What you typed will be lost.'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: const Text('Keep editing'),
          ),
          TextButton(
            key: const Key('discardChanges'),
            onPressed: () => Navigator.of(dialogContext).pop(true),
            child: const Text('Discard'),
          ),
        ],
      ),
    );
    return discard ?? false;
  }

  /// The phone rules, plus: no two contacts with the same number.
  String? _checkPhone(String? value) {
    final error = validatePhone(value);
    if (error != null) return error;
    final owner = widget.book.phoneOwner(value!, exceptId: widget.existing?.id ?? 0);
    return owner == null ? null : '${owner.name} already has this number';
  }

  Future<void> _pickPhoto() async {
    final messenger = ScaffoldMessenger.of(context);
    final String? path;
    try {
      path = await widget.services.pickPhoto();
    } on Exception {
      messenger.showSnackBar(const SnackBar(content: Text('Could not use that photo.')));
      return;
    }
    if (path == null) return; // The user closed the picker.
    _pickedPhotos.add(path);
    if (mounted) setState(() => _photoPath = path);
  }

  /// A birthday cannot be in the future, so the picker ends today.
  Future<void> _pickBirthday() async {
    final now = DateTime.now();
    final today = DateTime(now.year, now.month, now.day);
    final picked = await showDatePicker(
      context: context,
      initialDate: _birthday ?? today,
      firstDate: DateTime(1900),
      lastDate: today,
      helpText: 'Birthday',
    );
    if (picked != null) {
      setState(() => _birthday = DateTime(picked.year, picked.month, picked.day));
    }
  }

  Future<void> _save() async {
    // A second quick tap would save a new contact twice.
    if (_saving || !_formKey.currentState!.validate()) return;
    setState(() => _saving = true);
    final base = widget.existing ?? _empty;
    await widget.book.save(
      base.copyWith(
        name: _name.text.trim(),
        phone: _phone.text.trim(),
        email: _email.text.trim(),
        city: _city.text.trim(),
        birthday: _birthday,
        photoPath: _photoPath,
        groupId: _groupId,
      ),
    );
    _saved = true;
    if (mounted) Navigator.of(context).pop();
  }

  @override
  Widget build(BuildContext context) {
    final isNew = widget.existing == null;
    // Rebuilt on every keystroke, so PopScope always knows whether there is something to lose.
    return ListenableBuilder(
      listenable: Listenable.merge([_name, _phone, _email, _city]),
      builder: (context, child) => PopScope(
        // The back arrow, the Back button and the back gesture all stop here while there are changes.
        // Save closes the form with Navigator.pop, which PopScope does not block.
        canPop: !_hasChanges,
        onPopInvokedWithResult: (didPop, _) async {
          if (didPop) return;
          final navigator = Navigator.of(context);
          if (await _confirmDiscard()) navigator.pop();
        },
        child: _buildForm(isNew),
      ),
    );
  }

  Widget _buildForm(bool isNew) {
    final textTheme = Theme.of(context).textTheme;
    return Scaffold(
      appBar: AppBar(
        title: Text(isNew ? 'New contact' : 'Edit contact'),
        actions: [
          TextButton(
            key: const Key('saveButton'),
            onPressed: _saving ? null : _save,
            child: const Text('Save'),
          ),
        ],
      ),
      body: Form(
        key: _formKey,
        child: Center(
          // On a tablet or in landscape the form stays 600 wide in the middle, like CenteredColumn.
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 600),
            // A short form, so every field is built at once (a ListView would build only what is on screen).
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  PhotoPickerField(
                    name: _name.text,
                    photoPath: _photoPath,
                    onPick: _pickPhoto,
                    onRemove: () => setState(() => _photoPath = null),
                  ),
                  const SizedBox(height: 12),
                  AppTextField(
                    key: const Key('nameField'),
                    controller: _name,
                    label: 'Full name',
                    icon: Icons.person,
                    validator: validateName,
                    keyboardType: TextInputType.name,
                    textCapitalization: TextCapitalization.words,
                  ),
                  AppTextField(
                    key: const Key('phoneField'),
                    controller: _phone,
                    label: 'Phone',
                    icon: Icons.phone,
                    validator: _checkPhone,
                    keyboardType: TextInputType.phone,
                  ),
                  AppTextField(
                    key: const Key('emailField'),
                    controller: _email,
                    label: 'Email',
                    icon: Icons.email,
                    validator: validateEmail,
                    keyboardType: TextInputType.emailAddress,
                  ),
                  AppTextField(
                    key: const Key('cityField'),
                    controller: _city,
                    label: 'City',
                    icon: Icons.location_city,
                    textCapitalization: TextCapitalization.words,
                    textInputAction: TextInputAction.done,
                  ),
                  Row(
                    children: [
                      OutlinedButton.icon(
                        key: const Key('birthdayButton'),
                        onPressed: _pickBirthday,
                        icon: const Icon(Icons.cake),
                        label: Text(_birthday == null ? 'Choose birthday' : formatBirthday(_birthday!)),
                      ),
                      if (_birthday != null)
                        TextButton(
                          key: const Key('clearBirthday'),
                          onPressed: () => setState(() => _birthday = null),
                          child: const Text('Clear'),
                        ),
                    ],
                  ),
                  const SizedBox(height: 16),
                  Text('Group', style: textTheme.labelLarge),
                  const SizedBox(height: 8),
                  Wrap(
                    spacing: 8,
                    runSpacing: 4,
                    children: [
                      ChoiceChip(
                        key: const Key('group:none'),
                        label: const Text('None'),
                        selected: _groupId == null,
                        onSelected: (_) => setState(() => _groupId = null),
                      ),
                      for (final group in Group.all)
                        ChoiceChip(
                          key: Key('group:${group.name}'),
                          label: Text(group.name),
                          selected: _groupId == group.id,
                          onSelected: (_) => setState(() => _groupId = group.id),
                        ),
                    ],
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
