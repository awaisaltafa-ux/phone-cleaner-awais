package com.example.phonecleaner.core.speedtest.speedtest;


import android.util.Log;

import java.io.Closeable;
import java.io.DataOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLSocketFactory;

public class HttpUploadTest extends Thread {
    private static final String TAG = "HttpUploadTest";
    protected static final int BUFFER_SIZE = 150 * 1024; // 150KB
    protected static final int TIMEOUT_SECONDS = 8;
    protected static final int THREAD_POOL_SIZE = 4;
    protected static final int CONNECTION_TIMEOUT_MS = 10000;
    protected static final int READ_TIMEOUT_MS = 15000;

    private final String fileURL;
    private final AtomicInteger uploadedBytes = new AtomicInteger(0);
    private volatile double uploadElapsedTime = 0;
    private volatile boolean finished = false;
    private volatile double finalUploadRate = 0.0;
    private volatile long startTime;
    private volatile Exception error = null;

    public HttpUploadTest(String fileURL) {
        this.fileURL = fileURL;
    }

    private double round(double value, int places) {
        if (places < 0) throw new IllegalArgumentException();

        try {
            BigDecimal bd = BigDecimal.valueOf(value);
            bd = bd.setScale(places, RoundingMode.HALF_UP);
            return bd.doubleValue();
        } catch (Exception ex) {
            Log.w(TAG, "Error rounding value: " + value, ex);
            return 0.0;
        }
    }

    public boolean isFinished() {
        return finished;
    }

    public double getInstantUploadRate() {
        if (uploadedBytes.get() <= 0 || startTime == 0) {
            return 0.0;
        }

        long now = System.currentTimeMillis();
        double elapsedTime = (now - startTime) / 1000.0;

        if (elapsedTime <= 0) {
            return 0.0;
        }

        // Calculate Mbps: (bytes * 8 bits/byte) / (seconds * 1,000,000 bits/Mb)
        double rate = (uploadedBytes.get() * 8.0) / (elapsedTime * 1000 * 1000);
        return round(rate, 2);
    }

    public double getFinalUploadRate() {
        return round(finalUploadRate, 2);
    }

    public boolean hasError() {
        return error != null;
    }

    public Exception getError() {
        return error;
    }

    @Override
    public void run() {
        ExecutorService executor = null;

        try {
            // Validate URL
            if (fileURL == null || fileURL.trim().isEmpty()) {
                throw new IllegalArgumentException("File URL cannot be null or empty");
            }

            URL url = new URL(fileURL);
            uploadedBytes.set(0);
            startTime = System.currentTimeMillis();

            Log.d(TAG, "Starting upload test to: " + fileURL);

            // Create thread pool for concurrent uploads
            executor = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
            List<Future<?>> futures = new ArrayList<>();

            // Start multiple upload threads
            for (int i = 0; i < THREAD_POOL_SIZE; i++) {
                futures.add(executor.submit(new UploadHandler(url, uploadedBytes, startTime)));
            }

            // Wait for all threads to complete or timeout
            executor.shutdown();
            boolean completed = executor.awaitTermination(TIMEOUT_SECONDS + 5, TimeUnit.SECONDS);

            if (!completed) {
                Log.w(TAG, "Upload test timed out, forcing shutdown");
                executor.shutdownNow();
            }

            // Calculate final upload rate
            long endTime = System.currentTimeMillis();
            uploadElapsedTime = (endTime - startTime) / 1000.0;

            if (uploadElapsedTime > 0 && uploadedBytes.get() > 0) {
                finalUploadRate = (uploadedBytes.get() * 8.0) / (uploadElapsedTime * 1000 * 1000);
            } else {
                finalUploadRate = 0.0;
            }

            Log.d(TAG, String.format("Upload test finished: %.2f Mbps, %d bytes in %.2f seconds",
                    finalUploadRate, uploadedBytes.get(), uploadElapsedTime));

        } catch (Exception ex) {
            Log.e(TAG, "Upload test failed", ex);
            error = ex;
            finalUploadRate = 0.0;
        } finally {
            if (executor != null) {
                executor.shutdownNow();
            }
            finished = true;
        }
    }
}

class UploadHandler implements Runnable {
    private static final String TAG = "UploadHandler";

    private final URL url;
    private final AtomicInteger uploadedBytes;
    private final long testStartTime;

    public UploadHandler(URL url, AtomicInteger uploadedBytes, long testStartTime) {
        this.url = url;
        this.uploadedBytes = uploadedBytes;
        this.testStartTime = testStartTime;
    }

    @Override
    public void run() {
        HttpsURLConnection conn = null;
        DataOutputStream dos = null;

        try {
            byte[] buffer = new byte[HttpUploadTest.BUFFER_SIZE];
            // Fill buffer with random data
            new Random().nextBytes(buffer);

            String hostname = url.getHost();

            while (!Thread.currentThread().isInterrupted()) {
                // Check timeout
                long currentTime = System.currentTimeMillis();
                double elapsedTime = (currentTime - testStartTime) / 1000.0;
                if (elapsedTime >= HttpUploadTest.TIMEOUT_SECONDS) {
                    Log.d(TAG, "Upload handler timeout reached");
                    break;
                }

                conn = null;
                dos = null;

                try {
                    // Create connection
                    conn = (HttpsURLConnection) url.openConnection();
                    configureConnection(conn, hostname);

                    // Write data
                    dos = new DataOutputStream(conn.getOutputStream());
                    dos.write(buffer);
                    dos.flush();

                    // Check response
                    int responseCode = conn.getResponseCode();
                    if (responseCode >= 200 && responseCode < 300) {
                        // Success - update uploaded bytes
                        uploadedBytes.addAndGet(buffer.length);
                        Log.v(TAG, "Upload successful, response: " + responseCode);
                    } else {
                        Log.w(TAG, "Upload failed with response: " + responseCode);
                        break;
                    }

                } catch (SSLException e) {
                    Log.w(TAG, "SSL error during upload", e);
                    break;
                } catch (IOException e) {
                    Log.w(TAG, "Network error during upload", e);
                    break;
                } finally {
                    // Cleanup for this iteration
                    closeQuietly(dos);
                    if (conn != null) {
                        conn.disconnect();
                    }
                }

                // Small delay between requests to prevent overwhelming the server
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }

        } catch (Exception ex) {
            Log.e(TAG, "Upload handler failed", ex);
        } finally {
            closeQuietly(dos);
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private void configureConnection(HttpsURLConnection conn, String hostname) throws IOException {
        conn.setDoOutput(true);
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(HttpUploadTest.CONNECTION_TIMEOUT_MS);
        conn.setReadTimeout(HttpUploadTest.READ_TIMEOUT_MS);

        // Set request properties
        conn.setRequestProperty("Connection", "Keep-Alive");
        conn.setRequestProperty("Content-Type", "application/octet-stream");
        conn.setRequestProperty("User-Agent", "SpeedTest/1.0");

        // Configure SSL
        conn.setSSLSocketFactory((SSLSocketFactory) SSLSocketFactory.getDefault());
        conn.setHostnameVerifier((host, session) -> host.equals(hostname));
    }

    private void closeQuietly(Closeable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (IOException e) {
                Log.w(TAG, "Error closing resource", e);
            }
        }
    }
}