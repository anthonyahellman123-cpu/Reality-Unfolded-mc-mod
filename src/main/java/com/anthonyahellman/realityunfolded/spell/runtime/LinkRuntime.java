package com.anthonyahellman.realityunfolded.spell.runtime;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import com.anthonyahellman.realityunfolded.entity.SpellManifestationEntity;
import com.anthonyahellman.realityunfolded.network.ModNetwork;
import com.anthonyahellman.realityunfolded.network.SpellVisualPacket;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = RealityUnfolded.MOD_ID)
public final class LinkRuntime {
    private static final Map<ServerLevel, Map<LinkKey, LinkedHashSet<UUID>>> LINKS = new WeakHashMap<>();

    private LinkRuntime() {}

    public static synchronized void register(ServerLevel level, UUID castId, int nodeId,
                                             SpellManifestationEntity manifestation) {
        LinkKey key = new LinkKey(castId, nodeId);
        LinkedHashSet<UUID> members = LINKS.computeIfAbsent(level, ignored -> new java.util.HashMap<>())
            .computeIfAbsent(key, ignored -> new LinkedHashSet<>());
        if (members.add(manifestation.getUUID())) {
            RealityUnfolded.LOGGER.info("[RU SPELL] LINK_CREATION cast={} node={} member={} memberCount={}",
                castId, nodeId, manifestation.manifestationId(), members.size());
        }
    }

    public static synchronized void unregister(ServerLevel level, SpellManifestationEntity manifestation) {
        Map<LinkKey, LinkedHashSet<UUID>> levelLinks = LINKS.get(level);
        if (levelLinks == null) return;
        Iterator<Map.Entry<LinkKey, LinkedHashSet<UUID>>> iterator = levelLinks.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<LinkKey, LinkedHashSet<UUID>> entry = iterator.next();
            if (entry.getValue().remove(manifestation.getUUID())) {
                RealityUnfolded.LOGGER.info("[RU SPELL] LINK_REMOVAL cast={} node={} member={} remaining={}",
                    entry.getKey().castId(), entry.getKey().nodeId(), manifestation.manifestationId(), entry.getValue().size());
            }
            if (entry.getValue().isEmpty()) iterator.remove();
        }
        if (levelLinks.isEmpty()) LINKS.remove(level);
    }

    public static synchronized int relationshipCount(ServerLevel level) {
        Map<LinkKey, LinkedHashSet<UUID>> levelLinks = LINKS.get(level);
        return levelLinks == null ? 0 : levelLinks.size();
    }

    public static synchronized int memberCount(ServerLevel level) {
        Map<LinkKey, LinkedHashSet<UUID>> levelLinks = LINKS.get(level);
        return levelLinks == null ? 0 : levelLinks.values().stream().mapToInt(LinkedHashSet::size).sum();
    }

    /** Visit each group once per pulse, even if its original first member has unloaded. */
    @SubscribeEvent
    public static synchronized void tickVisuals(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
            || level.getGameTime() % 4 != 0) return;
        Map<LinkKey, LinkedHashSet<UUID>> groups = LINKS.get(level);
        if (groups == null) return;
        Iterator<LinkedHashSet<UUID>> values = groups.values().iterator();
        while (values.hasNext()) {
            LinkedHashSet<UUID> ids = values.next();
            Entity previous = null;
            for (Iterator<UUID> iterator = ids.iterator(); iterator.hasNext();) {
                Entity entity = level.getEntity(iterator.next());
                if (!(entity instanceof SpellManifestationEntity) || entity.isRemoved()) {
                    iterator.remove();
                    continue;
                }
                if (previous != null) {
                    ModNetwork.visual(level, new SpellVisualPacket(level.dimension().location(),
                        SpellVisualPacket.Kind.LINK, previous.position(), entity.position(), 0,
                        previous.getId(), entity.getId()));
                }
                previous = entity;
            }
            if (ids.isEmpty()) values.remove();
        }
        if (groups.isEmpty()) LINKS.remove(level);
    }

    private record LinkKey(UUID castId, int nodeId) {}
}
