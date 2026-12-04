# CampusAtlas — Performance Optimization Plan

**Baseline:** `CampusAtlas-submission(1).zip`, revision `3b2feb98d9304e110a71b7d67d08fbe4d79a5482` (3 December 2026)  
**Purpose:** Make everyday map and image operations substantially more responsive and reduce actual Oracle latency without changing the course project's functional scope.  
**Status:** Implementation recommendations, not completed fixes or measured benchmark results.

## 1. Executive summary

The latest submission already fixes unnecessary saves on ordinary map clicks using `geometryChanged`, introduces resizing and vertex editing, runs image search and rotation in `SwingWorker`, reuses rotated image bytes, and initializes Oracle image features with `SI_InitFeatures()`. Keep these improvements.

The remaining bottlenecks are synchronous JDBC calls on Swing's Event Dispatch Thread (EDT), repeated physical Oracle connections, unnecessary full-map reloads, synchronous image retrieval/decoding, and repeated spatial queries. The campus contains relatively few entities, so first address network round trips and blocking operations rather than redesigning the database or replacing Java Swing.

| Priority | Change | Expected benefit | Main files |
|---|---|---|---|
| P0 | Measure connection, SQL/fetch and UI latency | Identify real bottlenecks | ConnectionManager, DAOs, UI |
| P0 | Reuse Oracle connections safely | Reduce actual connection overhead | ConnectionManager, build configuration |
| P0 | Run spatial queries and map saves/loads in background | Prevent UI freezes | SpatialQueryDialog, MapPanel, MainFrame |
| P1 | Update local map incrementally | Eliminate unnecessary SQL calls and geometry transfers | MapPanel, MainFrame, FacilityDAO |
| P1 | Make image manager operations asynchronous | Responsive image browsing and editing | ImageManagerDialog, ImageTools |
| P1 | Cache bounded image previews | Faster repeat selections and fewer downloads | ImageManagerDialog, ImageSearchDialog |
| P2 | Reduce query round trips and result payload | Lower actual query/fetch latency | FacilityDAO, SpatialQueryDAO |
| P2 | Tune Oracle image similarity search | Reduce multimedia query work where possible | FacilityImageDAO |

All Java paths below are relative to `src/main/java/dbs/oracle_project/`.

## 2. Constraints: retain assignment compliance

The Moodle specification (`Course_ Advanced Database Systems (in English) (PDBe 26_27Z) _ E-LEARNING VUT.html`, module 709612) requires Oracle Enterprise Edition on campus, five spatial entity types, map-based CRUD and control, the required spatial operators and analytical functions, multimedia CRUD/manipulation and content-based search, integration with relational data, Java GUI/help, Linux and Windows execution, configurable login and database (re)initialization.

- Preserve the five existing spatial categories and indexes; no schema redesign is needed for these fixes.
- Keep `SDO_RELATE`, `SDO_WITHIN_DISTANCE`, `SDO_NN`, area, length, distance, and ranking in Oracle. Do not replace required database processing with Java-only calculations.
- Keep Oracle image storage, extracted features, and `SI_ScoreByFtrList` content search. Preview caches are only a UI optimization.
- Use Java SE facilities and permitted Oracle libraries. The course requires instructor approval for other libraries/components. Verify Oracle UCP availability/permission before adding it; do not introduce HikariCP or other dependencies without approval.
- Preserve transaction semantics, geometry validity, image integrity triggers, configurable credentials and reinitialization. Never cache or log passwords.

## 3. P0 — Establish a performance baseline first

`ui/ImageSearchDialog.java` already measures connection, query/fetch and total duration. Extend that approach to map reload, geometry save, create/delete/rename, spatial queries, image list/preview/upload/replace/rotate/delete, and login/reinitialization.

Use `System.nanoTime()` for durations and Java's standard logging facilities. Record operation name, connection checkout time, SQL execution/fetch time, decoding/scaling time (where applicable), total time, row count and image byte count. Separate first/cold requests from warm requests. Never log credentials, image contents or sensitive data.

Run the same actions repeatedly on the same Oracle account, dataset, network and machine before and after each change. Record median and p95 (at least 20 repetitions for common read operations, more if feasible); use disposable test records for writes. Measure both actual completion time and EDT responsiveness. A background operation may take the same time but no longer freeze the application.

