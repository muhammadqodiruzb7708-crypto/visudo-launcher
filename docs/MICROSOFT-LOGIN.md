# Microsoft loginni yoqish

Buni faqat loyiha egasi qila oladi. Microsoft arizani qo'lda ko'rib chiqadi, shuning uchun erta topshirgan ma'qul.

1. <https://portal.azure.com> ga kiring, **App registrations**, **New registration**.
2. Nomi: `Visudo Launcher`. Nomda "Minecraft" so'zini ishlatmang.
3. **Supported account types**: *Personal Microsoft accounts only*.
4. Ochilgach, **Authentication** bo'limida **Allow public client flows** ni **Yes** qiling. Client secret kerak emas.
5. **Application (client) ID** ni nusxa oling.
6. Minecraft API ruxsatini so'rang: <https://aka.ms/mce-reviewappid>. Izoh: <https://help.minecraft.net/hc/en-us/articles/16254801392141>. Ruxsatsiz login oxirgi qadamda 403 beradi.
7. Raqamni `core/src/main/resources/dev/visudo/launcher/launcher.properties` faylidagi `microsoft.clientId=` qatoriga yozing. Bu raqam maxfiy emas.

Boshqa launcherlarning raqamini ishlatmang.

## Qanday ishlaydi

O'yinchi launcherdagi qisqa kodni Microsoft sahifasiga kiritadi, parolini launcher ko'rmaydi. Tokenlar `account.json` faylida saqlanadi (Linux va macOS'da faqat egasi o'qiy oladi). Internet bo'lmasa, avval tekshirilgan akkaunt bilan yakka o'yin ochiladi.
