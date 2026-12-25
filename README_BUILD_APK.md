# Himu Ai Printer — Android APK Project

This project wraps the **Himu Ai Printer** web app into a real Android WebView APK with native Android `PrintManager`, USB OTG, Bluetooth, and Wi-Fi Direct bridge hooks.

## Option 1: Build APK in Android Studio (PC)
1. Extract this ZIP folder.
2. Copy the compiled web app `dist/` files (from `npm run build`) into:
   `app/src/main/assets/www/`
3. Open this folder in **Android Studio**.
4. Wait for Gradle Sync to finish.
5. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
6. Transfer `app/build/outputs/apk/debug/app-debug.apk` to your phone and install it!

## Option 2: Build APK Automatically on GitHub (No PC Android Studio Needed)
1. Upload this extracted project to a new GitHub repository (including your `dist/` files inside `app/src/main/assets/www/`).
2. Open the **Actions** tab on GitHub and run **Build Himu Ai Printer APK**.
3. Download **Himu-Ai-Printer-APK** (`app-debug.apk`) directly to your Android phone and install it.

## Bangla Guide (বাংলা নির্দেশিকা)
১. এই ZIP ফাইলটি Extract করুন।
২. ওয়েব অ্যাপের `dist/` ফোল্ডারের সব ফাইল `app/src/main/assets/www/` ফোল্ডারে রাখুন।
৩. Android Studio-তে ফোল্ডারটি Open করে **Build → Build APK(s)** ক্লিক করলে আসল **Himu Ai Printer (.apk)** তৈরি হয়ে যাবে।
৪. কম্পিউটার না থাকলে GitHub-এ আপলোড করে **Actions** ট্যাব থেকেও অটোমেটিক APK ডাউনলোড করতে পারবেন।
