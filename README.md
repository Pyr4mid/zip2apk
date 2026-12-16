# zip2apk

مكتبة شخصية لتجميع مشاريعك البرمجية في مكان واحد على تليفونك.

- تخزين محلي بالكامل: كل ملف ZIP بيتحفظ في مجلد التطبيق، والبيانات في ملف JSON محلي. مفيش سيرفر ومفيش إنترنت.
- إضافة مشروع: اسم، وصف مختصر، نوع (Android Studio / Sketchware / Web / Python / Flutter / Java / أخرى)، صورة اختيارية، وملف ZIP.
- بحث بالاسم، تصفية بالنوع، ترتيب بالأحدث/الأقدم/الاسم، عرض الحجم وتاريخ الإضافة.
- تفاصيل المشروع: تنزيل ملف ZIP الأصلي، تعديل البيانات، حذف المشروع وملفاته.
- نسخة احتياطية: تصدير المكتبة كلها في ملف ZIP واحد، واستعادتها في أي وقت.

## التحميل

آخر إصدار: صفحة Releases في نفس المستودع (`zip2apk-<version>.apk`).

## البناء

المشروع Gradle عادي (Java، AndroidX، Material 3):

```
gradle assembleRelease
```

أو ارفع الملفات على GitHub وشغّل الـworkflow: بيبني APK موقّع وينشره في Releases تلقائيًا.

- `compileSdk 33`، `minSdk 21`، `targetSdk 33`.
- النسخة في `gradle.properties` (`VERSION_CODE` / `VERSION_NAME`) — زوّد `VERSION_CODE` مع كل بناء.
- التوقيع: `keystore/zip2apk.jks` + `keystore/keystore.properties`. المفتاح ده لازم يفضل معاك، لأن التحديثات لازم تتوقّع بنفس المفتاح.
