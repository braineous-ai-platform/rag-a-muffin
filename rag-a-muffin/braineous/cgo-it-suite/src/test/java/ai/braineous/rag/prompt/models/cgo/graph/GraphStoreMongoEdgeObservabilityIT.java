package ai.braineous.rag.prompt.models.cgo.graph;

import ai.braineous.rag.prompt.cgo.api.Edge;
import ai.braineous.rag.prompt.cgo.api.Fact;
import ai.braineous.rag.prompt.observe.Console;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class GraphStoreMongoEdgeObservabilityIT {

    private static final String MONGO_URI = "mongodb://localhost:27017";

    private MongoClient mongoClient;
    private GraphStoreMongo store;
    private String fromId;
    private String toId;
    private String edgeId;

    @BeforeEach
    void setup() {
        this.mongoClient = com.mongodb.client.MongoClients.create(MONGO_URI);
        this.store = new GraphStoreMongo(this.mongoClient);

        String suffix = String.valueOf(System.nanoTime());
        this.fromId = "Airport:IT:AUS:" + suffix;
        this.toId = "Airport:IT:DFW:" + suffix;
        this.edgeId = "Flight:IT:AUS-DFW:" + suffix;
    }

    @AfterEach
    void teardown() {
        if (this.mongoClient == null) {
            return;
        }

        try {
            this.nodes().deleteMany(new Document("factId", this.fromId));
            this.nodes().deleteMany(new Document("factId", this.toId));
            this.edges().deleteMany(new Document("edgeId", this.edgeId));
            this.observability().deleteMany(new Document("edgeId", this.edgeId));
        } finally {
            this.mongoClient.close();
        }
    }

    @Test
    void observability_add_persists_authoritative_edge_and_observation() {
        Console.log("IT", "observability_add_persists_authoritative_edge_and_observation");

        this.store.mutate(this.airport(this.fromId), this.airport(this.toId), this.flight(this.edgeId));

        GraphSnapshot snap = this.store.snapshot();
        assertTrue(snap.edges().containsKey(this.edgeId));
        Edge edge = snap.edges().get(this.edgeId);
        assertEquals(this.edgeId, edge.getId());
        assertEquals(this.fromId, edge.getFromFactId());
        assertEquals(this.toId, edge.getToFactId());

        List<Document> observations = this.observationsForEdge();
        assertEquals(1, observations.size());
        this.assertApprovedFields(this.observation(observations, "ADD"), this.edgeId, this.fromId, this.toId, "ADD");
    }

    @Test
    void observability_update_appends_observation_for_authoritative_edge() {
        Console.log("IT", "observability_update_appends_observation_for_authoritative_edge");

        this.store.mutate(this.airport(this.fromId), this.airport(this.toId), this.flight(this.edgeId));
        this.store.mutate(this.airport(this.fromId), this.airport(this.toId), this.flight(this.edgeId));

        GraphSnapshot snap = this.store.snapshot();
        assertTrue(snap.edges().containsKey(this.edgeId));
        Edge edge = snap.edges().get(this.edgeId);
        assertEquals(this.edgeId, edge.getId());
        assertEquals(this.fromId, edge.getFromFactId());
        assertEquals(this.toId, edge.getToFactId());

        List<Document> observations = this.observationsForEdge();
        assertEquals(2, observations.size());
        this.assertApprovedFields(this.observation(observations, "ADD"), this.edgeId, this.fromId, this.toId, "ADD");
        this.assertApprovedFields(this.observation(observations, "UPDATE"), this.edgeId, this.fromId, this.toId, "UPDATE");
    }

    @Test
    void observability_remove_retains_historical_observation_after_edge_deleted() {
        Console.log("IT", "observability_remove_retains_historical_observation_after_edge_deleted");

        this.store.mutate(this.airport(this.fromId), this.airport(this.toId), this.flight(this.edgeId));
        this.store.deleteNode(this.airport(this.fromId));

        GraphSnapshot snap = this.store.snapshot();
        assertFalse(snap.nodes().containsKey(this.fromId));
        assertFalse(snap.edges().containsKey(this.edgeId));
        assertTrue(snap.nodes().containsKey(this.toId));
        assertNull(this.edges().find(new Document("edgeId", this.edgeId)).first());

        List<Document> observations = this.observationsForEdge();
        assertEquals(2, observations.size());
        this.assertApprovedFields(this.observation(observations, "ADD"), this.edgeId, this.fromId, this.toId, "ADD");
        this.assertApprovedFields(this.observation(observations, "REMOVE"), this.edgeId, this.fromId, this.toId, "REMOVE");
    }

    private Fact airport(String id) {
        Fact fact = new Fact();
        fact.setId(id);
        fact.setText("{\"id\":\"" + id + "\",\"kind\":\"Airport\"}");
        fact.setMode("atomic");
        fact.setAttributes(new HashSet<String>());
        return fact;
    }

    private Fact flight(String id) {
        Fact fact = new Fact();
        fact.setId(id);
        fact.setText("{\"id\":\"" + id + "\",\"kind\":\"Flight\"}");
        fact.setMode("relational");
        fact.setAttributes(new HashSet<String>());
        return fact;
    }

    private MongoCollection<Document> nodes() {
        return this.mongoClient.getDatabase(GraphStoreMongo.DEFAULT_DB_NAME)
                .getCollection(GraphStoreMongo.DEFAULT_NODE_COLLECTION_NAME);
    }

    private MongoCollection<Document> edges() {
        return this.mongoClient.getDatabase(GraphStoreMongo.DEFAULT_DB_NAME)
                .getCollection(GraphStoreMongo.DEFAULT_EDGE_COLLECTION_NAME);
    }

    private MongoCollection<Document> observability() {
        return this.mongoClient.getDatabase(GraphStoreMongo.DEFAULT_DB_NAME)
                .getCollection(GraphStoreMongo.DEFAULT_OBSERVABILITY_COLLECTION_NAME);
    }

    private List<Document> observationsForEdge() {
        List<Document> docs = new ArrayList<Document>();
        for (Document doc : this.observability().find(new Document("edgeId", this.edgeId))) {
            docs.add(doc);
        }
        return docs;
    }

    private Document observation(List<Document> docs, String operation) {
        for (Document doc : docs) {
            if (operation.equals(doc.getString("operation"))) {
                return doc;
            }
        }
        return null;
    }

    private void assertApprovedFields(
            Document doc,
            String expectedEdgeId,
            String expectedFromFactId,
            String expectedToFactId,
            String expectedOperation) {
        assertNotNull(doc);
        assertEquals(expectedEdgeId, doc.getString("edgeId"));
        assertEquals(expectedFromFactId, doc.getString("fromFactId"));
        assertEquals(expectedToFactId, doc.getString("toFactId"));
        assertEquals(expectedOperation, doc.getString("operation"));
        assertNotNull(doc.getString("observedAt"));
        Instant.parse(doc.getString("observedAt"));
        Console.log("IT.observability", doc.toJson());
    }
}
