# AeroBlock Mobile

Separate Android project built only from the `Only-mobile` branch.

## Implemented
- Modrinth mod search.
- CurseForge mod search using an API key supplied by the user at runtime.
- Download Java mod JARs and copy them into a folder selected with Android's Storage Access Framework.
- No PojavLauncher or other external launcher is started.

## Not implemented
This is not yet a complete Minecraft launcher. The desktop Freya game runtime has not been ported to Android, so this APK does not install or launch Minecraft Java Edition. Bedrock/Pocket runtime support is not implemented. CurseForge may not provide direct download URLs for every file.

## Build
JDK 17 and Gradle 8.7: `cd mobile/android && gradle assembleDebug`
