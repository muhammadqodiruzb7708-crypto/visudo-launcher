package dev.visudo.launcher.core;

/** How the menu looks: everything in the picture behind it can be exchanged. Fields are public for Gson and the screen that changes them. */
public final class Look {
    /** Something to choose, with the name the player sees. */
    public interface Choice {
        String title();
    }

    public enum Pet implements Choice {
        RABBIT("Quyon", "Patrick"), CAT("Mushuk", "Mosh"), DOG("It", "Bo'ribosar"), CAPYBARA("Kapibara", "Mandarin"), GOOSE("G'oz", "G'ag'a");

        private final String title;
        private final String name;

        Pet(String title, String name) {
            this.title = title;
            this.name = name;
        }

        @Override
        public String title() {
            return title;
        }
    }

    public enum Sky implements Choice {
        HOLE("Qora tuynuk"), STARS("Yulduzlar"), SUN("Quyosh"), MOON("Oy"), AURORA("Qutb yog'dusi"), PICTURE("O'z rasmim");

        private final String title;

        Sky(String title) {
            this.title = title;
        }

        @Override
        public String title() {
            return title;
        }

        /** Can only be seen in the dark. */
        public boolean night() {
            return this == STARS || this == MOON || this == AURORA;
        }
    }

    public enum Ground implements Choice {
        FIELD("Sariq dala"), HILLS("Yashil tepaliklar"), FLAT("Tekislik"), SNOW("Qor"), SAND("Cho'l");

        private final String title;

        Ground(String title) {
            this.title = title;
        }

        @Override
        public String title() {
            return title;
        }
    }

    public enum Seat implements Choice {
        BENCH("Skameyka"), SOFA("Divan"), STREAM("Stream stoli"), LOG("Gulxan yonida");

        private final String title;

        Seat(String title) {
            this.title = title;
        }

        @Override
        public String title() {
            return title;
        }
    }

    public enum Air implements Choice {
        CALM("Oddiy"), PETALS("Gul barglari"), LEAVES("Xazon"), SNOW("Qor"), RAIN("Yomg'ir"), FIREFLIES("Yaltiroqlar");

        private final String title;

        Air(String title) {
            this.title = title;
        }

        @Override
        public String title() {
            return title;
        }
    }

    public enum Time implements Choice {
        CLOCK("Soatga qarab", -1), MORNING("Tong", 7), DAY("Kun", 12), EVENING("Shom", 18.4f), NIGHT("Tun", 22);

        private final String title;
        private final float hour;

        Time(String title, float hour) {
            this.title = title;
            this.hour = hour;
        }

        @Override
        public String title() {
            return title;
        }

        /** Below zero: the clock decides. */
        public float hour() {
            return hour;
        }
    }

    public enum Paint implements Choice {
        GOLD("Oltin", 0xffd08a), VIOLET("Binafsha", 0xc4a2ff), BLUE("Moviy", 0x8cc8ff), GREEN("Yashil", 0x92e6a0), RED("Qizil", 0xff938a),
        PINK("Pushti", 0xffa3d0), WHITE("Kumush", 0xdfe4ea);

        private final String title;
        private final int rgb;

        Paint(String title, int rgb) {
            this.title = title;
            this.rgb = rgb;
        }

        @Override
        public String title() {
            return title;
        }

        public int rgb() {
            return rgb;
        }
    }

    public enum Glass implements Choice {
        BLACK("Qora"), CLEAR("Tiniq"), DYED("Rangli"), SOLID("To'q");

        private final String title;

        Glass(String title) {
            this.title = title;
        }

        @Override
        public String title() {
            return title;
        }
    }

    public static final int LONGEST_NAME = 16;

    public Pet pet = Pet.RABBIT;
    /** Empty = the animal's usual name. */
    public String petName = "";
    public Sky sky = Sky.HOLE;
    public Ground ground = Ground.FIELD;
    public Seat seat = Seat.BENCH;
    public Air air = Air.CALM;
    public Time time = Time.CLOCK;
    public Paint paint = Paint.GOLD;
    public Glass glass = Glass.BLACK;
    /** The player's picture fills the whole sky instead of hanging in it. */
    public boolean wide;
    public boolean sword = true;
    public boolean names = true;

    public String petName() {
        return petName.isEmpty() ? pet.name : petName;
    }

    /** What an older or newer launcher has written may miss something. */
    static Look checked(Look l) {
        Look d = new Look();
        if (l == null) {
            return d;
        }
        l.pet = l.pet == null ? d.pet : l.pet;
        l.petName = l.petName == null ? "" : l.petName;
        l.sky = l.sky == null ? d.sky : l.sky;
        l.ground = l.ground == null ? d.ground : l.ground;
        l.seat = l.seat == null ? d.seat : l.seat;
        l.air = l.air == null ? d.air : l.air;
        l.time = l.time == null ? d.time : l.time;
        l.paint = l.paint == null ? d.paint : l.paint;
        l.glass = l.glass == null ? d.glass : l.glass;
        return l;
    }
}