## 4. P0 — Safe connection reuse

**File:** `db/ConnectionManager.java`, `borrow()` and `configure()`.

Current code uses `OracleDataSource.getConnection()` for each borrow without configuring a pool. `configure()` also opens and closes a validation connection. Existing DAO callers use try-with-resources, which is a good ownership pattern to preserve.

### Recommended approach

1. Check whether a compatible Oracle Universal Connection Pool (UCP) is already available through the existing Oracle production dependency and lab environment (`./gradlew dependencies --configuration runtimeClasspath`). Confirm course permission and compatibility before changing dependencies.
2. If available, use an Oracle pool-backed datasource with a small initial/minimum size of 1 and maximum of 3–4 as a starting point, adjusted to campus session limits. Configure bounded checkout waits, idle connection cleanup, validation/recovery for stale sessions, and appropriate JDBC network/query timeouts supported by the driver.
3. Keep `borrow()` returning a JDBC `Connection`. Existing try-with-resources calls must return the logical connection to the pool, not close the underlying physical session on every operation.
4. Configure and validate a replacement pool before publishing it. On successful reconnect, invalidate old session work/caches and close the previous pool once in-flight work is safely resolved. Close the active pool on application shutdown.
5. Audit all DAO paths for commit/rollback, auto-commit restoration, resource closure and connection state leakage. Never share one raw JDBC connection concurrently across multiple workers.
6. If UCP is not permitted, use a single dedicated database executor owning a persistent connection, with explicitly serialized access and reconnect/transaction handling. This requires refactoring connection ownership; do not simply return the same raw connection from `borrow()` while callers close it.

**Acceptance:** repeated warm operations reuse physical sessions; failed login preserves a usable existing session or cleanly disconnects; no resource leaks or mixed-user data; connection checkout latency is measured before/after.

## 5. P0 — Move JDBC and expensive work off the Swing EDT

### General implementation pattern

Use `SwingWorker` (already used in the latest image search dialog). Capture and validate form values and deep-copy mutable facility data on the EDT. Run JDBC, file I/O, geometry parsing and expensive image decoding in `doInBackground()`. Apply results to Swing components only in `done()`.

Illustrative Java pattern (adapt types and controls to each dialog):

```java
final QueryRequest request = snapshotAndValidateOnEdt();
setBusy(true);
new SwingWorker<QueryResult, Void>() {
    @Override protected QueryResult doInBackground() throws Exception {
        try (Connection c = ConnectionManager.borrow()) {
            return executeQuery(c, request); // no Swing access here
        }
    }
    @Override protected void done() {
        try {
            QueryResult result = get(); // worker has completed
            if (isCurrentRequest(request)) applyResultOnEdt(result);
        } catch (java.util.concurrent.CancellationException ignored) {
            // Superseded or closed dialog.
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            showErrorOnEdt(ex);
        } catch (java.util.concurrent.ExecutionException ex) {
            showErrorOnEdt(ex.getCause());
        } finally {
            finishBusyIfCurrent(request);
        }
    }
}.execute();
```

This is pseudocode using proposed helper types, not a drop-in patch. Do not call `get()` immediately after `execute()` on the EDT. Limit concurrent work; disable duplicate actions and show a small loading/saving state. Use request IDs and a session generation token to reject stale results after selection changes, reconnect or reset. Worker cancellation alone does not guarantee JDBC cancellation; use supported statement timeouts/cancellation where appropriate. Avoid automatic retry of writes whose commit outcome is unknown.

### 5.1 Spatial query dialog

**File:** `ui/SpatialQueryDialog.java`, `runSelected()` and `runRelate`, `runWithin`, `runNN`, `runArea`, `runLength`, `runDistance`, `runRank`.

Currently `runSelected()` borrows a connection and invokes all seven handlers synchronously. The handlers also read Swing fields and mutate the result area/map highlights. Do not simply wrap the existing entire method in a worker.

- Capture the query type, selected facility, second facility, target category, distance and result count on the EDT. Validate positive/finite inputs and appropriate geometry types.
- Return a result DTO containing scalar values, facility keys, ranking rows and/or formatted results; keep DAO calls separate from UI operations.
- Update `resultArea` and `mapPanel.setHighlighted()` in `done()` only. Keep the dialog responsive, prevent duplicate queries and ignore outdated results.

