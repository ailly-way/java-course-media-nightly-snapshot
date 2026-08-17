package education.media;

public record MediaAsset(String assetId, String title, State state, long bytes) {
    public enum State { INGESTING, PROCESSING, READY }

    public MediaAsset {
        if (assetId.isBlank() || title.isBlank() || bytes < 0) {
            throw new IllegalArgumentException("assetId, title, and non-negative bytes are required");
        }
    }
}
