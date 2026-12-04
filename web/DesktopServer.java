import btools.router.OsmNodeNamed;
import btools.router.RoutingContext;
import btools.router.RoutingEngine;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.awt.Desktop;
import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Executors;

class DesktopServer {
    private static final String HOST = "127.0.0.1";
    private static final int PORT = 8765;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
    private static final Map<String, String> TYPES = Map.of(
        "html", "text/html; charset=utf-8", "css", "text/css; charset=utf-8",
        "js", "text/javascript; charset=utf-8", "json", "application/json",
        "geojson", "application/geo+json", "png", "image/png", "txt", "text/plain; charset=utf-8"
    );
    private final Path web;
    private final Path assets;
    private final Path icon;
    private final Object routerLock = new Object();
    private long nextOnlineRequest;

    DesktopServer(Path web, Path assets, Path icon) {
        this.web = web;
        this.assets = assets;
        this.icon = icon;
    }

    public static void main(String[] args) throws Exception {
        Path web = Path.of(args[0]).toRealPath();
        var app = new DesktopServer(web, Path.of(args[1]).toRealPath(), Path.of(args[2]).toRealPath());
        var server = HttpServer.create(new InetSocketAddress(HOST, PORT), 0);
        server.createContext("/", app::handle);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        URI uri = URI.create("http://" + HOST + ":" + PORT + "/");
        System.out.println("Nevsky Course: " + uri);
        System.out.println("Keep this window open. Press Ctrl+C to stop.");
        if (!Arrays.asList(args).contains("--no-browser") && Desktop.isDesktopSupported()) {
            try {
                Desktop.getDesktop().browse(uri);
            } catch (IOException ignored) {
                System.out.println("Open the address in your browser.");
            }
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String host = exchange.getRequestHeaders().getFirst("Host");
            if (!(HOST + ":" + PORT).equals(host) && !("localhost:" + PORT).equalsIgnoreCase(host)) {
                send(exchange, 403, "text/plain", "Local requests only");
                return;
            }
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
            if (!exchange.getRequestMethod().equals("GET")) {
                send(exchange, 405, "text/plain", "GET required");
                return;
            }
            String path = exchange.getRequestURI().getPath();
            try {
                switch (path) {
                    case "/api/route" -> route(exchange);
                    case "/api/transit" -> transit(exchange);
                    case "/catalog.json" -> file(exchange, assets.resolve("catalog.json"));
                    case "/districts.geojson" -> file(exchange, assets.resolve("spb-districts.geojson"));
                    case "/icon.png" -> file(exchange, icon);
                    case "/", "/index.html", "/app.js", "/map.js", "/planner.js", "/style.css",
                         "/vendor/maplibre-gl.js", "/vendor/maplibre-gl.css", "/vendor/LICENSE.txt" ->
                        file(exchange, web.resolve(path.equals("/") ? "index.html" : path.substring(1)));
                    default -> send(exchange, 404, "text/plain", "Not found");
                }
            } catch (IllegalArgumentException ex) {
                error(exchange, 400, "Проверьте выбранные точки и режим.");
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                error(exchange, 503, "Расчёт прерван.");
            }
        }
    }

    private record Point(double lon, double lat) {
        boolean covered() { return lon >= 25 && lon < 35 && lat >= 55 && lat < 65; }
        String pair() { return lon + "," + lat; }
    }

    private static Map<String, String> params(HttpExchange exchange) {
        var res = new HashMap<String, String>();
        String query = exchange.getRequestURI().getRawQuery();
        if (query != null) {
            for (String item : query.split("&")) {
                int i = item.indexOf('=');
                if (i > 0) res.put(item.substring(0, i), URLDecoder.decode(item.substring(i + 1), StandardCharsets.UTF_8));
            }
        }
        return res;
    }

    private static List<Point> points(Map<String, String> args) {
        var result = new ArrayList<Point>();
        String[] parts = args.getOrDefault("points", "").split("\\|", -1);
        if (parts.length < 2 || parts.length > 104) throw new IllegalArgumentException();
        for (String item : parts) {
            String[] pair = item.split(",", -1);
            if (pair.length != 2) throw new IllegalArgumentException();
            double lon = Double.parseDouble(pair[0]), lat = Double.parseDouble(pair[1]);
            if (!Double.isFinite(lon) || !Double.isFinite(lat) || Math.abs(lon) > 180 || Math.abs(lat) > 90) {
                throw new IllegalArgumentException();
            }
            result.add(new Point(lon, lat));
        }
        return result;
    }

    private void route(HttpExchange exchange) throws IOException, InterruptedException {
        var args = params(exchange);
        var points = points(args);
        String profile = switch (args.getOrDefault("mode", "")) {
            case "walk" -> "hiking-mountain";
            case "car" -> "car-fast";
            default -> throw new IllegalArgumentException();
        };
        synchronized (routerLock) {
            if (points.stream().allMatch(Point::covered)) {
                try {
                    if (localRoute(exchange, points, profile)) return;
                } catch (RuntimeException ignored) {
                    // Try the same network fallback as the Android app.
                }
            }
            onlineRoute(exchange, points, profile);
        }
    }

