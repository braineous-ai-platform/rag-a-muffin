package ai.braineous.cgo.history;

import ai.braineous.cgo.config.CGOSystemConfig;
import ai.braineous.rag.prompt.cgo.api.GraphContext;
import ai.braineous.rag.prompt.cgo.api.Meta;
import ai.braineous.rag.prompt.cgo.api.QueryExecution;
import ai.braineous.rag.prompt.cgo.api.ValidateTask;
import ai.braineous.rag.prompt.cgo.query.QueryRequest;
import ai.braineous.rag.prompt.cgo.query.QueryTask;
import ai.braineous.rag.prompt.observe.Console;
import com.google.gson.JsonObject;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import io.quarkus.test.common.DevServicesContext;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.bson.Document;
import org.eclipse.microprofile.config.ConfigProvider;
import org.eclipse.microprofile.config.ConfigValue;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.mongodb.client.model.Filters.eq;

@QuarkusTest
public class MongoHistoryStoreIT {

    @Inject
    MongoClient mongoClient;

    @ConfigProperty(name = "quarkus.mongodb.connection-string")
    Optional<String> quarkusMongoConnectionString;

    DevServicesContext devServicesContext;




    @Test
    void addRecord_and_findHistory_and_getAll_roundtrip() {
        Console.log("IT", "MongoHistoryStoreIT.addRecord_and_findHistory_and_getAll_roundtrip");

        String dbName = "cgo_it";
        String collection = "history_roundtrip";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        HistoryRecord record = newRecord("TEST_QUERY");

        store.addRecord(record);

        HistoryView view = store.findHistory("TEST_QUERY");
        java.util.List<HistoryRecord> all = store.getAll();

        org.junit.jupiter.api.Assertions.assertNotNull(view);
        org.junit.jupiter.api.Assertions.assertEquals(1, view.size());
        org.junit.jupiter.api.Assertions.assertEquals(1, all.size());

        HistoryRecord fromView = view.getRecords().get(0);
        HistoryRecord fromAll = all.get(0);

        org.junit.jupiter.api.Assertions.assertEquals("TEST_QUERY", fromView.getQueryKind());
        org.junit.jupiter.api.Assertions.assertEquals("TEST_QUERY", fromAll.getQueryKind());
    }

    @Test
    void addRecord_nullRecord_isNoop() {
        Console.log("IT", "MongoHistoryStoreIT.addRecord_nullRecord_isNoop");

        String dbName = "cgo_it";
        String collection = "history_null_noop";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        store.addRecord(null);

        java.util.List<HistoryRecord> all = store.getAll();
        org.junit.jupiter.api.Assertions.assertEquals(0, all.size());
    }

    @Test
    void findHistory_nullQueryKind_returnsEmpty() {
        Console.log("IT", "MongoHistoryStoreIT.findHistory_nullQueryKind_returnsEmpty");

        String dbName = "cgo_it";
        String collection = "history_find_null_querykind";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        // seed one legit record so we know "empty" is due to guard, not empty DB
        store.addRecord(newRecord("TEST_QUERY"));

        HistoryView view = store.findHistory(null);

        org.junit.jupiter.api.Assertions.assertNotNull(view);
        org.junit.jupiter.api.Assertions.assertEquals(0, view.size());
    }

    @Test
    void findHistory_blankQueryKind_returnsEmpty() {
        Console.log("IT", "MongoHistoryStoreIT.findHistory_blankQueryKind_returnsEmpty");

        String dbName = "cgo_it";
        String collection = "history_find_blank_querykind";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        store.addRecord(newRecord("TEST_QUERY"));

        HistoryView view = store.findHistory("   ");

        org.junit.jupiter.api.Assertions.assertNotNull(view);
        org.junit.jupiter.api.Assertions.assertEquals(0, view.size());
    }

    @Test
    void findHistory_trimmedQueryKind_findsRecord() {
        Console.log("IT", "MongoHistoryStoreIT.findHistory_trimmedQueryKind_findsRecord");

        String dbName = "cgo_it";
        String collection = "history_find_trimmed_querykind";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        store.addRecord(newRecord("TEST_QUERY"));

        HistoryView view = store.findHistory("  TEST_QUERY  ");

        org.junit.jupiter.api.Assertions.assertNotNull(view);
        org.junit.jupiter.api.Assertions.assertEquals(1, view.size());

        HistoryRecord r = view.getRecords().get(0);
        org.junit.jupiter.api.Assertions.assertEquals("TEST_QUERY", r.getQueryKind());
    }

