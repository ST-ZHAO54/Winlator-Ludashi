package com.zhao.pocketdeck.contents;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;

import com.zhao.pocketdeck.core.Callback;
import java.net.URL;
import java.net.URLConnection;

public class Downloader {
    private static final java.util.concurrent.atomic.AtomicInteger active = new java.util.concurrent.atomic.AtomicInteger();
    public static boolean isBusy() { return active.get() > 0; }

    public static boolean downloadFile(String address, File file) {
        return downloadFile(address, file, null);
    }

    public static boolean downloadFile(String address, File file, Callback<Integer> progressCallback) {
        if (!com.zhao.pocketdeck.core.ContainerSessionGate.transfer()) return false;
        active.incrementAndGet();
        try {
            URL url = new URL(address);
            URLConnection connection = url.openConnection();
            connection.connect();

            long contentLength = connection.getContentLengthLong();
            long downloadedSize = 0;
            int lastProgress = -1;

            try (InputStream input = connection.getInputStream();
                 OutputStream output = new FileOutputStream(file.getAbsolutePath())) {
                byte[] data = new byte[8192];
                int count;
                while ((count = input.read(data)) != -1) {
                    output.write(data, 0, count);
                    if (progressCallback != null && contentLength > 0) {
                        downloadedSize += count;
                        int progress = Math.min(100, (int)(downloadedSize * 100 / contentLength));
                        if (progress != lastProgress) {
                            lastProgress = progress;
                            progressCallback.call(progress);
                        }
                    }
                }
                output.flush();
            }
            if (progressCallback != null) progressCallback.call(100);
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally { active.decrementAndGet(); com.zhao.pocketdeck.core.ContainerSessionGate.transferred(); }
    }

    /**
     * GitHub raw is commonly unreachable in mainland China. Keep the original URL first, then
     * retry through a CDN mirror so catalog pages still load.
     */
    private static String[] mirrorCandidates(String address) {
        String prefix = "https://raw.githubusercontent.com/";
        if (!address.startsWith(prefix)) return new String[]{address};
        String rest = address.substring(prefix.length());
        int a = rest.indexOf('/');
        int b = a < 0 ? -1 : rest.indexOf('/', a + 1);
        int c = b < 0 ? -1 : rest.indexOf('/', b + 1);
        if (c < 0) return new String[]{address};
        String jsdelivr = "https://cdn.jsdelivr.net/gh/" + rest.substring(0, a) + "/" + rest.substring(a + 1, b)
                + "@" + rest.substring(b + 1, c) + "/" + rest.substring(c + 1);
        return new String[]{address, jsdelivr, "https://ghfast.top/" + address};
    }

    public static String downloadString(String address) {
        for (String candidate : mirrorCandidates(address)) {
            try {
                URL url = new URL(candidate);
                URLConnection connection = url.openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                try (InputStream input = connection.getInputStream();
                     BufferedReader reader = new BufferedReader(new InputStreamReader(input))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line).append("\n");
                    }
                    return sb.toString();
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return null;
    }
}
