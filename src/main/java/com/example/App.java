package com.example;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;
public class App {
    private static final int PORT = 5051;
    private static final Path FOLDER = Path.of(
            System.getProperty("user.home"),
            "Downloads",
            "ReceivedFiles"
    );
    private static final Path FAVICON = Path.of("favicon.png");
    public static void main(String[] args) {
        try {
            Files.createDirectories(FOLDER);
            HttpServer server = HttpServer.create(
                    new InetSocketAddress("0.0.0.0", PORT), 0
            );
            server.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                // FAVICON
                if (path.equals("/favicon.png")) {
                    if (!Files.isRegularFile(FAVICON)) {
                        exchange.sendResponseHeaders(404, -1);
                        exchange.close();
                        return;
                    }
                    byte[] icon = Files.readAllBytes(FAVICON);
                    exchange.getResponseHeaders().set(
                            "Content-Type", "image/png"
                    );
                    exchange.sendResponseHeaders(200, icon.length);
                    exchange.getResponseBody().write(icon);
                    exchange.close();
                    return;
                }
                // UPLOAD
                if (path.equals("/upload")) {
                    if (!exchange.getRequestMethod().equals("POST")) {
                        exchange.sendResponseHeaders(405, -1);
                        exchange.close();
                        return;
                    }
                    String query = exchange.getRequestURI().getRawQuery();
                    String filename = "received-file";
                    if (query != null && query.startsWith("filename=")) {
                        filename = URLDecoder.decode(
                                query.substring(9),
                                StandardCharsets.UTF_8
                        );
                    }
                    filename = Path.of(filename).getFileName().toString();
                    if (filename.isBlank()
                            || filename.equals(".")
                            || filename.equals("..")) {
                        filename = "received-file";
                    }
                    Path destination = FOLDER.resolve(filename);
                    Files.copy(
                            exchange.getRequestBody(),
                            destination,
                            StandardCopyOption.REPLACE_EXISTING
                    );
                    sendText(exchange, 200,
                            "File received successfully: " + filename);
                    System.out.println("File received: " + filename);
                // FILE LIST
                } else if (path.equals("/files")) {
                    StringBuilder result = new StringBuilder("[");
                    boolean first = true;
                    try (Stream<Path> files = Files.list(FOLDER)) {
                        for (Path file : files.filter(Files::isRegularFile)
                                .toList()) {
                            if (!first) {
                                result.append(",");
                            }
                            first = false;
                            String name = file.getFileName().toString();
                            long size = Files.size(file);
                            result.append("{")
                                    .append("\"name\":\"")
                                    .append(jsonEscape(name))
                                    .append("\",")
                                    .append("\"size\":")
                                    .append(size)
                                    .append("}");
                        }
                    }
                    result.append("]");
                    sendText(exchange, 200, result.toString());
                // DOWNLOAD
                } else if (path.equals("/download")) {
                    String query = exchange.getRequestURI().getRawQuery();
                    if (query == null || !query.startsWith("filename=")) {
                        sendText(exchange, 400, "Filename missing");
                        return;
                    }
                    String filename = URLDecoder.decode(
                            query.substring(9),
                            StandardCharsets.UTF_8
                    );
                    if (!isSafeFilename(filename)) {
                        sendText(exchange, 400, "Invalid filename");
                        return;
                    }
                    Path file = FOLDER.resolve(filename).normalize();
                    if (!file.getParent().equals(FOLDER)
                            || !Files.isRegularFile(file)) {
                        sendText(exchange, 404, "File not found");
                        return;
                    }
                    long size = Files.size(file);
                    exchange.getResponseHeaders().set(
                            "Content-Type", "application/octet-stream"
                    );
                    exchange.getResponseHeaders().set(
                            "Content-Disposition",
                            "attachment; filename*=UTF-8''"
                                    + URLEncoder.encode(
                                    filename,
                                    StandardCharsets.UTF_8
                            ).replace("+", "%20")
                    );
                    exchange.sendResponseHeaders(200, size);
                    try (var output = exchange.getResponseBody();
                         var input = Files.newInputStream(file)) {
                        input.transferTo(output);
                    }
                    System.out.println("File downloaded: " + filename);
                // DELETE
                } else if (path.equals("/delete")) {
                    if (!exchange.getRequestMethod().equals("POST")) {
                        sendText(exchange, 405, "Method not allowed");
                        return;
                    }
                    String query = exchange.getRequestURI().getRawQuery();
                    if (query == null || !query.startsWith("filename=")) {
                        sendText(exchange, 400, "Filename missing");
                        return;
                    }
                    String filename = URLDecoder.decode(
                            query.substring(9),
                            StandardCharsets.UTF_8
                    );
                    if (!isSafeFilename(filename)) {
                        sendText(exchange, 400, "Invalid filename");
                        return;
                    }
                    Path file = FOLDER.resolve(filename).normalize();
                    if (!file.getParent().equals(FOLDER)
                            || !Files.isRegularFile(file)) {
                        sendText(exchange, 404, "File not found");
                        return;
                    }
                    Files.delete(file);
                    sendText(exchange, 200, "File deleted successfully");
                    System.out.println("File deleted: " + filename);
                // HOME PAGE
                } else {
                    String html = getHTML();
                    byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set(
                            "Content-Type", "text/html; charset=UTF-8"
                    );
                    exchange.sendResponseHeaders(200, bytes.length);
                    exchange.getResponseBody().write(bytes);
                    exchange.close();
                }
            });
            server.setExecutor(null);
            server.start();
            System.out.println("================================");
            System.out.println("   LAN FILE TRANSFER APPLICATION");
            System.out.println("================================");
            System.out.println("Server started successfully!");
            System.out.println("Port: " + PORT);
            System.out.println("Open http://10.133.114.143:5051 on your iPhone");
        } catch (IOException e) {
            System.out.println("Server Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
    private static boolean isSafeFilename(String filename) {
        return filename != null
                && !filename.isBlank()
                && !filename.equals(".")
                && !filename.equals("..")
                && Path.of(filename).getFileName().toString().equals(filename);
    }
    private static String jsonEscape(String value) {
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
    private static void sendText(
            com.sun.net.httpserver.HttpExchange exchange,
            int status,
            String message
    ) throws IOException {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set(
                "Content-Type", "text/plain; charset=UTF-8"
        );
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
    private static String getHTML() {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>LAN File Transfer</title>
                <link rel="icon" type="image/png" href="/favicon.png">
                <style>
                * {
                    box-sizing: border-box;
                }
                body {
                    margin: 0;
                    min-height: 100vh;
                    padding: 25px;
                    font-family: Arial, sans-serif;
                    color: white;
                    background: linear-gradient(135deg, #101124, #20254b, #29204b);
                }
                .container {
                    max-width: 650px;
                    margin: 30px auto;
                    padding: 30px 24px;
                    border-radius: 25px;
                    background: rgba(255,255,255,0.08);
                    border: 1px solid rgba(255,255,255,0.15);
                    box-shadow: 0 20px 60px rgba(0,0,0,0.3);
                    backdrop-filter: blur(15px);
                }
                .header {
                    text-align: center;
                }
                .icon {
                    font-size: 55px;
                }
                h1 {
                    font-size: 29px;
                    margin-bottom: 10px;
                }
                .subtitle {
                    color: #c4c7df;
                    line-height: 1.6;
                    font-size: 14px;
                }
                .section {
                    margin-top: 30px;
                }
                h2 {
                    font-size: 19px;
                    margin-bottom: 15px;
                }
                .upload-area {
                    padding: 30px 15px;
                    border: 2px dashed #8b83ff;
                    border-radius: 18px;
                    text-align: center;
                    background: rgba(139,131,255,0.08);
                    cursor: pointer;
                }
                .upload-area.dragover {
                    background: rgba(139,131,255,0.25);
                }
                .upload-icon {
                    font-size: 38px;
                }
                input[type="file"] {
                    display: none;
                }
                button {
                    border: none;
                    border-radius: 11px;
                    padding: 12px 18px;
                    font-size: 14px;
                    font-weight: bold;
                    cursor: pointer;
                }
                .choose-btn {
                    background: white;
                    color: #28234c;
                    margin-top: 12px;
                }
                .send-btn {
                    width: 100%;
                    margin-top: 18px;
                    padding: 15px;
                    color: white;
                    background: linear-gradient(90deg, #7771ff, #a66cff);
                }
                button:disabled {
                    opacity: 0.5;
                    cursor: not-allowed;
                }
                .file-item {
                    padding: 14px;
                    margin-top: 10px;
                    border-radius: 13px;
                    background: rgba(255,255,255,0.09);
                    overflow-wrap: anywhere;
                }
                .file-name {
                    font-weight: bold;
                    margin-bottom: 6px;
                }
                .file-size {
                    color: #bfc2df;
                    font-size: 12px;
                }
                .progress-bg {
                    height: 7px;
                    margin-top: 10px;
                    border-radius: 10px;
                    background: rgba(255,255,255,0.15);
                    overflow: hidden;
                }
                .progress-bar {
                    height: 100%;
                    width: 0%;
                    background: #9d8cff;
                    transition: width 0.15s;
                }
                .status {
                    margin-top: 8px;
                    font-size: 12px;
                    color: #d7d8ed;
                }
                .success {
                    color: #70f0a1;
                }
                .error {
                    color: #ff8585;
                }
                .download-btn {
                    margin-top: 10px;
                    margin-right: 7px;
                    background: #8179ff;
                    color: white;
                }
                .delete-btn {
                    margin-top: 10px;
                    background: #ff7272;
                    color: white;
                }
                .refresh-btn {
                    background: white;
                    color: #28234c;
                }
                .empty {
                    color: #c4c7df;
                    font-size: 13px;
                    padding: 15px;
                    text-align: center;
                }
                .footer {
                    margin-top: 25px;
                    color: #aaaed0;
                    font-size: 12px;
                    text-align: center;
                }
                </style>
                </head>
                <body>
                <div class="container">
                    <div class="header">
                        <div class="icon">📁</div>
                        <h1>LAN File Transfer</h1>
                        <p class="subtitle">
                            Transfer files wirelessly between your devices.
                            Fast, simple and private on your local network.
                        </p>
                    </div>
                    <div class="section">
                        <h2>📤 Send Files to MacBook</h2>
                        <div class="upload-area" id="dropArea">
                            <div class="upload-icon">☁️</div>
                            <p>Drag and drop files here</p>
                            <p>or choose files from your device</p>
                            <input type="file" id="fileInput" multiple>
                            <button class="choose-btn"
                                onclick="document.getElementById('fileInput').click()">
                                Choose Files
                            </button>
                        </div>
                        <div id="uploadList"></div>
                        <button class="send-btn" id="sendBtn"
                            onclick="sendFiles()" disabled>
                            Send Files
                        </button>
                    </div>
                    <div class="section">
                        <h2>📥 Received Files</h2>
                        <button class="refresh-btn"
                            onclick="loadFiles()">
                            ↻ Refresh Files
                        </button>
                        <div id="receivedFiles">
                            <div class="empty">Loading files...</div>
                        </div>
                    </div>
                    <div class="footer">
                        Local network transfer · Same Wi-Fi required
                    </div>
                </div>
                <script>
                const fileInput = document.getElementById("fileInput");
                const dropArea = document.getElementById("dropArea");
                const uploadList = document.getElementById("uploadList");
                const sendBtn = document.getElementById("sendBtn");
                let selectedFiles = [];
                function formatSize(bytes) {
                    if (bytes < 1024) return bytes + " B";
                    if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(2) + " KB";
                    return (bytes / (1024 * 1024)).toFixed(2) + " MB";
                }
                function displayFiles() {
                    uploadList.innerHTML = "";
                    selectedFiles.forEach((file, index) => {
                        const item = document.createElement("div");
                        item.className = "file-item";
                        item.innerHTML = `
                            <div class="file-name">📄 ${escapeHTML(file.name)}</div>
                            <div class="file-size">${formatSize(file.size)}</div>
                            <div class="progress-bg">
                                <div class="progress-bar" id="progress-${index}"></div>
                            </div>
                            <div class="status" id="status-${index}">Ready to upload</div>
                        `;
                        uploadList.appendChild(item);
                    });
                    sendBtn.disabled = selectedFiles.length === 0;
                    sendBtn.textContent = "Send " + selectedFiles.length + " File(s)";
                }
                function escapeHTML(value) {
                    return value.replace(/[&<>"']/g, char => ({
                        "&": "&amp;",
                        "<": "&lt;",
                        ">": "&gt;",
                        '"': "&quot;",
                        "'": "&#039;"
                    })[char]);
                }
                fileInput.addEventListener("change", () => {
                    selectedFiles = selectedFiles.concat(
                        Array.from(fileInput.files)
                    );
                    fileInput.value = "";
                    displayFiles();
                });
                dropArea.addEventListener("dragover", event => {
                    event.preventDefault();
                    dropArea.classList.add("dragover");
                });
                dropArea.addEventListener("dragleave", () => {
                    dropArea.classList.remove("dragover");
                });
                dropArea.addEventListener("drop", event => {
                    event.preventDefault();
                    dropArea.classList.remove("dragover");
                    selectedFiles = selectedFiles.concat(
                        Array.from(event.dataTransfer.files)
                    );
                    displayFiles();
                });
                function uploadFile(file, index) {
                    return new Promise(resolve => {
                        const xhr = new XMLHttpRequest();
                        const progress = document.getElementById("progress-" + index);
                        const status = document.getElementById("status-" + index);
                        xhr.open(
                            "POST",
                            "/upload?filename=" + encodeURIComponent(file.name)
                        );
                        xhr.upload.onprogress = event => {
                            if (event.lengthComputable) {
                                const percent = Math.round(
                                    (event.loaded / event.total) * 100
                                );
                                progress.style.width = percent + "%";
                                status.textContent = "Uploading... " + percent + "%";
                            }
                        };
                        xhr.onload = () => {
                            if (xhr.status >= 200 && xhr.status < 300) {
                                progress.style.width = "100%";
                                status.textContent = "✓ Upload successful";
                                status.className = "status success";
                                resolve(true);
                            } else {
                                status.textContent = "✕ Upload failed";
                                status.className = "status error";
                                resolve(false);
                            }
                        };
                        xhr.onerror = () => {
                            status.textContent = "✕ Network error";
                            status.className = "status error";
                            resolve(false);
                        };
                        xhr.send(file);
                    });
                }
                async function sendFiles() {
                    sendBtn.disabled = true;
                    sendBtn.textContent = "Uploading...";
                    for (let i = 0; i < selectedFiles.length; i++) {
                        await uploadFile(selectedFiles[i], i);
                    }
                    sendBtn.textContent = "Upload Finished";
                    await loadFiles();
                }
                async function loadFiles() {
                    const container = document.getElementById("receivedFiles");
                    try {
                        const response = await fetch("/files");
                        if (!response.ok) {
                            throw new Error("Could not load files");
                        }
                        const files = await response.json();
                        container.innerHTML = "";
                        if (files.length === 0) {
                            container.innerHTML =
                                '<div class="empty">No received files yet.</div>';
                            return;
                        }
                        files.forEach(file => {
                            const item = document.createElement("div");
                            item.className = "file-item";
                            const name = document.createElement("div");
                            name.className = "file-name";
                            name.textContent = "📄 " + file.name;
                            const size = document.createElement("div");
                            size.className = "file-size";
                            size.textContent = formatSize(file.size);
                            const download = document.createElement("button");
                            download.className = "download-btn";
                            download.textContent = "⬇ Download";
                            download.onclick = () => {
                                window.location.href =
                                    "/download?filename=" + encodeURIComponent(file.name);
                            };
                            const remove = document.createElement("button");
                            remove.className = "delete-btn";
                            remove.textContent = "🗑 Delete";
                            remove.onclick = async () => {
                                if (!confirm("Delete " + file.name + "?")) {
                                    return;
                                }
                                try {
                                    const result = await fetch(
                                        "/delete?filename=" + encodeURIComponent(file.name),
                                        { method: "POST" }
                                    );
                                    if (!result.ok) {
                                        throw new Error("Delete failed");
                                    }
                                    await loadFiles();
                                } catch (error) {
                                    alert("Could not delete this file.");
                                }
                            };
                            item.appendChild(name);
                            item.appendChild(size);
                            item.appendChild(download);
                            item.appendChild(remove);
                            container.appendChild(item);
                        });
                    } catch (error) {
                        container.innerHTML =
                            '<div class="empty">Unable to load files.</div>';
                    }
                }
                loadFiles();
                </script>
                </body>
                </html>
                """;
    }
}