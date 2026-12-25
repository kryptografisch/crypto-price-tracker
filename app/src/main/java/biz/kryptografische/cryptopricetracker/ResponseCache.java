package biz.kryptografische.cryptopricetracker;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;

/** Keeps HTTP responses on disk so that charts are not downloaded repeatedly. */
final class ResponseCache {
    private final File directory;
    private final PriceFetcher.Http http;

    ResponseCache(File directory, PriceFetcher.Http http) {
        this.directory = directory;
        this.http = http;
    }

    /** Falls back to an outdated response if the request fails. */
    String get(String url, long maxAgeMillis, long now) throws Exception {
        File file = new File(directory, fileName(url));
        if (file.isFile()) {
            long age = now - file.lastModified();
            if (age >= 0 && age < maxAgeMillis) return read(file);
        }
        String response;
        try {
            response = http.get(url);
        } catch (Exception error) {
            if (file.isFile()) return read(file);
            throw error;
        }
        try {
            write(file, response, now);
        } catch (IOException ignored) {
            // A full disk must not prevent showing the downloaded chart.
        }
        return response;
    }

    private static String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private void write(File file, String response, long now) throws IOException {
        Files.createDirectories(directory.toPath());
        // Written elsewhere first, so that nobody reads a half-written file.
        File temporary = File.createTempFile("response", null, directory);
        Files.write(temporary.toPath(), response.getBytes(StandardCharsets.UTF_8));
        temporary.setLastModified(now);
        Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static String fileName(String url) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(url.getBytes(StandardCharsets.UTF_8));
        StringBuilder name = new StringBuilder();
        for (byte value : hash) name.append(String.format("%02x", value));
        return name.toString();
    }
}
