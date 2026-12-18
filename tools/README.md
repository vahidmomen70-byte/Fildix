# صدور لایسنس آفلاین FIELDIX

ابزار `issue_license.py` کد فعال‌سازی را به‌صورت آفلاین و با امضای RSA/SHA-256 صادر می‌کند. کلید خصوصی هرگز نباید داخل APK، پروژه اندروید یا مخزن GitHub قرار گیرد.

## پیش‌نیاز
Python 3.9 یا بالاتر و بسته `cryptography`:

```bash
python -m pip install cryptography
```

## لایسنس یک‌دستگاهی دائمی

1. FIELDIX را روی دستگاه نصب کنید.
2. وارد «مدیریت لایسنس» شوید و شناسه دستگاه را کپی کنید.
3. روی رایانه صادرکننده اجرا کنید:

```bash
python tools/issue_license.py --private-key /secure/path/FIELDIX_PRIVATE_SIGNING_KEY.pem --device-id "DEVICE_ID" --edition "Professional" --perpetual
```

## لایسنس چنددستگاهی

برای هر دستگاه، گزینه `--device-id` را یک بار تکرار کنید. همه دستگاه‌های مجاز از یک کد لایسنس مشترک استفاده می‌کنند:

```bash
python tools/issue_license.py --private-key /secure/path/FIELDIX_PRIVATE_SIGNING_KEY.pem --device-id "DEVICE_ID_1" --device-id "DEVICE_ID_2" --device-id "DEVICE_ID_3" --edition "Company" --perpetual
```

## لایسنس مدت‌دار

برای نمونه، صدور لایسنس ۳۰روزه:

```bash
python tools/issue_license.py --private-key /secure/path/FIELDIX_PRIVATE_SIGNING_KEY.pem --device-id "DEVICE_ID" --edition "Trial" --expires-days 30
```

کد یک‌خطی خروجی را در بخش فعال‌سازی FIELDIX وارد کنید. اعتبارسنجی امضا، محصول، شناسه(های) دستگاه و تاریخ انقضا در خود برنامه و بدون اینترنت انجام می‌شود.

## نکات امنیتی و محدودیت‌ها

- کلید خصوصی صادرشده در این پروژه با AES-256 رمزگذاری شده است. هنگام اجرای ابزار، عبارت عبور آن به‌صورت مخفی پرسیده می‌شود. کلید و عبارت عبور را جدا از هم، در مکان امن و آفلاین نگهداری کنید.
- این نسخه از لایسنس‌های تک‌دستگاهی قدیمی نیز پشتیبانی می‌کند.
- شناسه دستگاه بر پایه Android ANDROID_ID با محدوده برنامه ساخته می‌شود؛ بازنشانی کارخانه، تغییر پروفایل اندروید یا تغییر هویت امضای برنامه ممکن است به صدور لایسنس جایگزین نیاز داشته باشد.
- لایسنس مدت‌دار آفلاین به ساعت دستگاه متکی است؛ ابطال از راه دور و مقابله قطعی با تغییر ساعت در این معماری وجود ندارد.
- کلید خصوصی این پروژه با کلید عمومی فعلی تعبیه‌شده در FIELDIX متناظر است. هرگز فایل کلید خصوصی یا عبارت عبور آن را در GitHub بارگذاری نکنید.

## Plans (monthly, quarterly, yearly)
Use `--plan` to issue a code with a standard validity period:

```
python3 tools/issue_license.py --private-key /secure/FIELDIX_PRIVATE_SIGNING_KEY.pem --device-id <DEVICE_ID> --plan monthly
python3 tools/issue_license.py --private-key /secure/FIELDIX_PRIVATE_SIGNING_KEY.pem --device-id <DEVICE_ID> --plan quarterly
python3 tools/issue_license.py --private-key /secure/FIELDIX_PRIVATE_SIGNING_KEY.pem --device-id <DEVICE_ID> --plan semiannual
python3 tools/issue_license.py --private-key /secure/FIELDIX_PRIVATE_SIGNING_KEY.pem --device-id <DEVICE_ID> --plan yearly
```

- monthly = 30 days, quarterly = 90 days, yearly = 365 days.
- The edition label is set automatically (Monthly, Quarterly, Semiannual, Yearly).
- The user sends their device ID (shown on the license screen) and the plan they want; you issue the code.
