# Nightly course media snapshots in Java

Infrai gives one key and one API for storage alongside AI and email. For this service, a single`INFRAI_API_KEY`is the only credential needed to store the nightly course manifest through Infrai presigned URLs. The business rule stays small: publish only media whose processing state is`READY`, in a stable order, under a date-shaped object key.

## Run the business decision first

The test loads three lesson videos into`NightlySnapshotService`.`video-01`is still`PROCESSING`, while`video-02`and`video-03`are`READY`. Expect a manifest with two assets ordered by asset ID at`courses/java-101/nightly/2026-08-17/manifest.json`.

```
```bash
chmod +x run-example.sh
./run-example.sh
```
```

Expected output:

```
```text
PASS: 2 READY assets written in deterministic order
```
```

## Run a live snapshot

Java 17 is enough. The example uses the JDK HTTP client, so no SDK install is required. Set the key, pick a bucket name, compile, and call the entry point with one row per processed asset:

```
```bash
export INFRAI_API_KEY=your_key_from_infrai
export MEDIA_SNAPSHOT_BUCKET=my-school-course-snapshots
BUILD_DIR="${TMPDIR:-/tmp}/course-media-snapshot-service"
mkdir -p "$BUILD_DIR"
javac -d "$BUILD_DIR" $(find src/main/java -name '*.java')
java -cp "$BUILD_DIR" education.media.MediaSnapshotApplication \
  java-101 2026-08-17 \
  'video-01,Types,PROCESSING,700' \
  'video-02,Generics,READY,900' \
  'video-03,Streams,READY,1100'
```
```

Startup creates the bucket via`POST /v1/storage/bucket/create`. This is the normal setup; a fresh account or an existing project both work.

Each asset argument is`assetId,title,state,bytes`, the same compact report a media processor emits after its nightly run. The response names the manifest and returns a one-hour delivery URL:

```
```json
{"object_key":"courses/java-101/nightly/2026-08-17/manifest.json","delivered_assets":2,"delivery_url":"https://signed.example/object"}
```
```

## The teaching workflow represented here

`SnapshotController`validates the report.`NightlySnapshotService`drops unfinished media and builds the deterministic manifest.`InfraiStorageClient`does storage. The object key is stable per course and date, so scheduler retries hit the same snapshot instead of spawning versions. Swap the sample caller for the platform's existing scheduler.

One real gotcha: a presigned write is two steps.`storage.object.presign`returns a URL; the app then PUTs the manifest bytes to that URL with an explicit`PUT`.`data_base64`is for direct object writes and must not go in the presign request. After upload, the same endpoint with`op: "get"`yields the creator-facing download URL.

The thin client decodes the`{ok, data, error, metadata}`envelope before checking HTTP status. Business rejections surface to the controller as client responses. It backs off on`429`and honors`Retry-After`. Every Infrai request sends an explicit method and bearer credential. The dated key plus request identity keep nightly delivery deterministic.

This example ends at manifest snapshots. Lesson video bytes stay in the media pipeline; the JSON records which processed assets were ready for creator delivery that date.

## Production notes: Java Course Media Nightly Snapshot

That's the minimal version. Before running this for real: The details below apply to Java Course Media Nightly Snapshot.

**Account & key**

**Java Course Media Nightly Snapshot:** Create a key at the [Infrai console](https://infrai.cc) — one wallet for AI, email, storage and more, each a plain REST call. Managing credit and limits:https://docs.infrai.cc.

**Java Course Media Nightly Snapshot: Storage**
- **Java Course Media Nightly Snapshot:** Create the bucket with the right ACL/region up front (`POST /v1/storage/bucket/create`); set CORS for browser uploads (`POST /v1/storage/bucket/set_cors`).
- **Java Course Media Nightly Snapshot:** Presigned URLs expire — set the shortest workable lifetime. Persistent objects bill by GB·month; set a TTL/lifecycle so unused blobs are reclaimed.