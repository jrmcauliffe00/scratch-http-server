package com.httpserver;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import com.httpserver.handler.SSEHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executors;

public class Server {
    private static final int PORT = 8080;
    private static final Path STATIC_DIR = Path.of("src/main/resources/static");
    private static final int SSE_INTERVAL_MS = 2000; // Update every 2 seconds

    public static void main(String[] args) throws IOException {
        // Create shared NetworkMonitor instance
        NetworkMonitor monitor = new NetworkMonitor();
        
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        
        // Static files (HTML, CSS, JS)
        server.createContext("/", new StaticFileHandler());
        
        // API endpoints
        server.createContext("/health", new HealthHandler());
        server.createContext("/api/connections", new ConnectionsHandler(monitor));
        
        // SSE endpoint for real-time streaming
        server.createContext("/api/stream", new SSEHandler(monitor, SSE_INTERVAL_MS));
        
        // Use thread pool for concurrent connections (needed for SSE)
        server.setExecutor(Executors.newFixedThreadPool(10));
        server.start();
        
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║    Network Monitor Server Started      ║");
        System.out.println("╠════════════════════════════════════════╣");
        System.out.println("║  URL: http://localhost:" + PORT + "             ║");
        System.out.println("║                                        ║");
        System.out.println("║  Endpoints:                            ║");
        System.out.println("║    /              - Dashboard UI       ║");
        System.out.println("║    /api/connections - Get connections  ║");
        System.out.println("║    /api/stream   - SSE real-time feed  ║");
        System.out.println("║    /health       - Health check        ║");
        System.out.println("╚════════════════════════════════════════╝");
    }

    /**
     * Serves static files from the static directory.
     */
    static class StaticFileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            
            // Default to index.html for root path
            if (path.equals("/")) {
                path = "/index.html";
            }
            
            Path filePath = STATIC_DIR.resolve(path.substring(1));
            
            if (Files.exists(filePath) && !Files.isDirectory(filePath)) {
                byte[] fileBytes = Files.readAllBytes(filePath);
                String contentType = getContentType(filePath.toString());
                
                exchange.getResponseHeaders().set("Content-Type", contentType);
                exchange.sendResponseHeaders(200, fileBytes.length);
                
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(fileBytes);
                }
            } else {
                String response = "404 Not Found";
                exchange.sendResponseHeaders(404, response.length());
                
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response.getBytes());
                }
            }
        }
        
        private String getContentType(String path) {
            if (path.endsWith(".html")) return "text/html; charset=UTF-8";
            if (path.endsWith(".css")) return "text/css; charset=UTF-8";
            if (path.endsWith(".js")) return "application/javascript; charset=UTF-8";
            if (path.endsWith(".json")) return "application/json; charset=UTF-8";
            if (path.endsWith(".png")) return "image/png";
            if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
            if (path.endsWith(".svg")) return "image/svg+xml";
            return "text/plain; charset=UTF-8";
        }
    }

    /**
     * Returns current connections as JSON (one-time snapshot).
     */
    static class ConnectionsHandler implements HttpHandler {
        private final NetworkMonitor monitor;
        
        public ConnectionsHandler(NetworkMonitor monitor) {
            this.monitor = monitor;
        }
        
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String response = monitor.toJsonArray(monitor.getConnections());
            
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.getBytes().length);
            
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response.getBytes());
            }
        }
    }

    /**
     * Health check endpoint.
     */
    static class HealthHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String response = "{\"status\": \"ok\", \"timestamp\": " + System.currentTimeMillis() + "}";
            
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.getBytes().length);
            
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response.getBytes());
            }
        }
    }
}
