# StreamDelay

Android app for comparing internet stream audio with TV audio delay.

## Recording duration choices

The measurement recording duration choices are exactly 5, 8, 10, 15, and 30 seconds. The selected value is used as the actual capture duration (no extra 20-second extension).

## Channel playlists

Import channel lists in M3U, CFG, TXT, or XML formats.

## Saved audio library

Use “Add audio file to app” to copy an audio file into the app's private storage. The copy remains available after closing and reopening the app. Open “Saved audio files / play / delete” to play, replace, or delete a saved file. Replacing a file updates the saved copy in place.

## Build

Open this project in Android Studio or use the included GitHub Actions workflow to build the debug APK.


## التعديلات الأخيرة
- زر واحد لفتح قائمة الصوتيات بصيغ M3U وCFG وTXT وXML.
- زر لحفظ القائمة المستوردة داخل التطبيق، واسترجاعها تلقائياً بعد إعادة فتح التطبيق.
- زر لحذف القائمة المحفوظة من التطبيق.
- مدد التسجيل الفعلية: 10 و15 و25 و30 ثانية؛ مدة التسجيل تساوي الخيار المحدد دون إضافة 20 ثانية.
- زر لحفظ إعدادات التطبيق، مع حفظ تلقائي عند مغادرة التطبيق. يتم حفظ رابط البث ومدة التسجيل المختارة.
