# Ish jurnali

Yangi yozuv tepaga qo'shiladi.

## Claude, `ai/launcher-core`, 2026-12-26, 0.10.0

- **Ko'rinish**: `Look` (core) tanlovlar, `LookView` oynasi, `LauncherApp.dress()` hammasini qo'llaydi. Hayvonlar `Pet` dan: `Patrick` va `Critter`; ovozlari `Voices` da kod bilan yasaladi, o'yinchining fayli `Clip` orqali (4 s gacha). Osmonlar `OpenSky`, o'rindiqlar `Furniture`. Tanish anime qahramonlari chizilmagan va mem yozuvlari olinmagan (huquqi boshqalarniki), o'rniga "O'z rasmim" va o'z ovozi bor.
- **Portlash**: tuynuk bosilganda `u_blast` to'lqini o'tni yotqizadi, somon uchadi, `Ambience` da bo'ron ko'tariladi, 3 s atrofida hammasi qaytadi.
- **Tez chiqish**: `Way.leave()` olamdan chiqishda oynani darrov yashiradi, o'yin orqada saqlab yopiladi; `Launcher.settle()` keyingi o'yindan oldin shuni kutadi. Telefonda `LeavingView`.
- **Uzoq ufq**: `Horizon` Distant Horizons'ni qo'yadi va bir marta sozlaydi, o'yinchi o'yinda o'zgartirgani qoladi.
- **Skinlar**: `EntryMod` o'rnida `Inside`: `visudo-entry.jar` endi `<ildiz>/parts` da, yuklovchiga `-Dfabric.addMods` / `-Dloader.addMods` bilan aytiladi. `Skins` skinni fayldan (o'ziniki) yoki Visudo serveridan (boshqalarniki, `cache/skins` da qoladi) oladi, `Wardrobe` kiydiradi: 1.20.1 gacha rasm xaritasi, 1.20.2+ `PlayerSkin` yozuvi (plash saqlanadi), 26.4+ `ExternalTextureProvider`. Launcher o'zi qo'ygan CustomSkinLoader'ni olib tashlaydi (o'yinchi qo'yganiga tegmaydi). `SkinPicture` eski 64x32 skinni o'giradi.
- **Egasining modi**: `Owner`. Yig'ishda `visudoOwner` (Gradle xossasi) berilmasa, bu qism umuman yo'q. Qoidalari `AGENTS.md` da.

Tekshirildi (Linux, demo, haqiqiy o'yin): o'z skini 1.20.1, 1.21.1, 1.21.11, 26.4.1 da va serverdan kelgan ingichka qo'lli skin 1.21.11 da ekranda ko'rindi. Chiqish: oyna 118-140 ms da yo'qoldi, dastur 0.9-1.3 s da yopildi (to'rttala versiya). Egasining modi 1.21.11 da `parts` dan yuklandi. Android 11 emulyatorida menyu, Ko'rinish oynasi va kod oynasi ishladi.

Olamga kirish: `MetaspaceSize` 0.5-0.8 s berdi, boshqa Java bayroqlari, C2ME va ScalableLux aniq foyda bermadi (23 s dan, videokartasiz 2 yadroda).

**Tekshirilmadi:** haqiqiy telefon, Windows va macOS; hayvon ovozlari quloq bilan; Distant Horizons'ning FPS i haqiqiy videokartada; Quilt'da `loader.addMods`; ikki o'yinchi bir-birining skinini ko'rishi (ikkita akkaunt kerak); GitHub'dan yangilanishning o'zi (sinovda javob soxta edi, bu yerdan GitHub API yopiq).

## Claude, `ai/launcher-core`, 2026-12-26, 0.9.0

