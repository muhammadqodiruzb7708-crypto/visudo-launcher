# Visudo Launcher

Minecraft: Java Edition uchun bepul launcher. Java 17+, libGDX. Windows, Linux, macOS va Android ([docs/ANDROID.md](docs/ANDROID.md)).

> Rasmiy Minecraft mahsuloti emas. Mojang yoki Microsoft tomonidan tasdiqlanmagan va ular bilan bog'liq emas.

## Nima qiladi

- **Bosh menyu**: osmonda qora tuynuk, oldinda sap-sariq dala, toshga sanchilgan qadimiy qilich. O'yinchi skameykada quyoni Patrick bilan o'tiradi; Patrickni bossangiz, ovoz chiqarib sakraydi va kuladi. Sahna soatga qarab o'zgaradi (tong, kun, shom, tun), personaj o'yinchining skinini kiyadi. Qora tuynukni bossangiz, portlash to'lqini va kuchli shamol dalani bosib o'tadi, keyin hammasi o'z holiga qaytadi. Uzoqda ba'zan kimdir turadi, qarasangiz yo'qoladi.
- **Ko'rinish**: osmon (qora tuynuk, yulduzlar, quyosh, oy, qutb yog'dusi yoki o'z rasmingiz), yer (dala, tepaliklar, tekis, qor, qum), o'rindiq (skameyka, kreslo, strim stoli, to'nka), havo (gulbarg, barg, qor, yomg'ir, tillaqo'ng'iz), rang va shisha tanlanadi. Quyon o'rniga mushuk, it, kapibara yoki g'oz bo'lishi mumkin, har birining ovozi va kayfiyati bor; ovoz o'rniga o'z MP3 yoki WAV faylingizni qo'ysangiz ham bo'ladi.
- **Ovoz**: har bir oynaning o'z musiqasi bor: dalada shamol, kunduzi qushlar, kechasi chirildoqlar, olamlarda organ, xonalarda gulxan, serverlarda uzoq signallar. Har bir sayyoraning o'z kuyi bor, u olamning raqamidan kelib chiqadi. Hammasi kodda yaratiladi, faqat Patrickning ovozi yozib olingan.
- **Olamlar**: quyosh sistemasi. Har bir olam o'z nomi bilan aylanadigan yer sayyorasi, bosilsa yaqinlashadi va ochiladi.
- **To'g'ridan-to'g'ri kirish**: "Davom etish", "Yangi olam" va "Serverga kirish" Minecraft menyusini ochmasdan ichkariga kiritadi, olamdan chiqilganda launcher qaytadi (1.20 va yangi versiyalar). O'yin yuklanayotganda sayyora yaqinlashadi, telefonda bulutlar orasidan tushasiz. Serverdan chiqilganda ham launcher qaytadi (Fabric yoki Quilt bilan, 1.14.4+). Olamdan chiqilganda o'yin oynasi darrov yo'qoladi, Minecraft menyusi ko'rinmaydi. Olam ochilgach, kamera osmondan tushib, personaj atrofida aylanadi va uning ko'ziga kiradi (Fabric yoki Quilt bilan, 1.14.4+).
- **Barcha versiyalar**: Mojang ro'yxatidan. Kerakli Java ham o'zi yuklanadi.
- **Yakka o'yin**: har bir dunyo yonida uning versiyasi turadi va u o'sha versiyada to'g'ridan-to'g'ri ochiladi (1.20 dan eski versiyalar o'z menyusida ochiladi). Yangiroq versiya tanlansa, dunyoning **nusxasi** ochiladi, aslisi o'zgarmaydi. Eskiroq versiya taklif qilinmaydi, chunki u dunyoni buzadi. Rasmiy launcherdagi dunyolar ham ko'rinadi.
- **Xonalar**: do'stlar guruhining umumiy olami. Hech kim uni ochiq ushlab turmaydi: birinchi kirgan o'yinchi olamni ochadi, qolganlar unga qo'shiladi, u chiqsa olam saqlanib keyingisiga o'tadi. O'yinchilar hech qanday mod qidirmaydi. Fayllar Visudo serverida turadi, o'yin esa o'yinchining o'z qurilmasida ishlaydi (1.20+).
- **LAN**: bir tarmoqdagi do'st olamini LAN'ga ochsa, u launcherda o'zi chiqadi. Visudo serveri ulansa, uzoqdagi o'yinchilarning LAN olamlari ham internet orqali ko'rinadi, kod bilan ham kirsa bo'ladi. Sozlamada olam kirishingiz bilan o'zi LAN'ga ochiladigan qilinadi. O'yinchi akkauntini o'yinning o'zi Mojang orqali tekshiradi.
- **Serverlar**: launcher serverdan versiyasini so'raydi, o'sha versiyani yuklaydi va kiritadi. Versiyani qo'lda ham belgilash mumkin.
- **Modlar, resurspaklar, shaderlar**: Modrinth'dan qidirish va o'rnatish, kerakli qo'shimcha modlari bilan. Fabric, Quilt, NeoForge va Forge; yuklovchi almashtirilsa, eski modlar o'chmaydi, chetga olib qo'yiladi. Yangilanishlar bir tugma bilan o'rnatiladi va qaytariladi. Boshqa saytdan olingan `.jar`/`.zip` fayl oynaga sudrab tashlanadi, telefonda "Fayldan qo'shish" tugmasi bor. Resurspak o'yin ochiq turganda ham qo'shiladi.
- **Tezlik**: "Tez rejim" har bir versiyaga tezlashtiruvchi modlarni o'zi qo'yadi, grafika to'plamlari bor. Telefonda o'yin FPS ni o'lchab, past bo'lsa tasvir aniqligini o'zi moslaydi va eslab qoladi.
- **Uzoq ufq**: Sozlamada 64-256 chunk tanlansa, launcher [Distant Horizons](https://modrinth.com/mod/distanthorizons) modini o'zi qo'yadi va sozlaydi. Uzoq joylar soddalashtirib chiziladi, lekin baribir videokarta va xotira so'raydi.
- **Tayyor to'plamlar**: Tez, Qulay, Chiroyli, Do'stlar bilan. O'rnatilgan modlarni boshqa versiyaga bir tugma bilan ko'chirish mumkin.
- **Do'st bilan ulashish**: o'rnatilgan modlar ro'yxati bitta havola bo'lib yuboriladi (versiya, yuklovchi va Modrinth raqamlari), do'st uni bir bosishda o'rnatadi. Fayllar do'stdan emas, Modrinth'dan olinadi.
- **Akkaunt**: Microsoft (to'liq o'yin; bitta bosishda Microsoft sahifasi ochiladi va o'zi qaytadi), Visudo (o'z ismi va skini) va offline (avval tekshirilgan akkaunt bilan internetsiz).
- **O'z skini**: PNG tanlanadi, menyudagi personaj uni kiyadi. O'yinda uni launcherning o'z qismi kiydiradi (Fabric va Quilt, 1.14.4+): modlar papkasida ham, ro'yxatida ham turmaydi, internetsiz ham ishlaydi. Forge, NeoForge va eskiroq versiyalarda [CustomSkinLoader](https://modrinth.com/mod/customskinloader) ishlatiladi. Visudo serveri ulansa, shu launcherdan kirgan boshqa o'yinchilar ham ko'radi.
- **Telefon tugmalari**: 8 xil joylashuv (shu jumladan Visudo MQAH), 7 xil ko'rinish, o'lcham va quyuqlik. O'yin ichida har bir tugmani alohida o'zgartirsa ham bo'ladi.
- **Tushunarli xatolar**: o'yin yiqilsa, sababi o'zbekcha aytiladi.

Har bir versiyaning o'z papkasi bor (`instances/<versiya>`), modlar va dunyolar aralashmaydi.

## Akkaunt

O'ynash uchun Minecraft sotib olingan Microsoft akkaunt kerak. Kirish uchun Microsoft ilova raqami va uning ruxsati kerak, raqam launcherning o'zida ham yoziladi (Akkaunt, kalit belgisi), tartibi [docs/MICROSOFT-LOGIN.md](docs/MICROSOFT-LOGIN.md) da. Akkaunt tekshirilmaguncha o'yin ochilmaydi. Litsenziyasiz o'ynash rejimi yo'q va qo'shilmaydi.

Visudo akkaunt o'yin litsenziyasini almashtirmaydi, u faqat ism va skin. Serveri `server` papkasida, bepul o'rnatish tartibi [docs/VISUDO-SERVER.md](docs/VISUDO-SERVER.md) da.

Faqat ishlab chiqish uchun: `-Pdemo=true` bilan yig'ilgan sinov nusxasi o'yinning rasmiy demosini akkauntsiz ochadi. Bunday nusxa tarqatilmaydi.

## Yig'ish

```
gradle build                 # testlar va desktop/build/dist/visudo-launcher-<versiya>.jar
gradle :desktop:run          # ishga tushirish
gradle :desktop:appImage     # ichida Java bor dastur (shu tizim uchun)
gradle :desktop:windowsSetup # VisudoLauncher-Setup.exe, istalgan tizimda yig'iladi (NSIS kerak)
gradle :desktop:linuxPackages # VisudoLauncher-x86_64.AppImage va visudo-launcher_amd64.deb (Linux'da, mksquashfs va dpkg-deb kerak)
gradle :android:assembleRelease     # .apk, Android SDK (ANDROID_HOME) va git kerak
gradle :core:smoke -Pdemo=true -Pgame=1.21.11   # haqiqiy o'yinni demo rejimida ochib ko'rish
```

Gradle 9.8+, JDK 21+. macOS'da `java -XstartOnFirstThread -jar ...`. Linux'da 1.12 va undan eski versiyalarga `xrandr` kerak.

Sozlamalar: `-Dvisudo.home=<papka>` ma'lumotlar joyi, `-Dvisudo.hour=20` sahna soati, `-Dvisudo.touch=true` telefon ko'rinishi.

## Tuzilishi

- `core`: o'yinni yuklash va ochish, dunyolar, serverlar, Modrinth, login. Ekranga bog'liq emas, testlari bor.
- `ui`: menyu, 3D sahna, ekranlar (libGDX). Sahna va skin kodda chizilgan, o'yindan hech narsa olinmagan. Logo egasiniki (`desktop/src/tools/logo`, matn ko'rinishida).
- `desktop`: Windows, Linux va macOS uchun ishga tushirish, belgi, Windows o'rnatuvchisi, Linux uchun AppImage va deb. Do'st yuborgan `visudo://` havolasi launcherni ochadi, launcher ochiq bo'lsa o'shaning o'ziga boradi.
- `mod`: o'yin ichidagi kichik modimiz, olamga kirish kamerasi, serverdan chiqqanda launcherga qaytish, olamni o'zi LAN'ga ochish, skinlar va FPS o'lchovi. U launcher papkasida (`parts`) turadi, mod yuklovchiga manzili aytiladi. Bitta fayl hamma versiyaga tushadi, o'yin kodi kerak emas. `core` uni o'z ichida olib yuradi.
- `server`: Visudo serveri (skinlar, uzoqdagi olamlar, xonalar, havola sahifalari), Cloudflare Worker (JavaScript). Testlari: `node --test` (shu papkada, Node 22+).
- `android`: telefon uchun ishga tushirish.
- `engine`: o'yinni telefonda ochadigan qism, Amethyst-Android asosida. Litsenziyasi alohida: LGPL-3.0 ([engine/README.md](engine/README.md)).

Protokol jadvali: [PrismarineJS/minecraft-data](https://github.com/PrismarineJS/minecraft-data) (MIT). Shriftlar: Pixelify Sans, Manrope (OFL). Belgilar: Lucide (ISC). Patrickning ovozini o'qish: JLayer (LGPL). AppImage boshlovchisi: [type2-runtime](https://github.com/AppImage/type2-runtime) (MIT).
