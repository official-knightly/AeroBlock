# AeroBlock Mobile

Separate Android companion app. It does not modify the desktop Freya launcher or Cargo workspace.

- Import Java `.jar` mods through Android's document picker.
- Connect a PojavLauncher profile's mods directory through Android Storage Access Framework.
- Copy imported mods into that directory, replacing a same-named file.
- Open PojavLauncher from AeroBlock.

Requires Android 8.0+ and PojavLauncher installed separately. The selected profile needs a compatible Fabric or Forge loader. This manages Java Edition mods; it does not install Minecraft, provide game files, or support Bedrock add-ons.

Build with Gradle 8.7 and JDK 17: `cd mobile/android && gradle assembleDebug`. APK: `app/build/outputs/apk/debug/app-debug.apk`.
