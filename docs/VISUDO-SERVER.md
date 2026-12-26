# Visudo skin serverini ochish

Bu server o'yinchining skinini boshqa Visudo o'yinchilariga ko'rsatadi. Usiz ham launcher ishlaydi, faqat skinni o'yinchining o'zi ko'radi.

Cloudflare Workers va D1 ning **bepul** tarifida ishlaydi (kuniga 100 000 so'rov). Pullik tarifga o'tmang, kerak emas. Ro'yxatdan o'tishda karta so'ralsa, to'xtang va shu yerga yozing: boshqa joy topiladi.

## Tartibi (telefon brauzerida ham bo'ladi)

1. <https://dash.cloudflare.com/sign-up> da bepul akkaunt oching.
2. **Workers & Pages** → **Create application** → **Start with Hello World!** → **Get started**. Nomi: `visudo`. **Deploy**.
3. **D1 SQL database** → **Create Database**. Nomi: `visudo`. **Create**.
4. **Workers & Pages** → `visudo` → **Bindings** → **Add binding** → **D1 database**. **Variable name**: `DB` (katta harflar bilan), baza: `visudo`. **Add binding**.
5. `visudo` Worker'ida **Edit code** (`</>`) ni bosing. Ichidagi hamma narsani o'chirib, o'rniga `server/worker.js` faylining to'liq matnini qo'ying. Saqlang va **Deploy** qiling.
6. Manzil `https://visudo.<nom>.workers.dev` ko'rinishida bo'ladi. Uni brauzerda ochsangiz, `Bunday manzil yo'q` degan javob chiqishi kerak: server ishlayapti.
7. Shu manzilni `core/src/main/resources/dev/visudo/launcher/launcher.properties` faylidagi `visudo.server=` qatoriga yozing va launcherni qayta yig'ing. Manzil maxfiy emas.

Jadvallar birinchi so'rovda o'zi yaratiladi.

## Nima saqlanadi

Ism, skin rasmi, tasdiqlangan Minecraft nomi va kalitning SHA-256 xeshi. Parol, e-pochta va Microsoft tokeni serverga kelmaydi. IP manzil faqat xesh ko'rinishida, ko'pi bilan bir kun (soxta akkauntlarni cheklash uchun). O'yinchi akkauntini launcherdan butunlay o'chira oladi.

## Nega skin faqat tasdiqlangan nomda ko'rinadi

Aks holda istalgan odam birovning nomiga yomon rasm qo'ya olardi. Tasdiqlash o'yin serverlari ishlatadigan usul bilan: o'yinchi Mojang'ga bizning tasodifiy so'z bilan "kirdim" deydi, server Mojang'dan so'raydi. Shuning uchun bu qism Microsoft login yoqilgandan keyin to'liq ishlaydi.

## Yomon skinni o'chirish

D1 bazasining **Console** bo'limida: `UPDATE accounts SET skin = NULL WHERE minecraft = 'Nom';`

## Kompyuterda sinash

```
node server/local.mjs        # http://127.0.0.1:8787
cd server && node --test
```

`launcher.properties` da `visudo.server=http://127.0.0.1:8787` qo'yilsa, launcher shu serverga ulanadi. Boshqa barcha manzillar `https` bo'lishi shart.
