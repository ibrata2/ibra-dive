# Ibra Dive

<img src="iOS/App/Assets.xcassets/AppIcon.appiconset/Icon.png" width="144" alt="Ibra Dive">

## [تنزيل آخر إصدار لكل الأجهزة](https://github.com/ibrata2/ibra-dive/releases/latest)

البحث عن تحديث يعرض رقم النسخة. للمستودع الخاص افتح آخر إصدار بحسابك على GitHub وقارن الرقم يدوياً.

## اختر نوع الجهاز

| الجهاز | النسخة التجريبية |
|---|---|
| موبايل آيفون | [مشروع iOS 27](iOS) يحتاج توقيع Apple |
| موبايل أندرويد | [Phone APK](Preview/Ibra-Dive-Android-Phone.apk) |
| تابلت أندرويد | [Tablet APK](Preview/Ibra-Dive-Android-Tablet.apk) |
| شاشة Android TV أو Google TV | [TV APK](Preview/Ibra-Dive-Android-TV.apk) |
| شاشة سيارة أندرويد مستقلة | [Car APK](Preview/Ibra-Dive-Android-Car.apk) 0.2 |
| تي في بوكس أندرويد | [Box APK](Preview/Ibra-Dive-Android-Box.apk) |
| أندرويد عام | [Universal APK](Preview/Ibra-Dive-Android-Universal.apk) |
| Windows x64 و ARM64 | [مشروع سطح المكتب](Desktop) |
| MacBook Intel و Apple Silicon | [مشروع سطح المكتب](Desktop) |

## شاشة السيارة 1.1.0

التشغيل دائماً افتراضياً ضمن قيود النظام. جرّب «وديني إلى الكرادة» مع تطبيق ملاحة متوافق. تجنّب استخدام الشاشة أثناء القيادة. عند تفعيل «التشغيل عند الوقوف فقط» يطلب التطبيق الموقع الدقيق ويقفل الأوامر لحين رصد سرعة أقل من 1.8 كم بالساعة لمدة خمس ثوانٍ. يتوقف عن التتبع عند مغادرة الواجهة. لا يؤكد GPS وضع ناقل الحركة أو الركن ولا يوقف تطبيقاً خارجياً بعد فتحه.

## أندرويد

اختر نسخة واحدة. الحزم تستخدم نفس الأوامر وتختلف بمعرّف التطبيق وتسمية الجهاز. النسخة العامة تخمّن الفئة من وضع النظام وحجم الشاشة. يلزم Android 5 أو أحدث مع دعم تثبيت APK. لا يشمل Android Auto أو أنظمة التلفزيون الأخرى. استخدم الأسهم وزر OK لاختيار تكلّم. يعتمد مايك الريموت على خدمة التعرف الصوتي بالنظام وقد يقتصر على مساعد الشركة. تتوفر الأزرار والكتابة عند غياب الخدمة.

جرّب «افتح يوتيوب»، «افتح الخرائط»، «افتح الإعدادات»، «واي فاي» أو «ابحث عن بغداد». يتطلب فتح الروابط تطبيقاً مناسباً. ملفات APK موقعة بمفتاح تجريبي غير منشور. قد يلزم حذف النسخة التجريبية قبل تثبيت إصدار بتوقيع آخر.

## Windows و macOS 1.1.0

فك الضغط وشغّل البرنامج. يفتح واجهة محلية في المتصفح الافتراضي. جرّب «افتح الحاسبة»، «افتح الملفات» أو «افتح المفكرة». استخدم زر إغلاق التطبيق لإنهاء الخدمة المحلية. تنتهي أيضاً بعد ثماني ساعات. النسخ تجريبية بدون توقيع ناشر أو توثيق Apple وقد يمنعها النظام.

خدمة الصوت على الكمبيوتر والموبايل قد ترسل الكلام إلى مزود التعرّف. تدعم الإصدارات الجديدة أوامر محددة فقط، ولا تشاهد الشاشة أو تتحكم داخل التطبيقات مثل مشروع الآيفون.

### Build

- Android requires Bash, JDK 17+, Android SDK 35 with build-tools 35.0.0, ImageMagick and zip. Set ANDROID_HOME and run `bash Android/build.sh`. Debug APKs appear in build/android/out.
- Desktop requires Go 1.24+ and Python 3. Run `python3 Desktop/package.py` to create four ZIPs in build/desktop. An internet-enabled speech service may be required at runtime.
- [Android preview checksums](Preview/SHA256SUMS).

## iPhone

نسخة إبراهيم روسم الخاصة من [Mobile Dive](https://github.com/PallavAg/mobile-dive) للتحكم بالآيفون بالصوت. تتضمن أيقونة وشاشة بدء ومعرّفات مستقلة وترجمة عربية جزئية لأزرار الجلسة والإعدادات.

## التشغيل

يتطلب البناء جهاز Mac وبيئة Xcode 27.3 وفريق توقيع يدعم Network Extensions. اتبع [خطوات البناء](Docs/Development.md) من جذر المستودع. احتفظنا باسم المشروع الداخلي MobileDive لضمان توافق أدوات البناء. معرّفات التطبيق والإضافات معدّلة مسبقاً.

على آيفون بنظام iOS 27 أو أحدث، ابدأ على شبكة موثوقة واختر Pair this iPhone ثم Check connection ثم Test one tap. تأكد من عمل الاقتران قبل تسجيل الدخول. مشاركة الشاشة قد تشمل الإشعارات والمعلومات الحساسة. أوقف المشاركة قبل فتح بيانات خاصة.

## Provenance

Independent source build based on PallavAg/mobile-dive at bef38f141ced1b81f2e3dc215d571140e64e5d50. Changes cover branding, app and extension identifiers, links, Arabic strings and matching tests. No signed build or device verification yet. ChatGPT integration is unofficial and requires eligible access. The original [guide](UPSTREAM.md), website files and TestFlight links describe the upstream product only.

See [LICENSE](LICENSE) and [NOTICE](NOTICE) for licensing and third-party credits.
