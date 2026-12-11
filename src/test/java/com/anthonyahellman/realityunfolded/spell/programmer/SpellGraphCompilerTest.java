package com.anthonyahellman.realityunfolded.spell.programmer;

import com.anthonyahellman.realityunfolded.spell.SpellPort;
import com.anthonyahellman.realityunfolded.spell.SpellProgram;
import com.anthonyahellman.realityunfolded.spell.SpellValidationException;
import com.anthonyahellman.realityunfolded.spell.SpellWordId;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpellGraphCompilerTest {
    @Test
    void codecPreservesPositionsRootArgumentsAndBranchPorts() throws Exception {
        SpellGraphDraft graph = branchGraph();

        SpellGraphDraft restored = SpellGraphCodec.decode(SpellGraphCodec.encode(graph));

        assertEquals(graph.nodes(), restored.nodes());
        assertEquals(graph.edges(), restored.edges());
        assertEquals(graph.rootId(), restored.rootId());
    }

    @Test
    void trueAndFalseBranchesCompileAsDistinctRuntimeEdges() throws Exception {
        SpellProgram program = SpellGraphCompiler.compile(branchGraph());

        assertEquals(0, program.rootNode());
        assertEquals(java.util.List.of(1, 2), program.node(0).next());
        assertEquals(SpellWordId.BOLT, program.node(1).word());
        assertEquals(SpellWordId.BREAK, program.node(2).word());
    }

    @Test
    void absentFalseBranchCompilesToExplicitTerminal() throws Exception {
        SpellGraphDraft graph = new SpellGraphDraft();
        int condition = graph.add(SpellWordId.IF, 0, 0).id();
        int bolt = graph.add(SpellWordId.BOLT, 140, -40).id();
        graph.connect(condition, SpellPort.TRUE, bolt);

        SpellProgram program = SpellGraphCompiler.compile(graph);

        assertEquals(java.util.List.of(bolt, SpellProgram.TERMINAL), program.node(condition).next());
    }

    @Test
    void semanticNonsenseCompilesButMalformedStructureDoesNot() throws Exception {
        SpellGraphDraft graph = new SpellGraphDraft();
        graph.add(SpellWordId.ACCELERATE, 20, 30);
        assertEquals(SpellWordId.ACCELERATE, SpellGraphCompiler.compile(graph).node(0).word());

        SpellGraphDraft malformed = new SpellGraphDraft();
        malformed.addLoaded(new SpellGraphDraft.Node(0, SpellWordId.BOLT, 0, 0, 0));
        malformed.setRootId(0);
        malformed.addLoaded(new SpellGraphDraft.Edge(0, 99, SpellPort.NEXT));
        assertThrows(SpellValidationException.class, () -> SpellGraphCompiler.compile(malformed));
    }

    @Test
    void disconnectedNodesPersistButDoNotAffectDescriptiveAnalysis() throws Exception {
        SpellGraphDraft graph = new SpellGraphDraft();
        int root = graph.add(SpellWordId.BOLT, 0, 0).id();
        graph.add(SpellWordId.BREAK, 400, 400);

        SpellGraphAnalysis.Summary analysis = SpellGraphAnalysis.summarize(graph);

        assertEquals(Set.of(root), SpellGraphCompiler.connectedNodeIds(graph));
        assertEquals(1, analysis.connectedNodes());
        assertEquals(1, analysis.disconnectedNodes());
        assertEquals("Combat", analysis.force());
    }

    @Test
    void graphCodecRejectsOutOfBoundsCoordinatesIncludingIntegerOverflow() {
        int limit = SpellGraphDraft.MAX_COORDINATE;
        for (int invalid : new int[]{Integer.MIN_VALUE, -limit - 1, limit + 1, Integer.MAX_VALUE}) {
            String x = "RU_GRAPH_1|0|N,0,BOLT,0," + invalid + ",0;|";
            String y = "RU_GRAPH_1|0|N,0,BOLT,0,0," + invalid + ";|";
            assertThrows(SpellValidationException.class, () -> SpellGraphCodec.decode(x));
            assertThrows(SpellValidationException.class, () -> SpellGraphCodec.decode(y));
        }
    }

    @Test
    void graphCodecAcceptsBothCoordinateBoundaries() throws Exception {
        int limit = SpellGraphDraft.MAX_COORDINATE;
        SpellGraphDraft graph = SpellGraphCodec.decode(
            "RU_GRAPH_1|0|N,0,BOLT,0," + -limit + "," + limit + ";|");
        assertEquals(-limit, graph.node(0).x());
        assertEquals(limit, graph.node(0).y());
        assertEquals(graph.nodes(), SpellGraphCodec.decode(SpellGraphCodec.encode(graph)).nodes());
    }

    @Test
    void graphEditorReusesFreeIdsAfterWireFormatLimitWithoutChangingExistingNodes() throws Exception {
        SpellGraphDraft graph = new SpellGraphDraft();
        int retained = graph.add(SpellWordId.BOLT, 0, 0).id();
        for (int i = 0; i < SpellGraphDraft.MAX_NODE_ID + 2; i++) {
            int temporary = graph.add(SpellWordId.BREAK, 1, 1).id();
            assertTrue(temporary >= 0 && temporary <= SpellGraphDraft.MAX_NODE_ID);
            assertTrue(temporary != retained);
            graph.remove(temporary);
        }
        int next = graph.add(SpellWordId.IGNITE, 2, 2).id();
        assertTrue(graph.connect(retained, SpellPort.NEXT, next));
        SpellGraphDraft restored = SpellGraphCodec.decode(SpellGraphCodec.encode(graph));
        assertEquals(graph.nodes(), restored.nodes());
        assertEquals(graph.edges(), restored.edges());
        assertEquals(retained, restored.rootId());
    }

    @Test
    void disconnectedSplitExperimentsCannotInflateManifestationEstimate() throws Exception {
        SpellGraphDraft graph = new SpellGraphDraft();
        int root = graph.add(SpellWordId.BOLT, 0, 0).id();
        int loose = graph.add(SpellWordId.ORB, 10, 20).id();
        for (int i = 0; i < 7; i++) {
            int split = graph.add(SpellWordId.SPLIT, 30 + i, 20).id();
            assertTrue(graph.connect(loose, SpellPort.NEXT, split));
            loose = split;
        }
        SpellProgram program = SpellGraphCompiler.compile(graph);
        assertEquals(root, program.rootNode());
        assertEquals(1, com.anthonyahellman.realityunfolded.spell.SpellProgramAnalysis
            .estimatedManifestations(program));
    }

    @Test
    void reachableManifestationEstimateTerminatesOnCycle() throws Exception {
        SpellGraphDraft graph = new SpellGraphDraft();
        int root = graph.add(SpellWordId.BOLT, 0, 0).id();
        int split = graph.add(SpellWordId.SPLIT, 20, 0).id();
        assertTrue(graph.connect(root, SpellPort.NEXT, split));
        assertTrue(graph.connect(split, SpellPort.NEXT, root));
        SpellProgram program = SpellGraphCompiler.compile(graph);
        assertEquals(2, com.anthonyahellman.realityunfolded.spell.SpellProgramAnalysis
            .estimatedManifestations(program));
    }

    private static SpellGraphDraft branchGraph() {
        SpellGraphDraft graph = new SpellGraphDraft();
        int branch = graph.add(SpellWordId.IF, 0, 0).id();
        int truth = graph.add(SpellWordId.BOLT, 160, -70).id();
        int lie = graph.add(SpellWordId.BREAK, 160, 70).id();
        graph.connect(branch, SpellPort.TRUE, truth);
        graph.connect(branch, SpellPort.FALSE, lie);
        return graph;
    }
}
