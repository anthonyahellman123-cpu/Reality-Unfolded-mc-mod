package com.anthonyahellman.realityunfolded.spell.runtime;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import com.anthonyahellman.realityunfolded.entity.*;
import com.anthonyahellman.realityunfolded.grimoire.GrimoireData;
import com.anthonyahellman.realityunfolded.grimoire.GrimoireSpellService;
import com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphCodec;
import com.anthonyahellman.realityunfolded.mana.ManaData;
import com.anthonyahellman.realityunfolded.spell.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTab;
import com.anthonyahellman.realityunfolded.item.ModCreativeTabs;
import com.anthonyahellman.realityunfolded.item.ModItems;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** Opt-in test harness. Uses a separate run directory, real entity ticks and an in-memory player channel. */
@Mod.EventBusSubscriber(modid = RealityUnfolded.MOD_ID)
public final class SpellServerCheck {
    private static ServerLevel level;
    private static ServerPlayer player;
    private static EmbeddedChannel channel, peerChannel;
    private static ServerPlayer peer;
    private static UUID sharedCast, limitedCast;
    private static ImpactVolleyServerCheck direct, linked;
    private static ImpactVolleyServerCheck.Terrain point, terrain;
    private static BlockPos wall, veto, returnBlock;
    private static int vetoCount;
    private static Vec3 start;
    private static SpellOrbEntity moving, held, reverse;
    private static java.util.List<SpellOrbEntity> siblings;
    private static SpellOrbEntity independent;
    private static Vec3 meeting;
    private static final Vec3[] samples = new Vec3[5];
    private static SpellBoltEntity bolt, impactTimer, around, blocked, returningBolt;
    private static long began;
    private static UUID linkedCast, chainCast;
    private static boolean checkedRebound, checkedImpact, checkedResume;

