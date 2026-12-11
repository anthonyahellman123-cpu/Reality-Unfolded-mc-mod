package com.anthonyahellman.realityunfolded.spell;

import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphCodec;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphCompiler;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphDraft;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SpellLanguageVersionTest {
    @Test void currentProgramDistinguishesCasterAndSelf() throws Exception {
        SpellProgram original = SpellParser.parse("CASTER ORB SELF");
        assertEquals(SpellWordId.CASTER, original.node(0).word());
        assertEquals(SpellWordId.SELF, original.node(2).word());
        assertEquals(original.nodes(), SpellProgram.load(original.save()).nodes());
    }

    @Test void oldManifestationProgramPreservesCasterIntent() throws Exception {
        var tag = SpellParser.parse("SELF IGNITE").save();
        tag.remove("language_version");
        SpellProgram migrated = SpellProgram.load(tag);
        assertEquals(SpellWordId.CASTER, migrated.node(0).word());
        assertEquals("CASTER IGNITE", migrated.source());
        assertEquals(migrated.nodes(), SpellProgram.load(migrated.save()).nodes());
    }

    @Test void oldGraphMigratesWithoutChangingIdsPositionsOrEdges() throws Exception {
        var old = SpellGraphCodec.decode("RU_GRAPH_1|3|N,3,SELF,0,12,-40;N,7,IGNITE,0,45,16;|E,3,7,NEXT;");
        assertEquals(SpellWordId.CASTER, old.node(3).word());
        assertEquals(-40, old.node(3).y());
        assertEquals(7, old.edges().get(0).to());
        var current = SpellGraphCodec.decode(SpellGraphCodec.encode(old));
        assertEquals(old.nodes(), current.nodes());
        assertEquals(old.edges(), current.edges());
        assertEquals(SpellWordId.CASTER, SpellGraphCompiler.compile(current).node(3).word());
    }

    @Test void newGraphNeverMigratesCanonicalSelf() throws Exception {
        SpellGraphDraft graph = new SpellGraphDraft();
        int id = graph.add(SpellWordId.SELF, 0, 0).id();
        assertEquals(SpellWordId.SELF, SpellGraphCodec.decode(SpellGraphCodec.encode(graph)).node(id).word());
    }

    @Test void migrationMatchesWholeWordsNotIdentifiers() {
        assertEquals("CASTER SELFISH OTHER_SELF", SpellLanguageVersion.migrateLegacySource("self SELFISH OTHER_SELF"));
    }
}
