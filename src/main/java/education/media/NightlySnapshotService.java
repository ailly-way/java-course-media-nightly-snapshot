package education.media;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public final class NightlySnapshotService {
    private final SnapshotStore store;
    private final String bucket;

    public NightlySnapshotService(SnapshotStore store, String bucket) {
        this.store = store;
        this.bucket = bucket;
    }

    public void initializeStorage() throws IOException, InterruptedException {
        store.createBucket(bucket);
    }

    public SnapshotResult snapshot(String courseId, LocalDate date, List<MediaAsset> assets)
            throws IOException, InterruptedException {
        List<MediaAsset> ready = assets.stream()
                .filter(asset -> asset.state() == MediaAsset.State.READY)
                .sorted(Comparator.comparing(MediaAsset::assetId))
                .toList();
        String key = "courses/" + safe(courseId) + "/nightly/" + date + "/manifest.json";
        String manifest = manifest(courseId, date, ready);
        String requestId = "snapshot-" + safe(courseId) + "-" + date;
        String deliveryUrl = store.put(bucket, key, manifest.getBytes(StandardCharsets.UTF_8), requestId);
        return new SnapshotResult(key, ready.size(), deliveryUrl, manifest);
    }

    private String manifest(String courseId, LocalDate date, List<MediaAsset> assets) {
        String rows = assets.stream().map(asset -> "{\"asset_id\":\"" + json(asset.assetId()) +
                "\",\"title\":\"" + json(asset.title()) + "\",\"bytes\":" + asset.bytes() + "}")
                .reduce((left, right) -> left + "," + right).orElse("");
        return "{\"course_id\":\"" + json(courseId) + "\",\"snapshot_date\":\"" + date +
                "\",\"ready_assets\":[" + rows + "]}";
    }

    private static String safe(String value) {
        if (!value.matches("[A-Za-z0-9_-]+")) throw new IllegalArgumentException("courseId must be URL-safe");
        return value;
    }

    private static String json(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public record SnapshotResult(String objectKey, int deliveredAssets, String deliveryUrl, String manifest) {}
}