**Acceptance:** all seven queries retain equivalent results and highlighting; the interface can repaint while Oracle is slow; errors restore controls.

### 5.2 Map loading, editing and saving

**File:** `ui/MapPanel.java`, `reload()`, `saveSelectedGeometry()`, `deleteSelected()`, `finishDrawing()`.

`reload()` currently clears the map before a synchronous fetch. Fetch into a new list in a worker; retain the old view until success, then atomically replace the list on EDT. On failure retain the previous view and show an error (except on account change, where old-account data must not be shown).

Preserve `geometryChanged` and save only once per completed drag/resize. Snapshot the original and new coordinates, facility category and ID before background saving. `FacilityDAO.save()` mutates the passed object (coordinates and possibly generated ID), so never pass the live map object to the worker. Use a detached copy.

For geometry changes, prevent conflicting edits to the same facility while saving, or serialize writes and use versions to prevent stale completion. Apply the committed geometry on success; on failure restore the previous geometry or reload the affected row. Never overwrite newer edits with an older completion. Handle ambiguous commit outcomes by reconciling with Oracle.

**File:** `ui/MainFrame.java`, `onRename()`, `onConnected()`, `onReinit()`; `ui/LoginDialog.java`, `doConnect()`.

Move rename, login and database initialization into workers. Reinitialization must be exclusive: confirm action, block conflicting writes and reads, invalidate caches, then perform one fresh reload. Do not run reset concurrently with saves.

**Acceptance:** selection, pan and zoom issue zero SQL calls; completed geometry edit issues one logical save; loading and writes no longer block painting; reconnect/reset and error recovery work correctly.

## 6. P1 — Avoid reloading the entire campus for one change

**Files:** `ui/MapPanel.java`, `ui/MainFrame.java`, `dao/FacilityDAO.java`.

`FacilityDAO.listAll()` loops over five category tables. `finishDrawing()`, `deleteSelected()` and `MainFrame.onRename()` call `reload()` after the write. This means a single edit triggers a new connection checkout plus five category queries.

| Action | Proposed successful path |
|---|---|
| Create | Insert; obtain generated ID and normalized geometry; add committed object to local list; repaint |
| Rename | Update name only in Oracle; update matching local object; repaint |
| Delete | Delete in Oracle; remove matching local object; clear selection/highlights as appropriate; repaint |
| Move/resize | Save geometry only if changed; reconcile committed coordinates; repaint |
| Manual refresh / initial connect / reset | Full asynchronous reload |

Add targeted `updateName` and, if useful, `updateGeometry` methods rather than rewriting the entire row when only one attribute changes. Check update/delete row counts and generated keys. Use the composite identity `(FacilityCategory, id)` because IDs may overlap across tables. Preserve selection where possible and notify selection listeners. Invalidate affected highlights/image cache on relevant writes. If other clients can modify data, provide explicit refresh and reconcile missing/conflicting records rather than assuming the local list is always authoritative.

**Acceptance:** create/rename/delete no longer call `listAll()` on success; one targeted write plus any necessary targeted read; database state matches the map after reopening.

## 7. P1 — Optimize image management and previews

**File:** `ui/ImageManagerDialog.java`.

`reload()` and `refreshPreview()` still borrow connections on the EDT. `onAdd()`, `onReplace()` and `onDelete()` are also synchronous. Rotation already has a worker, but decoding/scaling in its completion handler can still block. Inspect `onExport()` for expensive local file operations as well.

