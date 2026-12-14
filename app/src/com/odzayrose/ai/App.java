package com.odzayrose.ai;

import android.app.Application;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

/** Captures crash stack traces to a file so the next launch can show them
 *  on screen (the user can copy/send the report instead of guessing). */
public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                StringWriter sw = new StringWriter();
                error.printStackTrace(new PrintWriter(sw));
                String report = "Thread: " + thread.getName() + "\n" + sw;
                try (FileOutputStream out = new FileOutputStream(
                        new File(getFilesDir(), "crash.txt"))) {
                    out.write(report.getBytes(StandardCharsets.UTF_8));
                }
            } catch (Throwable ignored) {}
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }
}
