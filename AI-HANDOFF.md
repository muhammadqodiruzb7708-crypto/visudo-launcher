# Ish jurnali

Yangi yozuv tepaga qo'shiladi.

## Claude, `ai/launcher-core`, 2026-12-25

Launcherning birinchi ishlaydigan ko'rinishi: `core`, `ui`, `desktop`.

Linux'da, virtual ekranda (dasturiy OpenGL) haqiqiy o'yin bilan tekshirildi, hammasi demo rejimida:

- 26.4.1, 1.21.11, 1.16.5 va 1.8.9 yuklandi va ochildi.
- 26.4.1 Fabric va Fabric API bilan ochildi, launcher menyusidan o'rnatib.
- 26.4.1 dunyosi menyusiz, to'g'ridan-to'g'ri ochildi, versiyasi `level.dat` dan to'g'ri o'qildi.
- O'yin ochiq turganda o'rnatilgan resurspak o'yin ro'yxatida o'zi chiqdi.
- Server versiyasini aniqlash: soxta server bilan (1.21.4).
- Barcha ekranlar ko'rib chiqildi. Ichida Java bor dastur ishga tushdi.

**Tekshirilmadi:**

- Microsoft login: ilova raqami yo'q, kod biror marta ham haqiqiy akkaunt bilan ishlamagan.
- Haqiqiy serverga kirish va yakka dunyoni launcher tugmasi bilan ochish: akkaunt kerak.
- Windows va macOS: hali yig'ilmagan ham. `docs/ci-build.yml` ni `.github/workflows/build.yml` ga ko'chirish kerak, ulagichda bunga ruxsat yo'q edi.
- Haqiqiy videokarta, shaderlar (Iris), fayl sudrab tashlash.
- Internetdagi server va DNS SRV: bu muhitdan faqat https ochiq edi.
