package com.anthonyahellman.realityunfolded.grimoire;

import com.anthonyahellman.realityunfolded.network.GrimoireStatePacket;
import com.anthonyahellman.realityunfolded.spell.*;
import com.anthonyahellman.realityunfolded.spell.programmer.*;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TargetingMigrationTest {
    private static final String V2 = "RU_GRAPH_2|1|N,1,SELF,0,0,0;N,7,PLAYER,0,-8,10;N,11,HOME,0,1,1;|E,1,7,NEXT;E,7,11,NEXT;";

    @Test void existingGraphsRetainOldSelectorsThroughEditsButNewNodesDoNot() throws Exception {
        var graph = SpellGraphCodec.decode(V2);
        assertEquals(SpellWordId.SELF, graph.node(1).word());
        graph.move(7, 110, 45);
        var added = graph.add(SpellWordId.ENTITY, 5, 8);
        var saved = SpellGraphCodec.decode(SpellGraphCodec.encode(graph));
        assertEquals(graph.nodes(), saved.nodes());
        assertEquals(graph.edges(), saved.edges());
        var program = SpellGraphCompiler.compile(saved);
        assertTrue(program.node(7).legacyTargeting());
        assertTrue(program.node(11).legacyTargeting());
        assertFalse(program.node(added.id()).legacyTargeting());
        assertEquals(program.nodes(), SpellProgram.load(program.save()).nodes());
    }

    @Test void oldTextRetainsIntentAcrossPacketAndGraphSave() throws Exception {
        var tag = new CompoundTag();
        tag.putBoolean("initialized", true);
        tag.putInt("language_version", 2);
        tag.putString("slot_0_source", "ORB SELF PLAYER HOME");
        var data = new GrimoireData(tag);
        var state = GrimoireStatePacket.from(data.snapshot(), "", true, 1, true);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            GrimoireStatePacket.encode(state, buffer);
            var client = GrimoireStatePacket.decode(buffer);
            assertEquals(state, client);
            var graph = GrimoireSpellService.graph(client.slots().get(0));
            assertEquals(SpellWordId.SELF, graph.node(1).word());
            assertTrue(graph.node(2).legacyTargeting());
            assertTrue(GrimoireSpellService.saveGraph(data, 0, "Old", SpellGraphCodec.encode(graph), true).success());
            assertTrue(GrimoireSpellService.graph(data.slot(0)).node(3).legacyTargeting());
            assertFalse(GrimoireSpellService.saveGraph(data, 1, "New", SpellGraphCodec.encode(graph), true).success());
            data.saveSlot(0, "New", "PLAYER NEAREST");
            assertFalse(GrimoireSpellService.graph(new GrimoireData(tag).slot(0)).node(0).legacyTargeting());
        } finally {
            buffer.release();
        }
    }

    @Test void versionTwoNbtKeepsFormSelfAndOldTargeting() throws Exception {
        var tag = SpellParser.parse("ORB SELF PLAYER HOME").save();
        tag.putInt("language_version", 2);
        var restored = SpellProgram.load(tag);
        assertEquals(SpellWordId.SELF, restored.node(1).word());
        assertTrue(restored.node(2).legacyTargeting());
        assertTrue(restored.node(3).legacyTargeting());
        assertEquals(restored.nodes(), SpellProgram.load(restored.save()).nodes());
    }

    @Test void exclusionIsExplicitAndPreservesFilterKind() throws Exception {
        assertTrue(EntityQuery.players().includeCaster());
        assertTrue(EntityQuery.entities().includeCaster());
        var query = EntityQuery.entities().hostile().other();
        assertFalse(query.includeCaster());
        assertTrue(query.hostileOnly());
        assertEquals(EntityQuery.Kind.PLAYER, EntityQuery.players().other().kind());
        var source = SpellParser.parse("PLAYER OTHER NEAREST BOLT HOME");
        assertEquals(source.nodes(), SpellGraphCompiler.compile(SpellGraphCodec.fromProgram(source)).nodes());
        assertThrows(SpellValidationException.class, () -> SpellGraphCodec.decode("RU_GRAPH_3|0|N,0,BOLT,0,0,0,1;|"));
    }
}
