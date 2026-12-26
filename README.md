# Clicker Legends — Android Studio project

A native Kotlin + Jetpack Compose clicker game.

## Included gameplay
- Tap-to-earn crystal button
- Five upgrade tracks with escalating prices
- Passive coins per second
- Pet egg hatching with rarity tiers and permanent earning bonuses
- Rebirth system with permanent +50% earning multiplier
- Four progression worlds/milestones
- Daily reward
- Offline earnings (25% of passive production, capped at 8 hours)
- Local save using Android SharedPreferences

## Open and run
1. Download and unzip `ClickerLegends.zip`.
2. Open Android Studio.
3. Choose **Open**, then select the `ClickerLegends` folder (the one containing `settings.gradle.kts`).
4. Allow Gradle sync to finish. Internet is needed the first time so Gradle can download Android/Kotlin dependencies.
5. Connect an Android phone with USB debugging enabled, or create an emulator.
6. Press **Run ▶**.

## Build an APK
In Android Studio, choose **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
The debug APK is usually created at `app/build/outputs/apk/debug/app-debug.apk`.

## Requirements
- Android Studio with JDK 17
- Android SDK platform 35
- Minimum Android version: Android 6.0 (API 23)

The project is source code, not a prebuilt APK. Android Studio builds the installable APK on your computer.
