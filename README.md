# Scratch Network Servers

Building network servers from scratch using raw TCP sockets. No frameworks, no HTTP libraries - just `ServerSocket` and protocol parsing.

## Project Structure

```
scratch-http-server/
├── http-server/          # HTTP/1.1 server from scratch
│   ├── HttpServer.java
│   └── www/              # Static files served by HTTP server
│       └── index.html
├── smtp-server/          # SMTP server from scratch
│   ├── SmtpServer.java
│   └── mailbox/          # Received emails stored here
└── visualize-connections/  # Network monitor dashboard (uses com.sun.net.httpserver)
```

## The Architecture

Both servers follow the same layered architecture:

```
┌─────────────────────────────────────────────────────────┐
│  Application Layer (YOU WRITE THIS)                     │
│  - HTTP: Parse "GET /path HTTP/1.1", send "200 OK"     │
│  - SMTP: Parse "HELO", "MAIL FROM", send "250 OK"      │
└─────────────────────────────────────────────────────────┘
                          │
┌─────────────────────────────────────────────────────────┐
│  Transport Layer (Java + OS)                            │
│  - ServerSocket, Socket                                 │
│  - TCP connection handling, buffering, reliability      │
└─────────────────────────────────────────────────────────┘
                          │
┌─────────────────────────────────────────────────────────┐
│  Network Layer (OS + Hardware)                          │
│  - IP routing, network interfaces, drivers              │
└─────────────────────────────────────────────────────────┘
```

## HTTP vs SMTP: Protocol Comparison

| Aspect | HTTP | SMTP |
|--------|------|------|
| Default Port | 80 (or 8080) | 25 (or 2525) |
| Who speaks first | Client | Server (sends greeting) |
| Conversation style | Single request/response | Multi-step dialogue |
| State | Stateless | Stateful (tracks transaction) |
| Commands | `GET`, `POST`, `PUT`, `DELETE` | `HELO`, `MAIL`, `RCPT`, `DATA`, `QUIT` |
| Response codes | `200 OK`, `404 Not Found` | `250 OK`, `354 Start input` |

### HTTP Flow

```
Client: GET /index.html HTTP/1.1
        Host: localhost

Server: HTTP/1.1 200 OK
        Content-Type: text/html
        
        <html>...</html>

[Connection closed]
```

### SMTP Flow

```
Server: 220 localhost SMTP Ready      <- Server speaks first!

Client: HELO myclient
Server: 250 Hello myclient

Client: MAIL FROM:<alice@example.com>
Server: 250 OK

Client: RCPT TO:<bob@example.com>
Server: 250 OK

Client: DATA
Server: 354 Start mail input; end with <CRLF>.<CRLF>

Client: Subject: Hello
Client: 
Client: This is the message body.
Client: .
Server: 250 OK: Message accepted

Client: QUIT
Server: 221 Bye
```

## Requirements

- Java 17+
- macOS/Linux (for network monitoring features)

## Running the Servers

### HTTP Server

```bash
cd http-server
javac HttpServer.java
java HttpServer
```

Open http://localhost:8080 in your browser. Static files are served from the `www/` directory.

Options:
- `-p PORT` - Set port (default: 8080)
- `-r PATH` - Set web root directory (default: www)

### SMTP Server

```bash
cd smtp-server
javac SmtpServer.java
java SmtpServer
```

Test with telnet:

```bash
telnet localhost 2525
```

Then type:

```
HELO myclient
MAIL FROM:<sender@test.com>
RCPT TO:<recipient@test.com>
DATA
Subject: Test Email

This is a test message.
.
QUIT
```

Emails are saved to the `mailbox/` directory as `.eml` files.

Options:
- `-p PORT` - Set port (default: 2525)
- `-h HOSTNAME` - Set server hostname (default: localhost)
- `-d PATH` - Set mail directory (default: mailbox)

## Key Implementation Details

### HTTP Server (`HttpServer.java`)

1. **Create TCP socket**: `new ServerSocket(8080)`
2. **Accept connection**: `serverSocket.accept()` returns a `Socket`
3. **Parse request**: Read lines like `GET /path HTTP/1.1` and headers
4. **Send response**: Write `HTTP/1.1 200 OK\r\n` + headers + body

### SMTP Server (`SmtpServer.java`)

1. **Create TCP socket**: `new ServerSocket(2525)`
2. **Accept connection**: `serverSocket.accept()` returns a `Socket`
3. **Send greeting**: Server speaks first with `220 hostname SMTP Ready`
4. **Process commands**: State machine handling HELO, MAIL, RCPT, DATA, QUIT
5. **Receive email**: After DATA, read lines until lone `.`
6. **Store email**: Save to disk as `.eml` file

## Network Monitor (visualize-connections)

A separate project that uses `com.sun.net.httpserver` (not from scratch) to create a real-time network connection dashboard with Server-Sent Events.

```bash
cd visualize-connections
javac -d out $(find src -name "*.java")
java -cp out com.httpserver.Server
```

Open http://localhost:8080 to see the dashboard.
