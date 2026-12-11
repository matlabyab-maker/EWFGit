# راهنمای فارسی InWorking — نسخه 2.4

## هدف و سیاست هزینه
این پروژه یک مرورگر اندرویدی همراه با پل هوش مصنوعی Cloudflare است.
اتصال هوش مصنوعی فقط از Cloudflare Workers AI انجام می‌شود.
هیچ OpenAI API، کلید OpenAI، سرویس جایگزین پولی، ارتقای خودکار طرح یا پرداخت خودکار در کد وجود ندارد.

**شرط استفاده رایگان:** حساب Cloudflare باید روی Workers Free باقی بماند. سهمیه رسمی Workers AI در طرح Free برابر ۱۰٬۰۰۰ Neurons در روز است و در ساعت ۰۰:۰۰ UTC بازنشانی می‌شود. پس از مصرف سهمیه، درخواست‌ها در طرح Free با خطا متوقف می‌شوند؛ پروژه هیچ تلاش خودکاری برای رفتن به طرح Paid انجام نمی‌دهد. از ارتقای طرح یا افزودن روش پرداخت برای این پروژه خودداری کنید.

## مدل‌های فعال
- دستیار متنی: `@cf/google/gemma-4-26b-a4b-it`
- تحلیل تصویر: `@cf/meta/llama-3.2-11b-vision-instruct`

مدل Gemma 4 در فهرست مدل‌های قابل استفاده Workers AI قرار دارد. مدل Vision در اولین استفاده نیازمند پذیرش مجوز Meta است.

## فایل‌های اصلی
- برنامه اندروید: `app/src/main/java/MainActivity.kt`
- Worker: `cloudflare-worker/src/index.js`
- تنظیمات Worker: `cloudflare-worker/wrangler.toml`
- گردش ساخت اندروید: `.github/workflows/android.yml`

## راه‌اندازی Cloudflare
1. در Workers & Pages یک Worker با نام `inworking-bridge` بسازید یا همان Worker موجود را باز کنید.
2. محتوای کامل `cloudflare-worker/src/index.js` را در ویرایشگر Worker قرار دهید.
3. در Settings → Bindings یک Workers AI binding با نام دقیق `AI` اضافه کنید.
4. در Settings → Variables and Secrets یک Secret با نام `APP_ACCESS_TOKEN` بسازید. این رمز اتصال برنامه است.
5. در برنامه، نشانی HTTPS Worker و مقدار `APP_ACCESS_TOKEN` را در Setup وارد و «ذخیره و آزمایش» را اجرا کنید.

### مدیریت اختیاری حساب Cloudflare
برای فهرست Workerها و مدیریت نام Secretها، دو مقدار زیر لازم است:
- Variable: `CLOUDFLARE_ACCOUNT_ID`
- Secret: `CLOUDFLARE_API_TOKEN`

اگر این دو مورد تنظیم نشوند، دستیار متنی و تحلیل تصویر همچنان قابل استفاده‌اند؛ فقط پنل مدیریت حساب غیرفعال می‌ماند. API Token را با حداقل مجوزهای موردنیاز بسازید و فقط به‌صورت Secret در تنظیمات خود Worker نگه دارید؛ هرگز آن را داخل برنامه یا APK وارد نکنید.

Secretهای اصلی `APP_ACCESS_TOKEN`، `CLOUDFLARE_API_TOKEN` و `CLOUDFLARE_ACCOUNT_ID` از پنل داخل برنامه محافظت شده‌اند و قابل حذف یا تغییر از آن پنل نیستند.

## مسیرهای Worker
- `GET /health` — آزمایش اتصال
- `POST /v1/assistant` — دستیار متنی
- `POST /v1/vision` — تحلیل تصویر
- `GET /v1/cloudflare/workers` — فهرست Workerهای حساب
- `GET /v1/cloudflare/secrets?script=NAME` — نمایش نام Secretها، نه مقدار آن‌ها
- `POST /v1/cloudflare/secrets` — افزودن Secret با تأیید کاربر
- `DELETE /v1/cloudflare/secrets?script=NAME&name=SECRET` — حذف Secret با تأیید کاربر

## مجوز تحلیل تصویر و پذیرش خودکار توافق Meta
مدل `@cf/meta/llama-3.2-11b-vision-instruct` ممکن است در نخستین اجرا خطای توافق‌نامه Meta (از جمله خطای 5016) بدهد. نسخه 2.4 Worker در صورت تشخیص این خطا، یک درخواست پذیرش با متن دقیق `agree` از مسیر API حساب Cloudflare می‌فرستد و سپس اجرای تحلیل تصویر را یک بار دیگر امتحان می‌کند.

برای این مرحله، دو مقدار باید در محیط Worker موجود باشند:
- `CLOUDFLARE_ACCOUNT_ID` به‌صورت Variable.
- `CLOUDFLARE_API_TOKEN` به‌صورت Secret با دسترسی لازم برای اجرای مدل Workers AI در حساب.

`APP_ACCESS_TOKEN` همچنان برای احراز هویت درخواست‌های برنامه لازم است. هیچ‌یک از مقدارهای محرمانه را در برنامه Android یا فایل‌های پروژه قرار ندهید. اگر مقادیر لازم برای پذیرش خودکار موجود نباشند یا API درخواست را رد کند، خطا در پاسخ Worker گزارش می‌شود. این تغییر هیچ مسیر پولی یا ارتقای خودکار طرح اضافه نمی‌کند؛ حساب را روی Workers Free نگه دارید.

## دکمه‌های Cloudflare در برنامه
- `Creat Key` صفحه رسمی ساخت API Token را باز می‌کند.
- `Creat Action` صفحه Workers & Pages را باز می‌کند.
این دکمه‌ها فقط صفحه رسمی را باز می‌کنند و هیچ کلید، Worker، طرح پولی یا پرداختی را خودکار ایجاد نمی‌کنند.

## ساخت اندروید
پروژه از Java 17، Android Gradle Plugin 8.7.3، Kotlin Gradle Plugin 2.3.0 و Gradle 8.9 در GitHub Actions استفاده می‌کند. اجرای واقعی Build باید در GitHub Actions یا محیط دارای Android SDK تأیید شود.

## پیوندهای رسمی
- Workers AI pricing: https://developers.cloudflare.com/workers-ai/platform/pricing/
- Gemma 4 model: https://developers.cloudflare.com/workers-ai/models/gemma-4-26b-a4b-it/
- Llama Vision model: https://developers.cloudflare.com/workers-ai/models/llama-3.2-11b-vision-instruct/
