package net.kdt.pojavlaunch;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.os.Build;

import net.kdt.pojavlaunch.multirt.MultiRTUtils;
import net.kdt.pojavlaunch.tasks.AsyncAssetManager;

import org.apache.commons.io.FileUtils;

import net.kdt.pojavlaunch.prefs.LauncherPreferences;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** The door between our launcher and Amethyst-Android. Everything here is called from the launcher's own process. */
public final class Engine {
    /** Renderers a player can choose; the first one is right for almost every version. */
    public static final String MOBILE_GLUES = "opengles_mobileglues";
    public static final String KRYPTON = "opengles2";
    public static final String ZINK = "opengles3_desktopgl_zink_kopper";

    private static final int[] JAVA = {8, 17, 21, 25};
    private static final String COMPLETE = ".visudo-complete";

    private Engine() {
    }

    /** The oldest Java there is for Android that runs a game made for the given one, or 0. */
    public static int javaFor(int needed) {
        for (int version : JAVA) {
            if (version >= needed) {
                return version;
            }
        }
        return 0;
    }

    static String runtimeName(int java) {
        return "java-" + java;
    }

    private static File runtime(int java) {
        return new File(Tools.MULTIRT_HOME, runtimeName(java));
    }

    public static boolean hasJava(int java) {
        return new File(runtime(java), COMPLETE).isFile();
    }

    /** Where that Java can be downloaded for this phone. */
    public static String javaUrl(int java) {
        return "https://github.com/AngelAuraMC/angelauramc-openjdk-build/releases/download/download_jre" + java
                + "/jre" + java + "-android-" + Architecture.archAsString(Architecture.getDeviceArchitecture()) + ".tar.xz";
    }

    public static void installJava(int java, File archive) throws IOException {
        String name = runtimeName(java);
        MultiRTUtils.installRuntimeNamed(Tools.NATIVE_LIB_DIR, new FileInputStream(archive), name);
        MultiRTUtils.postPrepare(name);
        if (MultiRTUtils.forceReread(name).javaVersion != java) {
            FileUtils.deleteDirectory(runtime(java));
            throw new IOException("Java " + java + " could not be unpacked");
        }
        if (!new File(runtime(java), COMPLETE).createNewFile()) {
            throw new IOException("Java " + java + " could not be marked as ready");
        }
    }

    /** Puts the engine's own files in place; does nothing when they are there already. */
    public static void unpack(Context context) throws IOException {
        AsyncAssetManager.unpackNow(context);
    }

    /** Folder for files that belong to one start of the game. */
    public static File runDir() {
        return new File(Tools.DIR_GAME_NEW);
    }

    /** A layout file of the buttons. */
    public static File controls(String name) {
        return new File(Tools.CTRLMAP_PATH, name);
    }

    /** The version file the engine reads. */
    public static File versionFile() {
        return new File(runDir(), GameStart.VERSION + "/" + GameStart.VERSION + ".json");
    }

    public static void start(Activity from, GameStart start) {
        File exit = new File(runDir(), "exit");
        if (exit.exists() && !exit.delete()) {
            android.util.Log.w("Engine", "Could not remove " + exit);
        }
        from.startActivity(start.intent(from));
        from.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    public static boolean running(Context context) {
        ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        List<ActivityManager.RunningAppProcessInfo> list = manager.getRunningAppProcesses();
        if (list != null) {
            for (ActivityManager.RunningAppProcessInfo p : list) {
                if (p.processName.equals(context.getPackageName() + ":game")) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Why the last game ended: null for a normal end, otherwise a short technical reason.
     *
     * @param since when that game was started, in milliseconds
     */
    public static String failure(Context context, long since) {
        File exit = new File(runDir(), "exit");
        if (exit.isFile()) {
            try {
                return new String(java.nio.file.Files.readAllBytes(exit.toPath()), StandardCharsets.UTF_8);
            } catch (IOException e) {
                return "exit";
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            for (ApplicationExitInfo info : manager.getHistoricalProcessExitReasons(context.getPackageName(), 0, 5)) {
                if (info.getTimestamp() < since || !info.getProcessName().endsWith(":game")) {
                    continue;
                }
                switch (info.getReason()) {
                    case ApplicationExitInfo.REASON_CRASH:
                        return "crash";
                    case ApplicationExitInfo.REASON_CRASH_NATIVE:
                        return "native crash";
                    case ApplicationExitInfo.REASON_LOW_MEMORY:
                        return "low memory";
                    case ApplicationExitInfo.REASON_ANR:
                        return "not responding";
                    case ApplicationExitInfo.REASON_INITIALIZATION_FAILURE:
                        return "initialization";
                    case ApplicationExitInfo.REASON_SIGNALED:
                        // The engine ends its own process with a kill, that is the usual way out.
                        return info.getStatus() == 9 ? null : "signal " + info.getStatus();
                    default:
                        return null;
                }
            }
        }
        return null;
    }

    public static File log() {
        return new File(Tools.DIR_GAME_HOME, "latestlog.txt");
    }

    /** Lets the player send the last game's log with any app of theirs. */
    public static void shareLog(Context context) {
        LogShare.send(context, log());
    }

    /** How much of the screen's own resolution the game is drawn in, 0..1. Only meaningful in the game's process. */
    public static float sharpness() {
        return LauncherPreferences.PREF_SCALE_FACTOR;
    }

    /** Changes it, also while the game runs. Only on the screen's own thread. */
    public static void sharpness(Activity game, float factor) {
        LauncherPreferences.PREF_SCALE_FACTOR = factor;
        MinecraftGLSurface picture = game.findViewById(R.id.main_game_render_view);
        if (picture != null && picture.getWidth() > 0) {
            picture.refreshSize();
        }
    }
}
