# AI lar uchun yo'riqnoma (ish boshlashdan OLDIN to'liq o'qing)

## Egasi nimani xohlaydi

- 100% bepul Minecraft launcher, Java'da. Android, Windows, Linux, macOS.
- Sodda menyu va oldida personaj. Server va dunyo versiyasi o'zi aniqlansin.
- Sifat sondan muhim. `TODO` va yarim kod qoldirilmaydi.

## Qoidalar

- Litsenziyani chetlab o'tadigan rejim qo'shilmaydi. Akkaunt tekshirilmaguncha o'yin ochilmaydi. Rasmiy demo faqat `-Pdemo=true` sinov yig'masida, u tarqatilmaydi.
- Visudo akkaunt faqat ism va skin: u o'yinni ochmaydi. Serverga parol, e-pochta yoki Microsoft tokeni yuborilmaydi; skin faqat Mojang tasdiqlagan Minecraft nomida ko'rsatiladi.
- Uzoqdan o'ynash (`Tunnel`) faqat baytlarni o'tkazadi. O'yinning akkaunt tekshiruvi o'chirilmaydi va aylanib o'tilmaydi.
- `mod` o'yin klasslarini faqat nom bilan topadi (reflection). Yangi versiyada nom o'zgarsa, mod jim o'chishi va o'yin odatdagidek ochilishi kerak.
- Xona fayllari boshqa o'yinchidan keladi: faqat `RoomFiles.allowed` dagi nomlar olinadi (datapack yo'q), har bo'lak SHA-256 bilan tekshiriladi. Xonadagi `lease` ham kalit, jurnalga yozilmaydi.
- Do'stlar ulanadigan port faqat o'yinning o'z jurnal satridan olinadi (`Arrival.SERVING`): chatdagi matn uni o'zgartira olmasligi kerak.
- Do'stdan kelgan to'plam havolasi ishonchsiz: undan faqat versiya, yuklovchi nomi va Modrinth raqamlari olinadi, nom va fayl manzillari Modrinth'dan so'raladi, o'rnatishdan oldin o'yinchidan so'raladi.
- Mojang rasmlari, logotipi, shriftlari, musiqasi va boshqa modlarning kodi olinmaydi.
- Egasining modi (`Owner`): kodi yoki undan olingan qiymat repozitoriyga, hujjatga, PR ga, jurnalga yozilmaydi; u faqat egasining kompyuterida, `~/.gradle/gradle.properties` dagi `visudoOwner` da. Mod faqat egasining o'z olamida yuklanadi: serverda, xonada va do'stlarga ochiq olamda hech qachon. Uni tekshiruvdan yashiradigan kod yozilmaydi.
- Boshqa o'yinchidan kelgan skin faqat 64x64 PNG, 64 KB gacha bo'lsa o'yinga beriladi (`Skins.checked`).
- Token va kalitlar repozitoriyga, jurnalga yoki xato matniga tushmaydi.
- `core` va `ui` Android 8 da ham ishlashi kerak: `java.net.http`, AWT, Swing va yangi Java metodlari ishlatilmaydi. Regex'da `}` belgisi `\\}` deb yoziladi, Android aks holda xato beradi.
- Amethyst-Android kodi repozitoriyga ko'chirilmaydi, o'zgarish `engine/patches` ga yoziladi (LGPL-3.0, `engine/README.md`).
- Internetdan kelgan fayl nomi faqat `FileTools.inside` yoki `FileTools.fileName` orqali ishlatiladi.
- O'yinchining dunyosi hech qachon joyida yangi versiyaga o'tkazilmaydi, avval nusxa olinadi.

## Ish tartibi

1. `AGENTS.md`, `TASKS.md`, `AI-HANDOFF.md` ni o'qing, ochiq pull requestlarni ko'ring.
2. `ai/<vazifa>` branchida draft pull request oching. Bir PR = bitta vazifa.
3. `gradle build` o'tsin, `server` ga tegsangiz `node --test` ham. Ishga tushirishga tegsangiz, `gradle :core:smoke -Pdemo=true` bilan haqiqiy o'yinda tekshiring.
4. `AI-HANDOFF.md` boshiga yozing: nima qilindi, nima tekshirilmadi.
5. `main` ga o'zingiz merge qilmang va force push qilmang. Egasi tasdiqlaydi.
