package com.httpserver.handler;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import com.httpserver.NetworkMonitor;
import com.httpserver.model.Connection;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

/**
 * Server-Sent Events (SSE) handler for streaming network data.
 * 
 * SSE is a standard for pushing real-time updates from server to client.
 * The client uses EventSource API in JavaScript to receive updates.
 * 
 * SSE Message Format:
 *   data: {"your":"json"}\n\n
 * 
 * Each message must end with two newlines.
 */
public class SSEHandler implements HttpHandler {
    
    private final NetworkMonitor monitor;
    private final int intervalMs;
    
    public SSEHandler(NetworkMonitor monitor, int intervalMs) {
        this.monitor = monitor;
        this.intervalMs = intervalMs;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        // Set SSE headers
        exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        exchange.getResponseHeaders().set("Connection", "keep-alive");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        
        // Send headers with chunked transfer (0 = unknown length)
        exchange.sendResponseHeaders(200, 0);
        
        OutputStream os = exchange.getResponseBody();
        
        System.out.println("SSE client connected");

        boolean clientConnected = true;
        
        while (clientConnected) {
            try {
                // Get connections
                List<Connection> connections = monitor.getConnections();
                String json = monitor.toJsonArray(connections);
                
                // Format as SSE message
                String sseMessage = formatSSEMessage(json);
                
                // Send the message to the output stream and flush
                os.write(sseMessage.getBytes());
                os.flush();
                
                // Sleep for the interval
                Thread.sleep(intervalMs);
            } catch (IOException e) {
                // Client disconnected - this is expected
                System.out.println("SSE client disconnected");
                clientConnected = false;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                clientConnected = false;
            }
        }
        
        try {
            os.close();
        } catch (IOException ignored) {}
    }

    /**
     * Format data as SSE message.
     * 
     * @param data The data to send
     * @return Properly formatted SSE message
     */
    private String formatSSEMessage(String data) {
        return "data: " + data + "\n\n";
    }
}
