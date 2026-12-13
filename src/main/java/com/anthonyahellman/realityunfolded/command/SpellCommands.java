package com.anthonyahellman.realityunfolded.command;

import com.anthonyahellman.realityunfolded.RealityUnfolded;
import com.anthonyahellman.realityunfolded.mana.ManaData;
import com.anthonyahellman.realityunfolded.mana.SpellManaCost;
import com.anthonyahellman.realityunfolded.spell.SpellDebug;
import com.anthonyahellman.realityunfolded.spell.SpellTrace;
import com.anthonyahellman.realityunfolded.spell.SpellCastService;
import com.anthonyahellman.realityunfolded.spell.SpellNode;
import com.anthonyahellman.realityunfolded.spell.SpellParser;
import com.anthonyahellman.realityunfolded.spell.SpellProgram;
import com.anthonyahellman.realityunfolded.spell.SpellValidationException;
import com.anthonyahellman.realityunfolded.spell.runtime.LinkRuntime;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RealityUnfolded.MOD_ID)
public final class SpellCommands {
    private SpellCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ru")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("cast")
                .then(Commands.argument("words", StringArgumentType.greedyString())
                    .executes(context -> cast(context.getSource(), StringArgumentType.getString(context, "words")))))
            .then(Commands.literal("inspect")
                .then(Commands.argument("words", StringArgumentType.greedyString())
                    .executes(context -> inspect(context.getSource(), StringArgumentType.getString(context, "words")))))
            .then(Commands.literal("trace")
                .executes(context -> trace(context.getSource())))
            .then(Commands.literal("mana")
                .executes(context -> mana(context.getSource())))
            .then(Commands.literal("links")
                .executes(context -> links(context.getSource())))
            .then(Commands.literal("examples")
                .executes(context -> examples(context.getSource()))));
    }

    private static int cast(CommandSourceStack source, String words) {
        try {
            ServerPlayer player = source.getPlayerOrException();
            SpellCastService.CastResult result = SpellCastService.cast(player, words);
            source.sendSuccess(() -> Component.literal("[RU] Cast " + result.castId() + ": " + result.source() + " | mana spent " + result.manaCost() + " | remaining " + result.manaRemaining()), false);
            return 1;
        } catch (SpellValidationException exception) {
            SpellDebug.validation(words, exception.getMessage());
            source.sendFailure(Component.literal("[RU] Invalid spell: " + exception.getMessage()));
            return 0;
        } catch (Exception exception) {
            source.sendFailure(Component.literal("[RU] Cast failed: " + exception.getMessage()));
            RealityUnfolded.LOGGER.error("[RU SPELL] Cast failure for source {}", words, exception);
            return 0;
        }
    }

    private static int inspect(CommandSourceStack source, String words) {
        try {
            SpellProgram program = SpellParser.parse(words);
            source.sendSuccess(() -> Component.literal("[RU] Program root=" + program.rootNode()
                + " nodes=" + program.nodes().size()), false);
            for (SpellNode node : program.nodes()) {
                source.sendSuccess(() -> Component.literal(String.format(
                    "  #%d %s arg=%d power=%.2f next=%s", node.id(), node.word(),
                    node.integerArgument(), node.powerMultiplier(), node.next())), false);
            }
            SpellManaCost.Plan plan = SpellManaCost.plan(program);
            int entry = SpellManaCost.entryPayment(program, plan);
            source.sendSuccess(() -> Component.literal("[RU] Entry mana " + entry
                + (program.hasChain() ? " + per recipient (up to " + plan.initialMana() + " this segment)" : "")
                + (plan.segmented() ? " + later segments" : "")), false);
            return 1;
        } catch (SpellValidationException exception) {
            SpellDebug.validation(words, exception.getMessage());
            source.sendFailure(Component.literal("[RU] Invalid spell: " + exception.getMessage()));
            return 0;
        }
    }

    private static int trace(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var lines = SpellTrace.latest(source.getPlayerOrException().getUUID());
        if (lines.isEmpty()) {
            source.sendSuccess(() -> Component.literal("[RU] No spell recorded this session."), false);
            return 0;
        }
        source.sendSuccess(() -> Component.literal("[RU] Latest cast · branch and recent events"), false);
        for (String line : lines) source.sendSuccess(() -> Component.literal(line), false);
        return lines.size();
    }

    private static int mana(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ManaData mana = ManaData.get(source.getPlayerOrException());
        source.sendSuccess(() -> Component.literal("[RU] Mana: " + mana.current() + " / " + mana.maximum()
            + " | regeneration: " + mana.regenPerSecond() + "/s"), false);
        return 1;
    }

    private static int links(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        int relationships = LinkRuntime.relationshipCount(level);
        int members = LinkRuntime.memberCount(level);
        source.sendSuccess(() -> Component.literal("[RU] Active link relationships: "
            + relationships + " | manifestations: " + members), false);
        return relationships;
    }

    private static int examples(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("[RU] /ru cast BOLT"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast OTHER BOLT FLIGHT SPLIT(3) IMPACT CONVERGE"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast OTHER BOLT FLIGHT VELOCITY(5) SPLIT(3) LINK IMPACT CONVERGE ORB"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast OTHER BOLT FLIGHT SPLIT(3) IMPACT POSITION CONVERGE"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast BOLT IMPACT IGNITE"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast BOLT IMPACT EXPLOSION AMPLIFY"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast ORB RISE TIMER(40) SINK TIMER(60)"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast BOLT FLIGHT BOUNCE SPLIT LINK TIMER(80)"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast TOUCH ORE IF ORB TIMER(40)"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast TOUCH ORE IF MINE"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru trace"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast OTHER BOLT HOME IMPACT IGNITE"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast OTHER BOLT SPLIT SPLIT HOME IMPACT IGNITE"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast OTHER ENTITY HOSTILE CHAIN(3) ORB VELOCITY(0) TIMER(40)"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast ORB FLIGHT VELOCITY(7) RISE TIMER(16) RETRACE TIMER(16)"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast ORB FLIGHT VELOCITY(4) SPLIT(4) TIMER(28) CONVERGE TIMER(14)"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast BOLT FLIGHT VELOCITY(5) AVOID_WALLS TIMER(24)"), false);
        source.sendSuccess(() -> Component.literal("[RU] /ru cast TOUCH ROCK IF POSITION ORB VELOCITY(0) ANTI_GRAVITY TIMER(18)"), false);
        return 1;
    }
}
