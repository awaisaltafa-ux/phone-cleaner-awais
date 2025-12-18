package com.example.phonecleaner.core.speedtest.speedtest;

import android.os.Build;
import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;

/**
 * @author erdigurbuz
 */
public class PingTest extends Thread {
    private static final String TAG = "PingTest";

    private final String server;
    private final int count;
    private volatile double instantRtt = 0;
    private volatile double avgRtt = 0.0;
    private volatile boolean finished = false;
    private volatile boolean started = false;
    private volatile Exception error = null;

    public PingTest(String serverIpAddress, int pingTryCount) {
        this.server = serverIpAddress;
        this.count = pingTryCount;
    }

    public double getAvgRtt() {
        return avgRtt;
    }

    public double getInstantRtt() {
        return instantRtt;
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
        started = true;
        BufferedReader in = null;
        Process pr = null;

        try {
            // Validate input parameters
            if (server == null || server.trim().isEmpty()) {
                throw new IllegalArgumentException("Server address cannot be null or empty");
            }

            if (count <= 0 || count > 10) {
                throw new IllegalArgumentException("Ping count must be between 1 and 10");
            }

            // Use array format for ProcessBuilder to avoid shell injection and parsing issues
            ProcessBuilder ps = new ProcessBuilder("ping", "-c", String.valueOf(count), "-W", "5", this.server);

            // For Windows compatibility, you might need:
            // ProcessBuilder ps = new ProcessBuilder("ping", "-n", String.valueOf(count), "-w", "5000", this.server);

            ps.redirectErrorStream(true);
            pr = ps.start();

            in = new BufferedReader(new InputStreamReader(pr.getInputStream()));
            String line;
            boolean success = false;

            while ((line = in.readLine()) != null) {
                Log.d(TAG, "Ping output: " + line);

                // Parse instant RTT from lines like: "64 bytes from 8.8.8.8: icmp_seq=0 ttl=117 time=12.6 ms"
                if (line.contains("time=")) {
                    try {
                        String[] parts = line.split("time=");
                        if (parts.length > 1) {
                            String timePart = parts[1].split(" ")[0]; // Get "12.6" from "12.6 ms"
                            instantRtt = Double.parseDouble(timePart);
                            success = true;
                        }
                    } catch (Exception e) {
                        Log.w(TAG, "Failed to parse instant RTT from: " + line, e);
                    }
                }

                // Parse average RTT from lines like: "rtt min/avg/max/mdev = 12.654/15.789/18.123/2.123 ms"
                if (line.startsWith("rtt ") || line.contains("min/avg/max")) {
                    try {
                        String[] parts = line.split("/");
                        if (parts.length >= 5) {
                            // The 4th element (index 3) is typically the average
                            avgRtt = Double.parseDouble(parts[3]);
                            Log.d(TAG, "Parsed average RTT: " + avgRtt + " ms");
                            break;
                        }
                    } catch (Exception e) {
                        Log.w(TAG, "Failed to parse average RTT from: " + line, e);
                    }
                }

                // Check for failure conditions
                if (line.contains("100% packet loss") ||
                        line.contains("Unreachable") ||
                        line.contains("Unknown") ||
                        line.contains("Request timeout") ||
                        line.contains("Network is unreachable")) {
                    Log.w(TAG, "Ping failed: " + line);
                    success = false;
                    break;
                }
            }

            // Wait for process to complete with timeout
            boolean exited = false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                exited = pr.waitFor(30, TimeUnit.SECONDS);
            }
            if (!exited) {
                Log.w(TAG, "Ping process timed out");
                pr.destroy();
            }

            int exitCode = pr.exitValue();
            if (exitCode != 0) {
                Log.w(TAG, "Ping process exited with code: " + exitCode);
            }

            // If we couldn't parse average RTT but have successful pings, use the last instant RTT
            if (avgRtt == 0.0 && success && instantRtt > 0) {
                avgRtt = instantRtt;
                Log.d(TAG, "Using last instant RTT as average: " + avgRtt + " ms");
            }

            if (!success) {
                Log.w(TAG, "No successful ping responses received");
                avgRtt = 0.0;
                instantRtt = 0.0;
            }

        } catch (Exception e) {
            Log.e(TAG, "Ping test failed for server: " + server, e);
            error = e;
            avgRtt = 0.0;
            instantRtt = 0.0;
        } finally {
            // Clean up resources
            if (in != null) {
                try {
                    in.close();
                } catch (IOException e) {
                    Log.w(TAG, "Failed to close input stream", e);
                }
            }
            if (pr != null) {
                pr.destroy();
            }
            finished = true;
            Log.d(TAG, String.format("Ping test finished. Avg RTT: %.2f ms, Instant RTT: %.2f ms", avgRtt, instantRtt));
        }
    }
}