# engine: o'yinni telefonda ochadigan qism

Bu modul [Amethyst-Android](https://github.com/AngelAuraMC/Amethyst-Android) (PojavLauncher davomchisi) asosida ishlaydi. Mualliflari: AngelAuraMC, PojavLauncherTeam va hissa qo'shganlar. Litsenziyasi **LGPL-3.0** (`LICENSE`), shu papkadagi o'zgarishlar ham shu litsenziyada.

Kodi bu yerga ko'chirilmagan. Yig'ish paytida (`fetchUpstream`, `prepareEngine`):

1. Manbasi `1.1.7` tegidan olinadi, commit raqami tekshiriladi.
2. Unga `patches/` dagi o'zgarishlar qo'llanadi.
3. Native kutubxonalar (LWJGL, MobileGlues, Zink, SDL, OpenAL va boshqalar) o'sha tegning rasmiy `Amethyst.apk` faylidan olinadi, SHA-256 si tekshiriladi. Shu sabab Android NDK kerak emas.
4. Kerakli qismlari tanlab olinadi. O'yin ustidagi tugmalarni `core` dagi `Controls` tuzadi va har bir tanlov alohida faylga yoziladi.

Boshqa launcherning o'z ekranlari, akkaunt va yuklab olish qismi yig'ilmaydi: bularni bizning `core` va `ui` qiladi.

## Bizning o'zgarishlar

- Fayllar ilovaning yopiq papkasida: `files/launcher` (bizniki) va `files/engine` (dvigatelniki).
- O'yin argumentlarini `core` tayyorlaydi (`LaunchPlan.arguments`), dvigatel LWJGL, Java va grafikani qo'shadi. Token faqat `Intent` ichida o'tadi, faylga va jurnalga yozilmaydi.
- O'yin alohida jarayonda (`:game`) ochiladi. Yiqilsa, menyu joyida qoladi va sababini aytadi.
- Tugmaga sig'magan so'z kichikroq yoziladi (`ControlButton`).
- `src/main/java` dagi `Engine`, `GameStart`, `GameActivity`, `Companion`, `LogShare` bizniki. `Companion` launcherning o'yin yonida ishlaydigan qismi uchun eshik.

## O'zgartirish yoki almashtirish

LGPL talab qilganidek, istalgan odam bu qismni o'zgartirib, ilovani qayta yig'a oladi: `patches/` ga yangi patch qo'shing yoki `build.gradle` dagi teg, commit va SHA-256 ni almashtiring, keyin `gradle :android:assembleRelease`.

Android uchun Java [AngelAuraMC/angelauramc-openjdk-build](https://github.com/AngelAuraMC/angelauramc-openjdk-build) dan (GPL-2.0, Classpath Exception) o'yin birinchi marta ochilganda telefonga yuklanadi.