- **Yo'qolgan ovoz** (egasi telefonda ko'rgan: Patrickning ovozi qo'shilgach musiqa va shamol yo'qolgan). Emulyatorda takrorlanmadi. Shubhali joylar olib tashlandi: Patrick endi alohida `SoundPool` orqali emas, `Ambience` ning o'zi ichida yangraydi (mp3 ni JLayer o'qiydi); telefonda `PhoneSpeaker` libGDX'nikining o'rnida, karnay olib qo'yilsa (naushnik, qo'ng'iroq) sezadi va 1.5 s dan keyin qayta ochadi; libGDX'niki shunda abadiy kutib qolar edi. O'yinchining o'z musiqasi yangrasa, menyu jim bo'lmaydi, faqat tabiat ovozi qoladi.
- `Ambience.Place`: har bir oynaning akkordlari, cholg'usi, ritmi va shovqinlari. Yangi oyna qo'shilsa, `View.place()` ni bering. Sayyora kuyi `Ambience.sing` da, urug'i `Space.Planet.seed`. Kuylar o'zimizniki, hech qaysi film yoki o'yin musiqasidan olinmasin.
- `Sky`: tuynuk qaytadan yozildi. Nur 46 qadamda egiladi (Schwarzschild), disk shundan o'zi chiqadi. Oldingi xatolar: diskning o'rtasida siniq, bir tomoni kesilgan, halqa bilan nur orasida kir bo'shliq, 1000 soniyada sakrash, qora shar ustida uchib yuradigan donalar.
- `desktop`: `Single` (bitta papkada bitta launcher, ikkinchisi havolani birinchisiga beradi; port va kalit `open.txt` da, faqat egasi o'qiydi), `linux.gradle`, `LinuxDesktop` (AppImage o'zini dasturlar menyusiga yozadi).

Tekshirildi: Android 11 emulyatorida ovoz kanali Patrick 6 marta bosilgach, orqaga o'tib qaytgach va ekran o'chib yongach ishladi. Har bir oynaning ovozi WAV da tahlil qilindi. AppImage va deb Ubuntu 24.04 da ochildi, AppImage'dan haqiqiy o'yin (demo, 26.4.1) olamgacha bordi, havola ochiq launcherga yetdi. Exe Wine'da o'rnatildi, `visudo://` ro'yxatga yozildi va ishladi. Kutubxonalar glibc 2.17 dan yangisini so'ramaydi.

**Tekshirilmadi:** haqiqiy telefonda ovoz, ovozning o'zi quloq bilan (men eshitolmayman), haqiqiy Windows, boshqa Linux distributivlari, Wayland, kuchsiz telefonda yangi tuynukning FPS i.

## Claude, `ai/launcher-core`, 2026-12-26, 0.8.0

- **Xonalar**: `Rooms` (server bilan gaplashadi, `rooms.json`), `RoomFiles` (olamni 1 MB li bo'laklarga bo'ladi, faqat o'zgarganini yuboradi), `Launcher.enterRoom/hostRoom/saveRooms`, `RoomsView`. Serverda `Room` Durable Object: `lease` olgan o'yinchigina yozadi, qolganlar `guest` bo'lib `Tunnel` orqali kiradi. Olam `saves/visudo-room-<kod>` da, Olamlar ro'yxatida ko'rinmaydi. Berishdan oldin `level.dat` dan `Player` va `singleplayer_uuid` olib tashlanadi (`Nbt.strip`, qolgan baytlar o'zgarmaydi), shunda keyingi o'yinchi avvalgisining narsalari bilan uyg'onmaydi.
- `mod`: `Lan` olamni o'zi LAN'ga ochadi (`lan=true`). 26.3+ da `publishServer` boshqa parametr oladi, ikkalasi ham bor.
- **Kirish**: `MicrosoftLogin.page/finish` brauzer orqali (authorization code + PKCE). Kompyuterda javob `http://localhost:<port>` ga, telefonda `visudo://login` ga keladi. Savol `login.json` da turadi, launcher yopilib qolsa ham ishlaydi. Kod usuli qoldi. Ilova raqami va server manzili launcherda yoziladi (`Settings.clientId`, `Settings.server`).
- **Patrick**: 4 xil yuz, qo'rqib sakraydi, keyin kuladi. Ovozi egasi bergan yozuvning boshidan.
- **Topilgan xatolar**: 26.3 dan boshlab o'yin jurnalga "Published LAN server on port" yozadi, eski "Started serving on" emas, shuning uchun uzoqdagi LAN u yerda ishlamas edi. Yana: port satri chatdan ham o'qilar edi, mehmon uni boshqa portga burishi mumkin edi. Endi faqat o'yinning o'z satri olinadi.

