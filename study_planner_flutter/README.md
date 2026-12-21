# Study Planner Flutter Dashboard

This is a separate Flutter companion app for Study Planner Lite.

It shows:
- Progress summary
- Due today / overdue counts
- Pomodoro timer

The Android Study Planner app launches this app with the button **Open Flutter Dashboard** and passes task stats to it.

## Package

```text
com.example.study_planner_flutter
```

## Run

The Android platform files are already generated in this folder.

Get packages:

```powershell
cd D:\Projects\StudyPlanner\study_planner_flutter
flutter pub get
```

Run on an emulator or device:

```powershell
flutter run
```

Build a debug APK:

```powershell
flutter build apk --debug
```

Install the APK on the same device as Study Planner Lite:

```powershell
adb install -r build\app\outputs\flutter-apk\app-debug.apk
```

## Android launch

The main Android app launches this package:

```text
com.example.study_planner_flutter
```

and passes these extras:

```text
total_tasks
completed_tasks
pending_tasks
due_today_tasks
overdue_tasks
```

The Flutter `MainActivity` reads those extras and sends them to Dart through the `study_planner/stats` method channel.

The dashboard refreshes when:
- **Open Flutter Dashboard** is pressed again while the Flutter app is already open.
- The Flutter app is resumed after switching back from the Android app.

If the Flutter app is not installed, the Android app shows:

```text
Flutter dashboard app is not installed.
```
