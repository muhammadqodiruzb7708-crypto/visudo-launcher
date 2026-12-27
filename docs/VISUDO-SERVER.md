# Visudo serverini ochish

Bu server to'rt ishni qiladi:

1. **Skin**: o'yinchining skinini boshqa Visudo o'yinchilariga ko'rsatadi.
2. **Uzoqdagi do'stlar**: LAN'ga ochilgan olamni internet orqali boshqa Visudo o'yinchilariga ulab beradi. Bir Wi-Fi shart emas, routerda port ochish ham shart emas.
3. **Xonalar**: guruhning umumiy olamini saqlaydi va kirgan o'yinchiga beradi. O'yin bu serverda ishlamaydi, uni birinchi kirgan o'yinchining qurilmasi yuritadi.
4. **To'plam havolasi**: do'stga yuborilgan modlar ro'yxati messenjerda bosiladigan `https` havola bo'ladi (`/set` sahifasi launcherni ochadi). Ro'yxat `#` dan keyin turadi, serverga yetib bormaydi.

Usiz ham launcher ishlaydi: to'plam nusxalanadigan matn bo'lib yuboriladi, skinni o'yinchining o'zi ko'radi, LAN esa bir Wi-Fi ichida qoladi.

Cloudflare'ning **bepul** tarifida ishlaydi. Pullik tarifga o'tmang, kerak emas. Ro'yxatdan o'tishda karta so'ralsa, to'xtang va shu yerga yozing: boshqa joy topiladi.

## Tartibi (telefon brauzerida ham bo'ladi)

1. <https://dash.cloudflare.com/sign-up> da bepul akkaunt oching.
2. **Workers & Pages** → **Create application** → **Import a repository** (GitHub'ni ulang) → `visudo-launcher`.
3. Sozlamalarda: **Project name** `visudo`, **Root directory** (yoki Path) `server`, **Deploy command** `npx wrangler deploy`. Build command bo'sh qoladi. Fayllar hali `main` da bo'lmasa, **Production branch** ga `ai/launcher-core` yozing.
4. **Deploy**. Baza ham, o'yin ulagichi ham `server/wrangler.toml` bo'yicha o'zi yaratiladi.
5. Manzil `https://visudo.<nom>.workers.dev` ko'rinishida bo'ladi. Uni brauzerda ochsangiz, `Bunday manzil yo'q` degan javob chiqishi kerak: server ishlayapti.
6. Shu manzilni launcherda **Xonalar** yoki **Sozlash → Ulanishlar** orqali yozing (shu qurilma uchun). Do'stlaringiz yozib o'tirmasligi uchun uni `core/src/main/resources/dev/visudo/launcher/launcher.properties` faylidagi `visudo.server=` qatoriga yozing va launcherni qayta yig'ing. Manzil maxfiy emas.

Jadvallar birinchi so'rovda o'zi yaratiladi. Cloudflare menyusidagi nomlar o'zgarib turadi; boshqacha chiqsa, ekran rasmini yuboring.

## Bepul tarif qancha yetadi

Kuniga 100 000 so'rov, WebSocket xabarlari 20 tasi 1 so'rov hisoblanadi (Durable Objects narxlari sahifasi). O'yinchi va olam orasida sekundiga taxminan 50 ta xabar o'tadi, bu hisobda uzoqdan o'ynash kuniga jami **10 soatcha** (masalan, 5 kishi 2 soatdan). Bu hisob, o'lchov emas. Chegaradan oshsa, uzoqdagi o'yin ertangi kungacha to'xtaydi (UTC 00:00), pul yechilmaydi.

## Xonalar qancha joy oladi

Bitta xona siqilgan holda 400 MB gacha, bepul tarifda hammasiga 5 GB. Yangi olam 10-20 MB. Har safar faqat o'zgargan 1 MB li bo'laklar yuriladi. O'yinchi chiqqanda telefoni o'chib qolsa, olam unda qoladi va launcher keyingi ochilganda yuboriladi; 4 daqiqa ichida yuborilmasa, xona boshqalarga eski holatidan ochiladi va u o'ynagan nusxa o'zining Olamlar ro'yxatida qoladi.

## Nima saqlanadi

Xona uchun: nomi, versiyasi, ochgan o'yinchi va olam fayllari. Xonani ochgan o'yinchi uni butunlay o'chira oladi.

Ism, skin rasmi, tasdiqlangan Minecraft nomi va kalitning SHA-256 xeshi. Ochiq olam uchun: nomi, versiyasi va o'yinchilar soni, u yopilgach o'chadi. Parol, e-pochta va Microsoft tokeni serverga kelmaydi. IP manzil faqat xesh ko'rinishida, ko'pi bilan bir kun (soxta akkauntlarni cheklash uchun). O'yinning o'z xabarlari serverdan o'tadi, lekin saqlanmaydi. O'yinchi akkauntini launcherdan butunlay o'chira oladi.

## Uzoqdagi olamga kim kira oladi

Olamni ochgan o'yinchi launcherda tanlaydi (Sozlash → "LAN'ga ochilgan olamni kim ko'radi"): hamma, faqat kod bilan yoki hech kim. Server faqat baytlarni o'tkazadi. O'yinchining akkauntini o'yinning o'zi Mojang orqali tekshiradi, bir uydagi LAN'da qanday bo'lsa, shunday.

## Nega skin faqat tasdiqlangan nomda ko'rinadi

Aks holda istalgan odam birovning nomiga yomon rasm qo'ya olardi. Tasdiqlash o'yin serverlari ishlatadigan usul bilan: o'yinchi Mojang'ga bizning tasodifiy so'z bilan "kirdim" deydi, server Mojang'dan so'raydi. Shuning uchun bu qism Microsoft login yoqilgandan keyin to'liq ishlaydi.

## Yomon skinni yoki olamni o'chirish

D1 bazasining **Console** bo'limida: `UPDATE accounts SET skin = NULL WHERE minecraft = 'Nom';` yoki `DELETE FROM worlds WHERE player = 'Nom';`

## Kompyuterda sinash

```
node server/local.mjs        # http://127.0.0.1:8787, faqat skinlar
npx wrangler dev             # server papkasida, hammasi
cd server && node --test
```

`launcher.properties` da `visudo.server=http://127.0.0.1:8787` qo'yilsa, launcher shu serverga ulanadi. Boshqa barcha manzillar `https` bo'lishi shart.
