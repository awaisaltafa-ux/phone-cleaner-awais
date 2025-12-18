package com.example.phonecleaner.core.speedtest.speedtest;

import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.List;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocketFactory;

public class DownloadSpeedTest extends Thread {
    private static final String TAG = "DownloadSpeedTest";
    private static final int BUFFER_SIZE = 10240; // 10KB
    private static final int TIMEOUT_SECONDS = 8;
    private static final int CONNECTION_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 10000;

    private final String fileURL;
    private long startTime = 0;
    private long endTime = 0;
    private double downloadElapsedTime = 0;
    private int downloadedByte = 0;
    private double finalDownloadRate = 0.0;
    private volatile boolean finished = false;
    private volatile double instantDownloadRate = 0.0;

    public DownloadSpeedTest(String fileURL) {
        this.fileURL = fileURL;
    }

    private double round(double value, int places) {
        if (places < 0) throw new IllegalArgumentException();

        try {
            BigDecimal bd = BigDecimal.valueOf(value);
            bd = bd.setScale(places, RoundingMode.HALF_UP);
            return bd.doubleValue();
        } catch (Exception ex) {
            return 0.0;
        }
    }

    public double getInstantDownloadRate() {
        return instantDownloadRate;
    }

    private void setInstantDownloadRate(int downloadedByte, double elapsedTime) {
        if (downloadedByte > 0 && elapsedTime > 0) {
            // Calculate Mbps: (bytes * 8 bits/byte) / (seconds * 1,000,000 bits/Mb)
            double rate = (downloadedByte * 8.0) / (elapsedTime * 1000 * 1000);
            this.instantDownloadRate = round(rate, 2);
        } else {
            this.instantDownloadRate = 0.0;
        }
    }

    public double getFinalDownloadRate() {
        return round(finalDownloadRate, 2);
    }

    public boolean isFinished() {
        return finished;
    }

    @Override
    public void run() {
        HttpsURLConnection httpsConn = null;
        InputStream inputStream = null;

        try {
            List<String> fileUrls = Arrays.asList(
                    fileURL + "random4000x4000.jpg",
                    fileURL + "random3000x3000.jpg"
            );

            startTime = System.currentTimeMillis();

            outer:
            for (String fileUrl : fileUrls) {
                try {
                    URL url = new URL(fileUrl);
                    httpsConn = (HttpsURLConnection) url.openConnection();

                    // Configure connection
                    httpsConn.setConnectTimeout(CONNECTION_TIMEOUT_MS);
                    httpsConn.setReadTimeout(READ_TIMEOUT_MS);
                    httpsConn.setRequestMethod("GET");

                    // Configure SSL
                    httpsConn.setSSLSocketFactory((SSLSocketFactory) SSLSocketFactory.getDefault());

                    // Set hostname verifier
                    String hostname = url.getHost();
                    httpsConn.setHostnameVerifier((host, session) -> host.equals(hostname));

                    // Connect
                    httpsConn.connect();

                    int responseCode = httpsConn.getResponseCode();
                    if (responseCode != HttpURLConnection.HTTP_OK) {
                        Log.w(TAG, "HTTP error response: " + responseCode + " for URL: " + fileUrl);
                        continue; // Try next URL
                    }

                    // Download data
                    inputStream = httpsConn.getInputStream();
                    byte[] buffer = new byte[BUFFER_SIZE];
                    int bytesRead;

                    while ((bytesRead = inputStream.read(buffer)) != -1) {
                        downloadedByte += bytesRead;
                        endTime = System.currentTimeMillis();
                        downloadElapsedTime = (endTime - startTime) / 1000.0;
                        setInstantDownloadRate(downloadedByte, downloadElapsedTime);

                        // Check timeout
                        if (downloadElapsedTime >= TIMEOUT_SECONDS) {
                            break outer;
                        }
                    }

                } catch (Exception ex) {
                    Log.e(TAG, "Error downloading from: " + fileUrl, ex);
                } finally {
                    // Close resources for this URL
                    if (inputStream != null) {
                        try {
                            inputStream.close();
                        } catch (IOException e) {
                            Log.e(TAG, "Error closing input stream", e);
                        }
                        inputStream = null;
                    }
                    if (httpsConn != null) {
                        httpsConn.disconnect();
                        httpsConn = null;
                    }
                }
            }

        } catch (Exception ex) {
            Log.e(TAG, "Fatal error in download test", ex);
        } finally {
            // Calculate final rate
            endTime = System.currentTimeMillis();
            downloadElapsedTime = (endTime - startTime) / 1000.0;

            if (downloadElapsedTime > 0 && downloadedByte > 0) {
                finalDownloadRate = (downloadedByte * 8.0) / (downloadElapsedTime * 1000 * 1000);
            } else {
                finalDownloadRate = 0.0;
            }

            finished = true;
            Log.d(TAG, String.format("Download test finished: %.2f Mbps, %d bytes in %.2f seconds",
                    finalDownloadRate, downloadedByte, downloadElapsedTime));
        }
    }
}