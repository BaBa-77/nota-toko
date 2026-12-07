[app]
title = Nota Toko
package.name = notatoko
package.domain = org.notatoko

source.dir = .
# Hanya kode yang dimasukkan ke APK (database dan kunci tidak ikut)
source.include_exts = py,kv

version = 0.1
requirements = python3,sqlite3,kivy

orientation = portrait
fullscreen = 0

# API 34 untuk pemasangan APK langsung. Play Store butuh 36.
android.api = 34
android.build_tools_version = 34.0.0
android.minapi = 24
android.archs = arm64-v8a, armeabi-v7a
android.accept_sdk_license = True

android.keystore = %(HOME)s/.android/debug.keystore
android.keystore_passwd = android
android.keyalias = androiddebugkey
android.keyalias_passwd = android

[buildozer]
log_level = 2
warn_on_root = 1
