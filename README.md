# FolderSync

FolderSync is an Android application designed to synchronize local folders on your device using the powerful `rsync` utility.

## Features

- **Local Folder Synchronization**: Sync files between two local directories on your Android device.
- **Rsync Backend**: Utilizes a native `rsync` binary for efficient and reliable synchronization.
- **Comparison Modes**: Supports synchronization based on file size/timestamp or MD5 checksums (Hash).
- **Progress Tracking**: View real-time logs and progress of the synchronization process, and cancel a running sync.

## Usage notes

- **Storage permission**: Syncing requires "All files access" (`MANAGE_EXTERNAL_STORAGE`) on Android 11+, because rsync works on filesystem paths. Without it, Start Sync opens the permission screen instead of running rsync.
- **Rsync arguments**: The default arguments are `-av --progress`. Arguments are split like a shell command line: whitespace separates tokens, and single quotes (`'...'`), double quotes (`"..."`) and backslash escapes (`\ `) are supported, e.g. `--exclude="with space.txt"`. Unterminated quotes are rejected before rsync runs.
- **Deleting files**: Arguments containing `--delete` (or `--del`/`--delete-*`) ask for confirmation before running, since extra files in the destination are removed.
- **Path checks**: Source and destination must be different, non-overlapping folders. Destination inside source (or vice versa) is rejected because rsync would copy the destination into itself.
- **Rotation / background**: A running sync is owned by an application-wide manager, so rotating the device keeps the sync, log and progress visible. Only one sync runs at a time; use Cancel to stop it.
- **Bundled rsync binary**: `app/src/main/jniLibs/<abi>/librsync.so` is a statically linked, prebuilt **rsync 3.2.0dev** (protocol 31, musl, GCC 8.x) for arm64-v8a, armeabi-v7a and x86. It is packaged as `lib*.so` so Android extracts it to the app's native library directory. It is a 2020 development snapshot; replacing it with a maintained rsync build (3.2.7+/3.4.x) with documented provenance is recommended. The library name `librsync.so` is only a packaging convention; it is the rsync executable, not the librsync library.

## Requirements

- **Android Version**: Android 7.0 (Nougat) / API Level 24 or higher.

## Building the Project

To build the project, you need the Android SDK (API 37 platform, build-tools 36.0.0) and JDK 17 installed. The project uses Gradle 9.9.4, Android Gradle Plugin 9.5.3 with built-in Kotlin, and compiles against `compileSdk`/`targetSdk` 37. You can build the debug APK and run the checks using the included Gradle wrapper:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The output APK will be located in `app/build/outputs/apk/debug/app-debug.apk`.

## License

This project is released into the public domain under the [Unlicense](https://unlicense.org/). See the `UNLICENSE` file for more details.
