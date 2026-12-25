package net.kdt.pojavlaunch;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;

import androidx.core.content.FileProvider;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** Hands a file to another app. Logs are cleaned first: old versions of the game write the player's token into them. */
final class LogShare {
    private static final Pattern SECRET = Pattern.compile(
            "(Session ID is |--accessToken[ ,=]+|token:|\"accessToken\"\\s*:\\s*\")[^\\s,)\"]+");

    private LogShare() {
    }

    static void send(Context context, File file) {
        File copy = new File(new File(context.getCacheDir(), "share"), file.getName());
        try {
            java.nio.file.Files.createDirectories(copy.getParentFile().toPath());
            if (file.getName().endsWith(".txt") || file.getName().endsWith(".log")) {
                clean(file, copy);
            } else {
                java.nio.file.Files.copy(file.toPath(), copy.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            Log.e("LogShare", "Could not prepare " + file, e);
            return;
        }
        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".share", copy);
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType(copy.getName().endsWith(".png") ? "image/png" : "text/plain")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri(copy.getName(), uri));
        context.startActivity(Intent.createChooser(send, copy.getName())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION));
    }

    private static void clean(File from, File to) throws IOException {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(from), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(to, "UTF-8")) {
            for (String line; (line = in.readLine()) != null; ) {
                out.println(SECRET.matcher(line).replaceAll("$1***"));
            }
            if (out.checkError()) {
                throw new IOException("Could not write " + to);
            }
        }
    }
}
