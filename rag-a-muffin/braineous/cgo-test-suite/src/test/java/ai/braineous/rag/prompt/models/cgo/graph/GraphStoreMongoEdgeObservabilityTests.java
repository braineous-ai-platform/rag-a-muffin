package ai.braineous.rag.prompt.models.cgo.graph;

import ai.braineous.rag.prompt.cgo.api.Edge;
import ai.braineous.rag.prompt.cgo.api.Fact;
import ai.braineous.rag.prompt.observe.Console;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.ReplaceOptions;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class GraphStoreMongoEdgeObservabilityTests {

    private MongoCollection<Document> nodes;
    private MongoCollection<Document> edges;
    private MongoCollection<Document> observability;
    private FindIterable<Document> edgeFind;
    private GraphStoreMongo store;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setup() {
        MongoClient mongoClient = mock(MongoClient.class);
        MongoDatabase database = mock(MongoDatabase.class);
        this.nodes = mock(MongoCollection.class);
        this.edges = mock(MongoCollection.class);
        this.observability = mock(MongoCollection.class);
        FindIterable<Document> nodeFind = mock(FindIterable.class);
        this.edgeFind = mock(FindIterable.class);
        MongoCursor<Document> emptyCursor = mock(MongoCursor.class);

        when(mongoClient.getDatabase(GraphStoreMongo.DEFAULT_DB_NAME)).thenReturn(database);
        when(database.getCollection(GraphStoreMongo.DEFAULT_NODE_COLLECTION_NAME)).thenReturn(this.nodes);
        when(database.getCollection(GraphStoreMongo.DEFAULT_EDGE_COLLECTION_NAME)).thenReturn(this.edges);
        when(database.getCollection(GraphStoreMongo.DEFAULT_OBSERVABILITY_COLLECTION_NAME))
                .thenReturn(this.observability);

        when(this.nodes.find(any(Bson.class))).thenReturn(nodeFind);
        when(nodeFind.first()).thenReturn(null);

        when(this.edges.find(any(Bson.class))).thenReturn(this.edgeFind);
        when(this.edgeFind.first()).thenReturn(null);
        when(emptyCursor.hasNext()).thenReturn(Boolean.FALSE);
        when(this.edgeFind.iterator()).thenReturn(emptyCursor);

        this.store = new GraphStoreMongo(mongoClient);
    }

    @Test
    void observability_add_mirrors_authoritative_edge_creation() {
        Console.log("UT", "observability_add_mirrors_authoritative_edge_creation");

        this.store.mutate(this.airport("Airport:AUS"), this.airport("Airport:DFW"), this.flight());

        verify(this.edges, times(1)).replaceOne(any(Bson.class), any(Document.class), any(ReplaceOptions.class));

        ArgumentCaptor<Document> captor = ArgumentCaptor.forClass(Document.class);
        verify(this.observability, times(1)).insertOne(captor.capture());
        this.assertApprovedFields(
                captor.getValue(),
                "Flight:AUS-DFW:001",
                "Airport:AUS",
                "Airport:DFW",
                "ADD");
    }

    @Test
    void observability_update_mirrors_authoritative_edge_persistence() {
        Console.log("UT", "observability_update_mirrors_authoritative_edge_persistence");

        when(this.edgeFind.first()).thenReturn(null, this.persistedEdgeDoc());

        this.store.mutate(this.airport("Airport:AUS"), this.airport("Airport:DFW"), this.flight());
        this.store.mutate(this.airport("Airport:AUS"), this.airport("Airport:DFW"), this.flight());

        verify(this.edges, times(2)).replaceOne(any(Bson.class), any(Document.class), any(ReplaceOptions.class));

        ArgumentCaptor<Document> captor = ArgumentCaptor.forClass(Document.class);
        verify(this.observability, times(2)).insertOne(captor.capture());
        List<Document> docs = captor.getAllValues();
        this.assertApprovedFields(
                docs.get(0),
                "Flight:AUS-DFW:001",
                "Airport:AUS",
                "Airport:DFW",
                "ADD");
        this.assertApprovedFields(
                docs.get(1),
                "Flight:AUS-DFW:001",
                "Airport:AUS",
                "Airport:DFW",
                "UPDATE");
    }

    @Test
    @SuppressWarnings("unchecked")
    void observability_remove_mirrors_incident_edge_deletion() {
        Console.log("UT", "observability_remove_mirrors_incident_edge_deletion");

        MongoCursor<Document> cursor = mock(MongoCursor.class);
        when(cursor.hasNext()).thenReturn(Boolean.TRUE, Boolean.FALSE);
        when(cursor.next()).thenReturn(this.persistedEdgeDoc());
        when(this.edgeFind.iterator()).thenReturn(cursor);

        this.store.mutate(this.airport("Airport:AUS"), this.airport("Airport:DFW"), this.flight());
        this.store.deleteNode(this.airport("Airport:AUS"));

        verify(this.edges, times(1)).deleteMany(any(Bson.class));
        verify(this.nodes, times(1)).deleteOne(any(Bson.class));

        ArgumentCaptor<Document> captor = ArgumentCaptor.forClass(Document.class);
        verify(this.observability, times(2)).insertOne(captor.capture());
        this.assertApprovedFields(
                captor.getAllValues().get(0),
                "Flight:AUS-DFW:001",
                "Airport:AUS",
                "Airport:DFW",
                "ADD");
        this.assertApprovedFields(
                captor.getAllValues().get(1),
                "Flight:AUS-DFW:001",
                "Airport:AUS",
                "Airport:DFW",
                "REMOVE");
    }

    @Test
    void observability_write_failure_does_not_alter_authoritative_persistence() {
        Console.log("UT", "observability_write_failure_does_not_alter_authoritative_persistence");

        doThrow(new RuntimeException("observability insert failed"))
                .when(this.observability)
                .insertOne(any(Document.class));

        this.store.mutate(this.airport("Airport:AUS"), this.airport("Airport:DFW"), this.flight());
        this.store.deleteNode(this.airport("Airport:AUS"));

        verify(this.edges, times(1)).replaceOne(any(Bson.class), any(Document.class), any(ReplaceOptions.class));
        verify(this.edges, times(1)).deleteMany(any(Bson.class));
        verify(this.nodes, times(1)).deleteOne(any(Bson.class));
    }

    private Fact airport(String id) {
        Fact fact = new Fact();
        fact.setId(id);
        fact.setText("{\"id\":\"" + id + "\",\"kind\":\"Airport\"}");
        fact.setMode("atomic");
        fact.setAttributes(new HashSet<String>());
        return fact;
    }

    private Fact flight() {
        Fact fact = new Fact();
        fact.setId("Flight:AUS-DFW:001");
        fact.setText("{\"id\":\"Flight:AUS-DFW:001\",\"kind\":\"Flight\"}");
        fact.setMode("relational");
        fact.setAttributes(new HashSet<String>());
        return fact;
    }

    private Document persistedEdgeDoc() {
        Edge edge = new Edge();
        edge.setId("Flight:AUS-DFW:001");
        edge.setText("{\"id\":\"Flight:AUS-DFW:001\",\"kind\":\"Flight\"}");
        edge.setMode("relational");
        edge.setAttributes(new HashSet<String>());
        edge.setFromFactId("Airport:AUS");
        edge.setToFactId("Airport:DFW");
        edge.setScore(1.0);
        Document doc = Document.parse(edge.toJsonString());
        doc.put("edgeId", "Flight:AUS-DFW:001");
        return doc;
    }

    private void assertApprovedFields(
            Document doc,
            String edgeId,
            String fromFactId,
            String toFactId,
            String operation) {
        assertNotNull(doc);
        assertEquals(edgeId, doc.getString("edgeId"));
        assertEquals(fromFactId, doc.getString("fromFactId"));
        assertEquals(toFactId, doc.getString("toFactId"));
        assertEquals(operation, doc.getString("operation"));
        assertNotNull(doc.getString("observedAt"));
        Instant.parse(doc.getString("observedAt"));
        Console.log("UT.observability", doc.toJson());
    }
}