    private SpellServerCheck() {}

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if (!Boolean.getBoolean("realityunfolded.serverTest")) return;
        try {
            var server = event.getServer();
            require(server.getPlayerCount() == 0, "isolated world required");
            level = server.overworld();
            creativeTabChecks();
            var spawn = level.getSharedSpawnPos();
            var origin = new BlockPos((spawn.getX() & ~15) + 6, level.getMaxBuildHeight() - 12,
                (spawn.getZ() & ~15) + 6);
            start = Vec3.atCenterOf(origin);
            wall = origin.east(2);
            require(level.getBlockState(wall).isAir(), "need empty test cell");
            player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "RU_Test"));
            var connection = new Connection(PacketFlow.SERVERBOUND);
            channel = new EmbeddedChannel(connection);
            server.getPlayerList().placeNewPlayer(connection, player);
            player.teleportTo(start.x, start.y - 2, start.z - 4);
            player.setNoGravity(true);
            level.setBlockAndUpdate(wall, Blocks.DIAMOND_ORE.defaultBlockState());
            var beforeCheck = GrimoireData.get(player).snapshot();
            double manaBeforeCheck = ManaData.get(player).current();
            var dryGraph = SpellGraphCodec.encode(SpellGraphCodec.fromProgram(SpellParser.parse("BOLT IMPACT IGNITE")));
            var checked = GrimoireSpellService.checkGraph(GrimoireData.get(player), 0, dryGraph);
            require(checked.success() && beforeCheck.equals(GrimoireData.get(player).snapshot())
                && ManaData.get(player).current() == manaBeforeCheck, "draft check changed saved spells or mana");
            RealityUnfolded.LOGGER.info("[RU SERVER TEST] Unsaved graph check left server mana and slots untouched");
            livingWordChecks();
            spatialChecks();
            miningChecks(origin.north(2));
            flightChecks();
            began = level.getGameTime();
        } catch (Throwable error) {
            fail(error);
        }
    }

    private static void creativeTabChecks() {
        var tab = ModCreativeTabs.REALITY_UNFOLDED.get();
        ItemStack icon = tab.getIconItem();
        require(icon.is(ModItems.GRIMOIRE.get()) && icon.hasTag()
            && icon.getTag().getInt("CustomModelData") == ModCreativeTabs.VOID_SIGIL_MODEL_DATA,
            "creative tab missing its Void sigil override");
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true, level.registryAccess()));
        var entries = tab.getDisplayItems();
        require(entries.size() == 2 && entries.stream().anyMatch(stack -> stack.is(ModItems.GRIMOIRE.get()))
            && entries.stream().anyMatch(stack -> stack.is(ModItems.VOID_CASTER_GAUNTLET.get())),
            "creative tab missing items");
        require(entries.stream().noneMatch(stack -> stack.hasTag() && stack.getTag().contains("CustomModelData")),
            "creative tab exposed its icon stack as a gameplay item");
        RealityUnfolded.LOGGER.info("[RU SERVER TEST] Dedicated creative tab, normal item entries and Void icon passed");
    }

    private static void spatialChecks() throws Exception {
        UUID id = UUID.randomUUID();
        var base = new SpellExecutionContext(level, player.getUUID(), id, id, null, SpellPhase.CAST,
            start, null, null, null, null, null, null, false, false, 1, SpellExecutionContext.Focus.ORIGIN, false);
        var everyone = apply("PLAYER", base);
        require(apply("NEAREST", everyone).entityTarget() == player, "new PLAYER omitted caster");
        require(!apply("DETECT", apply("OTHER", everyone)).condition(), "OTHER admitted the caster");
        require(!apply("DETECT", apply("PLAYER", apply("OTHER", base))).condition(), "lost early OTHER");
        var old = SpellParser.parse("PLAYER", true);
        var legacy = WordRegistry.get(SpellWordId.PLAYER).execute(old, old.node(0), base).context();
        require(!apply("DETECT", legacy).condition(), "old player query changed");
        var pulse = base.atPosition(player.getBoundingBox().getCenter().add(1, 0, 0));
        player.setDeltaMovement(Vec3.ZERO);
        apply("VACUUM", apply("OTHER", pulse));
        require(player.getDeltaMovement().lengthSqr() == 0, "excluded caster was pulled");
        apply("VACUUM", pulse);
        require(player.getDeltaMovement().x > .7, "caster has implicit immunity");
        player.setDeltaMovement(Vec3.ZERO);
        RealityUnfolded.LOGGER.info("[RU SERVER TEST] Caster inclusion, legacy targeting and OTHER passed");
        var hit = base.withBlockTarget(wall, Direction.WEST);
        require(apply("AIR", base).condition(), "air");
        require(!apply("AIR", hit).condition(), "solid rejects air");
        require(apply("LAND", hit).condition(), "solid face");
        require(apply("ORE", hit).condition(), "Forge ores tag");
        require(!apply("ROCK", hit).condition(), "rock must exclude ore");
        require(!apply("ORE", base).condition(), "non-ore");
        var fixed = apply("POSITION", hit);
        require(fixed.blockTarget() == null && fixed.position().equals(Vec3.atCenterOf(wall)), "position");
        Zombie target = new Zombie(level);
        target.setPos(start.add(1, 0, 3));
        target.setNoAi(true);
        require(level.addFreshEntity(target), "test target spawn");
        propertyChecks(base, target);
        var copy = orb(SpellParser.parse("FLIGHT"), -2);
        var source = copy.context(SpellPhase.MANIFESTATION).withEntityTarget(target);
        target.setDeltaMovement(new Vec3(0, .2, -.3));
        apply("VELOCITY", source);
        require(copy.getDeltaMovement().equals(target.getDeltaMovement()), "target velocity copy");
        apply("VELOCITY(0)", source);
        require(copy.getDeltaMovement().lengthSqr() == 0, "explicit zero should stop");
        copy.discard();
        var query = apply("HOSTILE", apply("ENTITY", base));
        var found = apply("DETECT", query);
        require(found.condition() && apply("NEAREST", found).entityTarget() == target, "filtered detection");
        var point = apply("POSITION", apply("NEAREST", found));
        target.setPos(start.add(4, 0, 3));
        require(point.position().distanceTo(target.position()) > 2, "fixed point followed target");
        Zombie second = new Zombie(level);
        second.setNoAi(true);
        second.setPos(start.add(6, 0, 3));
        require(level.addFreshEntity(second), "second target spawn");
        var chain = SpellParser.parse("ENTITY HOSTILE CHAIN(4) ORB TIMER(5)");
        var paidChain = SpellCastService.cast(player, chain);
        chainCast = paidChain.castId();
        require(paidChain.manaCost() == 27, "chain must only buy two recipients");
        RealityUnfolded.LOGGER.info("[RU SERVER TEST] CHAIN bought two of four requested recipients for 27 mana");
        require(DelayedSpellRuntime.continuationCount(level, chainCast) == 2, "chain must stop after two hostiles");
        var orbs = level.getEntitiesOfClass(SpellOrbEntity.class, target.getBoundingBox().inflate(9),
            orb -> chainCast.equals(orb.castId()));
        require(orbs.size() == 2 && orbs.stream().anyMatch(o -> o.position().equals(target.getBoundingBox().getCenter()))
            && orbs.stream().anyMatch(o -> o.position().equals(second.getBoundingBox().getCenter())),
            "the same entity received a chain twice");
        target.discard();
        second.discard();
        require(!apply("DETECT", query).condition(), "dead target");
        RealityUnfolded.LOGGER.info("[RU SERVER TEST] Spatial predicates and target snapshots passed");
    }

    private static void livingWordChecks() throws Exception {
        UUID id = UUID.randomUUID();
        var base = new SpellExecutionContext(level, player.getUUID(), id, id, null, SpellPhase.CAST,
            player.getBoundingBox().getCenter(), null, null, null, null, null, null, false, false, 1,
            SpellExecutionContext.Focus.ORIGIN, false);
        var caster = apply("CASTER", base);
        Cow first = EntityType.COW.create(level);
        Cow second = EntityType.COW.create(level);
        require(first != null && second != null, "living effect test entities");
        float previousHealth = player.getHealth();
        try {
            for (Cow cow : java.util.List.of(first, second)) {
                cow.setNoAi(true);
                cow.setNoGravity(true);
                cow.setHealth(2);
            }
            first.setPos(player.position().add(1, 0, 0));
            second.setPos(player.position().add(2, 0, 0));
            require(level.addFreshEntity(first) && level.addFreshEntity(second), "living effect fixture spawn");
            player.setHealth(12);
            var heal = SpellGraphCodec.fromProgram(SpellParser.parse("CASTER HEAL"));
            var healCast = SpellCastService.cast(player,
                com.anthonyahellman.realityunfolded.spell.programmer.SpellGraphCompiler.compile(heal));
            require(healCast.manaCost() == 7 && player.getHealth() == 16, "compiled self heal or mana debit");
            var chained = SpellCastService.cast(player, "OTHER ENTITY CHAIN(2) HEAL");
            require(chained.manaCost() == 17 && first.getHealth() == 6 && second.getHealth() == 6
                && player.getHealth() == 16, "paid chain heal did not reach two distinct non-caster targets");

            var firstContext = base.withEntityTarget(first);
            var secondContext = base.withEntityTarget(second);
            require(apply("ALIVE", firstContext).condition(), "living predicate");
            player.setShiftKeyDown(true);
            require(apply("SNEAKING", caster).condition(), "sneaking predicate");
            player.setShiftKeyDown(false);
            require(!apply("SNEAKING", caster).condition(), "sneaking predicate stayed true");
            require(!apply("ALIVE", base).condition(), "missing subject invented a predicate match");

            first.setHealth(first.getMaxHealth());
            var dampened = SpellParser.parse("HARM DAMPEN");
            WordRegistry.get(SpellWordId.HARM).execute(dampened, dampened.node(0), firstContext);
            require(first.getHealth() == first.getMaxHealth() - 1.5F, "dampened direct harm");
            require(second.getHealth() == 6, "harm affected a second recipient");
            apply("FREEZE", firstContext);
            var frozen = first.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            require(frozen != null && frozen.getDuration() == 60 && frozen.getAmplifier() == 2, "freeze effect");
            apply("INVISIBLE", firstContext);
            require(first.hasEffect(MobEffects.INVISIBILITY)
                && first.getEffect(MobEffects.INVISIBILITY).getDuration() == 160, "invisibility effect");

            second.setHealth(second.getMaxHealth());
            float firstHealth = first.getHealth();
            apply("LIGHTNING", secondContext);
            require(second.getHealth() == second.getMaxHealth() - 8 && first.getHealth() == firstHealth,
                "targeted lightning struck a bystander or missed");
            require(!first.isOnFire() && !second.isOnFire(), "lightning applied unintended fire");

            first.setHealth(first.getMaxHealth());
            second.setHealth(second.getMaxHealth());
            first.invulnerableTime = 0;
            second.invulnerableTime = 0;
            var point = apply("OTHER", base.atPosition(player.getBoundingBox().getCenter()));
            apply("LIGHTNING", point);
            require(first.getHealth() == first.getMaxHealth() - 8 && second.getHealth() == second.getMaxHealth() - 8
                && player.getHealth() == 16, "point lightning ignored sphere or OTHER");

            // Missing or excluded recipients may not be silently replaced with another subject.
            for (var invalid : java.util.List.of(base, caster.excludingCaster(), apply("ENTITY", base),
                    firstContext.withQuery(EntityQuery.entities().withProperty(EntityQuery.Property.HOSTILE), true))) {
                var harm = SpellParser.parse("HARM");
                require(WordRegistry.get(SpellWordId.HARM).execute(harm, harm.node(0), invalid).disposition()
                    == WordDisposition.TERMINATE, "harm accepted an unresolved/excluded recipient");
            }
            var lightning = SpellParser.parse("LIGHTNING");
            require(WordRegistry.get(SpellWordId.LIGHTNING).execute(lightning, lightning.node(0),
                apply("ENTITY", base)).disposition() == WordDisposition.TERMINATE, "unresolved query became area strike");
            first.discard();
            require(!apply("ALIVE", firstContext).condition(), "discarded reference tested alive");
            require(WordRegistry.get(SpellWordId.LIGHTNING).execute(lightning, lightning.node(0), firstContext).disposition()
                == WordDisposition.TERMINATE, "stale target became an area strike");
            RealityUnfolded.LOGGER.info("[RU SERVER TEST] Living effects, predicates, graph mana, chain heal and isolated lightning passed");
        } finally {
            first.discard();
            second.discard();
            player.setHealth(previousHealth);
            player.setShiftKeyDown(false);
            // This fixture runs before the remaining mana-sensitive tests.
            ManaData.get(player).regenerate(10000);
        }
    }

    private static void propertyChecks(SpellExecutionContext base, Zombie zombie) throws Exception {
        Cod fish = EntityType.COD.create(level);
        Cod secondFish = EntityType.COD.create(level);
        Cow nearer = EntityType.COW.create(level);
        require(fish != null && secondFish != null && nearer != null, "test property mobs");
        try {
            fish.setNoAi(true);
            fish.setNoGravity(true);
            fish.setPos(start.add(0, 0, 1.5));
            secondFish.setNoAi(true);
            secondFish.setNoGravity(true);
            secondFish.setPos(start.add(0, 0, 4.5));
            nearer.setNoAi(true);
            nearer.setNoGravity(true);
            nearer.setPos(start.add(0, 0, .5));
            require(level.addFreshEntity(fish) && level.addFreshEntity(secondFish)
                && level.addFreshEntity(nearer), "property test entities spawned");

            var all = apply("ENTITY", base);
            var undead = apply("UNDEAD", all);
            var aquatic = apply("AQUATIC", all);
            require(apply("NEAREST", undead).entityTarget() == zombie, "UNDEAD selected another mob");
            require(apply("NEAREST", aquatic).entityTarget() == fish, "AQUATIC selected another mob");
            require(apply("NEAREST", apply("OTHER", apply("HOSTILE", undead))).entityTarget() == zombie,
                "stacked properties lost the undead filter");
            require(!apply("DETECT", apply("HOSTILE", aquatic)).condition(), "property filters were not conjunctive");
            require(!apply("DETECT", apply("UNDEAD", apply("PLAYER", base))).condition(), "property widened PLAYER");
            require(apply("AQUATIC", apply("ENTITY", apply("SENSE", base))).condition(), "SENSE did not resolve a filtered query");
            require(TargetResolver.nextHop(aquatic, aquatic.selectionQuery(), fish.getBoundingBox().getCenter(),
                java.util.Set.of(fish.getUUID())) == secondFish, "chain hop lost aquatic filter");
            var missing = SpellParser.parse("UNDEAD");
            require(WordRegistry.get(SpellWordId.UNDEAD).execute(missing, missing.node(0), base).disposition()
                == WordDisposition.TERMINATE, "property invented an implicit entity query");
        } finally {
            fish.discard();
            secondFish.discard();
            nearer.discard();
        }
        require(!apply("DETECT", apply("AQUATIC", apply("ENTITY", base))).condition(), "discarded aquatic target matched");
        RealityUnfolded.LOGGER.info("[RU SERVER TEST] Undead/aquatic property matching, intersection, sensing and hop selection passed");
    }

    private static SpellExecutionContext apply(String word, SpellExecutionContext context) throws Exception {
        var p = SpellParser.parse(word);
        var result = WordRegistry.get(p.node(0).word()).execute(p, p.node(0), context);
        require(result.disposition() == WordDisposition.CONTINUE, "word rejected " + word);
        return result.context();
    }

    @SubscribeEvent
    public static void vetoBlockBreak(BlockEvent.BreakEvent event) {
        if (veto != null && veto.equals(event.getPos()) && event.getPlayer() == player) {
            vetoCount++;
            event.setCanceled(true);
        }
    }

    private static void miningChecks(BlockPos ore) throws Exception {
        require(level.getBlockState(ore).isAir(), "need clear mining cell");
        level.setBlockAndUpdate(ore, Blocks.DIAMOND_ORE.defaultBlockState());
        player.teleportTo(ore.getX() + .5, ore.getY() + .5 - player.getEyeHeight(), ore.getZ() - 1.5);
        player.setYRot(0);
        player.setXRot(0);
        UUID id = UUID.randomUUID();
        var base = new SpellExecutionContext(level, player.getUUID(), id, id, null, SpellPhase.CAST,
            player.getEyePosition(), null, null, null, null, null, null, false, false, 1,
            SpellExecutionContext.Focus.ORIGIN, false);
        var hit = apply("TOUCH", base);
        require(ore.equals(hit.blockTarget()), "touch did not select the reachable ore");
        var mine = SpellParser.parse("MINE");
        var destroy = SpellParser.parse("BREAK");
        require(WordRegistry.get(SpellWordId.MINE).execute(mine, mine.node(0), hit).disposition()
            == WordDisposition.TERMINATE, "wrong tool should preserve ore");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        veto = ore;
        for (var program : new SpellProgram[]{mine, destroy}) {
            var node = program.node(0);
            var result = WordRegistry.get(node.word()).execute(program, node, hit);
            require(result.disposition() == WordDisposition.TERMINATE, "ignored Forge veto");
        }
        veto = null;
        require(vetoCount == 2 && level.getBlockState(ore).is(Blocks.DIAMOND_ORE), "break event count");
        var cast = SpellCastService.cast(player, "TOUCH ORE IF MINE");
        require(cast.manaCost() == 9 && level.getBlockState(ore).isAir(), "guarded mining");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(ore).inflate(.6),
            item -> item.getItem().is(Items.DIAMOND));
        require(drops.size() == 1 && drops.get(0).getItem().getCount() == 1, "expected one diamond");
        require(player.getMainHandItem().getDamageValue() == 1, "tool wear");
        drops.get(0).discard();
        level.setBlockAndUpdate(ore, Blocks.BEDROCK.defaultBlockState());
        require(WordRegistry.get(SpellWordId.BREAK).execute(destroy, destroy.node(0), hit).disposition()
            == WordDisposition.TERMINATE && level.getBlockState(ore).is(Blocks.BEDROCK), "bedrock");
        level.setBlockAndUpdate(ore, Blocks.AIR.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        RealityUnfolded.LOGGER.info("[RU SERVER TEST] Reach, ore, tool wear, loot and Forge veto passed");
    }

    private static void flightChecks() throws Exception {
        level.setBlockAndUpdate(wall.above(3), Blocks.STONE.defaultBlockState());
        for (int y = 5; y <= 7; y++) for (int z = -1; z <= 1; z++) {
            level.setBlockAndUpdate(wall.offset(0, y, z), Blocks.STONE.defaultBlockState());
        }
        returnBlock = wall.offset(0, 9, 3);
        require(level.getBlockState(returnBlock).isAir(), "return path needs to begin clear");
        var back = SpellParser.parse("FLIGHT VELOCITY(10) TIMER(3) RETRACE TIMER(6)");
        returningBolt = SpellBoltEntity.create(level, back, player.getUUID(), UUID.randomUUID(), null,
            start.add(0, 9, 3), new Vec3(1, 0, 0), 1);
        require(level.addFreshEntity(returningBolt), "return bolt spawn");
        SpellExecutor.begin(back, returningBolt.context(SpellPhase.MANIFESTATION));
        around = navigator(3);
        blocked = navigator(6);
        require(apply("ROCK", around.context(SpellPhase.MANIFESTATION)
            .withBlockTarget(wall.above(3), Direction.WEST)).condition(), "rock tag missing stone");
        var group = orb(SpellParser.parse("FLIGHT VELOCITY(5) SPLIT(3) TIMER(3) CONVERGE TIMER(5)"), 6);
        siblings = level.getEntitiesOfClass(SpellOrbEntity.class, new AABB(wall).inflate(10),
            orb -> !orb.isRemoved() && group.castId().equals(orb.castId()));
        require(siblings.size() == 3, "convergence needs three real split children");
        independent = orb(SpellParser.parse("FLIGHT VELOCITY(5) FLIGHT TIMER(3) CONVERGE TIMER(5)"), -3);
        reverse = orb(SpellParser.parse("FLIGHT VELOCITY(4) RISE TIMER(4) RETRACE TIMER(6)"), -5);
        samples[0] = reverse.position();
        var movingProgram = SpellParser.parse("RISE TIMER(4) SINK TIMER(6)");
        moving = orb(movingProgram, 2);
        var heldProgram = SpellParser.parse("DELAY(4) RELEASE RISE TIMER(6)");
        held = orb(heldProgram, 4);
        require(moving.appearance() == ManifestationAppearance.TIMED, "timer flag");
        require(held.appearance() == ManifestationAppearance.HELD, "hold flag");
        var program = SpellParser.parse("FLIGHT BOUNCE IMPACT LINK");
        bolt = SpellBoltEntity.create(level, program, player.getUUID(), UUID.randomUUID(),
            null, start, new Vec3(1, 0, 0), 1);
        require(level.addFreshEntity(bolt), "bolt spawn");
        SpellExecutor.begin(program, bolt.context(SpellPhase.MANIFESTATION));
        var afterHit = SpellParser.parse("IMPACT TIMER(4) ORE IF ORB TIMER(2)");
        impactTimer = SpellBoltEntity.create(level, afterHit, player.getUUID(), UUID.randomUUID(),
            null, start.add(4, 0, 0), new Vec3(-1, 0, 0), 1);
        require(level.addFreshEntity(impactTimer), "impact timer spawn");
        SpellExecutor.begin(afterHit, impactTimer.context(SpellPhase.MANIFESTATION));
        var impulse = orb(SpellParser.parse("SELF BLAST DAMPEN"), 6);
        require(Math.abs(impulse.getDeltaMovement().length() - .2675) < 1.0e-6, "dampened impulse");
        impulse.discard();
    }

    private static SpellBoltEntity navigator(int y) throws Exception {
        var program = SpellParser.parse("FLIGHT VELOCITY(10) AVOID_WALLS TIMER(10)");
        var nav = SpellBoltEntity.create(level, program, player.getUUID(), UUID.randomUUID(),
            null, start.add(0, y, 0), new Vec3(1, 0, 0), 1);
        require(level.addFreshEntity(nav), "navigator spawn");
        SpellExecutor.begin(program, nav.context(SpellPhase.MANIFESTATION));
        return nav;
    }

    private static SpellOrbEntity orb(SpellProgram program, double z) {
        var orb = SpellOrbEntity.create(level, program, player.getUUID(), UUID.randomUUID(), null,
            start.add(0, 0, z), new Vec3(1, 0, 0), 1);
        require(level.addFreshEntity(orb), "orb spawn");
        SpellExecutor.begin(program, orb.context(SpellPhase.MANIFESTATION));
        return orb;
    }

    private static void secondPlayerChecks() throws Exception {
        var server = level.getServer();
        peer = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "RU_Peer"));
        var connection = new Connection(PacketFlow.SERVERBOUND);
        peerChannel = new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, peer);
        peer.teleportTo(player.getX() + 3, player.getY(), player.getZ());
        peer.setNoGravity(true);
        var ownerTrace = SpellTrace.latest(player.getUUID());
        var ownerMana = ManaData.get(player).current();
        var ownerBook = GrimoireData.get(player);
        var saved = ownerBook.slot(3);
        var selected = ownerBook.selectedSlot();
        var program = SpellParser.parse("PLAYER OTHER CHAIN(3) ORB VELOCITY(0) TIMER(2)");
        var wire = SpellGraphCodec.encode(SpellGraphCodec.fromProgram(program));
        require(GrimoireSpellService.saveGraph(GrimoireData.get(peer), 3, "Guests", wire, true).success(),
            "second player could not save graph");
        var mana = ManaData.get(peer);
        double before = mana.current();
        require(GrimoireSpellService.castSelected(peer).success(), "second player could not cast graph");
        require(before - mana.current() == 18, "charged for missing players");
        var recipients = level.getEntitiesOfClass(SpellOrbEntity.class, player.getBoundingBox().inflate(8),
            orb -> orb.context(SpellPhase.MANIFESTATION).casterId().equals(peer.getUUID()));
        require(recipients.size() == 1 && recipients.get(0).position().equals(player.getBoundingBox().getCenter()),
            "PLAYER OTHER must pick just the other player");
        sharedCast = recipients.get(0).castId();

        require(mana.consume(mana.current() - 14), "set limited budget");
        var limited = SpellCastService.cast(peer, "PLAYER CHAIN(2) ORB TIMER(2)");
        limitedCast = limited.castId();
        require(limited.manaCost() == 14 && mana.current() == 0, "limited chain payment");
        require(DelayedSpellRuntime.continuationCount(level, limitedCast) == 1, "unpaid branch scheduled");
        require(SpellTrace.latest(peer.getUUID()).stream().anyMatch(s -> s.contains("before unpaid recipient")),
            "missing insufficient mana trace");
        require(ownerBook.selectedSlot() == selected && ownerBook.slot(3).equals(saved)
            && SpellTrace.latest(player.getUUID()).equals(ownerTrace) && ManaData.get(player).current() == ownerMana,
            "player state leaked across casts");
        RealityUnfolded.LOGGER.info("[RU SERVER TEST] Two players, saved graph, trace isolation and unpaid hop passed");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(TickEvent.LevelTickEvent event) {
        if (level == null || event.level != level || event.phase != TickEvent.Phase.END) return;
        long ticks = level.getGameTime() - began;
        try {
            if (ticks > 0 && ticks <= 4) {
                samples[(int) ticks] = reverse.position();
                require(Math.abs(reverse.getX() - start.x - .4 * ticks) < 1.e-6, "velocity set at " + ticks);
            }
            if (ticks == 4) {
                require((reverse.appearance() & ManifestationAppearance.RETRACING) != 0, "reverse cue missing");
                require(samples[4].y - samples[3].y > samples[1].y - samples[0].y, "test path must curve");
            }
            if (ticks > 4 && ticks <= 8) {
                require(reverse.position().distanceTo(samples[8 - (int) ticks]) < 1.e-6, "skipped turn at " + ticks);
                if (ticks == 8) {
                    require(reverse.getDeltaMovement().lengthSqr() == 0, "did not stop at return");
                    require((reverse.appearance() & ManifestationAppearance.RETRACING) == 0, "stuck returning");
                    RealityUnfolded.LOGGER.info("[RU SERVER TEST] Velocity, curved return and stop passed");
                }
            }
            if (ticks == 3) {
                require((returningBolt.appearance() & ManifestationAppearance.RETRACING) != 0,
                    "bolt must be on its way back before placing a wall");
                level.setBlockAndUpdate(returnBlock, Blocks.STONE.defaultBlockState());
                require(blocked.isRemoved() && blocked.impactSpent(), "sealed wall bypassed");
                require(!around.isRemoved() && Math.abs(around.getZ() - start.z) > 1
                    && (around.appearance() & ManifestationAppearance.DETOUR) != 0, "bolt missed detour");
                require(siblings.stream().allMatch(o -> (o.appearance() & ManifestationAppearance.CONVERGING) != 0),
                    "split children did not join");
                require((independent.appearance() & ManifestationAppearance.CONVERGING) == 0, "mixed two casts");
                meeting = siblings.stream().map(o -> o.position()).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / 3);
                require(siblings.stream().anyMatch(o -> o.position().distanceTo(meeting) > .1), "no spread");
                require(moving.getX() > start.x && moving.getY() > start.y, "timer should travel");
                require(Math.abs(held.getX() - start.x) < 1.0e-6, "delay drifted");
                require(!bolt.isRemoved() && bolt.getDeltaMovement().x < 0 && bolt.getX() < wall.getX(), "rebound");
                require(LinkRuntime.memberCount(level) == 1, "impact continuation");
                bolt.discard();
                require(LinkRuntime.memberCount(level) == 0, "link cleanup");
                require(impactTimer.impactSpent() && !impactTimer.isRemoved(), "timed contact lost");
                require(impactTimer.getDeltaMovement().lengthSqr() == 0
                    && Math.abs(impactTimer.getX() - wall.getX() - 1) < .001, "timed contact drifted");
                checkedRebound = true;
                double before = ManaData.get(player).current();
                var cast = SpellCastService.cast(player, "ORB SPLIT LINK SUSTAIN TIMER(6)");
                linkedCast = cast.castId();
                require(LinkRuntime.memberCount(level) == 2, "linked split siblings");
                require(DelayedSpellRuntime.continuationCount(level, linkedCast) == 2, "both children scheduled");
                double debit = before - ManaData.get(player).current();
                require(cast.manaCost() == 36 && Math.abs(debit - 36) < 1.0e-6, "upkeep must be paid per child");
            }
            if (ticks == 6) {
                require(returningBolt.impactSpent() && returningBolt.isRemoved()
                    && DelayedSpellRuntime.continuationCount(level, returningBolt.castId()) == 0,
                    "return crossed a fresh wall or left pending work");
                level.setBlockAndUpdate(returnBlock, Blocks.AIR.defaultBlockState());
                RealityUnfolded.LOGGER.info("[RU SERVER TEST] A new obstacle interrupted the returning bolt");
                require(siblings.stream().allMatch(o -> o.position().distanceTo(meeting) < 1.e-6
                    && o.getDeltaMovement().lengthSqr() == 0
                    && (o.appearance() & ManifestationAppearance.CONVERGING) == 0), "missed convergence");
                require(independent.getX() > start.x + 2.9, "other cast pulled into group");
                RealityUnfolded.LOGGER.info("[RU SERVER TEST] Three timed split children converged in isolation");
            }
            if (ticks == 7) {
                require(DelayedSpellRuntime.continuationCount(level, chainCast) == 0, "chain timers did not expire");
                require(impactTimer.isRemoved(), "spent bolt survived its impact timer");
                require(DelayedSpellRuntime.continuationCount(level, impactTimer.castId()) == 1,
                    "timed ore check did not create exactly one orb");
                checkedImpact = true;
            }
            if (ticks == 9) {
                require(!around.isRemoved() && Math.abs(around.getZ() - start.z) < .001
                    && around.getX() > wall.getX() + 2 && around.getDeltaMovement().x > .99
                    && (around.appearance() & ManifestationAppearance.DETOUR) == 0, "did not rejoin path");
                RealityUnfolded.LOGGER.info("[RU SERVER TEST] Rock tag, clear detour and sealed wall impact passed");
                require(independent.isRemoved() && siblings.stream().allMatch(o -> o.isRemoved()), "group survived");
                require(moving.getDeltaMovement().y < 0, "timed sink");
                require(held.getDeltaMovement().y > 0, "delay release");
                require(held.appearance() == ManifestationAppearance.TIMED, "timer follows hold");
                require(LinkRuntime.memberCount(level) == 0, "linked timer cleanup");
                require(DelayedSpellRuntime.continuationCount(level, linkedCast) == 0, "children left queued");
                long expiries = SpellTrace.latest(player.getUUID()).stream()
                    .filter(line -> line.endsWith("TIMER expired")).count();
                require(expiries == 2, "trace lost a sibling expiry");
                secondPlayerChecks();
                checkedResume = true;
            }
            if (ticks == 11) {
                require(checkedRebound && checkedImpact && checkedResume, "missed an earlier test phase");
                require(DelayedSpellRuntime.continuationCount(level, impactTimer.castId()) == 0,
                    "impact child did not expire");
                require(reverse.isRemoved() && moving.isRemoved() && held.isRemoved(), "terminal timer expiry");
                require(DelayedSpellRuntime.continuationCount(level, moving.castId()) == 0, "queue cleanup");
                require(around.isRemoved(), "navigator survived its timer");
                level.setBlockAndUpdate(wall.above(3), Blocks.AIR.defaultBlockState());
                for (int y = 5; y <= 7; y++) for (int z = -1; z <= 1; z++) {
                    level.setBlockAndUpdate(wall.offset(0, y, z), Blocks.AIR.defaultBlockState());
                }
                level.setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
                require(DelayedSpellRuntime.continuationCount(level, sharedCast) == 0
                    && DelayedSpellRuntime.continuationCount(level, limitedCast) == 0, "peer queue cleanup");
                linked = new ImpactVolleyServerCheck(level, player, start.add(-3, 3, -4), true);
                direct = new ImpactVolleyServerCheck(level, peer, start.add(4, 3, -4), false);
            }
            if (ticks > 11 && ticks <= 38) {
                linked.tick();
                direct.tick();
            }
            if (ticks == 38) {
                linked.finish();
                direct.finish();
                require(LinkRuntime.memberCount(level) == 0, "impact volley left links");
                point = new ImpactVolleyServerCheck.Terrain(level, player, start.add(-3, 3, -4), true);
                terrain = new ImpactVolleyServerCheck.Terrain(level, peer, start.add(4, 3, -4), false);
            }
            if (ticks > 38) {
                point.tick();
                terrain.tick();
            }
            if (ticks >= 58) {
                point.finish();
                terrain.finish();
                RealityUnfolded.LOGGER.info("[RU SERVER TEST] POSITION accepted terrain, living-target mode ignored it");
                var server = level.getServer();
                server.getPlayerList().remove(peer);
                peerChannel.finishAndReleaseAll();
                server.getPlayerList().remove(player);
                channel.finishAndReleaseAll();
                level = null;
                RealityUnfolded.LOGGER.info("[RU SERVER TEST] PASS");
                server.halt(false);
            }
        } catch (Throwable error) {
            fail(error);
        }
    }

    private static void require(boolean pass, String reason) {
        if (!pass) throw new AssertionError(reason);
    }

    private static void fail(Throwable error) {
        RealityUnfolded.LOGGER.error("[RU SERVER TEST] FAILED", error);
        if (level != null) level.getServer().halt(false);
        level = null;
    }
}
