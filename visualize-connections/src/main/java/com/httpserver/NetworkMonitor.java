package com.httpserver;

import com.httpserver.model.Connection;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Monitors network connections on the local system.
 * 
 * Uses OS commands to gather connection data:
 * - macOS/Linux: netstat -an
 * - Alternative: lsof -i -P -n
 */
public class NetworkMonitor {

    /**
     * Get all active network connections.
     * 
     * @return List of Connection objects representing current connections
     */
    public List<Connection> getConnections() throws IOException {
        List<Connection> connections = new ArrayList<>();
        
        // Execute netstat command
        ProcessBuilder pb = new ProcessBuilder("netstat", "-an");
        pb.redirectErrorStream(true);
        Process process = pb.start();
        
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream()))) {
            
            String line;
            while ((line = reader.readLine()) != null) {
                // Skip header lines and non-connection lines
                if (shouldSkipLine(line)) {
                    continue;
                }
                
                Connection conn = parseLine(line);
                if (conn != null) {
                    connections.add(conn);
                }
            }
        }
        
        return connections;
    }

    /**
     * Determines if a line from netstat output should be skipped.
     * 
     * @param line The raw line from netstat
     * @return true if the line should be skipped
     */
    private boolean shouldSkipLine(String line) {
        // Skip empty lines
        if (line == null || line.trim().isEmpty()) {
            return true;
        }
        
        // Skip header lines (they typically contain these strings)
        if (line.contains("Active Internet") || 
            line.contains("Proto") ||
            line.contains("Active LOCAL") ||
            line.contains("Active UNIX")) {
            return true;
        }
        
        // Only process TCP/UDP lines
        String trimmed = line.trim().toLowerCase();
        return !trimmed.startsWith("tcp") && !trimmed.startsWith("udp");
    }

    /**
     * Parse a netstat output line into a Connection object.
     * 
     * Example netstat -an output on macOS:
     * tcp4       0      0  192.168.1.100.55432    142.250.80.46.443      ESTABLISHED
     * tcp4       0      0  *.3000                 *.*                    LISTEN
     * tcp6       0      0  ::1.5432               *.*                    LISTEN
     * udp4       0      0  *.5353                 *.*                    
     * 
     * Columns: Proto | Recv-Q | Send-Q | Local Address | Foreign Address | State
     * 
     * @param line A single line from netstat output
     * @return A Connection object, or null if parsing fails
     */
    private Connection parseLine(String line) {
        try {
            // Split by whitespace
            String[] parts = line.trim().split("\\s+");
            
            // Need at least 5 parts: proto, recv-q, send-q, local, foreign
            if (parts.length < 5) {
                return null;
            }
            
            Connection conn = new Connection();
            
            // Protocol (first column)
            conn.setProtocol(parts[0]);
            
            // Local address and port (4th column, index 3)
            String[] localParts = parseAddressPort(parts[3]);
            if (localParts != null) {
                conn.setLocalAddress(localParts[0]);
                try {
                    conn.setLocalPort(Integer.parseInt(localParts[1]));
                } catch (NumberFormatException e) {
                    conn.setLocalPort(0);
                }
            }
            
            // Remote address and port (5th column, index 4)
            String[] remoteParts = parseAddressPort(parts[4]);
            if (remoteParts != null) {
                conn.setRemoteAddress(remoteParts[0]);
                try {
                    conn.setRemotePort(Integer.parseInt(remoteParts[1]));
                } catch (NumberFormatException e) {
                    conn.setRemotePort(0);
                }
            }
            
            // State (6th column, index 5) - may not exist for UDP
            if (parts.length >= 6) {
                conn.setState(parts[5]);
            } else {
                conn.setState("");
            }
            
            return conn;
        } catch (Exception e) {
            // Parsing failed, return null
            return null;
        }
    }

    /**
     * Parse address.port format used by macOS netstat.
     * 
     * Examples:
     *   "192.168.1.100.55432" -> ["192.168.1.100", "55432"]
     *   "*.3000" -> ["*", "3000"]
     *   "::1.5432" -> ["::1", "5432"]
     *   "*.*" -> ["*", "*"]
     * 
     * @param addressPort Combined address.port string
     * @return String array with [address, port], or null if invalid
     */
    public String[] parseAddressPort(String addressPort) {
        if (addressPort == null || addressPort.isEmpty()) {
            return null;
        }
        
        // Special case: "*.*" means all interfaces, all ports
        if (addressPort.equals("*.*")) {
            return new String[]{"*", "*"};
        }
        
        // Find the last dot - port is after it
        int lastDot = addressPort.lastIndexOf('.');
        
        if (lastDot == -1 || lastDot == addressPort.length() - 1) {
            return null;
        }
        
        String address = addressPort.substring(0, lastDot);
        String port = addressPort.substring(lastDot + 1);
        
        return new String[]{address, port};
    }

    /**
     * Convert a list of connections to a JSON array string.
     * 
     * @param connections List of connections
     * @return JSON array string
     */
    public String toJsonArray(List<Connection> connections) {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        
        for (int i = 0; i < connections.size(); i++) {
            sb.append(connections.get(i).toJson());
            if (i < connections.size() - 1) {
                sb.append(",");
            }
        }
        
        sb.append("]");
        return sb.toString();
    }
}