- Move list retrieval, image-byte retrieval, uploads, replacements, deletions, export I/O, decoding and scaling into workers. Keep file chooser dialogs and component updates on EDT.
- Fetch image metadata separately from full image BLOBs. Download only the selected photograph, not every image in a list.
- Mirror the existing stale-preview protection in `ImageSearchDialog`: cancel/supersede prior requests and verify selected image ID and session before displaying a result.
- Reuse bytes already available after upload/replace/rotation when valid; update metadata from the committed result or targeted fetch rather than refreshing the whole image list unnecessarily.
- Use a bounded access-order `LinkedHashMap` or equivalent standard Java LRU cache for decoded, display-sized previews. Start with a conservative memory budget (e.g. 16–32 MiB estimated by pixel dimensions) and adjust after measuring. Do not keep unlimited full-resolution byte arrays. A cache key should include session identity, image ID, revision/version (or explicit invalidation), and preview size.
- Invalidate on replace, rotate, delete, facility deletion, reset and reconnect. If external changes are possible, explicit refresh must invalidate stale entries. Do not use cached thumbnails as the source for rotation/export of the original.
- Generate display-sized previews off the EDT, optionally using `ImageReader` subsampling for large images. Preserve original image quality and database storage. Consider stored thumbnails only if profiling shows large BLOB transfer is dominant and the additional schema change is justified.

**Acceptance:** repeat selection of an unchanged cached image does not download the BLOB again; rapidly changing selection never displays the wrong image; successful edits invalidate stale previews; full-resolution export and similarity search remain correct.

## 8. P2 — Reduce SQL round trips and payload

**Files:** `dao/FacilityDAO.java`, `dao/SpatialQueryDAO.java`.

`listAll()`, `relateAnyInteract()` and `withinDistance()` currently execute five separate SQL statements. Spatial hit queries also retrieve `SDO_UTIL.TO_WKTGEOMETRY(geom)` for each hit even though the map already contains the geometries.

1. For spatial hit queries, introduce a lightweight result containing category, ID, name and any required score/distance. Resolve map highlights using the existing local list and composite identity. If a facility is missing locally, fetch that row or refresh explicitly; do not silently omit database results.
2. Prototype a single `UNION ALL` query for cross-category hits, keeping each spatial predicate directly on the indexed geometry column of its own table. Bind all WKT and distance parameters; use only the trusted category enum for table identifiers. Compare plans and results with current SQL before adopting. Preserve self-exclusion and nearest-neighbor ordering.
3. For map reload, be careful: `SDO_UTIL.TO_WKTGEOMETRY` returns a CLOB and Oracle set operators have LOB restrictions. Do not blindly UNION CLOB WKT columns or truncate geometries. Keep the five queries if a safe, tested single-query alternative is not worthwhile; incremental reload elimination already removes most of their cost. Consider a server-side cursor/approved geometry retrieval strategy only if measured latency justifies it.
4. Tune JDBC fetch size modestly based on measured rows and payload; avoid indiscriminate large fetch sizes for LOBs. Evaluate statement caching with the approved connection pool if useful.
5. Confirm all five spatial indexes remain valid and Oracle uses appropriate indexed predicates. Use available query plans and timings; ask the lab instructor if privileges restrict plan inspection. Do not add speculative indexes or change spatial tolerance/SRID to improve speed.

**Acceptance:** same facility keys, order where defined, scalar results and spatial validity; reduced query count or transferred payload; no regressions in Oracle spatial plans.

## 9. P2 — Verify and tune image similarity search

**File:** `dao/FacilityImageDAO.java`, `findSimilar()` and `refreshFeatures()`; `ui/ImageSearchDialog.java`.

The latest code already calls `SI_InitFeatures()` and stores image features, and `findSimilar()` uses `SI_ScoreByFtrList` with four adjustable weights. It scores all eligible destination images and sorts them by similarity. Feature initialization may improve search time, but this has not been measured; it also adds write-time work.

- Benchmark search with identical query images and weights, separately timing connection, SQL/fetch and previews. Compare old/new images and check feature initialization on existing rows. If backfill is needed, use a controlled, tested migration with backups/rollback planning; do not reinitialize all features on every startup/search.
- Confirm features are regenerated on every upload/replace/rotation and transactionally consistent with the stored original.
- If many results are returned, offer a clearly labelled top-N result mode or pagination while preserving the ability to see the full result set. Use Oracle-version-compatible SQL and stable ordering (similarity, ID). Limiting returned rows may reduce fetch/sort work but does not guarantee fewer similarity computations; benchmark first.
- Retain the current Oracle content scoring semantics and weights; verify ranking equivalence for identical input. Do not replace content similarity with filenames, captions or Java-only matching.

## 10. Suggested implementation sequence

