# Ibra Dive

<img src="iOS/App/Assets.xcassets/AppIcon.appiconset/Icon.png" width="144" alt="Ibra Dive">

نسخة إبراهيم روسم الخاصة من [Mobile Dive](https://github.com/PallavAg/mobile-dive) للتحكم بالآيفون بالصوت. تتضمن أيقونة وشاشة بدء ومعرّفات مستقلة وترجمة عربية جزئية لأزرار الجلسة والإعدادات.

## التشغيل

يتطلب البناء جهاز Mac وبيئة Xcode 27.3 وفريق توقيع يدعم Network Extensions. اتبع [خطوات البناء](Docs/Development.md) من جذر المستودع. احتفظنا باسم المشروع الداخلي MobileDive لضمان توافق أدوات البناء. معرّفات التطبيق والإضافات معدّلة مسبقاً.

على آيفون بنظام iOS 27 أو أحدث، ابدأ على شبكة موثوقة واختر Pair this iPhone ثم Check connection ثم Test one tap. تأكد من عمل الاقتران قبل تسجيل الدخول. مشاركة الشاشة قد تشمل الإشعارات والمعلومات الحساسة. أوقف المشاركة قبل فتح بيانات خاصة.

## Provenance

Independent source build based on PallavAg/mobile-dive at bef38f141ced1b81f2e3dc215d571140e64e5d50. Changes cover branding, app and extension identifiers, links, Arabic strings and matching tests. No signed build or device verification yet. ChatGPT integration is unofficial and requires eligible access. The original [guide](UPSTREAM.md), website files and TestFlight links describe the upstream product only.

See [LICENSE](LICENSE) and [NOTICE](NOTICE) for licensing and third-party credits.
