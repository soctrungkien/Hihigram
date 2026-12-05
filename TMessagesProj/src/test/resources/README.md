# Hihigram Extras resource checks

From the repository root, using Python 3.9+:

```powershell
python TMessagesProj/src/test/resources/validate-hihigram-resources.py
# Also compile the affected resource XML files with an existing Android build-tools executable:
python TMessagesProj/src/test/resources/validate-hihigram-resources.py --aapt2 'C:\Android\Sdk\build-tools\36.0.0\aapt2.exe'
```

The script parses default and Vietnamese values XML, checks Hihigram/emoji-mode key
presence, scoped duplicate names, nonblank text, and format-placeholder parity. The
optional `aapt2` step catches Android resource escaping/compilation errors in the
scoped files. It downloads nothing and removes temporary compiler outputs.

This is not app resource linking, a Settings wiring test, an Android build, or a
visual/runtime localization test. Unrelated preexisting keys are not audited for
locale parity. The Android Gradle build must still pass.
