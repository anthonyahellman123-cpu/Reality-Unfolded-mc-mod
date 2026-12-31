package com.anthonyahellman.realityunfolded.client;

import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphDraft;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphDraft.Edge;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GrimoireGraphToolsTest {
    @Test void insertOnExistingBranchPreservesOtherPathAndDestination() {
        var graph = new SpellGraphDraft();
        int branch = graph.add(SpellWordId.IF,0,0).id();
        int truth = graph.add(SpellWordId.BOLT,150,-60).id();
        int lie = graph.add(SpellWordId.ORB,150,60).id();
        graph.connect(branch,SpellPort.TRUE,truth);
        graph.connect(branch,SpellPort.FALSE,lie);
        var inserted = GrimoireGraphTools.insert(graph,branch,SpellPort.TRUE,SpellWordId.OTHER,100,-50);
        assertTrue(inserted.success(),inserted.error());
        int id = inserted.node().id();
        assertTrue(graph.edges().contains(new Edge(branch,id,SpellPort.TRUE)));
        assertTrue(graph.edges().contains(new Edge(id,truth,SpellPort.NEXT)));
        assertTrue(graph.edges().contains(new Edge(branch,lie,SpellPort.FALSE)));
        assertFalse(graph.edges().contains(new Edge(branch,truth,SpellPort.TRUE)));
    }

    @Test void ambiguousInsertionIsNonDestructive() {
        var graph = new SpellGraphDraft();
        int bolt = graph.add(SpellWordId.BOLT,0,0).id();
        int ignite = graph.add(SpellWordId.IGNITE,150,0).id();
        graph.connect(bolt,SpellPort.NEXT,ignite);
        var beforeNodes = graph.nodes(); var beforeEdges = graph.edges();
        assertFalse(GrimoireGraphTools.insert(graph,bolt,SpellPort.NEXT,SpellWordId.IF,100,0).success());
        assertEquals(beforeNodes,graph.nodes());
        assertEquals(beforeEdges,graph.edges());
    }

    @Test void duplicatePreservesParameterButNotWiresOrLegacyFlags() {
        var graph = new SpellGraphDraft();
        int timer = graph.add(SpellWordId.TIMER,0,0).id();
        int bolt = graph.add(SpellWordId.BOLT,150,0).id();
        graph.connect(timer,SpellPort.NEXT,bolt);
        graph.setParameter(timer,137);
        var copy = GrimoireGraphTools.duplicate(graph,timer);
        assertEquals(137,copy.integerArgument());
        assertNotEquals(timer,copy.id());
        assertTrue(graph.edges().stream().noneMatch(e -> e.from()==copy.id() || e.to()==copy.id()));
        var legacy = new SpellGraphDraft.Node(123, SpellWordId.HOME,0,0,80,true);
        graph.addLoaded(legacy);
        var modernCopy = GrimoireGraphTools.duplicate(graph,legacy.id());
        assertFalse(modernCopy.legacyTargeting());
        assertTrue(graph.node(legacy.id()).legacyTargeting());
    }

    @Test void linearRemovalBridgesEveryIncomingPortButNotAmbiguousNodes() {
        var graph = new SpellGraphDraft();
        int branch = graph.add(SpellWordId.IF,0,0).id();
        int middle = graph.add(SpellWordId.OTHER,150,0).id();
        int bolt = graph.add(SpellWordId.BOLT,300,0).id();
        graph.connect(branch,SpellPort.TRUE,middle);
        graph.connect(branch,SpellPort.FALSE,middle);
        graph.connect(middle,SpellPort.NEXT,bolt);
        assertFalse(GrimoireGraphTools.removeAndBridge(graph,branch));
        assertTrue(GrimoireGraphTools.removeAndBridge(graph,middle));
        assertNull(graph.node(middle));
        assertTrue(graph.edges().contains(new Edge(branch,bolt,SpellPort.TRUE)));
        assertTrue(graph.edges().contains(new Edge(branch,bolt,SpellPort.FALSE)));
    }

    @Test void arrangementIsPositionOnlyAndSupportsCyclesAndLooseGlyphs() {
        var graph = new SpellGraphDraft();
        int branch = graph.add(SpellWordId.IF,0,0).id();
        int truth = graph.add(SpellWordId.BOLT,0,0).id();
        int lie = graph.add(SpellWordId.ORB,0,0).id();
        int timer = graph.add(SpellWordId.TIMER,0,0).id();
        graph.add(SpellWordId.IGNITE,0,0);
        graph.connect(branch,SpellPort.TRUE,truth);
        graph.connect(branch,SpellPort.FALSE,lie);
        graph.connect(truth,SpellPort.NEXT,timer);
        graph.connect(lie,SpellPort.NEXT,timer);
        graph.connect(timer,SpellPort.NEXT,branch);
        var edges = graph.edges(); long revision = graph.semanticRevision();
        GrimoireGraphTools.arrange(graph);
        assertEquals(edges,graph.edges());
        assertEquals(revision,graph.semanticRevision());
        assertEquals(branch,graph.rootId());
        assertTrue(graph.node(branch).x() < graph.node(truth).x());
        var nodes = graph.nodes();
        for (int i=0;i<nodes.size();i++) for (int j=i+1;j<nodes.size();j++) {
            var a=nodes.get(i); var b=nodes.get(j);
            assertTrue(Math.abs(a.x()-b.x())>=GrimoireGraphTools.NODE_WIDTH ||
                Math.abs(a.y()-b.y())>=GrimoireGraphTools.NODE_HEIGHT);
        }
    }

    @Test void placementFindsSpaceEvenAtCoordinateLimit() {
        var graph = new SpellGraphDraft();
        int limit = SpellGraphDraft.MAX_COORDINATE;
        var a = graph.add(SpellWordId.BOLT,limit,limit);
        var next = GrimoireGraphTools.openPosition(graph,limit+100,limit+100);
        assertTrue(next.x()<=limit && next.y()<=limit);
        assertTrue(Math.abs(next.x()-a.x())>=GrimoireGraphTools.NODE_WIDTH ||
            Math.abs(next.y()-a.y())>=GrimoireGraphTools.NODE_HEIGHT);
    }
}
