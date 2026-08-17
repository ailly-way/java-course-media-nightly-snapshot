package education.media;

import java.time.LocalDate;
import java.util.List;

public final class NightlySnapshotServiceTest {
    public static void main(String[] args) throws Exception {
        RecordingStore store = new RecordingStore();
        NightlySnapshotService service = new NightlySnapshotService(store, "learning-media");
        service.initializeStorage();
        NightlySnapshotService.SnapshotResult result = service.snapshot("java-101", LocalDate.parse("2026-08-17"), List.of(
                new MediaAsset("video-02", "Generics", MediaAsset.State.READY, 900),
                new MediaAsset("video-01", "Types", MediaAsset.State.PROCESSING, 700),
                new MediaAsset("video-03", "Streams", MediaAsset.State.READY, 1100)));

        check(store.createdBucket.equals("learning-media"), "bucket setup");
        check(result.deliveredAssets() == 2, "only READY assets are delivered");
        check(result.objectKey().equals("courses/java-101/nightly/2026-08-17/manifest.json"), "stable object key");
        check(result.manifest().indexOf("video-02") < result.manifest().indexOf("video-03"), "assets sorted by id");
        check(!result.manifest().contains("video-01"), "processing asset excluded");
        System.out.println("PASS: 2 READY assets written in deterministic order");
    }

    private static void check(boolean condition, String decision) {
        if (!condition) throw new AssertionError(decision);
    }

    private static final class RecordingStore implements SnapshotStore {
        private String createdBucket;

        @Override public void createBucket(String bucket) { createdBucket = bucket; }

        @Override public String put(String bucket, String key, byte[] content, String requestId) {
            check(requestId.equals("snapshot-java-101-2026-08-17"), "stable write identity");
            return "https://download.example/course-manifest";
        }
    }
}