    private boolean localRoute(HttpExchange exchange, List<Point> points, String profile) throws IOException {
        Path base = assets.resolve("brouter");
        var nodes = new ArrayList<OsmNodeNamed>();
        for (var point : points) {
            var node = new OsmNodeNamed();
            node.name = Integer.toString(nodes.size() + 1);
            node.ilon = (int) Math.round((point.lon + 180) * 1_000_000);
            node.ilat = (int) Math.round((point.lat + 90) * 1_000_000);
            nodes.add(node);
        }
        var context = new RoutingContext();
        context.localFunction = base.resolve("profiles").resolve(profile + ".brf").toString();
        context.memoryclass = 48;
        var engine = new RoutingEngine(null, null, base.resolve("segments").toFile(), nodes, context);
        engine.quite = true;
        engine.doRun(15_000);
        var track = engine.getFoundTrack();
        if (track == null || track.nodes.size() < 2 || track.distance <= 0 || track.getTotalSeconds() <= 0) {
            String reason = Objects.toString(engine.getErrorMessage(), "");
            if (reason.contains("island") || reason.contains("no track") || reason.contains("not mapped") || reason.isEmpty()) {
                error(exchange, 422, "Дорожный маршрут не найден. Проверьте точки и доступность прохода.");
                return true;
            }
            return false;
        }
        var line = new StringJoiner(",", "[", "]");
        int gap = 0;
        for (int i = 0; i < track.nodes.size(); i++) {
            var node = track.nodes.get(i);
            line.add("[" + (node.getILon() / 1e6 - 180) + "," + (node.getILat() / 1e6 - 90) + "]");
            var match = track.getMatchedWaypoint(i);
            if (match != null) gap = Math.max(gap, (int) Math.round(match.radius));
        }
        send(exchange, 200, "application/json", "{\"line\":" + line + ",\"meters\":" + track.distance
            + ",\"seconds\":" + track.getTotalSeconds() + ",\"offline\":true,\"gap\":" + gap + "}");
        return true;
    }

    private void onlineRoute(HttpExchange exchange, List<Point> points, String profile) throws IOException, InterruptedException {
        long delay = nextOnlineRequest - System.currentTimeMillis();
        if (delay > 1500) {
            error(exchange, 503, "Сервис маршрутов занят. Попробуйте чуть позже.");
            return;
        }
        if (delay > 0) Thread.sleep(delay);
        nextOnlineRequest = System.currentTimeMillis() + 1000;
        String waypoints = String.join("%7C", points.stream().map(Point::pair).toList());
        URI url = URI.create("https://brouter.de/brouter?lonlats=" + waypoints + "&profile="
            + (profile.equals("hiking-mountain") ? "hiking-beta" : profile) + "&alternativeidx=0&format=geojson");
        try {
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(13))
                .header("User-Agent", "NevskyCourseDesktop/1.0").build();
            var response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var stream = response.body()) {
                if (response.statusCode() == 429 || response.statusCode() == 503) {
                    nextOnlineRequest = System.currentTimeMillis() + 30_000;
                }
                if (response.statusCode() == 200) {
                    byte[] data = stream.readNBytes(6_000_001);
                    if (data.length <= 6_000_000) {
                        send(exchange, 200, "application/json", new String(data, StandardCharsets.UTF_8));
                        return;
                    }
                }
            }
        } catch (IOException ignored) {
            // The local graph stays available when the external service is unreachable.
        }
        error(exchange, 503, "Офлайн-карта не смогла рассчитать этот маршрут. Сетевой сервис недоступен.");
    }

    private void transit(HttpExchange exchange) throws IOException, InterruptedException {
        var points = points(params(exchange));
        if (points.size() != 2) throw new IllegalArgumentException();
        String endpoint = System.getenv("NEVSKY_OTP_ENDPOINT");
        if (endpoint == null || endpoint.isBlank()) {
            error(exchange, 503, "Сервер расписаний не подключён.");
            return;
        }
        URI url = URI.create(endpoint);
        if (!"https".equals(url.getScheme()) || url.getHost() == null || url.getUserInfo() != null) {
            error(exchange, 503, "Адрес сервера расписаний недействителен.");
            return;
        }
        Point a = points.get(0), b = points.get(1);
        String time = ZonedDateTime.now(ZoneId.of("Europe/Moscow"))
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT));
        String query = """
            {planConnection(
              origin:{location:{coordinate:{latitude:%s,longitude:%s}}}
              destination:{location:{coordinate:{latitude:%s,longitude:%s}}}
              dateTime:{earliestDeparture:"%s"}
              modes:{direct:[WALK],transit:{transit:[{mode:BUS},{mode:SUBWAY},{mode:TRAM},{mode:TROLLEYBUS},{mode:RAIL}]}}
            ){edges{node{duration waitingTime numberOfTransfers legs{mode distance duration startTime endTime
              headsign realTime interlineWithPreviousLeg from{name} to{name} route{shortName longName}
              legGeometry{points}}}}}}
            """.formatted(a.lat, a.lon, b.lat, b.lon, time);
        String body = "{\"query\":\"" + query.replace("\"", "\\\"").replace("\n", " ") + "\"}";
        try {
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(13))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
            var response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var stream = response.body()) {
                if (response.statusCode() == 200) {
                    byte[] data = stream.readNBytes(6_000_001);
                    if (data.length <= 6_000_000) {
                        send(exchange, 200, "application/json", new String(data, StandardCharsets.UTF_8));
                        return;
                    }
                }
            }
        } catch (IOException ignored) {
            // The browser offers the external navigation link on this response.
        }
        error(exchange, 503, "Сервис расписаний недоступен.");
    }

    private static void file(HttpExchange exchange, Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            send(exchange, 404, "text/plain", "Not found");
            return;
        }
        String name = file.getFileName().toString();
        exchange.getResponseHeaders().set("Content-Type", TYPES.get(name.substring(name.lastIndexOf('.') + 1)));
        exchange.sendResponseHeaders(200, Files.size(file));
        Files.copy(file, exchange.getResponseBody());
    }

    private static void error(HttpExchange exchange, int status, String message) throws IOException {
        send(exchange, status, "application/json", "{\"error\":\"" + message + "\"}");
    }

    private static void send(HttpExchange exchange, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
