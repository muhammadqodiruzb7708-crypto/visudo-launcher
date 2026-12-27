# Microsoft loginni yoqish

Buni faqat loyiha egasi qila oladi. Mojang arizani qo'lda ko'rib chiqadi, shuning uchun erta topshirgan ma'qul.

## Narxi

- Ilovani ro'yxatdan o'tkazish: bepul.
- Minecraft API arizasi: bepul, bir marta, butun launcher uchun.
- Lekin shaxsiy Microsoft akkaunt bilan ro'yxatdan o'tkazish uchun avval bepul Azure akkaunt ochiladi. Azure shaxsni tasdiqlash uchun bank kartasini so'raydi. "Pay-as-you-go" tarifiga o'tmang va hech qanday xizmat ochmang, bularning keragi yo'q.
- Karta bo'lmasa: tashkilotingizning (masalan, universitetning) Microsoft 365 akkaunti orqali ham ro'yxatdan o'tkazish mumkin, agar administrator bunga ruxsat bergan bo'lsa.
- O'yinchilar uchun kirish bepul, lekin ularda sotib olingan Minecraft: Java Edition bo'lishi kerak.

## Arizaning shartlari

- O'yin faqat akkaunt va litsenziya tekshirilgandan keyin ochilishi kerak. Oddiy yig'mada shunday, `-Pdemo=true` yig'masini tarqatmang.
- Nomda Mojang, Minecraft, Microsoft, Live, Xbox, Discord, Hypixel so'zlari bo'lmaydi.
- Tekshiruvchi loyihani ko'ra olishi kerak: repozitoriyni ochiq qiling yoki sayt havolasini bering.

## Tartibi

1. <https://portal.azure.com> ga kiring, **Microsoft Entra ID**, **App registrations**, **New registration**. "The ability to create applications outside of a directory has been deprecated" degan yozuv chiqsa, avval bepul Azure akkaunt oching.
2. Nomi: `Visudo Launcher`. Nomda "Minecraft" so'zini ishlatmang.
3. **Supported account types**: *Personal Microsoft accounts only*.
4. Ochilgach, **Authentication** bo'limida **Allow public client flows** ni **Yes** qiling. Client secret kerak emas.
5. Shu bo'limda **Add a platform**, **Mobile and desktop applications** ni tanlab, ikkita qaytish manzilini qo'shing: `http://localhost` (kompyuter) va `visudo://login` (telefon). Ularsiz bir bosishda kirish ishlamaydi, lekin "Kod bilan" usuli ishlaydi.
6. **Application (client) ID** va **Directory (tenant) ID** ni nusxa oling.
7. Minecraft API ruxsatini so'rang: <https://aka.ms/mce-reviewappid>. Izoh: <https://help.minecraft.net/hc/en-us/articles/16254801392141>. Javob bir necha kundan bir necha haftagacha kutiladi. Ruxsatsiz login oxirgi qadamda 403 beradi.
8. Client ID ni launcherda **Akkaunt**, kalit belgisi orqali yozing (shu qurilma uchun). Hamma yig'mada bo'lishi uchun `core/src/main/resources/dev/visudo/launcher/launcher.properties` faylidagi `microsoft.clientId=` qatoriga yozing. Bu raqam maxfiy emas.

Boshqa launcherlarning raqamini ishlatmang.

## Qanday ishlaydi

"Microsoft bilan kirish" brauzerda Microsoft'ning o'z sahifasini ochadi, parolni launcher ko'rmaydi. O'yinchi kirgach, brauzer launcherga o'zi qaytadi (PKCE bilan, javob faqat so'ragan launcherga yaraydi). Boshqa qurilmada kirish uchun "Kod bilan" bor. Tokenlar `account.json` faylida saqlanadi (Linux va macOS'da faqat egasi o'qiy oladi). Internet bo'lmasa, avval tekshirilgan akkaunt bilan yakka o'yin ochiladi.
