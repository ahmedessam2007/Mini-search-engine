import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

public class SearchWebServer {
    private final DocumentManager docManager;
    private final SearchEngine searchEngine;
    private final Map<String, SessionManager> userSessions = new ConcurrentHashMap<>();
    private String activeUsername = "Alex Rivera";
    private HttpServer server;

    public SearchWebServer(DocumentManager docManager, SearchEngine searchEngine) {
        this.docManager = docManager;
        this.searchEngine = searchEngine;
        this.userSessions.put(activeUsername, new SessionManager());
    }

    public void start(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(8));

        server.createContext("/", this::handleStatic);
        server.createContext("/api/session", this::handleSession);
        server.createContext("/api/suggest", this::handleSuggest);
        server.createContext("/api/search", this::handleSearch);
        server.createContext("/api/documents", this::handleDocuments);

        server.start();
        System.out.println("Plato Search UI running at http://localhost:" + port);
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private synchronized SessionManager getActiveSession() {
        if (activeUsername == null || activeUsername.trim().isEmpty()) {
            return null;
        }
        return userSessions.computeIfAbsent(activeUsername, k -> new SessionManager());
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }

        Path htmlPath = Paths.get("web", "index.html");
        if (!Files.exists(htmlPath)) {
            String msg = "Missing web/index.html in working directory: " + Paths.get("").toAbsolutePath();
            sendText(ex, 404, "text/plain; charset=UTF-8", msg);
            return;
        }

        byte[] bytes = Files.readAllBytes(htmlPath);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void handleSession(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod().toUpperCase();

        if ("GET".equals(method) && "/api/session".equals(path)) {
            sendJson(ex, 200, buildSessionStateJson(null));
            return;
        }

        if (!"POST".equals(method)) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }

        Map<String, String> body = JsonUtil.parseObject(readBody(ex));

        if ("/api/session/login".equals(path)) {
            String username = body.getOrDefault("username", "").trim();
            if (username.isEmpty()) {
                sendJson(ex, 400, "{\"error\":\"Username is required\"}");
                return;
            }
            synchronized (this) {
                activeUsername = username;
                userSessions.computeIfAbsent(username, k -> new SessionManager());
            }
            sendJson(ex, 200, buildSessionStateJson("Signed in as " + username));
            return;
        }

        if ("/api/session/logout".equals(path)) {
            synchronized (this) {
                activeUsername = null;
            }
            sendJson(ex, 200, buildSessionStateJson("Session ended"));
            return;
        }

        SessionManager session = getActiveSession();
        if (session == null) {
            sendJson(ex, 401, "{\"error\":\"No active session. Please sign in.\"}");
            return;
        }

        if ("/api/session/enqueue".equals(path)) {
            String query = body.getOrDefault("query", "").trim();
            if (query.isEmpty()) {
                sendJson(ex, 400, "{\"error\":\"Query cannot be empty\"}");
                return;
            }
            synchronized (this) {
                session.enqueueQuery(query);
            }
            sendJson(ex, 200, buildSessionStateJson("Enqueued query: " + query));
            return;
        }

        if ("/api/session/process-next".equals(path)) {
            String nextQuery;
            List<SearchResult> results;
            synchronized (this) {
                nextQuery = session.processNextQuery();
                results = (nextQuery != null) ? searchEngine.searchTop5(nextQuery) : Collections.emptyList();
            }
            sendJson(ex, 200, buildSearchResponseJson(nextQuery, results));
            return;
        }

        if ("/api/session/back".equals(path)) {
            String prevQuery;
            List<SearchResult> results;
            synchronized (this) {
                prevQuery = session.goBack();
                results = (prevQuery != null) ? searchEngine.searchTop5(prevQuery) : Collections.emptyList();
            }
            sendJson(ex, 200, buildSearchResponseJson(prevQuery, results));
            return;
        }

        if ("/api/session/forward".equals(path)) {
            String nextQuery;
            List<SearchResult> results;
            synchronized (this) {
                nextQuery = session.goForward();
                results = (nextQuery != null) ? searchEngine.searchTop5(nextQuery) : Collections.emptyList();
            }
            sendJson(ex, 200, buildSearchResponseJson(nextQuery, results));
            return;
        }

