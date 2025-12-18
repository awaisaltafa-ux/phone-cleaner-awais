package com.example.phonecleaner.core.speedtest.speedtest;

import android.util.Log;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

public class getSpeedTestHostsHandler extends Thread {
    private static final String TAG = "SpeedTestHostsHandler";

    private final HashMap<Integer, String> mapKey = new HashMap<>();
    private final HashMap<Integer, List<String>> mapValue = new HashMap<>();
    private volatile double selfLat = 0.0;
    private volatile double selfLon = 0.0;
    private volatile boolean finished = false;
    private volatile Exception error = null;

    public HashMap<Integer, String> getMapKey() {
        return new HashMap<>(mapKey); // Return copy for thread safety
    }

    public HashMap<Integer, List<String>> getMapValue() {
        return new HashMap<>(mapValue); // Return copy for thread safety
    }

    public double getSelfLat() {
        return selfLat;
    }

    public double getSelfLon() {
        return selfLon;
    }

    public boolean isFinished() {
        return finished;
    }

    public boolean hasError() {
        return error != null;
    }

    public Exception getError() {
        return error;
    }

    @Override
    public void run() {
        InputStream configStream = null;
        InputStream serversStream = null;
        BufferedReader br = null;

        try {
            // Step 1: Get user location from config
            getSelfLocation();

            // Step 2: Get server list
            getServerList();

            Log.d(TAG, String.format("Successfully loaded %d servers. Location: lat=%.4f, lon=%.4f",
                    mapKey.size(), selfLat, selfLon));

        } catch (Exception ex) {
            Log.e(TAG, "Failed to load speed test hosts", ex);
            error = ex;
        } finally {
            // Close resources
            closeQuietly(configStream);
            closeQuietly(serversStream);
            closeQuietly(br);
            finished = true;
        }
    }

    private void getSelfLocation() throws IOException {
        HttpURLConnection connection = null;
        InputStream is = null;

        try {
            URL url = new URL("https://www.speedtest.net/speedtest-config.php");
            connection = (HttpURLConnection) url.openConnection();
            configureConnection(connection);

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP error code: " + responseCode);
            }

            is = connection.getInputStream();
            StringBuilder buffer = new StringBuilder();
            byte[] data = new byte[4096];
            int bytesRead;

            while ((bytesRead = is.read(data)) != -1) {
                buffer.append(new String(data, 0, bytesRead));
                String content = buffer.toString();

                // Parse latitude and longitude from XML
                if (content.contains("lat=") && content.contains("lon=")) {
                    selfLat = parseDoubleFromXml(content, "lat");
                    selfLon = parseDoubleFromXml(content, "lon");

                    if (selfLat != 0.0 && selfLon != 0.0) {
                        Log.d(TAG, String.format("Detected location: lat=%.4f, lon=%.4f", selfLat, selfLon));
                        break;
                    }
                }

                // Prevent infinite loop with reasonable limit
                if (buffer.length() > 100000) { // ~100KB limit
                    Log.w(TAG, "Location data not found in reasonable payload size");
                    break;
                }
            }

        } finally {
            closeQuietly(is);
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void getServerList() throws IOException {
        HttpURLConnection connection = null;
        BufferedReader br = null;

        try {
            URL url = new URL("https://www.speedtest.net/speedtest-servers-static.php");
            connection = (HttpURLConnection) url.openConnection();
            configureConnection(connection);

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP error code: " + responseCode);
            }

            br = new BufferedReader(new InputStreamReader(connection.getInputStream()));
            String line;
            int count = 0;

            while ((line = br.readLine()) != null) {
                if (line.contains("<server ")) {
                    try {
                        ServerInfo serverInfo = parseServerLine(line);
                        if (serverInfo != null) {
                            mapKey.put(count, serverInfo.uploadAddress);
                            mapValue.put(count, Arrays.asList(
                                    serverInfo.lat,
                                    serverInfo.lon,
                                    serverInfo.name,
                                    serverInfo.country,
                                    serverInfo.cc,
                                    serverInfo.sponsor,
                                    serverInfo.host
                            ));
                            count++;
                        }
                    } catch (Exception e) {
                        Log.w(TAG, "Failed to parse server line: " + line, e);
                    }
                }
            }

            Log.d(TAG, "Successfully parsed " + count + " servers");

        } finally {
            closeQuietly(br);
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private ServerInfo parseServerLine(String line) {
        try {
            // Use proper XML parsing instead of string splitting
            String uploadAddress = extractXmlAttribute(line, "url");
            String lat = extractXmlAttribute(line, "lat");
            String lon = extractXmlAttribute(line, "lon");
            String name = extractXmlAttribute(line, "name");
            String country = extractXmlAttribute(line, "country");
            String cc = extractXmlAttribute(line, "cc");
            String sponsor = extractXmlAttribute(line, "sponsor");
            String host = extractXmlAttribute(line, "host");

            // Validate required fields
            if (uploadAddress == null || lat == null || lon == null) {
                return null;
            }

            return new ServerInfo(uploadAddress, lat, lon, name, country, cc, sponsor, host);

        } catch (Exception e) {
            Log.w(TAG, "Error parsing server line", e);
            return null;
        }
    }

    private String extractXmlAttribute(String line, String attributeName) {
        try {
            String pattern = attributeName + "=\"([^\"]+)\"";
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
            java.util.regex.Matcher m = p.matcher(line);
            if (m.find()) {
                return m.group(1);
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to extract attribute: " + attributeName, e);
        }
        return null;
    }

    private double parseDoubleFromXml(String content, String attributeName) {
        try {
            String pattern = attributeName + "=\"([^\"]+)\"";
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
            java.util.regex.Matcher m = p.matcher(content);
            if (m.find()) {
                return Double.parseDouble(m.group(1));
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to parse double for attribute: " + attributeName, e);
        }
        return 0.0;
    }

    private void configureConnection(HttpURLConnection connection) throws IOException {
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (compatible; SpeedTest)");
        connection.setRequestProperty("Accept", "application/xml, text/xml, */*");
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

    // Helper class to store server information
    private static class ServerInfo {
        final String uploadAddress;
        final String lat;
        final String lon;
        final String name;
        final String country;
        final String cc;
        final String sponsor;
        final String host;

        ServerInfo(String uploadAddress, String lat, String lon, String name,
                   String country, String cc, String sponsor, String host) {
            this.uploadAddress = uploadAddress;
            this.lat = lat;
            this.lon = lon;
            this.name = name;
            this.country = country;
            this.cc = cc;
            this.sponsor = sponsor;
            this.host = host;
        }
    }
}