Create a separate branch, for example `performance-optimization`. Make small reviewable commits and keep the latest functional submission as a rollback point.

1. Add timing logs and record baseline (`perf: instrument database and UI operations`).
2. Introduce approved connection reuse and test login/reset/cleanup (`perf: reuse Oracle connections`).
3. Refactor spatial queries and map CRUD/loading into background operations (`perf: keep spatial operations off EDT`).
4. Replace post-write full reloads with incremental updates (`perf: update map state incrementally`).
5. Refactor image management and add bounded previews (`perf: async image manager and preview cache`).
6. Apply only benchmark-supported SQL/payload improvements (`perf: reduce spatial result payload`).
7. Run regression checks, compare measurements and update README/help.

If time is limited, complete steps 1–4 before more complex SQL/schema tuning. Do not merge unstable optimizations immediately before the defence.

## 11. Benchmark worksheet and acceptance criteria

The following are proposed engineering targets, not observed performance or lecturer requirements. Adjust after baseline measurement; remote Oracle and network latency are outside the application's full control.

| Operation | Baseline median / p95 | Optimized median / p95 | Structural acceptance |
|---|---|---|---|
| Select / pan / zoom | TBD | TBD | 0 database calls, responsive map |
| Warm connection checkout | TBD | TBD | Physical connection reuse; target substantial reduction |
| Initial map load | TBD | TBD | No EDT blocking; equivalent facilities |
| Create / rename / delete | TBD | TBD | No full-map reload on successful write |
| Move / resize | TBD | TBD | No save on simple click; one logical save per edit |
| Spatial query | TBD | TBD | No EDT blocking; equivalent results |
| First image preview | TBD | TBD | Async transfer and decode |
| Repeat image preview | TBD | TBD | Cache hit; zero BLOB downloads |
| Image upload / replace / rotate / delete | TBD | TBD | Responsive UI; correct stored features |
| Similar image search | TBD | TBD | Equivalent ranking; compare SQL/fetch and total time |

Aim for ordinary local actions and UI acknowledgement within roughly 100 ms on the test machine; treat that as a target, not a guarantee. For Oracle operations show progress promptly and evaluate actual completion speed separately. Record hardware, network, dataset size, image sizes, Oracle environment, cold/warm state and revision with each result. A measured improvement is stronger evidence than a claim that `SwingWorker` makes SQL faster.

## 12. Regression checklist before merging

- [ ] Build/test with the existing Gradle wrapper on Windows and Linux; preserve dependency verification metadata if an approved dependency changes.
- [ ] Verify login success/failure, reconnect, shutdown and database reinitialization.
- [ ] Create, move, resize, rename and delete all applicable facility types; check Oracle persistence and valid geometries.
- [ ] Run all spatial operators, calculations and ranking; compare results to baseline.
- [ ] Upload, view, replace, rotate, export, delete and search images; confirm multimedia integrity triggers still work.
- [ ] Test quick successive selections, repeated clicks, dialog closure, slow connections, connection failure and failed writes.
- [ ] Test concurrent actions, reset/reconnect during pending work, and stale-result rejection.
- [ ] Verify no cross-account cache leakage, JDBC resource leaks or unlimited memory growth.
- [ ] Run existing `schema/validate_geometry.sql`, `schema/test_spatial_operators.sql`, `schema/test_spatial_analysis.sql` and relevant Java tests against safe test data.
- [ ] Document benchmark results, approved dependencies, new behaviour and known limitations in README/help and team review records.

## 13. Evidence and limitations

This plan is based on static inspection of the latest ZIP, particularly `db/ConnectionManager.java`, `dao/FacilityDAO.java`, `dao/SpatialQueryDAO.java`, `dao/FacilityImageDAO.java`, `ui/MapPanel.java`, `ui/MainFrame.java`, `ui/LoginDialog.java`, `ui/SpatialQueryDialog.java`, `ui/ImageManagerDialog.java`, `ui/ImageSearchDialog.java`, and `build.gradle.kts`, plus the attached Moodle specification. No live Oracle benchmark or application execution was performed for this plan. The exact dominant bottleneck and speedup must be established by the measurements above. The implementation sequence and provisional performance targets are recommendations, not requirements from the lecturer.
