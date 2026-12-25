package dev.visudo.launcher.core;

import java.util.List;
import java.util.regex.Pattern;

/** Turns the usual reasons of a crash into one sentence the player can act on. */
final class CrashAdvice {
    private record Rule(Pattern pattern, String advice) {
    }

    private static final List<Rule> RULES = List.of(
            rule("LinuxDisplay\\.getAvailableDisplayModes",
                    "Bu eski versiyaga xrandr dasturi kerak. Uni o'rnating (Ubuntu'da: x11-xserver-utils)."),
            rule("OutOfMemoryError|Could not reserve enough space|insufficient memory",
                    "Xotira yetmadi. Sozlamalarda o'yin xotirasini o'zgartiring yoki boshqa dasturlarni yoping."),
            rule("Incompatible mods? found|Mod resolution (failed|encountered)|requires .* of .*, which is missing",
                    "Modlar bir-biriga mos emas. Oxirgi qo'shilgan modni o'chirib ko'ring."),
            rule("UnsupportedClassVersionError|Unrecognized VM option",
                    "Java versiyasi mos emas. Sozlamalarda o'z Java yo'lingizni tozalang, launcher keraklisini o'zi oladi."),
            rule("GLFW error 6554[23]|Failed to create (window|OpenGL)|Pixel format not accelerated|WGL: The driver|No OpenGL context|Couldn't find matching GLX",
                    "Videokarta drayveri o'yinni ocholmadi. Drayverni yangilang."),
            rule("session\\.lock|already locked|DirectoryLock",
                    "Bu dunyo boshqa oynada ochiq turibdi. Avval uni yoping."),
            rule("No space left on device|not enough space on the disk", "Diskda joy qolmagan."),
            rule("Mixin apply failed|MixinApplyError|mixin.*failed",
                    "Modlardan biri bu versiyaga mos emas. Oxirgi qo'shilgan modni o'chirib ko'ring."));

    private CrashAdvice() {
    }

    private static Rule rule(String regex, String advice) {
        return new Rule(Pattern.compile(regex), advice);
    }

    static String of(String log) {
        for (Rule r : RULES) {
            if (r.pattern().matcher(log).find()) {
                return r.advice();
            }
        }
        return "O'yin kutilmaganda yopildi. Sababi jurnal faylida.";
    }
}