Tekshirildi (Linux, demo, haqiqiy o'yin, workerd): xona 1.20.1, 1.21.1, 1.21.11, 26.4.1 da ochildi va o'zi LAN'ga chiqdi; 1.21.1 va 26.4.1 da olam bir launcherdan ikkinchisiga va qaytib o'tdi, o'yinchining joyi saqlandi; ikkinchi launcher tunnel orqali server javobini oldi; o'yin majburan yopilganda olam keyin yuborildi; boshqa o'yinchi olib qo'ygan holatda nusxa qoldi. Kirish soxta Microsoft/Xbox/Mojang serveri bilan sinaldi. `node --test` 6/6. Android 11 emulyatorida: taklif havolasi, xonalar ro'yxati, bir bosishda login.microsoftonline.com ochilishi va qaytish.

**Tekshirilmadi:** ikki o'yinchi bitta xonada birga (ikkita akkaunt kerak), haqiqiy Microsoft kirishi, haqiqiy Cloudflare, telefonda xona olamining o'zi.

## Claude, `ai/launcher-core`, 2026-12-26, 0.7.0

- Ovoz: `Ambience` (32 kHz, hammasi kodda: 8 akkord, qo'ng'iroqlar, shamol, tuynukka tushish shovqini, fazodagi guvillash) va `Sound` (o'z oqimi, jim turganda karnayni bo'shatadi). O'yin ko'ringanda, launcher orqaga o'tganda va o'yinchining o'z musiqasi yangrayotganda jim. `Settings.sound` foizda, bosh menyuda tugmasi bor.
- `mod` endi uchta ish qiladi, qaysi birini launcher `visudo-entry.properties` ga yozadi (`Wishes`): `flight` kirish kamerasi, `back` serverdan chiqqanda o'yinni o'zi yopish (`Way`, o'yinning `tick` iga ulanadi), `pace` yurganda har 5 soniyada `[Visudo] pace <fps>` yozish. Server uzib qo'ysa, sababi ko'rsatilgan oyna turadi, undan keyin yopiladi.
- `Sharpness` (core): tasvir aniqligini tanlaydi. O'rtacha 35 FPS dan past bo'lsa 15% pasaytiradi, FPS 8% oshmasa qaytaradi va shu o'yinda boshqa tegmaydi. `GameCompanion` uni telefonda qo'llaydi (`Engine.sharpness`), har versiya uchun eslab qoladi. Faqat "Avto" da.
- `ModSet`: `visudo://set/<versiya>/<yuklovchi>/<id.id.id>`. Server ochilgan bo'lsa, `https://.../set#...` sahifasi launcherni ochadi. Android `visudo://` havolasini va ulashilgan matnni qabul qiladi (`LauncherApp.received`). Fayldan qo'shilgan modlar va skin modi kirmaydi.

Tekshirildi (Linux, demo, haqiqiy o'yin): 1.20.1, 1.21.1, 1.21.11 va 26.4.1 da `back` yoqilganda olamdan chiqib bosh menyu ko'ringan zahoti o'yin o'zi, tartibli yopildi (1-3 s), `pace` FPS ni yozdi. Demo serverga kirmaydi, shuning uchun bu bir kishilik olamda sinaldi; server ro'yxati va "uzildi" oynasi yo'li faqat nomlar bo'yicha tekshirilgan. To'plam: 1.21.1 dan havola olinib, bo'sh papkaga 6 mod, resurspak va shader o'rnatildi, noto'g'ri havolalar rad etildi. `node --test` 5/5. Ovoz WAV faylga yozib tahlil qilindi (buzilish yo'q, -18 LUFS, bitta yadroning 0.5%).

Android 11 emulyatorida: `visudo://` havolasi ilova yopiq turganda ham to'plam oynasini ochdi va o'rnatdi, telefonga mos kelmaydigan Sodium tashlab ketildi; "Do'stga yuborish" oynasi chiqdi; ovoz kanali ishladi va boshqa oyna ochilganda bo'shadi. O'yin yuklanayotganda jurnalga sinov FPS qatorlari qo'yildi: tasvir 1280x720 dan 924x520 ga tushdi, foyda bo'lmagach 1088x612 ga qaytdi, qiymat saqlandi.

**Tekshirilmadi:** haqiqiy serverdan chiqish (akkaunt kerak), haqiqiy telefonda FPS bilan moslashish va ovozning o'zi (men eshitolmayman), `/set` sahifasi haqiqiy Cloudflare'da, 1.20 dan eski versiyalarda qaytish.

## Claude, `ai/launcher-core`, 2026-12-26, 0.6.0

- Sahna: `Sky` (qora tuynuk, yulduz nurini egadi), `Landscape` (sariq dala, tosh, qurigan daraxtlar, qilich), shamolda egiladigan o't, uzoqdagi "kimdir" (`Scene.watchStranger`), qarg'alar. Ko'l, tog' va sakuralar olib tashlandi. Qo'l Patrickning ustida tinch turadi, uni bossangiz silaydi. Sekin qurilmada avval uzoqdagi o't chizilmaydi (`Scene.rich`).
- `Space`: olamlar quyosh atrofidagi sayyoralar. Ko'rinishi nomidan (seed) kelib chiqadi, hardkor olam lavali, server binafsha. Bitta sahifada 6 olam. `FlightView` yuklash oynasi o'rnida: sayyoraga uchish. Kompyuterda launcher o'yin oynasini yopib turadi (`Platform.cover`), olam ochilgach so'nadi.
- `Arrival` o'yin jurnalidan yo'lning qayerida ekanini biladi. `mod` ("visudo-entry") kamerani osmondan olib tushadi, `EntryMod` uni Fabric/Quilt li versiyaga har safar qo'yadi. Mod o'yin klasslarini nom bilan topadi: 1.14.4-1.21.11 uchun intermediary, 26.1+ uchun o'z nomlari.
- Telefon: `GameCompanion` va `CloudsView` o'yin jarayonida (`net.kdt.pojavlaunch.Companion` orqali), Minecraft yuklash oynalarini yopib turadi.
- Uzoqdagi LAN: `Tunnel` + `WebSocket` (core) va `World` Durable Object (`server/worker.js`). Ikkala tomon serverga o'zi qo'ng'iroq qiladi. Kirish uchun Microsoft akkaunt kerakligi o'zgarmadi: tekshiruvni o'yinning o'zi qiladi. Deploy endi `server/wrangler.toml` orqali.
- `Controls`: "Visudo MQAH" joylashuvi egasining rasmidan (2576x1201) piksel bo'yicha olingan, "Qizil" ko'rinish. ♤ va ¥ nima qilishi noma'lum edi: hozir g'ildirak tepaga va pastga. "Proyeksiya" = M, "Mini xarita" = Z.
- Logo egasiniki, `desktop/src/tools/logo` da base64 matn; `IconMaker` undan hamma belgilarni yasaydi.
- "Tez rejim" ga Ksyxis qo'shildi. Versiyalar va protokollar ro'yxati 6 soat ichida qayta so'ralmaydi.

Tekshirildi (Linux, demo, haqiqiy o'yin): kirish kamerasi 1.20.1, 1.21.1, 1.21.11 va 26.4.1 da; to'liq yo'l (menyu, sayyora, olam, chiqish, menyu) 1.21.1 da openbox bilan; haqiqiy LAN olami (1.21.1) `Tunnel` va workerd orqali server ro'yxati so'roviga javob berdi, 8 MB ma'lumot o'zgarmasdan qaytdi. `node --test` 4/4. Android 11 emulyatorida: menyu, olamlar, tugmalar, bulutlar oynasi; o'yin yuklash oxirigacha bordi, olam ichi yana ko'rilmadi (emulyator tezlatishsiz).

Olam ochilish vaqti (server jarayoni boshlanganidan kirishgacha, bitta kompyuter): 1.20.1 da Ksyxis'siz 10.8 va 10.4 s, Ksyxis bilan 6.0 va 6.0 s; 1.21.1 da farq 0.5 s atrofida; 1.21.11 da farq yo'q. Java'ning AppCDS arxivi sinaldi: 23 s dan 1 s foyda, evaziga har versiyaga 127 MB, shuning uchun olinmadi.

**Tekshirilmadi:** ikki o'yinchi uzoqdan birga (akkaunt kerak), server haqiqiy Cloudflare'da, haqiqiy telefon, 1.20 dan eski versiyada kamera, Windows va macOS da oynani yopib turish.

## Claude, `ai/launcher-core`, 2026-12-26, 0.5.0

- Yangi sahna: `Landscape` (ko'l, torii, sakuralar, qorli tog'), `Voxels` (bloklarni mesh qiladi), `Avatar` (skameykada o'tiradi, Akkaunt oynasida turadi), `Patrick` (jigarrang quyon), `Boxes`. Ismlar figuralar ustida. Sekin qurilmada avval ko'ldagi aks, keyin sahna aniqligi kamayadi (`LauncherApp.ease`).
- Minecraft menyusisiz kirish: `NewWorld` olam faylini o'zi yozadi (1.20-1.21.11 va 26.1+ formatlari), `quickPlay` uni ochadi. O'yinchi olamdan chiqsa va olam saqlansa (`session.lock` bo'shaganda), o'yin yopiladi va launcher qoladi: `ProcessSession.watch`, telefonda `GameActivity`.
- 1.20 dan eski versiyalarda bunday imkoniyat yo'q, ular o'z menyusida ochiladi (faqat Olamlar ro'yxatidan). Serverdan chiqqanda hozircha Minecraft menyusi ko'rinadi: jurnalda belgi yo'q.
- LAN: `LanGames` o'yinning 224.0.2.60:4445 chaqiruvini eshitadi. Kirish uchun baribir Microsoft akkaunt kerak.
- Modlar: `Pack` tayyor to'plamlari, `takeAlong` modlarni boshqa versiyaga ko'chiradi.
- Tezlik: `Tez rejim` (Lithium va boshqalar, telefonda Sodium'siz), `Graphics` to'plamlari, telefonda tasvir aniqligi, eski versiyalarga Mojang'ning G1 sozlamalari.

Tekshirildi (Linux, demo rejimida, haqiqiy o'yin): launcher yozgan olamlar 1.20.1 (Baland tog'lar), 1.21.11 (Tekis), 26.4.1 (Oddiy, Katta biomlar) da ochildi; chiqqanda o'yin 3-7 soniyada yopildi; haqiqiy "Open to LAN" olamini launcher topdi va versiyasini aniqladi; 4 to'plam birga 1.21.11 da ishga tushdi; 1.21.1 modlari 26.4.1 ga ko'chdi.

FPS o'lchovi (1.21.11, videokartasiz server, 400x225 oyna, bir joy, bitta o'lchov): oddiy 9, Tez rejim 11, Tez rejim + "Eng tez" 29. Bu raqamlar haqiqiy videokartaga ko'chmaydi. Boshqa launcherlar bilan solishtirilmagan.

Android 11 emulyatorida: yangi sahna va menyu, "Davom etish" Minecraft menyusisiz olam yuklash oynasigacha bordi (1.21.1, Fabric, telefon modlari bilan). Olamning o'zi ko'rilmadi: tezlatishsiz emulyatorda yer yaratish yarim soatda ham tugamadi (ishchi oqim ishlab turgan edi). Sinash uchun qulay sozlama: `-XX:-UseSSE42Intrinsics -XX:TieredStopAtLevel=1`.

**Tekshirilmadi:** o'z olamini Microsoft akkaunt bilan ochish, ikki o'yinchi LAN'da birga, haqiqiy telefon va uning Wi-Fi'sida LAN qidiruvi, telefonda olamdan chiqqanda yopilish.

## Claude, `ai/launcher-core`, 2026-12-26, 0.4.0

- Akkaunt oynasi (`AccountView`): Microsoft, Visudo, Offline. Offline faqat avval tekshirilgan Microsoft akkaunt bilan to'liq o'yinni ochadi; sinov yig'masida u rasmiy demoni ochadi. Demoda o'yinchi nomi Visudo nomidan olinadi.
- Visudo profili (`Visudo`): ism va skin, serversiz ham ishlaydi. O'yinda `SkinMod` CustomSkinLoader'ni (GPL-3.0, Modrinth'dan yuklanadi, kodi olinmagan) o'rnatadi va sozlaydi; modsiz versiyaga avval Fabric qo'yiladi. Xato bo'lsa o'yin skinsiz ochiladi va sababi aytiladi. 1.13 dan eski versiyada demo bilan ishlatilmaydi: u yerda mod yuklovchi demoni o'chirib qo'yadi.
- Skin serveri (`server`): Cloudflare Worker + D1, `docs/VISUDO-SERVER.md`. Skin faqat Mojang tasdiqlagan Minecraft nomida ko'rsatiladi.
- Telefon tugmalari (`Controls`, `ControlsView`): 7 joylashuv, 6 ko'rinish, o'lcham, quyuqlik. Har bir tanlov `controlmap` da alohida fayl, o'yin ichidagi o'zgarishlar saqlanadi. Uzun so'z tugmaga sig'adigan qilib kichraytiriladi (patch).
- Yozuv maydoni bor oynalar telefonda tepada ochiladi: klaviatura ularni yopib qo'yardi.

Tekshirildi: Linux'da haqiqiy 1.21.11 (skin mahalliy sinov serveridan) va 1.16.5 (skin fayldan), ikkalasida o'yinchi skin bilan ko'rindi. Server: `node --test` va Cloudflare'ning o'z muhiti (workerd). Android 11 emulyatorida: profil ochish, skin faylini tanlash, tugma tanlash, tugmalar o'yin ustida va tahrir oynasida, Fabric + CustomSkinLoader bilan 1.21.1 ning bosh menyusi.

**Tekshirilmadi:** server haqiqiy Cloudflare'da va haqiqiy Mojang tasdig'i bilan (Microsoft login kerak, sinovda Mojang o'rnida soxta javob turgan), ikki o'yinchi bir serverda bir-birini ko'rishi, haqiqiy telefon, telefonda dunyo ichida tugmalar bilan o'ynash.

Eslatma: x86_64 emulyatorida (tezlatishsiz) Java'ning SSE4.2 buyruqlari xato natija beradi, Fabric bilan o'yin "no !/ found in url spec" deb yiqiladi. Bu emulyatorning xatosi; sinash uchun `javaArgs` sozlamasiga `-XX:-UseSSE42Intrinsics` yoziladi.

## Claude, `ai/launcher-core`, 2026-12-26, 0.3.0

- Android'da o'yinning o'zi ochiladi. Yangi `engine` moduli: Amethyst-Android 1.1.7 (LGPL-3.0) yig'ish paytida olinadi, unga `engine/patches` qo'llanadi. `core` dagi `Engine` interfeysi, `android` dagi `PhoneEngine`.
- O'yin alohida `:game` jarayonida. Tugagach menyu sababini aytadi, jurnalni yuborish mumkin, tokenlar undan o'chiriladi.
- Shisha dizayn: `Glass` (sahnaning xira nusxasi va panellar), `Theme`, `Icons`. Bosh menyu qayta tuzildi.
- Telefonda: xotira va grafika sozlamasi, fayldan mod qo'shish. Forge va NeoForge telefonda taklif qilinmaydi.

Tekshirildi: Android 11 emulyatorida (x86_64, dasturiy grafika, juda sekin) launcher menyusidan 1.21.1 demo: Java 21 yuklandi va o'rnatildi, o'yin bosh menyusi chiqdi, ekranga bosish ishladi va demo dunyo yaratish boshlandi. Dunyo ichiga kirish ko'rilmadi: emulyator uni bir soatda ham tugatmadi (server va ishchi oqimlar ishlab turgan edi). Uchta xato shu yerda topildi va tuzatildi: Android regex'i, `Matcher.appendTail(StringBuilder)`, va native kod nomi bilan qidiradigan `CriticalNativeTest` sinfi (usiz bosishlar yetib bormaydi).

**Tekshirilmadi:** dunyo ichida o'ynash va harakat tugmalari, haqiqiy telefon (arm64) va uning grafikasi, 26.x versiyalar, eski versiyalar, Fabric/Quilt modlari telefonda, serverga kirish, fayl tanlash oynasi, jurnalni yuborish oynasi.

Eslatma: test uchun yengil ("atd") Android tasviri oddiy oynalarni chizmaydi, `docs/ANDROID.md` ga qarang.

## Claude, `ai/launcher-core`, 2026-12-25, 0.2.0

- Forge, NeoForge, Quilt (`Loader`, `Loaders`). Forge va NeoForge o'zining rasmiy o'rnatuvchisi orqali qo'yiladi. Har bir yuklovchining modlari alohida papkada: ishlatilayotgani `mods`, qolganlari `mods-<yuklovchi>`.
- Ba'zi Linux tizimlarida (nostandart zlib) Forge o'rnatuvchisi "invalid outputs" deydi. Bunda Mojang'ning Java 8'i bilan qayta uriniladi.
- Modlarni yangilash fayl hash'i orqali, eski fayllar `backup` papkasida, bir marta qaytarish mumkin.
- Oddiy yig'mada akkauntsiz o'yin ochilmaydi. Demo faqat `-Pdemo=true` bilan. Eski Forge `--demo` ni e'tiborsiz qoldiradi, shuning uchun u holat ham yopilgan.

Haqiqiy o'yinda tekshirildi (demo): NeoForge 1.21.1, Forge 1.20.1, 26.4.1 va 1.12.2, Quilt 1.21.11. Yangilash va qaytarish: Sodium 0.5.11 > 0.8.15 > 0.5.11. Forge/NeoForge modlari bilan birga ishlashi va 1.7.10 tekshirilmadi.

## Claude, `ai/launcher-core`, 2026-12-25, ikkinchi qism

- Windows o'rnatuvchisi (`desktop/windows.gradle`, `desktop/windows/setup.nsi`), ichida Java bor. Istalgan tizimda yig'iladi.
- `android` moduli va `.apk`. `Launcher.canPlay()` telefonda `false`.
- Dastur belgisi kodda chizilgan (`IconMaker`).

Tekshirildi:

- Wine'da: o'rnatish, menyu ochilishi, o'chirish. Wine'da tarmoq funksiyasi yetishmagani uchun faqat sinov nusxasida Java sozlamasi o'zgartirildi. Haqiqiy Windows'da sinalmagan.
- Android 11 emulyatorida: bosh menyu, Modrinth ro'yxati, orqaga tugmasi, xabar oynasi. Haqiqiy telefonda sinalmagan.
- Android 8 da yo'q funksiyalar ishlatilmayotgani `api-versions.xml` bilan solishtirildi.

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
- macOS. `docs/ci-build.yml` ni `.github/workflows/build.yml` ga ko'chirish kerak, ulagichda bunga ruxsat yo'q edi.
- Haqiqiy videokarta, shaderlar (Iris), fayl sudrab tashlash.
- Internetdagi server va DNS SRV: bu muhitdan faqat https ochiq edi.
