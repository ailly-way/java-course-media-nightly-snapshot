package education.media;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class InfraiStorageClient implements SnapshotStore {
    private static final String BASE_URL = "https://api.infrai.cc";
    private static final Pattern OK = Pattern.compile("\\\"ok\\\"\\s*:\\s*(true|false)");
    private static final Pattern URL = Pattern.compile("\\\"url\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"])*)\\\"");
    private static final Pattern CODE = Pattern.compile("\\\"code\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"])*)\\\"");
    private static final Pattern MESSAGE = Pattern.compile("\\\"(?:message|hint)\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"])*)\\\"");
    private final HttpClient http;
    private final String apiKey;

    public InfraiStorageClient(String apiKey) {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(), apiKey);
    }

    InfraiStorageClient(HttpClient http, String apiKey) {
        this.http = http;
        this.apiKey = apiKey;
    }

    @Override
    public void createBucket(String bucket) throws IOException, InterruptedException {
        call("POST", "/v1/storage/bucket/create", "{\"name\":\"" + json(bucket) + "\"}");
    }

    @Override
    public String put(String bucket, String key, byte[] content, String requestId)
            throws IOException, InterruptedException {
        String body = "{\"op\":\"put\",\"expires_seconds\":600,\"content_type\":\"application/json\","+
                "\"idempotency_key\":\"" + json(requestId) + "\"}";
        String uploadUrl = dataUrl(call("POST", objectPath(bucket, key), body));
        HttpRequest upload = HttpRequest.newBuilder(URI.create(uploadUrl))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .method("PUT", HttpRequest.BodyPublishers.ofByteArray(content))
                .build();
        HttpResponse<String> response = http.send(upload, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Signed upload returned HTTP " + response.statusCode());
        }
        String deliveryBody = "{\"op\":\"get\",\"expires_seconds\":3600,"+
                "\"response_disposition\":\"attachment\"}";
        return dataUrl(call("POST", objectPath(bucket, key), deliveryBody));
    }

    private String objectPath(String bucket, String key) {
        return "/v1/storage/object/presign/" + bucket + "/" + key;
    }

    private String call(String method, String path, String body) throws IOException, InterruptedException {
        for (int attempt = 0; attempt < 4; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(BASE_URL + path))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            Envelope envelope = decode(response.body());
            if (response.statusCode() == 429 && attempt < 3) {
                Thread.sleep(retryDelayMillis(response, attempt));
                continue;
            }
            if (!envelope.ok()) {
                throw new InfraiException(envelope.code(), envelope.message(), response.statusCode());
            }
            if (response.statusCode() >= 500) {
                throw new IOException("Storage transport returned HTTP " + response.statusCode());
            }
            return response.body();
        }
        throw new IllegalStateException("retry loop exhausted");
    }

    private long retryDelayMillis(HttpResponse<?> response, int attempt) {
        return response.headers().firstValue("Retry-After")
                .map(value -> {
                    try { return Long.parseLong(value) * 1000L; }
                    catch (NumberFormatException ignored) { return 250L << attempt; }
                })
                .orElse(250L << attempt);
    }

    private Envelope decode(String json) throws IOException {
        Matcher ok = OK.matcher(json);
        if (!ok.find()) throw new IOException("Response was not an Infrai envelope");
        return new Envelope(Boolean.parseBoolean(ok.group(1)), match(CODE, json, "UNKNOWN"),
                match(MESSAGE, json, "Request rejected"));
    }

    private String dataUrl(String json) throws IOException {
        Matcher matcher = URL.matcher(json);
        if (!matcher.find()) throw new IOException("Successful response did not contain a URL");
        return unescape(matcher.group(1));
    }

    private static String match(Pattern pattern, String text, String fallback) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? unescape(matcher.group(1)) : fallback;
    }

    private static String json(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String unescape(String value) {
        return value.replace("\\/", "/").replace("\\\"", "\"").replace("\\\\", "\\");
    }

    private record Envelope(boolean ok, String code, String message) {}

    public static final class InfraiException extends IOException {
        private final String code;
        private final int status;

        InfraiException(String code, String message, int status) {
            super(message);
            this.code = code;
            this.status = status;
        }

        public String code() { return code; }
        public int status() { return status; }
    }
}
