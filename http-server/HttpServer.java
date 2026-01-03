import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * A bare-bones HTTP/1.1 server built from scratch using TCP sockets.
 * 
 * Architecture:
 *   [This code]     - HTTP parsing & response generation
 *   [TCP/IP]        - Java's ServerSocket/Socket (handled by JVM + OS)
 *   [Network HW]    - OS drivers
 */
public class HttpServer {
    
    private final int port;
    private final Path webRoot;
    
    public HttpServer(int port, Path webRoot) {
        this.port = port;
        this.webRoot = webRoot;
    }
    
    public void start() throws IOException {
        // Step 1: Create a TCP socket bound to our port
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("══════════════════════════════════════════════════");
            System.out.println("  HTTP Server listening on port " + port);
            System.out.println("  Web root: " + webRoot.toAbsolutePath());
            System.out.println("  Open http://localhost:" + port + " in your browser");
            System.out.println("══════════════════════════════════════════════════");
            
            // Step 2: Accept connections forever
            while (true) {
                // This blocks until a client connects
                Socket clientSocket = serverSocket.accept();
                
                // Handle each connection (single-threaded for simplicity)
                handleConnection(clientSocket);
            }
        }
    }
    
    private void handleConnection(Socket clientSocket) {
        String clientAddr = clientSocket.getInetAddress().getHostAddress();
        System.out.println("\n┌─ New connection from " + clientAddr);
        
        try (
            // Raw byte streams from the TCP socket
            InputStream in = clientSocket.getInputStream();
            OutputStream out = clientSocket.getOutputStream();
            
            // Wrap in readers/writers for easier text handling
            BufferedReader reader = new BufferedReader(new InputStreamReader(in));
            PrintWriter writer = new PrintWriter(out, false)
        ) {
            // Step 3: Read and parse the HTTP request
            HttpRequest request = parseRequest(reader);
            
            if (request != null) {
                System.out.println("│  " + request.method + " " + request.path + " " + request.version);
                
                // Step 4: Generate and send the HTTP response
                HttpResponse response = handleRequest(request);
                sendResponse(out, writer, response);
                
                System.out.println("│  → " + response.statusCode + " " + response.statusText);
            }
            
        } catch (IOException e) {
            System.out.println("│  Error: " + e.getMessage());
        } finally {
            try {
                clientSocket.close();
            } catch (IOException e) {
                // Ignore close errors
            }
            System.out.println("└─ Connection closed");
        }
    }
    
    /**
     * Parse raw HTTP request text from the socket.
     * 
     * HTTP Request format:
     *   GET /path HTTP/1.1\r\n
     *   Header-Name: Header-Value\r\n
     *   Another-Header: Value\r\n
     *   \r\n
     *   [optional body]
     */
    private HttpRequest parseRequest(BufferedReader reader) throws IOException {
        // Read the request line (e.g., "GET /index.html HTTP/1.1")
        String requestLine = reader.readLine();
        
        if (requestLine == null || requestLine.isEmpty()) {
            return null;
        }
        
        // Parse: METHOD PATH VERSION
        String[] parts = requestLine.split(" ");
        if (parts.length != 3) {
            return null;
        }
        
        HttpRequest request = new HttpRequest();
        request.method = parts[0];    // GET, POST, etc.
        request.path = parts[1];      // /index.html
        request.version = parts[2];   // HTTP/1.1
        
        // Read headers until we hit an empty line
        String headerLine;
        while ((headerLine = reader.readLine()) != null && !headerLine.isEmpty()) {
            int colonIndex = headerLine.indexOf(':');
            if (colonIndex > 0) {
                String name = headerLine.substring(0, colonIndex).trim();
                String value = headerLine.substring(colonIndex + 1).trim();
                request.headers.put(name.toLowerCase(), value);
            }
        }
        
        return request;
    }
    
    /**
     * Route the request and generate a response.
     */
    private HttpResponse handleRequest(HttpRequest request) {
        // Only handle GET for now
        if (!request.method.equals("GET")) {
            return errorResponse(405, "Method Not Allowed", 
                "This server only supports GET requests.");
        }
        
        // Normalize the path
        String path = request.path;
        if (path.equals("/")) {
            path = "/index.html";
        }
        
        // Security: prevent directory traversal attacks
        if (path.contains("..")) {
            return errorResponse(403, "Forbidden", "Nice try!");
        }
        
        // Try to serve a static file
        Path filePath = webRoot.resolve(path.substring(1)); // Remove leading /
        
        if (Files.exists(filePath) && Files.isRegularFile(filePath)) {
            return serveFile(filePath);
        } else {
            return errorResponse(404, "Not Found", 
                "The requested resource '" + request.path + "' was not found.");
        }
    }
    
    /**
     * Read a file and create an HTTP response.
     */
    private HttpResponse serveFile(Path filePath) {
        try {
            byte[] content = Files.readAllBytes(filePath);
            String contentType = guessContentType(filePath.toString());
            
            HttpResponse response = new HttpResponse();
            response.statusCode = 200;
            response.statusText = "OK";
            response.headers.put("Content-Type", contentType);
            response.headers.put("Content-Length", String.valueOf(content.length));
            response.body = content;
            
            return response;
            
        } catch (IOException e) {
            return errorResponse(500, "Internal Server Error", 
                "Failed to read file: " + e.getMessage());
        }
    }
    
    /**
     * Create an error response with an HTML body.
     */
    private HttpResponse errorResponse(int code, String status, String message) {
        String html = """
            <!DOCTYPE html>
            <html>
            <head>
                <title>%d %s</title>
                <style>
                    body { font-family: system-ui; max-width: 600px; margin: 100px auto; text-align: center; }
                    h1 { color: #e74c3c; }
                </style>
            </head>
            <body>
                <h1>%d %s</h1>
                <p>%s</p>
            </body>
            </html>
            """.formatted(code, status, code, status, message);
        
        HttpResponse response = new HttpResponse();
        response.statusCode = code;
        response.statusText = status;
        response.headers.put("Content-Type", "text/html; charset=UTF-8");
        response.body = html.getBytes();
        response.headers.put("Content-Length", String.valueOf(response.body.length));
        
        return response;
    }
    
    /**
     * Write the HTTP response to the socket.
     * 
     * HTTP Response format:
     *   HTTP/1.1 200 OK\r\n
     *   Content-Type: text/html\r\n
     *   Content-Length: 1234\r\n
     *   \r\n
     *   [body bytes]
     */
    private void sendResponse(OutputStream out, PrintWriter writer, HttpResponse response) 
            throws IOException {
        
        // Status line
        writer.print("HTTP/1.1 " + response.statusCode + " " + response.statusText + "\r\n");
        
        // Add standard headers
        response.headers.put("Server", "ScratchHTTP/1.0");
        response.headers.put("Date", DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now()));
        response.headers.put("Connection", "close");
        
        // Write all headers
        for (Map.Entry<String, String> header : response.headers.entrySet()) {
            writer.print(header.getKey() + ": " + header.getValue() + "\r\n");
        }
        
        // Empty line separates headers from body
        writer.print("\r\n");
        writer.flush();
        
        // Write body bytes directly to output stream
        if (response.body != null) {
            out.write(response.body);
            out.flush();
        }
    }
    
    /**
     * Guess MIME type from file extension.
     */
    private String guessContentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=UTF-8";
        if (path.endsWith(".css"))  return "text/css; charset=UTF-8";
        if (path.endsWith(".js"))   return "application/javascript; charset=UTF-8";
        if (path.endsWith(".json")) return "application/json; charset=UTF-8";
        if (path.endsWith(".png"))  return "image/png";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
        if (path.endsWith(".gif"))  return "image/gif";
        if (path.endsWith(".svg"))  return "image/svg+xml";
        if (path.endsWith(".ico"))  return "image/x-icon";
        if (path.endsWith(".txt"))  return "text/plain; charset=UTF-8";
        return "application/octet-stream";
    }
    
    // ─────────────────────────────────────────────────────────────
    // Simple data classes to hold parsed request/response
    // ─────────────────────────────────────────────────────────────
    
    static class HttpRequest {
        String method;
        String path;
        String version;
        Map<String, String> headers = new HashMap<>();
    }
    
    static class HttpResponse {
        int statusCode;
        String statusText;
        Map<String, String> headers = new LinkedHashMap<>();
        byte[] body;
    }
    
    // ─────────────────────────────────────────────────────────────
    // Entry point
    // ─────────────────────────────────────────────────────────────
    
    public static void main(String[] args) {
        int port = 8080;
        Path webRoot = Path.of("www");
        
        // Parse command line args
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-p") && i + 1 < args.length) {
                port = Integer.parseInt(args[++i]);
            } else if (args[i].equals("-r") && i + 1 < args.length) {
                webRoot = Path.of(args[++i]);
            }
        }
        
        // Create web root if it doesn't exist
        try {
            Files.createDirectories(webRoot);
            
            // Create a default index.html if none exists
            Path indexPath = webRoot.resolve("index.html");
            if (!Files.exists(indexPath)) {
                Files.writeString(indexPath, DEFAULT_INDEX_HTML);
                System.out.println("Created default index.html");
            }
            
        } catch (IOException e) {
            System.err.println("Failed to create web root: " + e.getMessage());
            System.exit(1);
        }
        
        // Start the server
        try {
            new HttpServer(port, webRoot).start();
        } catch (IOException e) {
            System.err.println("Server error: " + e.getMessage());
            System.exit(1);
        }
    }
    
    private static final String DEFAULT_INDEX_HTML = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>Scratch HTTP Server</title>
            <style>
                * { box-sizing: border-box; margin: 0; padding: 0; }
                
                body {
                    font-family: 'SF Mono', 'Fira Code', 'Consolas', monospace;
                    background: linear-gradient(135deg, #1a1a2e 0%, #16213e 50%, #0f3460 100%);
                    min-height: 100vh;
                    display: flex;
                    justify-content: center;
                    align-items: center;
                    color: #e8e8e8;
                }
                
                .container {
                    background: rgba(255, 255, 255, 0.03);
                    border: 1px solid rgba(255, 255, 255, 0.1);
                    border-radius: 16px;
                    padding: 3rem;
                    max-width: 600px;
                    backdrop-filter: blur(10px);
                    box-shadow: 0 25px 50px rgba(0, 0, 0, 0.3);
                }
                
                h1 {
                    font-size: 2rem;
                    margin-bottom: 1rem;
                    background: linear-gradient(90deg, #00d9ff, #00ff88);
                    -webkit-background-clip: text;
                    -webkit-text-fill-color: transparent;
                    background-clip: text;
                }
                
                .subtitle {
                    color: #888;
                    margin-bottom: 2rem;
                    font-size: 0.9rem;
                }
                
                .stack {
                    background: rgba(0, 0, 0, 0.3);
                    border-radius: 8px;
                    padding: 1.5rem;
                    margin: 1.5rem 0;
                }
                
                .layer {
                    display: flex;
                    align-items: center;
                    padding: 0.75rem 1rem;
                    margin: 0.5rem 0;
                    border-radius: 6px;
                    font-size: 0.85rem;
                }
                
                .layer.app {
                    background: linear-gradient(90deg, rgba(0, 217, 255, 0.2), rgba(0, 255, 136, 0.2));
                    border-left: 3px solid #00d9ff;
                }
                
                .layer.tcp {
                    background: rgba(255, 193, 7, 0.1);
                    border-left: 3px solid #ffc107;
                    color: #aaa;
                }
                
                .layer.hw {
                    background: rgba(156, 39, 176, 0.1);
                    border-left: 3px solid #9c27b0;
                    color: #888;
                }
                
                .layer-name {
                    font-weight: bold;
                    min-width: 140px;
                }
                
                .layer-desc {
                    opacity: 0.7;
                }
                
                .footer {
                    margin-top: 2rem;
                    padding-top: 1.5rem;
                    border-top: 1px solid rgba(255, 255, 255, 0.1);
                    font-size: 0.8rem;
                    color: #666;
                }
                
                code {
                    background: rgba(0, 217, 255, 0.1);
                    padding: 0.2em 0.5em;
                    border-radius: 4px;
                    color: #00d9ff;
                }
            </style>
        </head>
        <body>
            <div class="container">
                <h1>🚀 Scratch HTTP Server</h1>
                <p class="subtitle">Built from raw TCP sockets</p>
                
                <div class="stack">
                    <div class="layer app">
                        <span class="layer-name">HTTP Layer</span>
                        <span class="layer-desc">← You wrote this!</span>
                    </div>
                    <div class="layer tcp">
                        <span class="layer-name">TCP/IP</span>
                        <span class="layer-desc">← Java + OS</span>
                    </div>
                    <div class="layer hw">
                        <span class="layer-name">Network HW</span>
                        <span class="layer-desc">← Drivers</span>
                    </div>
                </div>
                
                <p>This page was served by parsing raw HTTP text over a TCP socket. 
                   No frameworks, no libraries — just <code>ServerSocket</code> and string parsing.</p>
                
                <div class="footer">
                    Add more files to the <code>www/</code> folder to serve them.
                </div>
            </div>
        </body>
        </html>
        """;
}

