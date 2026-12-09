package com.adeadfed.validators;

import com.adeadfed.common.OsType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class FsValidator {
    private static final long VERSION_CHECK_TIMEOUT_SECONDS = 10;

    public static boolean isDirValid(String directory) {
        return directory.length() != 0 && Files.isDirectory(Paths.get(directory));
    }

    // Spawns the executable, so it must not be called on the Swing EDT.
    public static boolean isChromiumExecutableValid(String pwnChromeExePath) {
        try {
            final var executablePath = Paths.get(pwnChromeExePath);
            if (!Files.isRegularFile(executablePath) || !Files.isExecutable(executablePath)) {
                return false;
            }

            String executableName = executablePath.getFileName().toString().toLowerCase(Locale.ROOT);
            if (!executableName.contains("chrom") && !executableName.contains("burp browser")) {
                return false;
            }

            // Check that the executable identifies itself as a supported browser.
            if (OsType.isWindows()) {
                return true;
            }

            ProcessBuilder processBuilder = new ProcessBuilder(executablePath.toString(), "--version")
                    .redirectErrorStream(true);
            Process process = processBuilder.start();
            process.getOutputStream().close();
            // do not wait forever for an executable that never exits
            if (!process.waitFor(VERSION_CHECK_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return false;
            }
            String output = new String(
                    process.getInputStream().readAllBytes(),
                    StandardCharsets.UTF_8
            ).toLowerCase(Locale.ROOT);
            return output.contains("chrom") || output.contains("burp browser");
        } catch (IOException | InvalidPathException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
