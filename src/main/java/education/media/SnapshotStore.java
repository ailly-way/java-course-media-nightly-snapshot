package education.media;

import java.io.IOException;

public interface SnapshotStore {
    void createBucket(String bucket) throws IOException, InterruptedException;
    String put(String bucket, String key, byte[] content, String requestId) throws IOException, InterruptedException;
}
