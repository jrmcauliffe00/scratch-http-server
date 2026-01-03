package com.httpserver.model;

/**
 * Represents a network connection on the system.
 * 
 * Example netstat output on macOS:
 * tcp4  0  0  192.168.1.100.55432  142.250.80.46.443  ESTABLISHED
 */
public class Connection {
    private String protocol;      // tcp4, tcp6, udp4, udp6
    private String localAddress;  // e.g., 192.168.1.100
    private int localPort;        // e.g., 55432
    private String remoteAddress; // e.g., 142.250.80.46
    private int remotePort;       // e.g., 443
    private String state;         // ESTABLISHED, LISTEN, TIME_WAIT, etc.
    private String process;       // Process name (if available)

    public Connection() {}

    // Getters and setters for all fields

    public String getProtocol() {
        return protocol;
    }

    public void setProtocol(String protocol) {
        this.protocol = protocol;
    }

    public String getLocalAddress() {
        return localAddress;
    }

    public void setLocalAddress(String localAddress) {
        this.localAddress = localAddress;
    }

    public int getLocalPort() {
        return localPort;
    }

    public void setLocalPort(int localPort) {
        this.localPort = localPort;
    }

    public String getRemoteAddress() {
        return remoteAddress;
    }

    public void setRemoteAddress(String remoteAddress) {
        this.remoteAddress = remoteAddress;
    }

    public int getRemotePort() {
        return remotePort;
    }

    public void setRemotePort(int remotePort) {
        this.remotePort = remotePort;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getProcess() {
        return process;
    }

    public void setProcess(String process) {
        this.process = process;
    }

    /**
     * 
     * Convert this Connection to a JSON string.
     * Don't use external libraries - build the string manually.
     * 
     * Expected output format:
     * {"protocol":"tcp4","localAddress":"192.168.1.100","localPort":55432,...}
     */
    public String toJson() {
        // Hint: Use StringBuilder or String concatenation
        // Remember to escape any special characters in strings
        // input is a json object with the following fields:
        // protocol, localAddress, localPort, remoteAddress, remotePort, state, process
        // output is a json object with the following fields:
        // protocol, localAddress, localPort, remoteAddress, remotePort, state, process
        // the output should be a valid json object with the fields in the same order as the input
        // the output should be a valid json object with the fields in the same order as the input
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"protocol\":\"").append(protocol == null ? "" : protocol.replace("\"", "\\\"")).append("\",");
        sb.append("\"localAddress\":\"").append(localAddress == null ? "" : localAddress.replace("\"", "\\\"")).append("\",");
        sb.append("\"localPort\":").append(localPort).append(",");
        sb.append("\"remoteAddress\":\"").append(remoteAddress == null ? "" : remoteAddress.replace("\"", "\\\"")).append("\",");
        sb.append("\"remotePort\":").append(remotePort).append(",");
        sb.append("\"state\":\"").append(state == null ? "" : state.replace("\"", "\\\"")).append("\",");
        sb.append("\"process\":\"").append(process == null ? "" : process.replace("\"", "\\\"")).append("\"");
        sb.append("}");
        return sb.toString();
    }
}

