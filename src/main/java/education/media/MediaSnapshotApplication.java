package education.media;

import java.util.Arrays;

public final class MediaSnapshotApplication {
    private MediaSnapshotApplication() {}

    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            throw new IllegalArgumentException("usage: <courseId> <snapshotDate> <asset CSV row> [asset CSV row]");
        }
        SnapshotConfig config = SnapshotConfig.fromEnvironment();
        InfraiStorageClient storage = new InfraiStorageClient(config.apiKey());
        NightlySnapshotService snapshots = new NightlySnapshotService(storage, config.bucket());
        snapshots.initializeStorage();
        SnapshotController.Response response = new SnapshotController(snapshots)
                .publish(args[0], args[1], Arrays.asList(args).subList(2, args.length));
        System.out.println(response.body());
        if (response.status() >= 400) System.exit(1);
    }
}
