# Android

**Hozir bor:** `android` moduli. Menyu, serverlar va Modrinth telefonda ishlaydi (Android 8 va yangirog'i). O'yinning o'zi ishga tushmaydi, launcher buni ochiq aytadi.

## O'yinni ishga tushirish rejasi

`core` va `ui` shu maqsadda ekran va tizimdan ajratilgan: menyu, dunyolar, serverlar va Modrinth qismi Android'da qayta yozilmaydi. Qiyin joyi o'yinning o'zi: Minecraft Java Android'da ishlashi uchun quyidagilar kerak.

1. Android uchun yig'ilgan Java (8, 17, 21, 25), har bir protsessor turi uchun.
2. Android uchun LWJGL. Diqqat: 26.4 GLFW o'rniga SDL kutubxonasini ishlatadi, eski versiyalar esa GLFW'ni.
3. OpenGL'ni OpenGL ES'ga aylantiradigan qatlam (gl4es, MobileGlues va shunga o'xshash).
4. Ekrandagi tugmalar: harakat, sakrash, inventar.

Bularni noldan yozish oylab ish. Tayyor ochiq loyiha bor: [Amethyst-Android](https://github.com/AngelAuraMC/Amethyst-Android), PojavLauncher davomchisi. PojavLauncher LGPL-3.0 litsenziyasida. Taklif: uning ishga tushirish qismini alohida modul qilib ulash, menyu o'zimizniki bo'lib qoladi.

Shartlar: litsenziya talablarini bajarish (manba kodi va mualliflar ko'rsatiladi), har bir qismning litsenziyasini alohida tekshirish.

Birinchi qadam: 1.21.11 ni ishga tushirish. Ikkinchi: 26.x va eski versiyalar.

`core` da Android uchun almashtiriladigan joylar: `Os` (papkalar, xotira), `JavaRuntimes` (Java manbasi), `GameSession` (jarayon o'rniga ichki ishga tushirish).

## Eslatma

Sinov `.apk` si yig'ilgan kompyuterning debug kaliti bilan imzolanadi. Boshqa kompyuterda yig'ilgani ustiga o'rnatilmaydi, avval eskisini o'chirish kerak. Haqiqiy chiqarish uchun egasi o'z kalitini yaratadi va uni repozitoriyga qo'ymaydi.
