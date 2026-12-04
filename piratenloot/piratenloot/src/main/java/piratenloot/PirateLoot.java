package piratenloot;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.EnderChestBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

import java.util.Random;

public class PirateLoot implements ModInitializer {
    public static final Random RANDOM = new Random();

    /** Pirate-Token: 1 zu 1000 bei JEDER Aktion. */
    public static final double PIRATE_CHANCE = 1.0 / 1000.0;
    /** Chance auf ein "normales" Zufallsereignis pro Aktion. */
    public static final double REWARD_CHANCE = 0.10;

    @Override
    public void onInitialize() {
        // Kiste / Fass / Shulker / Endertruhe öffnen + Block platzieren
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClient() || hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity sp)) {
                return ActionResult.PASS;
            }
            Block clicked = world.getBlockState(hit.getBlockPos()).getBlock();
            boolean container = clicked instanceof ChestBlock || clicked instanceof BarrelBlock
                    || clicked instanceof ShulkerBoxBlock || clicked instanceof EnderChestBlock;
            if (container && !sp.isSneaking()) {
                roll(sp);
            } else if (sp.getStackInHand(hand).getItem() instanceof BlockItem) {
                roll(sp);
            }
            return ActionResult.PASS;
        });

        // Block abbauen
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, be) -> {
            if (!world.isClient() && player instanceof ServerPlayerEntity sp) roll(sp);
        });

        // Jemanden töten (Mob oder Spieler)
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, entity, killed) -> {
            if (entity instanceof ServerPlayerEntity sp) roll(sp);
        });

        // Animationen am Laufen halten
        ServerTickEvents.END_SERVER_TICK.register(server -> PirateAnimation.tickAll());
    }

    public static void roll(ServerPlayerEntity player) {
        if (RANDOM.nextDouble() < PIRATE_CHANCE) {
            PirateAnimation.start(player);
            return;
        }
        if (RANDOM.nextDouble() < REWARD_CHANCE) {
            Rewards.giveRandom(player);
        }
    }
}
