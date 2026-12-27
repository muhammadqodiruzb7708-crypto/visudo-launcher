package dev.visudo.launcher.core;

/** Who finds the player's world when it is opened to LAN. */
public enum Share {
    ALL("Hamma", "Olamingizni LAN'ga ochsangiz, u barcha Visudo o'yinchilarining ro'yxatida chiqadi."),
    CODE("Faqat kod bilan", "Olamingizni LAN'ga ochsangiz, sizga kod beriladi. Faqat shu kodni bilganlar kiradi."),
    OFF("O'chiq", "LAN'ga ochilgan olamni faqat bir Wi-Fi'dagilar ko'radi.");

    private final String title;
    private final String text;

    Share(String title, String text) {
        this.title = title;
        this.text = text;
    }

    public String title() {
        return title;
    }

    public String text() {
        return text;
    }
}
