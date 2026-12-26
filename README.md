# SNAPFRAME Photoboo

SNAPFRAME is a clean, native Android photo-booth application built with Kotlin, Jetpack Compose, CameraX, and AndroidX.

The supplied SNAPFRAME mark is used on the welcome screen and as the launcher icon. Its external black matte is transparent; the dark burgundy artwork is preserved.

## Features

- Ten local built-in template layouts
- Custom JPG/PNG frame import
- First-pass photo-opening detection with manual editor controls
- CameraX live preview, front/rear camera switching, countdown, retakes, and gallery import
- Individual photo replacement
- Local custom-template metadata and artwork storage
- High-quality JPEG composition export to `Pictures/SnapFrame`
- Offline operation

## Build

```sh
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