        if ("/api/session/undo".equals(path)) {
            String status;
            synchronized (this) {
                status = session.undo(docManager, searchEngine);
            }
            sendJson(ex, 200, "{\"message\":" + JsonUtil.quote(status) + ",\"session\":" + buildSessionStateJson(status) + "}");
            return;
        }

        sendJson(ex, 404, "{\"error\":\"Unknown session endpoint\"}");
    }

    private void handleSuggest(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }

        Map<String, String> params = parseQueryParams(ex.getRequestURI().getRawQuery());
        String prefix = params.getOrDefault("prefix", "").toLowerCase().trim();

        List<String> suggestions;
        synchronized (this) {
            if (prefix.isEmpty()) {
                suggestions = Collections.emptyList();
            } else {
                List<String> raw = searchEngine.suggest(prefix);
                suggestions = raw.size() > 8 ? raw.subList(0, 8) : raw;
            }
        }
        sendJson(ex, 200, "{\"suggestions\":" + JsonUtil.stringListToJson(suggestions) + "}");
    }

    private void handleSearch(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }

        SessionManager session = getActiveSession();
        if (session == null) {
            sendJson(ex, 401, "{\"error\":\"No active session. Please sign in.\"}");
            return;
        }

        Map<String, String> params = parseQueryParams(ex.getRequestURI().getRawQuery());
        String query = params.getOrDefault("q", "").trim();
        boolean record = !"false".equalsIgnoreCase(params.getOrDefault("record", "true"));

        if (query.isEmpty()) {
            sendJson(ex, 200, buildSearchResponseJson("", Collections.emptyList()));
            return;
        }

        List<SearchResult> results;
        synchronized (this) {
            if (record && !query.equals(session.getCurrentQuery())) {
                session.enqueueQuery(query);
                session.processNextQuery();
            }
            results = searchEngine.searchTop5(query);
        }
        sendJson(ex, 200, buildSearchResponseJson(query, results));
    }

    private void handleDocuments(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod().toUpperCase();

        if ("GET".equals(method) && "/api/documents".equals(path)) {
            StringBuilder sb = new StringBuilder("{\"documents\":[");
            synchronized (this) {
                List<Document> docs = new ArrayList<>(docManager.getAllDocuments());
                docs.sort(Comparator.comparingInt(Document::getId));
                for (int i = 0; i < docs.size(); i++) {
                    if (i > 0) sb.append(",");
                    sb.append(JsonUtil.documentToJson(docs.get(i)));
                }
            }
            sb.append("]}");
            sendJson(ex, 200, sb.toString());
            return;
        }

        SessionManager session = getActiveSession();
        if (session == null) {
            sendJson(ex, 401, "{\"error\":\"No active session. Please sign in.\"}");
            return;
        }

        if ("POST".equals(method) && "/api/documents".equals(path)) {
            Map<String, String> body = JsonUtil.parseObject(readBody(ex));
            String title = body.getOrDefault("title", "").trim();
            String content = body.getOrDefault("content", "").trim();
            if (title.isEmpty() || content.isEmpty()) {
                sendJson(ex, 400, "{\"error\":\"Title and content are required\"}");
                return;
            }
            Document created;
            synchronized (this) {
                created = docManager.addDocument(title, content);
                searchEngine.indexDocument(created);
                session.recordAdd(created);
            }
            sendJson(ex, 201, JsonUtil.documentToJson(created));
            return;
        }

        if ("POST".equals(method) && "/api/documents/save".equals(path)) {
            Map<String, String> body = JsonUtil.parseObject(readBody(ex));
            String filePath = body.getOrDefault("filePath", "documents.txt").trim();
            synchronized (this) {
                docManager.saveToFile(filePath);
            }
            sendJson(ex, 200, "{\"message\":" + JsonUtil.quote("Saved corpus to " + filePath) + "}");
            return;
        }

        if ("POST".equals(method) && "/api/documents/load".equals(path)) {
            Map<String, String> body = JsonUtil.parseObject(readBody(ex));
            String filePath = body.getOrDefault("filePath", "documents.txt").trim();
            int count;
            synchronized (this) {
                docManager.loadFromFile(filePath);
                searchEngine.buildFullIndex();
                count = docManager.getDocumentsCount();
            }
            sendJson(ex, 200, "{\"count\":" + count + ",\"message\":" + JsonUtil.quote("Loaded " + count + " documents") + "}");
            return;
        }

        if (path.startsWith("/api/documents/")) {
            int docId;
            try {
                docId = Integer.parseInt(path.substring("/api/documents/".length()));
            } catch (NumberFormatException e) {
                sendJson(ex, 400, "{\"error\":\"Invalid document ID\"}");
                return;
            }

            if ("PUT".equals(method)) {
                Map<String, String> body = JsonUtil.parseObject(readBody(ex));
                String title = body.getOrDefault("title", "").trim();
                String content = body.getOrDefault("content", "").trim();
                if (title.isEmpty() || content.isEmpty()) {
                    sendJson(ex, 400, "{\"error\":\"Title and content are required\"}");
                    return;
                }
                Document updated;
                synchronized (this) {
                    updated = docManager.getDocument(docId);
                    if (updated == null) {
                        sendJson(ex, 404, "{\"error\":\"Document not found\"}");
                        return;
                    }
                    searchEngine.removeDocument(docId);
                    updated.title = title;
                    updated.content = content;
                    searchEngine.indexDocument(updated);
                }
                sendJson(ex, 200, JsonUtil.documentToJson(updated));
                return;
            }

            if ("DELETE".equals(method)) {
                Document removed;
                synchronized (this) {
                    removed = docManager.deleteDocument(docId);
                    if (removed == null) {
                        sendJson(ex, 404, "{\"error\":\"Document not found\"}");
                        return;
                    }
                    searchEngine.removeDocument(docId);
                    session.recordDelete(removed);
                }
                sendJson(ex, 200, JsonUtil.documentToJson(removed));
                return;
            }
        }

        sendJson(ex, 404, "{\"error\":\"Unknown document endpoint\"}");
    }

    private String buildSessionStateJson(String message) {
        SessionManager s = getActiveSession();
        List<String> users = new ArrayList<>(userSessions.keySet());
        Collections.sort(users);
        return "{"
                + "\"activeUser\":" + JsonUtil.quote(activeUsername) + ","
                + "\"users\":" + JsonUtil.stringListToJson(users) + ","
                + "\"currentQuery\":" + JsonUtil.quote(s != null ? s.getCurrentQuery() : null) + ","
                + "\"hasPendingQueries\":" + (s != null && s.hasPendingQueries()) + ","
                + "\"documentsCount\":" + docManager.getDocumentsCount() + ","
                + "\"message\":" + JsonUtil.quote(message)
                + "}";
    }

    private String buildSearchResponseJson(String query, List<SearchResult> results) {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"query\":").append(JsonUtil.quote(query)).append(",");
        sb.append("\"results\":[");
        for (int i = 0; i < results.size(); i++) {
            SearchResult r = results.get(i);
            Document doc = docManager.getDocument(r.docId);
            if (i > 0) sb.append(",");
            sb.append("{")
              .append("\"docId\":").append(r.docId).append(",")
              .append("\"title\":").append(JsonUtil.quote(r.title)).append(",")
              .append("\"score\":").append(r.score).append(",")
              .append("\"content\":").append(JsonUtil.quote(doc != null ? doc.getContent() : ""))
              .append("}");
        }
        sb.append("],");
        sb.append("\"session\":").append(buildSessionStateJson(null));
        sb.append("}");
        return sb.toString();
    }

    private static Map<String, String> parseQueryParams(String rawQuery) {
        Map<String, String> map = new HashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) return map;
        for (String pair : rawQuery.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                try {
                    String k = URLDecoder.decode(pair.substring(0, idx), "UTF-8");
                    String v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8");
                    map.put(k, v);
                } catch (UnsupportedEncodingException ignored) {
                }
            }
        }
        return map;
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) {
                baos.write(buf, 0, n);
            }
            return new String(baos.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        sendText(ex, status, "application/json; charset=UTF-8", json);
    }

    private static void sendText(HttpExchange ex, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
