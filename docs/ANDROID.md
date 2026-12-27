# Android

O'yin telefonda [Amethyst-Android](https://github.com/AngelAuraMC/Amethyst-Android) dvigateli bilan ochiladi. Menyu, yuklash, dunyolar, serverlar va modlar o'zimizniki, kompyuterdagi bilan bir xil. Ulanishi: [engine/README.md](../engine/README.md).

## Qanday ishlaydi

1. `core` versiyani, kutubxonalarni va resurslarni yuklaydi. LWJGL yuklanmaydi: u dvigatel bilan birga keladi.
2. Kerakli Java (8, 17, 21 yoki 25) yo'q bo'lsa, Android nusxasi yuklanadi (taxminan 30 MB).
3. `PhoneEngine` versiya faylini `files/engine/run/game` ga yozadi va o'yin ekranini alohida jarayonda ochadi.

4. `GameCompanion` o'yin jarayonida ishlaydi: `CloudsView` o'yinning yuklash oynalarini olam ko'ringuncha yopib turadi, `Tunnel` uzoqdagi do'stlar bilan aloqani ushlaydi. 40 soniyadan keyin ekranni bosib, bulutlar ortiga qarash mumkin.

## Cheklovlar

- Android 8 va yangirog'i, OpenGL ES 3.
- Mod yuklovchilardan faqat Fabric va Quilt. Forge va NeoForge o'rnatuvchisi kompyuter dasturi, uni telefonda ishga tushirish alohida vazifa.
- Standart versiya 1.21.11. 26.2 va undan yangi versiyalar Zink (Vulkan) orqali ochiladi, dvigatel mualliflari ularni hali to'liq barqaror demaydi.
- Sodium kabi grafika modlarini dvigatel rasman qo'llamaydi.

## Tugmalar

Sozlamalar > Tugmalar: joylashuv (Visudo MQAH, Joystik, Klassik, Bedrock uslubi, PvP, Qurilish, Chapaqay, Kam tugma), ko'rinish, o'lcham va quyuqlik. Har bir tugmani alohida o'zgartirish: o'yinda "Ko'proq" > "Sozlash" > "Tugmalarni o'zgartirish", tugagach yuqoridagi belgi orqali saqlang.

## Tezlik

Sozlamalar > Tasvir aniqligi: "Avto" da o'yin yurganingizda FPS ni o'lchaydi. O'rtacha 35 dan past bo'lsa, aniqlikni 15% ga kamaytirib ko'radi; FPS kamida 8% oshmasa, qaytarib qo'yadi (demak sekinlik tasvirdan emas). 40% dan pastga tushmaydi, topilgan qiymat har bir versiya uchun eslab qolinadi. O'yin menyusida o'zingiz o'zgartirsangiz, siz tanlagani qoladi. Bu sozlama FPS ga eng ko'p ta'sir qiladi, keyin "O'yin ko'rinishi: Eng tez". "Tez rejim" telefonda Lithium, FerriteCore, Entity Culling va Ksyxis qo'yadi.

## Muammo bo'lsa

Sozlamalar > "Jurnalni yuborish": oxirgi o'yin jurnali istalgan ilova orqali yuboriladi. Tokenlar undan o'chiriladi. Qora ekran yoki yopilib qolishda avval Sozlamalar > "Grafika" ni almashtirib ko'ring.

## Emulyatorda sinash

`gradle :android:assembleRelease -PengineAbis=x86_64 -Pdemo=true`. "atd" turidagi Android tasvirlari oddiy oynalarni chizmaydi, avval: `adb shell setprop debug.hwui.drawing_enabled 1`.

## Imzo

Sinov `.apk` si yig'ilgan kompyuterning debug kaliti bilan imzolanadi. Boshqa kompyuterda yig'ilgani ustiga o'rnatilmaydi, avval eskisini o'chirish kerak. Haqiqiy chiqarish uchun egasi o'z kalitini yaratadi va uni repozitoriyga qo'ymaydi.
