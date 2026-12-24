# repo-map — Anjaz (إنجاز)

## Quick index (ميزة → ملف → ابحث بـ)
- ثيم → ui/theme؛ مكوّنات → ui/components (`GlassNavBar`، `SchemaForm`)
- الرئيسية → ui/home → `HomeViewModel`؛ المهام → ui/tasks → `TasksViewModel`، `NewTaskSheet`؛ التنقل → ui/nav → `AnjazRoot`
- المنطق المحلي → data/ (`TaskRepository`، `DashboardRepository`، `DemoSeeder`)؛ اختبار ذاتي → core/SelfTest
- الخلفية → backend/firebase (القواعد + اختباراتها) و backend/worker (المسارات في `route` داخل src/index.js، الصلاحيات في policy.js، التصعيد cron.js، النسخ backup.js)
- الدخول → cloud/AuthRepository؛ المزامنة → sync/ (`SyncEngine`، `FirestoreRemoteStore`، `SyncWorker`، `ApiClient`)

## Features (v0.8.0)
- SOS: ui/sos؛ محادثة: ui/chat (SyncEngine.listenRoom).
- حسابات: data/AccountsRepository → ui/accounts؛ دليل: ui/directory؛ حول: ui/about/AboutCard؛ README: brand/tools/make_readme_assets.py.
- Room v10: Migrations 1→10 (9→10 squares.parentId)؛ سابقاً 1→9 (8→9 tasks.createdByName، users.campId، messages.senderName، rooms.memberNames)؛ PdfLayout منفصل لأن PdfDocument لا يعمل تحت Robolectric.
- وسائط: media/{MediaRepository، VoiceRecorder، MediaTransport}؛ Worker جسر مؤقت media.js؛ واجهة ui/chat/MediaUi.
- صوت→نص: stt/{WhisperModel، Transcriber، AudioPcm، SttViewModel}؛ AAR يُنزَّل ببصمة (fetchSherpa). فيديو: media/VideoCompressor.
- تنظيف: sync/CleanupWorker (يومي، MediaRepository.cleanOrphans)؛ ما الجديد: ui/about/Changelog؛ حالة فارغة: components/EmptyState؛ النشر: docs/DEPLOY.md.
- v0.8.0: خريطة ui/map؛ متكررة ui/templates؛ مكالمات `CallManager`؛ قفل `AppLock`؛ بحث ui/search؛ صور TaskPhotos.
- حجم: splits.abi؛ version.json فيه apks/sizes.
- v0.8.3: مكتبات onnx/sherpa/webrtc خارج الـ APK (excludes في gradle) → pack/`NativePacks` (يُنزَّل من release packs-v1، SHA-256، `PackPrefetchWorker` على Wi-Fi)؛ إن غيّرت هذه المكتبات ارفع PACK_ID/PACK_TAG وbuild.yml؛ الرئيسية: ui/home/HomeShortcuts (`MapCard`،`PlacesRow`).
- v0.15.0: نطاق مدير المربع الرئيسي `Profile.subSquares`/`leadsSquare` (client) + `isSquareLead`/`parentOf` (rules) + `leadsSquare` (Worker policy)؛ تفاصيل المهمة ui/tasks/`TaskDetailHost` فوق الشل عبر `TasksViewModel.openTask`؛ شارات `ChatSeen` و`TasksViewModel.fresh`؛ `MenuGroup`؛ `PasswordDialog`؛ `CrashLog`؛ `minutes()` ساعة حيّة.
- حركة: ui/motion (حزمة compose-ui-motion) + components/`Entrance`، `AnimatedNumber`، `SkeletonList`. التفاعل المميّز: `ApprovalStamp` (حلقة الشعار تكتمل عند الاعتماد).
- اختبار الشاشات: test/`ScreensTest` + `World` يرسم الشاشات الحقيقية (عادي/خط كبير/داكن)؛ `SHOTS_DIR=/tmp/shots ./gradlew testDebugUnitTest --tests '*ScreensTest'` يحفظها PNG.
- ui_audit قبل/بعد 0.15.0: شاشات بلا حركة 16→13 (الأداة لا تعدّ `rememberEntrance`)، حزمة الحركة غير موجودة→موجودة، ارتفاعات ثابتة 12→11، spinner 7→7 (داخل أزرار/تقدّم فعلي).
- v0.14.0: مربعات فرعية `squares.parentId` + `domain/SquareTree` (مستوى واحد، اليتيم يبقى رئيسياً، SquareTreeTest)؛ الإحصائيات والتوزيع على الرئيسية؛ `convertRegionToSquare(intoSquare)`؛ `DirectoryRepository.NO_PARENT`.
- v0.13.0: رؤية المهام `FirestoreRemoteStore.tasks` (union) + `TaskRepository.canAssignTo`؛ قارئ/منفّذ في القواعد `taskReader`/`executor`؛ جهات الاتصال `users` (union) + `ChatListViewModel.directoryGroups`؛ أسماء الغرف `encodeNames`؛ التوزيع ui/distribute + `Weights.allocate` (أكبر الباقي، WeightsTest)؛ إشعارات notify.js تذكر المرسِل.
- v0.12.0: الدليل `RegionSection`؛ نقل/تحويل `convertRegionToSquare`؛ `FormAlert`؛ كلمة مرور حرة `Username.authPassword` (لاحقة #anjaz للأقصر من 6).
- v0.11.0: إحصائيات ui/stats؛ أقسام المهام `TaskCategory`؛ `FitText`+حد الخط 1.3 في AnjazTheme؛ `Plural`؛ حذف سلة فعلي Worker trash.js؛ حذف الرسالة `unsend`.
- v0.10.0: تكليف `TaskRepository.createBatch`+`TaskTarget`؛ ui/tasks/`TaskTargetPicker`؛ سلة ui/trash+`Trash`؛ حذف ناعم deletedAt (حذف نهائي=EXPIRED=1)؛ تنظيف CleanupWorker.
- v0.9.0: صوت `VoiceBubble`/`HoldToRecord`؛ تنزيلات `DownloadCenter`؛ مزامنة `SyncSheet`.
- تحديث ذاتي: update/؛ build.yml ينشر Release+version.json؛ versionCode=VERSION_CODE*10000+BUILD_NUMBER.

## Decisions
- كل شيء مجاني وبلا بطاقة: Firebase Spark (Auth + Firestore + FCM) + Cloudflare Workers/D1/Cron. السبب: قرار ساجد.
- هوية: حلقة+مربع أخضر، #102E52/#24C27D (brand/، build_brand.py). Storage/Functions تحتاج Blaze فالبديل Worker+D1.
- العزل بين المناطق في Firestore Rules + تحقق Worker بالتوكن، لا في الواجهة.
- minSdk 24؛ targetSdk 36.

## Solved bugs (never reintroduce)
- رسالة صوتية فاشلة (Worker غير منشور) كانت توقف الصندوق الصادر كله؛ الإصلاح: SyncEngine.pushPending يتجاوز الفاشل ويكمل (تتوقف الجولة فقط عند انقطاع الشبكة)، وFAILED + إعادة إرسال/حذف بالضغط المطول.
- قاعدة readBy في رسائل المحادثة كانت تسمح بإضافة معرّف مستخدم آخر؛ السبب أن الشرط يفحص الحجم فقط. الإصلاح: المقارنة بالاتحاد الدقيق `readBy ∪ {uid}` + اختبار.
- الإنشاء يدفع الحالة الأولية (NEW/OPEN) وعمليات الحالة تدفع الحالة المسجلة في الحمولة؛ دفع الحالة الحالية محلياً كان يخالف القواعد ويُرفض (SyncEngineTest.offlineChain).
- Worker: تمرير `fetch` العام كخاصية (`this.fetch(...)`) يرمي Illegal invocation على Workers فقط؛ الحل `(...a) => fetch(...a)` (لم تلتقطه الاختبارات).

## Solved bugs (v0.15.0)
- هاتف مشترك: الخروج كان يُبقي `devices/{uid}` وقاعدة البيانات؛ الآن `DeviceTokens.forget` + `LocalData.wipe` عند تبدّل uid.
- مستمع Firestore كان يموت مع أول خطأ (`catch {}`) → `resilient()`؛ لا تُعِد `catch {}` فارغة.
- ضياع تأكيد الكتابة كان يظهر «مرفوضة»: `SyncEngine.landed` يقارن بالخادم قبل الحكم. مهلة الكتابة 25 ث (await بلا نت لا ينتهي).
- إرسال الصندوق بلا جلسة كان يحرق المحاولات → `pushPending` يتوقف بلا جلسة، وبـ Mutex.
- إشعار الخلفية يحمل kind/id لا route → `DeepLink.from`.
- الأوراق والحوارات لا ترث حدّ الخط من الثيم → `MainActivity.attachBaseContext`.
- لون نص `c.navy` على السطح غير مقروء في الداكن → `c.title` (إلا فوق خلفية فاتحة ثابتة مثل `HeaderChip`).

## Open issues
- Firebase والـ Worker منشوران ومجرّبان؛ التطبيق وتدفق التحديث لم يُجرَّبا على جهاز؛ لا Release قبل إضافة أسرار التوقيع (4) في GitHub.
- لم يُجرَّب على جهاز فعلي: المكالمات، FCM، البصمة، الموقع.

## Solved bugs (v0.13.0)
- المهمة لشخص لا تظهر لديه: كانت regionId/squareId للمرسِل → الآن نطاق المكلَّف.
- الميداني لا يرى مهام مربعه: الاستعلام كان assigneeId فقط → union مع مربع/مخيم غير مسندة.
- عنوان المحادثة باسم المستلم: room.name للطرف الآخر من جهة المنشئ → memberNames.

## النشر التلقائي للقواعد
- قواعد Firestore تُنشر تلقائياً: كل push إلى main يغيّر backend/worker أو firestore.rules يشغّل deploy-worker.yml (اختبار ← نشر Worker ← POST /v1/system/rules). الـ Worker ينشر النص المضمَّن `src/rules.generated.js` (من `npm run rules`) عبر Firebase Rules API بحساب الخدمة، ويتجاهل غير المتغيّر (hash في system/rules). الكرون الليلي يعيد المحاولة. اختبار يمنع اختلاف المضمَّن عن المصدر.
