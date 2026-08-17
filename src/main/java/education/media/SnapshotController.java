package education.media;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class SnapshotController {
    private final NightlySnapshotService service;

    public SnapshotController(NightlySnapshotService service) {
        this.service = service;
    }

    public Response publish(String courseId, String snapshotDate, List<String> assetRows) {
        try {
            NightlySnapshotService.SnapshotResult result = service.snapshot(
                    courseId, LocalDate.parse(snapshotDate), parseAssets(assetRows));
            String body = "{\"object_key\":\"" + result.objectKey() + "\",\"delivered_assets\":" +
                    result.deliveredAssets() + ",\"delivery_url\":\"" + json(result.deliveryUrl()) + "\"}";
            return new Response(200, body);
        } catch (InfraiStorageClient.InfraiException error) {
            int status = error.status() >= 400 && error.status() < 500 ? error.status() : 502;
            return new Response(status, "{\"error\":\"" + json(error.code()) + "\"}");
        } catch (IllegalArgumentException error) {
            return new Response(400, "{\"error\":\"invalid snapshot input\"}");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return new Response(503, "{\"error\":\"snapshot interrupted\"}");
        } catch (Exception error) {
            return new Response(502, "{\"error\":\"snapshot delivery failed\"}");
        }
    }

    private List<MediaAsset> parseAssets(List<String> rows) {
        List<MediaAsset> assets = new ArrayList<>();
        for (String row : rows) {
            String[] fields = row.split(",", 4);
            if (fields.length != 4) throw new IllegalArgumentException("four CSV fields required");
            assets.add(new MediaAsset(fields[0], fields[1], MediaAsset.State.valueOf(fields[2]), Long.parseLong(fields[3])));
        }
        return assets;
    }

    private static String json(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public record Response(int status, String body) {}
}
