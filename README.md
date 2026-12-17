# MG Reg — الإصدار 0.10.1

نسخة متكاملة جاهزة للبناء عبر **GitHub Actions** مع توافق واسع من **Android 6 (API 23) إلى Android 16 (API 36)**.

## جديد الإصدار 0.10.1
- إضافة وحدة `DailyEntryFragment` المتكاملة لإدخال القيود اليومية (دخل/قبض أو مصروف/صرف، العنوان، المبلغ الأساسي، التصنيف، الملاحظات، وحساب الرصيد الجاري تلقائياً).
- اختيار تاريخ القيد عبر `DatePickerDialog` وتحديث العرض الفوري.
- قائمة داخلية للبنود الفرعية (`RecyclerView`) مع نافذة إضافة/تعديل وحذف البنود الفرعية ودمجها في الرصيد الجاري.
- قائمة داخلية للتذكيرات المتعددة (`RecyclerView` + `AlarmManager`) مع تحديد التاريخ والوقت لكل تذكير، مفتاح تفعيل/إيقاف وحذف، وفحوصات أذونات `POST_NOTIFICATIONS` (Android 13+) و `SCHEDULE_EXACT_ALARM` (Android 12+).
- مستقبل التذكيرات `ReminderReceiver` مع إنشاء قناة الإشعارات وعرض الإشعارات وأيقونة متجهة مدمجة (`R.drawable.ic_mg_reminder`).

## هيكل المشروع
```text
Mg-Reg-0.10.1/
├── .github/
│   └── workflows/
│       └── android.yml
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       └── main/
│           ├── AndroidManifest.xml
│           ├── java/com/mgreg/app/
│           │   ├── MainActivity.java
│           │   ├── receiver/ReminderReceiver.java
│           │   └── ui/daily/DailyEntryFragment.java
│           └── res/
│               ├── drawable/
│               │   └── ic_mg_reminder.xml
│               ├── layout/
│               │   ├── activity_main.xml
│               │   ├── dialog_sub_item.xml
│               │   ├── fragment_daily_entry.xml
│               │   ├── item_reminder_entry.xml
│               │   └── item_sub_entry.xml
│               └── values/
│                   └── strings.xml
├── gradle/
│   └── wrapper/
│       └── gradle-wrapper.properties
├── build.gradle.kts
├── gradle.properties
├── gradlew
└── settings.gradle.kts
```