    @Test
    void addRecord_multipleSameQueryKind_accumulates() {
        Console.log("IT", "MongoHistoryStoreIT.addRecord_multipleSameQueryKind_accumulates");

        String dbName = "cgo_it";
        String collection = "history_multi_same_querykind";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        store.addRecord(newRecord("TEST_QUERY"));
        store.addRecord(newRecord("TEST_QUERY"));
        store.addRecord(newRecord("TEST_QUERY"));

        HistoryView view = store.findHistory("TEST_QUERY");
        java.util.List<HistoryRecord> all = store.getAll();

        org.junit.jupiter.api.Assertions.assertEquals(3, view.size());
        org.junit.jupiter.api.Assertions.assertEquals(3, all.size());
    }

    @Test
    void findHistory_mixedQueryKinds_isolatedResults() {
        Console.log("IT", "MongoHistoryStoreIT.findHistory_mixedQueryKinds_isolatedResults");

        String dbName = "cgo_it";
        String collection = "history_mixed_querykinds";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        store.addRecord(newRecord("A"));
        store.addRecord(newRecord("A"));
        store.addRecord(newRecord("B"));

        HistoryView aView = store.findHistory("A");
        HistoryView bView = store.findHistory("B");
        java.util.List<HistoryRecord> all = store.getAll();

        org.junit.jupiter.api.Assertions.assertEquals(2, aView.size());
        org.junit.jupiter.api.Assertions.assertEquals(1, bView.size());
        org.junit.jupiter.api.Assertions.assertEquals(3, all.size());
    }

    @Test
    void addRecord_nullQueryKind_isNotFindableButIsInGetAll() {
        Console.log("IT", "MongoHistoryStoreIT.addRecord_nullQueryKind_isNotFindableButIsInGetAll");

        String dbName = "cgo_it";
        String collection = "history_null_querykind_behavior";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        // record with null queryKind
        HistoryRecord record = newRecord(null);
        store.addRecord(record);

        HistoryView view = store.findHistory("TEST_QUERY");
        java.util.List<HistoryRecord> all = store.getAll();

        org.junit.jupiter.api.Assertions.assertEquals(0, view.size());
        org.junit.jupiter.api.Assertions.assertEquals(1, all.size());

        HistoryRecord only = all.get(0);
        org.junit.jupiter.api.Assertions.assertEquals(null, only.getQueryKind());
    }

    @Test
    void ctor_invalidArgs_failFast() {
        Console.log("IT", "MongoHistoryStoreIT.ctor_invalidArgs_failFast");

        // null client
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                new org.junit.jupiter.api.function.Executable() {
                    @Override
                    public void execute() {
                        new MongoHistoryStore(null, "db", "col");
                    }
                }
        );

