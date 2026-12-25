package biz.kryptografische.cryptopricetracker;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

final class HttpClient {
    private static final String USER_AGENT = "CryptoPriceTracker";

    private HttpClient() {}

    static String get(String endpoint, int connectTimeoutMillis, int readTimeoutMillis)
            throws Exception {
        return new String(request(endpoint, "application/json",
                connectTimeoutMillis, readTimeoutMillis), StandardCharsets.UTF_8);
    }

    static byte[] getBytes(String endpoint, int connectTimeoutMillis, int readTimeoutMillis)
            throws Exception {
        return request(endpoint, "*/*", connectTimeoutMillis, readTimeoutMillis);
    }

    private static byte[] request(String endpoint, String accept, int connectTimeoutMillis,
                                  int readTimeoutMillis) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(connectTimeoutMillis);
            connection.setReadTimeout(readTimeoutMillis);
            connection.setRequestProperty("Accept", accept);
            connection.setRequestProperty("User-Agent", USER_AGENT);

            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("HTTP " + status);
            }
            return readFully(connection.getInputStream());
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static byte[] readFully(InputStream stream) throws Exception {
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        try (InputStream input = stream) {
            int count;
            while ((count = input.read(buffer)) >= 0) result.write(buffer, 0, count);
        }
        return result.toByteArray();
    }
}
