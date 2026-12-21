package com.smartbank.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.awt.Desktop;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * SmartBank web server. Run this class, then open http://localhost:8080
 * Serves the frontend from the "web" folder and the JSON API under /api.
 */
public class WebServer {

    private static Path webRoot;

    public static void main(String[] args) throws Exception {
        webRoot = findWebRoot();
        if (webRoot == null) {
            System.out.println("ERROR: could not find the 'web' folder. Run this from the project folder.");
            return;
        }

        HttpServer server = null;
        int port = 8080;
        for (; port < 8090; port++) {
            try {
                server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
                break;
            } catch (java.net.BindException e) {
                // port busy - try the next one
            }
        }
        if (server == null) {
            System.out.println("ERROR: ports 8080-8089 are all busy.");
            return;
        }
        server.createContext("/", ex -> {
            try {
                handle(ex);
            } catch (Throwable t) {
                t.printStackTrace();
                try {
                    send(ex, 500, error("Unexpected server error."));
                } catch (Throwable ignored) {
                    // response already started
                }
            } finally {
                ex.close();
            }
        });
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        String url = "http://localhost:" + port;
        System.out.println("=============================================");
        System.out.println("  SmartBank is running  ->  " + url);
        System.out.println("  Admin login: use your configured administrator account");
        System.out.println("  Press Ctrl+C (or the red stop button) to quit");
        System.out.println("=============================================");
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
            }
        } catch (Throwable ignored) {
            // opening the browser is only a convenience
        }
    }

    // -------------------------------------------------------------- routing
    private static void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.startsWith("/api/")) {
            api(ex, path);
        } else {
            staticFile(ex, path);
        }
    }

    private static void api(HttpExchange ex, String path) throws IOException {
        String method = ex.getRequestMethod();
        String token = token(ex);
        try {
            Map<String, Object> body = new HashMap<>();
            if ("POST".equals(method)) {
                String raw = new String(readAll(ex.getRequestBody(), 100_000), StandardCharsets.UTF_8).trim();
                if (!raw.isEmpty()) {
                    Object o = Json.parse(raw);
                    if (!(o instanceof Map)) {
                        throw new BankException("Invalid request data.");
                    }
                    @SuppressWarnings("unchecked")
                    Map<String, Object> m = (Map<String, Object>) o;
                    body = m;
                }
            }
            Map<String, String> q = query(ex.getRequestURI().getRawQuery());
            Object result = route(method, path, body, q, token);
            send(ex, 200, result);
        } catch (BankException e) {
            send(ex, e.status, error(e.getMessage()));
        } catch (SQLException e) {
            System.out.println("DB error: " + e.getMessage());
            String msg = e.getMessage() == null ? "Database error." : e.getMessage().split("\n")[0];
            send(ex, 500, error("Database error: " + msg));
        }
    }

    private static Object route(String method, String path, Map<String, Object> body,
                                Map<String, String> q, String token) throws SQLException {
        switch (method + " " + path) {
            case "POST /api/register":
                return BankApi.register(body);
            case "POST /api/login": {
                Map<String, Object> r = BankApi.login(body);
                r.put("token", Sessions.create("CUSTOMER", (String) r.get("account")));
                return r;
            }
            case "POST /api/admin/login": {
                Map<String, Object> r = BankApi.adminLogin(body);
                r.put("token", Sessions.create("ADMIN", (String) r.get("username")));
                return r;
            }
            case "POST /api/logout":
                Sessions.remove(token);
                return ok();
            default:
                break;
        }

        if (path.startsWith("/api/admin/")) {
            Sessions.require(token, "ADMIN");
            switch (method + " " + path) {
                case "GET /api/admin/summary": return BankApi.adminSummary();
                case "GET /api/admin/customers": return BankApi.adminCustomers();
                case "GET /api/admin/accounts": return BankApi.adminAccounts();
                case "GET /api/admin/transactions":
                    return BankApi.adminTransactions(q.get("account"), parseInt(q.get("limit"), 100));
                case "GET /api/admin/search": return BankApi.adminSearch(q.get("by"), q.get("value"));
                case "POST /api/admin/status": return BankApi.adminSetStatus(body);
                case "POST /api/admin/close": return BankApi.adminCloseAccount(body);
                default: throw new BankException(404, "Unknown request.");
            }
        }

        String acc = Sessions.require(token, "CUSTOMER").account;
        switch (method + " " + path) {
            case "GET /api/me": return BankApi.me(acc);
            case "GET /api/statement": return BankApi.statement(acc, parseInt(q.get("limit"), 10));
            case "GET /api/lookup": return BankApi.lookup(acc, q.get("account"));
            case "POST /api/deposit": return BankApi.deposit(acc, body);
            case "POST /api/withdraw": return BankApi.withdraw(acc, body);
            case "POST /api/transfer": return BankApi.transfer(acc, body);
            case "POST /api/pin": return BankApi.changePin(acc, body);
            case "POST /api/profile": return BankApi.updateProfile(acc, body);
            case "POST /api/close": {
                Map<String, Object> r = BankApi.closeOwnAccount(acc, body);
                Sessions.remove(token);
                return r;
            }
            default: throw new BankException(404, "Unknown request.");
        }
    }

    // -------------------------------------------------------------- static files
    private static void staticFile(HttpExchange ex, String path) throws IOException {
        if (!"GET".equals(ex.getRequestMethod()) && !"HEAD".equals(ex.getRequestMethod())) {
            send(ex, 405, error("Method not allowed."));
            return;
        }
        String rel = "/".equals(path) ? "index.html" : path.substring(1);
        Path file = webRoot.resolve(rel).normalize();
        if (!file.startsWith(webRoot) || !Files.isRegularFile(file)) {
            ex.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
            byte[] msg = "404 - Not found".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(404, msg.length);
            ex.getResponseBody().write(msg);
            return;
        }
        byte[] data = Files.readAllBytes(file);
        ex.getResponseHeaders().set("Content-Type", mime(file.getFileName().toString()));
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        ex.sendResponseHeaders(200, data.length);
        ex.getResponseBody().write(data);
    }

    private static String mime(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".html")) return "text/html; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (n.endsWith(".svg")) return "image/svg+xml";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".ico")) return "image/x-icon";
        if (n.endsWith(".json")) return "application/json; charset=utf-8";
        return "application/octet-stream";
    }

    /** Looks for web/index.html next to the working folder, then next to the compiled classes. */
    private static Path findWebRoot() {
        java.util.List<Path> starts = new java.util.ArrayList<>();
        starts.add(Paths.get("").toAbsolutePath());
        try {
            Path code = Paths.get(WebServer.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            starts.add(code.toAbsolutePath());
        } catch (Exception ignored) {
            // fall through
        }
        for (Path start : starts) {
            Path p = start;
            for (int up = 0; up < 5 && p != null; up++, p = p.getParent()) {
                Path candidate = p.resolve("web");
                if (Files.isRegularFile(candidate.resolve("index.html"))) {
                    return candidate.toAbsolutePath().normalize();
                }
            }
        }
        return null;
    }

    // -------------------------------------------------------------- utils
    private static Map<String, Object> ok() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", Boolean.TRUE);
        return m;
    }

    private static Map<String, Object> error(String msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("error", msg);
        return m;
    }

    private static void send(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] data = Json.stringify(payload).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, data.length);
        ex.getResponseBody().write(data);
    }

    private static String token(HttpExchange ex) {
        String h = ex.getRequestHeaders().getFirst("Authorization");
        return (h != null && h.startsWith("Bearer ")) ? h.substring(7).trim() : null;
    }

    private static int parseInt(String s, int def) {
        try {
            return s == null ? def : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static Map<String, String> query(String raw) {
        Map<String, String> m = new HashMap<>();
        if (raw == null || raw.isEmpty()) {
            return m;
        }
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            String k = eq < 0 ? pair : pair.substring(0, eq);
            String v = eq < 0 ? "" : pair.substring(eq + 1);
            m.put(URLDecoder.decode(k, StandardCharsets.UTF_8), URLDecoder.decode(v, StandardCharsets.UTF_8));
        }
        return m;
    }

    private static byte[] readAll(InputStream in, int max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > max) {
                throw new BankException(413, "Request too large.");
            }
        }
        return out.toByteArray();
    }
}
