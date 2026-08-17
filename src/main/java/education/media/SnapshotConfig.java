package education.media;

public record SnapshotConfig(String apiKey, String bucket, int port) {
    public static SnapshotConfig fromEnvironment() {
        String apiKey = required("INFRAI_API_KEY");
        String bucket = System.getenv().getOrDefault("MEDIA_SNAPSHOT_BUCKET", "course-media-snapshots");
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        return new SnapshotConfig(apiKey, bucket, port);
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " must be set");
        }
        return value;
    }
}
