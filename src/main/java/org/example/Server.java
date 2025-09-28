package org.example;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Server {
    private static final List<String> VALID_PATHS = List.of("/index.html",
            "/spring.svg",
            "/spring.png",
            "/resources.html",
            "/styles.css",
            "/app.js",
            "/links.html",
            "/forms.html",
            "/classic.html",
            "/events.html",
            "/events.js");

    private final int port;
    private final ExecutorService threadPool;

    public Server(int port) {
        this.port = port;
        this.threadPool = Executors.newFixedThreadPool(64);
    }

    public void start() {
        try (final var serverSocket = new ServerSocket(port)) {
            System.out.println("Server is running on port " + port);
            while (true) {
                var socket = serverSocket.accept();
                threadPool.submit(() -> handleClientConnection(socket));
            }
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            threadPool.shutdown();
        }
    }

    private void handleClientConnection(Socket socket) {
        try (
                final var in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                final var out = new BufferedOutputStream(socket.getOutputStream());
        ) {
            final var requestLine = in.readLine();
            if (requestLine == null || !isValidRequest(requestLine)) {
                return;
            }
            final var path = requestLine.split(" ")[1];
            if (!VALID_PATHS.contains(path)) {
                sendResponse(out, "404 Not Found", "text/plsin", 0);
                return;
            }
            final var filePath = Path.of(".", "public", path);
            final var mimeType = Files.probeContentType(filePath);

            if (path.equals("/classic.html")) {
                sendClassicResponse(out, filePath, mimeType);
            } else {
                sendFileResponse(out, filePath, mimeType);
            }
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            try {
                socket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private boolean isValidRequest(String requestLine) {
        String[] parts = requestLine.split(" ");
        return parts.length == 3;
    }

    private void sendResponse(OutputStream out,
                              String status,
                              String mimeType,
                              long contentLength) throws IOException {
        out.write((
                "HTTP/1.1 " + status + "\r\n" +
                        "Content-Type: " + mimeType + "\r\n" +
                        "Content-Length: " + contentLength + "\r\n" +
                        "Connection: close\r\n" +
                        "\r\n"
        ).getBytes());
        out.flush();
    }

    private void sendClassicResponse(OutputStream out,
                                     Path filePath,
                                     String mimeType) throws IOException {
        final var template = Files.readString(filePath);
        final var content = template.replace("{time}", LocalDateTime.now().toString()).getBytes();
        sendResponse(out, "200 OK", mimeType, content.length);
        out.write(content);
        out.flush();
    }

    private void sendFileResponse(OutputStream out, Path filePath, String mimeType) throws IOException {
        long length = Files.size(filePath);
        sendResponse(out, "200 OK", mimeType, length);
        Files.copy(filePath, out);
        out.flush();
    }
}
