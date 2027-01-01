package org.blender.blender;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Log;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Diagnostic builds only: on launch, write what happened to the previous run into Downloads.
 */
final class CrashReport {
    private static final String TAG = "blender";

    static void saveForPreviousRun(Context context) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                return;
            }
            ActivityManager manager = context.getSystemService(ActivityManager.class);
            List<ApplicationExitInfo> exits = manager.getHistoricalProcessExitReasons(null, 0, 1);
            if (exits.isEmpty()) {
                return;
            }
            ApplicationExitInfo exit = exits.get(0);

            StringBuilder report = new StringBuilder();
            report.append("device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
                    .append("\nandroid: ").append(Build.VERSION.RELEASE).append(" (API ")
                    .append(Build.VERSION.SDK_INT).append(")\n");
            ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
            manager.getMemoryInfo(memory);
            report.append("ram: ").append(memory.totalMem / (1024 * 1024)).append(" MB\n");
            report.append("previous exit: ").append(exit.toString()).append('\n');

            report.append("\n===== LOG =====\n");
            Process logcat = new ProcessBuilder("logcat", "-d", "-v", "threadtime", "-t", "3000")
                    .redirectErrorStream(true).start();
            try (InputStream in = logcat.getInputStream()) {
                report.append(new String(readAll(in), StandardCharsets.UTF_8));
            }

            /* Native crash tombstone (protobuf), available from Android 12. */
            try (InputStream trace = exit.getTraceInputStream()) {
                if (trace != null) {
                    report.append("\n===== TRACE (base64) =====\n")
                            .append(Base64.encodeToString(readAll(trace), Base64.DEFAULT));
                }
            }

            String name = "blender-report-"
                    + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".txt";
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            values.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            Uri uri = context.getContentResolver()
                    .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                return;
            }
            try (OutputStream out = context.getContentResolver().openOutputStream(uri)) {
                out.write(report.toString().getBytes(StandardCharsets.UTF_8));
            }
            Log.i(TAG, "Saved report to Downloads/" + name);
            Toast.makeText(context, "Report saved to Downloads/" + name, Toast.LENGTH_LONG).show();
        }
        catch (Exception e) {
            /* Diagnostics must never stop the app from starting. */
            Log.w(TAG, "Could not save the report", e);
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[65536];
        for (int n; (n = in.read(buffer)) != -1;) {
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }
}