        // blank dbName
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                new org.junit.jupiter.api.function.Executable() {
                    @Override
                    public void execute() {
                        new MongoHistoryStore(mongoClient, "   ", "col");
                    }
                }
        );

        // blank collectionName
        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                new org.junit.jupiter.api.function.Executable() {
                    @Override
                    public void execute() {
                        new MongoHistoryStore(mongoClient, "db", "   ");
                    }
                }
        );
    }

    @Test
    void clear_emptiesCollection() {
        Console.log("IT", "MongoHistoryStoreIT.clear_emptiesCollection");

        String dbName = "cgo_it";
        String collection = "history_clear_empties";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        store.addRecord(newRecord("A"));
        store.addRecord(newRecord("B"));

        org.junit.jupiter.api.Assertions.assertEquals(2, store.getAll().size());

        store.clear();

        org.junit.jupiter.api.Assertions.assertEquals(0, store.getAll().size());
    }

    @Test
    void roundtrip_preservesValidateTaskFactId() {
        Console.log("IT", "MongoHistoryStoreIT.roundtrip_preservesValidateTaskFactId");

        String dbName = "cgo_it";
        String collection = "history_roundtrip_preserve_task";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        // build a record with a specific factId
        Meta meta = new Meta("v1", "TEST_QUERY", "IT");
        GraphContext ctx = new GraphContext(java.util.Map.of());
        ValidateTask task = new ValidateTask("IT task", "Flight:F999");
        QueryRequest<ValidateTask> req = new QueryRequest<ValidateTask>(meta, ctx, task);
        QueryExecution<ValidateTask> exec = new QueryExecution<ValidateTask>(req);
        HistoryRecord record = new HistoryRecord(exec, null);

        store.addRecord(record);

        HistoryView view = store.findHistory("TEST_QUERY");
        org.junit.jupiter.api.Assertions.assertEquals(1, view.size());

        HistoryRecord fromView = view.getRecords().get(0);

        // pull the task back out
        QueryExecution<?> qe = fromView.getQueryExecution();
        QueryRequest<?> rq = qe.getRequest();
        QueryTask t = rq.getTask();

        org.junit.jupiter.api.Assertions.assertEquals(ValidateTask.class.getName(), t.getClass().getName());
        ValidateTask vt = (ValidateTask) t;
        org.junit.jupiter.api.Assertions.assertEquals("Flight:F999", vt.getFactId());
    }

    @Test
    void upsertPending_overwrites_for_same_factId() {
        Console.log("IT", "MongoHistoryStoreIT.upsertPending_overwrites_for_same_factId");

        String dbName = "cgo_it";
        String collection = "history_upsert_pending_factid_only";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        // --- record 1 ---
        Meta meta1 = new Meta("v1", "TEST_QUERY", "IT");
        GraphContext ctx1 = new GraphContext(java.util.Map.of());
        ValidateTask task1 = new ValidateTask("IT task", "Flight:F900");
        QueryRequest<ValidateTask> req1 = new QueryRequest<ValidateTask>(meta1, ctx1, task1);
        QueryExecution<ValidateTask> exec1 = new QueryExecution<ValidateTask>(req1);

        HistoryRecord r1 = new HistoryRecord(exec1, null);
        r1.markPending(Instant.parse("2026-02-04T12:00:00Z"));

        store.upsertPending(r1);

        org.junit.jupiter.api.Assertions.assertEquals(1, store.getAll().size());

        HistoryRecord latest1 = store.findLatest("Flight:F900");
        org.junit.jupiter.api.Assertions.assertNotNull(latest1);
        org.junit.jupiter.api.Assertions.assertEquals(HistoryStatus.PENDING, latest1.getStatus());
        org.junit.jupiter.api.Assertions.assertEquals(Instant.parse("2026-02-04T12:00:00Z"), latest1.getUpdatedAt());

        // --- record 2 (same factId, newer updatedAt) ---
        Meta meta2 = new Meta("v1", "TEST_QUERY", "IT");
        GraphContext ctx2 = new GraphContext(java.util.Map.of());
        ValidateTask task2 = new ValidateTask("IT task", "Flight:F900");
        QueryRequest<ValidateTask> req2 = new QueryRequest<ValidateTask>(meta2, ctx2, task2);
        QueryExecution<ValidateTask> exec2 = new QueryExecution<ValidateTask>(req2);

        HistoryRecord r2 = new HistoryRecord(exec2, null);
        r2.markPending(Instant.parse("2026-02-04T12:00:10Z"));

        store.upsertPending(r2);

        // still one doc, but overwritten to newest
        org.junit.jupiter.api.Assertions.assertEquals(1, store.getAll().size());

        HistoryRecord latest2 = store.findLatest("Flight:F900");
        org.junit.jupiter.api.Assertions.assertNotNull(latest2);
        org.junit.jupiter.api.Assertions.assertEquals(HistoryStatus.PENDING, latest2.getStatus());
        org.junit.jupiter.api.Assertions.assertEquals(Instant.parse("2026-02-04T12:00:10Z"), latest2.getUpdatedAt());
    }

    @Test
    void markAccepted_sets_status_accepted_and_commitId_for_factId() {
        Console.log("IT", "MongoHistoryStoreIT.markAccepted_sets_status_accepted_and_commitId_for_factId");

        String dbName = "cgo_it";
        String collection = "history_markAccepted_factid_only";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        Meta meta = new Meta("v1", "TEST_QUERY", "IT");
        GraphContext ctx = new GraphContext(java.util.Map.of());

        ValidateTask task = new ValidateTask("IT task", "Flight:F901");
        QueryRequest<ValidateTask> req = new QueryRequest<ValidateTask>(meta, ctx, task);
        QueryExecution<ValidateTask> exec = new QueryExecution<ValidateTask>(req);

        HistoryRecord pending = new HistoryRecord(exec, null);
        pending.markPending(Instant.parse("2026-02-04T12:00:00Z"));

        store.upsertPending(pending);

        HistoryRecord before = store.findLatest("Flight:F901");
        org.junit.jupiter.api.Assertions.assertNotNull(before);
        org.junit.jupiter.api.Assertions.assertEquals(HistoryStatus.PENDING, before.getStatus());
        org.junit.jupiter.api.Assertions.assertNull(before.getApprovedCommitId());

        // executionId ignored in store; pass factId to keep it boring
        store.markAccepted("Flight:F901", "Flight:F901", "c-901");

        HistoryRecord after = store.findLatest("Flight:F901");
        org.junit.jupiter.api.Assertions.assertNotNull(after);
        org.junit.jupiter.api.Assertions.assertEquals(HistoryStatus.ACCEPTED, after.getStatus());
        org.junit.jupiter.api.Assertions.assertEquals("c-901", after.getApprovedCommitId());
        org.junit.jupiter.api.Assertions.assertNotNull(after.getUpdatedAt());
    }

    @Test
    void findByStatus_filters_by_factId_and_status() {
        Console.log("IT", "MongoHistoryStoreIT.findByStatus_filters_by_factId_and_status");

        String dbName = "cgo_it";
        String collection = "history_findByStatus_factid_only";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        Meta meta = new Meta("v1", "TEST_QUERY", "IT");
        GraphContext ctx = new GraphContext(java.util.Map.of());

        ValidateTask task = new ValidateTask("IT task", "Flight:F902");
        QueryRequest<ValidateTask> req = new QueryRequest<ValidateTask>(meta, ctx, task);
        QueryExecution<ValidateTask> exec = new QueryExecution<ValidateTask>(req);

        HistoryRecord pending = new HistoryRecord(exec, null);
        pending.markPending(Instant.parse("2026-02-04T12:00:00Z"));
        store.upsertPending(pending);

        java.util.List<HistoryRecord> pendingList =
                store.findByStatus("Flight:F902", HistoryStatus.PENDING);
        org.junit.jupiter.api.Assertions.assertEquals(1, pendingList.size());
        org.junit.jupiter.api.Assertions.assertEquals(HistoryStatus.PENDING, pendingList.get(0).getStatus());

        java.util.List<HistoryRecord> acceptedList =
                store.findByStatus("Flight:F902", HistoryStatus.ACCEPTED);
        org.junit.jupiter.api.Assertions.assertEquals(0, acceptedList.size());

        store.markAccepted("Flight:F902", "Flight:F902", "c-902");

        java.util.List<HistoryRecord> pendingAfter =
                store.findByStatus("Flight:F902", HistoryStatus.PENDING);
        org.junit.jupiter.api.Assertions.assertEquals(0, pendingAfter.size());

        java.util.List<HistoryRecord> acceptedAfter =
                store.findByStatus("Flight:F902", HistoryStatus.ACCEPTED);
        org.junit.jupiter.api.Assertions.assertEquals(1, acceptedAfter.size());
        org.junit.jupiter.api.Assertions.assertEquals("c-902", acceptedAfter.get(0).getApprovedCommitId());
    }

    @Test
    void findLatest_when_missing_returns_null_then_returns_latest_for_factId() {
        Console.log("IT", "MongoHistoryStoreIT.findLatest_when_missing_returns_null_then_returns_latest_for_factId");

        String dbName = "cgo_it";
        String collection = "history_findLatest_missing_then_present";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        org.junit.jupiter.api.Assertions.assertEquals(null, store.findLatest("Flight:F903"));

        Meta meta = new Meta("v1", "TEST_QUERY", "IT");
        GraphContext ctx = new GraphContext(java.util.Map.of());

        ValidateTask task = new ValidateTask("IT task", "Flight:F903");
        QueryRequest<ValidateTask> req = new QueryRequest<ValidateTask>(meta, ctx, task);
        QueryExecution<ValidateTask> exec = new QueryExecution<ValidateTask>(req);

        HistoryRecord pending = new HistoryRecord(exec, null);
        pending.markPending(Instant.parse("2026-02-04T12:00:00Z"));
        store.upsertPending(pending);

        HistoryRecord latest1 = store.findLatest("Flight:F903");
        org.junit.jupiter.api.Assertions.assertNotNull(latest1);
        org.junit.jupiter.api.Assertions.assertEquals(HistoryStatus.PENDING, latest1.getStatus());

        store.markAccepted("Flight:F903", "Flight:F903", "c-903");

        HistoryRecord latest2 = store.findLatest("Flight:F903");
        org.junit.jupiter.api.Assertions.assertNotNull(latest2);
        org.junit.jupiter.api.Assertions.assertEquals(HistoryStatus.ACCEPTED, latest2.getStatus());
        org.junit.jupiter.api.Assertions.assertEquals("c-903", latest2.getApprovedCommitId());
    }

    @Test
    void markAccepted_when_fact_missing_is_noop() {
        Console.log("IT", "MongoHistoryStoreIT.markAccepted_when_fact_missing_is_noop");

        String dbName = "cgo_it";
        String collection = "history_markAccepted_missing_noop";

        MongoHistoryStore store = new MongoHistoryStore(mongoClient, dbName, collection);
        store.clear();

        // sanity: empty store
        org.junit.jupiter.api.Assertions.assertEquals(0, store.getAll().size());

        // attempt to accept a fact that does not exist
        store.markAccepted("Flight:F9999", "Flight:F9999", "c-9999");

        // still empty — markAccepted must not create records
        org.junit.jupiter.api.Assertions.assertEquals(0, store.getAll().size());

        // findLatest should remain null
        org.junit.jupiter.api.Assertions.assertEquals(null, store.findLatest("Flight:F9999"));
    }

    @Test
    void noArgConstructor_honorsConfiguredMongoUri() throws Exception {
        Console.log("IT", "MongoHistoryStoreIT.noArgConstructor_honorsConfiguredMongoUri");

        String previousUri = System.getProperty("cgo.mongodb.uri");
        MongoClient verifyClient = null;
        MongoHistoryStore store = null;
        String isolatedUri = null;
        String queryKind = null;

        try {
            this.assertNoArgConstructorUsesConfiguredUri();

            isolatedUri = this.requireDevServicesMongoUri();
            org.junit.jupiter.api.Assertions.assertFalse(isolatedUri.contains(":27017"));
            org.junit.jupiter.api.Assertions.assertFalse(isolatedUri.contains(":27018"));
            org.junit.jupiter.api.Assertions.assertFalse(isolatedUri.contains(":27019"));

            System.setProperty("cgo.mongodb.uri", isolatedUri);
            String resolved = CGOSystemConfig.resolveMongoDBUri();
            org.junit.jupiter.api.Assertions.assertEquals(isolatedUri, resolved);
            org.junit.jupiter.api.Assertions.assertFalse(resolved.contains(":27017"));
            org.junit.jupiter.api.Assertions.assertFalse(resolved.contains(":27018"));
            org.junit.jupiter.api.Assertions.assertFalse(resolved.contains(":27019"));

            String marker = UUID.randomUUID().toString();
            queryKind = "IT_NOARG_URI_" + marker;
            String factId = "Flight:NOARG-" + marker;
            HistoryRecord record = this.newUniqueRecord(queryKind, factId);

            store = new MongoHistoryStore();
            store.addRecord(record);

            verifyClient = MongoClients.create(isolatedUri);
            MongoCollection<Document> collection =
                    verifyClient.getDatabase("cgo").getCollection("history_store");
            Document found = collection.find(eq("queryKind", queryKind)).first();

            org.junit.jupiter.api.Assertions.assertNotNull(found);
            org.junit.jupiter.api.Assertions.assertEquals(queryKind, found.getString("queryKind"));
            org.junit.jupiter.api.Assertions.assertEquals(
                    1L,
                    collection.countDocuments(eq("queryKind", queryKind)));
            org.junit.jupiter.api.Assertions.assertTrue(found.toJson().contains(factId));
        } finally {
            try {
                this.deleteTestRecord(verifyClient, isolatedUri, queryKind);
            } finally {
                if (verifyClient != null) {
                    verifyClient.close();
                }
                this.closeStoreClient(store);
                if (previousUri == null) {
                    System.clearProperty("cgo.mongodb.uri");
                } else {
                    System.setProperty("cgo.mongodb.uri", previousUri);
                }
            }
        }
    }

    ///---------------------
    private HistoryRecord newRecord(String queryKind) {

        Meta meta = new Meta("v1", queryKind, "IT");

        GraphContext ctx = new GraphContext(java.util.Map.of());

        ValidateTask task = new ValidateTask("IT task", "Flight:F100");

        QueryRequest<ValidateTask> req = new QueryRequest<ValidateTask>(meta, ctx, task);

        QueryExecution<ValidateTask> exec = new QueryExecution<ValidateTask>(req);

        return new HistoryRecord(exec, null);
    }

    private HistoryRecord newUniqueRecord(String queryKind, String factId) {
        Meta meta = new Meta("v1", queryKind, "IT");
        GraphContext ctx = new GraphContext(java.util.Map.of());
        ValidateTask task = new ValidateTask("IT task", factId);
        QueryRequest<ValidateTask> req = new QueryRequest<ValidateTask>(meta, ctx, task);
        QueryExecution<ValidateTask> exec = new QueryExecution<ValidateTask>(req);
        return new HistoryRecord(exec, null);
    }

    private void assertNoArgConstructorUsesConfiguredUri() throws Exception {
        java.io.InputStream in = MongoHistoryStore.class.getResourceAsStream("MongoHistoryStore.class");
        org.junit.jupiter.api.Assertions.assertNotNull(in);
        byte[] bytes = in.readAllBytes();
        in.close();
        String classBytes = new String(bytes, StandardCharsets.ISO_8859_1);
        org.junit.jupiter.api.Assertions.assertTrue(classBytes.contains("CGOSystemConfig"));
        org.junit.jupiter.api.Assertions.assertTrue(classBytes.contains("resolveMongoDBUri"));
        org.junit.jupiter.api.Assertions.assertFalse(classBytes.contains("mongodb://localhost:27017"));
    }

    private String requireDevServicesMongoUri() {
        org.junit.jupiter.api.Assertions.assertNotNull(this.devServicesContext);
        Map<String, String> devServicesProperties = this.devServicesContext.devServicesProperties();
        org.junit.jupiter.api.Assertions.assertNotNull(devServicesProperties);

        String devServicesUri = devServicesProperties.get("quarkus.mongodb.connection-string");
        org.junit.jupiter.api.Assertions.assertNotNull(devServicesUri);
        devServicesUri = devServicesUri.trim();
        org.junit.jupiter.api.Assertions.assertFalse(devServicesUri.isEmpty());

        org.junit.jupiter.api.Assertions.assertTrue(this.quarkusMongoConnectionString.isPresent());
        String configuredUri = this.quarkusMongoConnectionString.get().trim();
        org.junit.jupiter.api.Assertions.assertFalse(configuredUri.isEmpty());

        ConfigValue connectionString =
                ConfigProvider.getConfig().getConfigValue("quarkus.mongodb.connection-string");
        org.junit.jupiter.api.Assertions.assertEquals(configuredUri, connectionString.getValue());
        org.junit.jupiter.api.Assertions.assertEquals(configuredUri, devServicesUri);

        Console.log(
                "IT",
                "MongoHistoryStoreIT Dev Services MongoDB"
                        + " connection-string=" + devServicesUri
                        + " configuredUri=" + configuredUri
                        + " configSource=" + connectionString.getSourceName());
        return configuredUri;
    }

    private void deleteTestRecord(
            MongoClient verifyClient,
            String isolatedUri,
            String queryKind) {
        if (queryKind == null || isolatedUri == null) {
            return;
        }
        MongoClient cleanupClient = verifyClient;
        boolean closeCleanupClient = false;
        try {
            if (cleanupClient == null) {
                cleanupClient = MongoClients.create(isolatedUri);
                closeCleanupClient = true;
            }
            MongoCollection<Document> collection =
                    cleanupClient.getDatabase("cgo").getCollection("history_store");
            collection.deleteMany(eq("queryKind", queryKind));
            long remaining = collection.countDocuments(eq("queryKind", queryKind));
            Console.log(
                    "IT",
                    "MongoHistoryStoreIT deleted unique history record"
                            + " queryKind=" + queryKind
                            + " remaining=" + remaining);
            org.junit.jupiter.api.Assertions.assertEquals(0L, remaining);
        } finally {
            if (closeCleanupClient && cleanupClient != null) {
                cleanupClient.close();
            }
        }
    }

    private void closeStoreClient(MongoHistoryStore store) {
        if (store == null) {
            return;
        }
        try {
            Field field = MongoHistoryStore.class.getDeclaredField("mongoClient");
            field.setAccessible(true);
            Object client = field.get(store);
            if (client instanceof MongoClient) {
                ((MongoClient) client).close();
            }
        } catch (Exception ignored) {
            // store client cleanup is best-effort
        }
    }

}

