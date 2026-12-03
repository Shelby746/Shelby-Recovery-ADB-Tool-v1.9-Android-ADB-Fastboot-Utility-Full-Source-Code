# Keep USB / ADB protocol entry points reachable from the app shell.
-keep class com.shelby.adb.tool.core.** { *; }
-dontwarn org.jetbrains.annotations.**
