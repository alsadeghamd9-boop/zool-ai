# زول (zool-ai)

تطبيق أندرويد عربي أولاً (RTL) للمحادثة مع الذكاء الاصطناعي، مع متصفح مدمج لموقع Hugging Face.
الباكدج: `com.kgsoft.zoolai` — الإصدار: `1.0.0` (versionCode 1).

## المشروع الأصلي والترخيص

- المشروع الأساسي: [HOE-Team/OpenDroidChat](https://github.com/HOE-Team/OpenDroidChat) — رخصة **MIT**.
- ملف الترخيص الأصلي محفوظ كما هو في [`LICENSE`](LICENSE) (Copyright (c) 2025 HOE-Team).
- أُعيدت كتابة واجهة التطبيق وطبقة البيانات والاتصال بالعربية مع الحفاظ على أفكار OpenDroidChat
  (اتصال متوافق مع OpenAI، تشفير المفتاح عبر Android Keystore، تخزين الإعدادات في DataStore،
  وضع الثيمات). بعض الأكواد مشتقة مباشرة من OpenDroidChat، مثل `data/KeyStoreCrypto.kt`.

### لماذا OpenDroidChat؟

| المشروع | الرخصة | النتيجة |
|---|---|---|
| HOE-Team/OpenDroidChat | MIT | **مختار**: Kotlin + Compose، خفيف، يدعم مزوّدي LLM وسجل محادثات محلي |
| Msr7799/chat-ui-kotlin | لا يوجد ملف ترخيص (الـ README يدّعي MIT) | مستبعد: الرخصة غير مؤكدة |
| adityavardhansharma/EchoFlow | MIT | مناسب لكنه ضخم (نحو 98MB) وأكثر من المطلوب |
| rikkahub/rikkahub | AGPL-3.0 | مستبعد: AGPL ممنوع في المتطلبات |
| tk85457/LocalMind | MIT | مستبعد: يشغّل النماذج محلياً بدون مفاتيح API |

## الميزات

- **محادثة ذكاء اصطناعي عربية RTL** مع ردود متدفقة (streaming) وإمكانية إيقاف التوليد.
- **المستخدم يضع مفتاحه بنفسه** من شاشة الإعدادات: توكن Hugging Face أو مفتاح Google Gemini.
  لا توجد أي مفاتيح مبرمجة داخل التطبيق، والمفتاح يُخزَّن مشفّراً (AES-256-GCM عبر Android Keystore).
- **مزوّدان**: Hugging Face Router و Google Gemini (كلاهما عبر بروتوكول متوافق مع OpenAI)،
  مع اسم نموذج قابل للتعديل واقتراحات جاهزة.
- **متصفح Hugging Face**: شاشة WebView تفتح `https://huggingface.co` مع شريط عنوان،
  الرئيسية، إعادة التحميل، وزر الرجوع للتنقل داخل الصفحات.
- **حفظ المحادثات محلياً عبر Room**: قائمة محادثات، محادثة جديدة، حذف (مع تأكيد)، واستكمال أي محادثة سابقة.
- **Material 3** مع ثيم فاتح وغامق وحسب النظام.
- شعار بسيط (فقاعة محادثة مع بريق) وأيقونة تكيّفية.

## الصلاحيات والخصوصية

- `INTERNET` فقط. لا صلاحيات تخزين، ولا تثبيت تطبيقات، ولا ميكروفون، ولا كاميرا.
- `allowBackup="false"` — لا نسخ احتياطي تلقائي للبيانات.
- لا يوجد تتبّع ولا تحديث ذاتي ولا اتصال بأي خادم غير المزوّد الذي يختاره المستخدم وموقع Hugging Face.
- المحادثات تُحفظ في قاعدة بيانات Room داخل مساحة التطبيق الخاصة فقط.

## بناء APK

المتطلبات: JDK 17 و Android SDK (Platform 35، Build-Tools 35.0.0).

```bash
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleRelease
```

الناتج: `app/build/outputs/apk/release/app-release.apk`.

نسخة جاهزة للتثبيت موجودة في [`releases/zool-ai-1.0.0-release.apk`](releases/zool-ai-1.0.0-release.apk).

> ملاحظة: إذا لم يكن الملف `gradle/wrapper/gradle-wrapper.jar` موجوداً (مثلاً عند استنساخ الريبو من GitHub)،
> شغّل `gradle wrapper --gradle-version 8.9` مرة واحدة أو افتح المشروع في Android Studio.

> ملاحظة: الـ APK الحالي موقّع بمفتاح debug الخاص بـ Android حتى يُثبَّت مباشرة على الأجهزة.
> قبل الرفع إلى Google Play أنشئ مفتاحك الخاص (`keystore`) واستخدمه في `signingConfigs`.

## بنية المشروع

```
app/src/main/java/com/kgsoft/zoolai/
  MainActivity.kt          نقطة الدخول، التنقل بين الشاشات الثلاث، فرض اتجاه RTL
  data/AppSettings.kt      إعدادات DataStore + المزوّدون
  data/KeyStoreCrypto.kt   تشفير المفتاح (مشتق من OpenDroidChat)
  data/ChatDatabase.kt     Room: المحادثات والرسائل
  network/ChatApi.kt       OkHttp + تدفق SSE من مزوّدي OpenAI-compatible
  ui/ChatViewModel.kt      حالة المحادثة، الإرسال، الإيقاف، الحذف
  ui/ChatScreen.kt         شاشة المحادثة + درج قائمة المحادثات
  ui/BrowserScreen.kt      متصفح Hugging Face (WebView)
  ui/SettingsScreen.kt     المفتاح، النموذج، التعليمات، المظهر
```

## الترخيص

MIT — راجع ملف [`LICENSE`](LICENSE).
