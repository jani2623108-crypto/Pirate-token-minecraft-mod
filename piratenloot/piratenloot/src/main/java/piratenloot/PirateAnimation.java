package piratenloot;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FireworkExplosionComponent;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Die Pirate-Token-Animation (ca. 6 Sekunden):
 *  0-100 Ticks: Partikel-Spirale um den Spieler, steigender Herzschlag-Sound, Titel-Countdown
 *  100 Ticks:   Blitz, Explosion, Totem-Sound, Feuerwerk, Token wird vergeben, Server-Broadcast
 */
public class PirateAnimation {
    private static final List<PirateAnimation> RUNNING = new ArrayList<>();
    private static final int DURATION = 100;

    private final ServerPlayerEntity player;
    private int age = 0;

    private PirateAnimation(ServerPlayerEntity player) { this.player = player; }

    public static void start(ServerPlayerEntity p) {
        for (PirateAnimation a : RUNNING) if (a.player == p) return; // nur eine gleichzeitig
        RUNNING.add(new PirateAnimation(p));
        p.networkHandler.sendPacket(new TitleFadeS2CPacket(5, 70, 10));
        p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("\u2620 ???? \u2620").formatted(Formatting.DARK_RED, Formatting.OBFUSCATED)));
        p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("Etwas Gewaltiges naht...").formatted(Formatting.GRAY)));
    }

    public static void tickAll() {
        Iterator<PirateAnimation> it = RUNNING.iterator();
        while (it.hasNext()) {
            PirateAnimation a = it.next();
            if (a.player.isRemoved() || a.player.isDisconnected() || a.tick()) it.remove();
        }
    }

    /** @return true wenn fertig */
    private boolean tick() {
        ServerWorld w = player.getServerWorld();
        double px = player.getX(), py = player.getY(), pz = player.getZ();
        age++;

        // Spirale, die immer enger/schneller wird und aufsteigt
        double progress = age / (double) DURATION;
        double radius = 3.0 - 2.2 * progress;
        for (int arm = 0; arm < 3; arm++) {
            double ang = age * (0.25 + progress * 0.5) + arm * (Math.PI * 2 / 3);
            double y = py + (age % 40) * 0.07 + arm * 0.3;
            w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, px + Math.cos(ang) * radius, y, pz + Math.sin(ang) * radius, 1, 0, 0, 0, 0.0);
            w.spawnParticles(ParticleTypes.END_ROD, px + Math.cos(ang + Math.PI) * radius, y + 0.5, pz + Math.sin(ang + Math.PI) * radius, 1, 0, 0, 0, 0.0);
        }

        // Herzschlag, wird schneller
        int beatEvery = Math.max(4, 20 - age / 6);
        if (age % beatEvery == 0) {
            w.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value(), SoundCategory.PLAYERS, 1.5f, (float) (0.5 + progress));
        }

        // Titel-Countdown
        if (age == 40) title(Text.literal("\u2620 SPÜRST DU DAS? \u2620").formatted(Formatting.RED), "Das Meer ruft dich...");
        if (age == 70) title(Text.literal("\u2693 ACHTUNG \u2693").formatted(Formatting.GOLD), "Es ist fast soweit!");
        if (age == 90) w.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.PLAYERS, 1.2f, 1.2f);

        // Finale
        if (age == DURATION) {
            cosmeticLightning(player);
            w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, px, py + 1, pz, 3, 1.5, 1, 1.5, 0);
            w.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, px, py + 1, pz, 300, 1.5, 1.5, 1.5, 0.5);
            w.playSound(null, player.getBlockPos(), SoundEvents.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 1.5f, 1.0f);
            w.playSound(null, player.getBlockPos(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1.5f, 1.0f);
            fireworks(player, 8);

            ItemStack token = new ItemStack(Items.HEART_OF_THE_SEA);
            token.set(DataComponentTypes.CUSTOM_NAME, Text.literal("\u2620 Pirate-Token \u2620").formatted(Formatting.GOLD, Formatting.BOLD));
            token.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            Rewards.give(player, token);
            Rewards.give(player, new ItemStack(Items.DIAMOND, 16));
            Rewards.give(player, new ItemStack(Items.GOLD_BLOCK, 8));

            player.networkHandler.sendPacket(new TitleFadeS2CPacket(5, 80, 20));
            player.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("\u2620 PIRATE-TOKEN \u2620").formatted(Formatting.GOLD, Formatting.BOLD)));
            player.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("1 zu 1000! Du bist der Kapitän!").formatted(Formatting.YELLOW)));

            player.getServer().getPlayerManager().broadcast(
                Text.literal("\u2620 ").formatted(Formatting.GOLD)
                    .append(player.getDisplayName().copy().formatted(Formatting.YELLOW, Formatting.BOLD))
                    .append(Text.literal(" hat das PIRATE-TOKEN gezogen! (1:1000) \u2620").formatted(Formatting.GOLD)),
                false);
            return true;
        }
        return false;
    }

    private void title(Text title, String sub) {
        player.networkHandler.sendPacket(new TitleFadeS2CPacket(2, 25, 5));
        player.networkHandler.sendPacket(new TitleS2CPacket(title));
        player.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal(sub).formatted(Formatting.GRAY)));
    }

    public static void cosmeticLightning(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(w);
        if (bolt == null) return;
        bolt.refreshPositionAfterTeleport(p.getX(), p.getY(), p.getZ());
        bolt.setCosmetic(true); // kein Schaden, kein Feuer
        w.spawnEntity(bolt);
    }

    public static void fireworks(ServerPlayerEntity p, int count) {
        ServerWorld w = p.getServerWorld();
        int[] palette = {0xFFD700, 0xFF2020, 0x20C0FF, 0xFFFFFF, 0x40FF40};
        for (int i = 0; i < count; i++) {
            FireworkExplosionComponent ex = new FireworkExplosionComponent(
                i % 2 == 0 ? FireworkExplosionComponent.Type.LARGE_BALL : FireworkExplosionComponent.Type.STAR,
                IntArrayList.of(palette[PirateLoot.RANDOM.nextInt(palette.length)], palette[PirateLoot.RANDOM.nextInt(palette.length)]),
                IntArrayList.of(0xFFFFFF), true, true);
            ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
            rocket.set(DataComponentTypes.FIREWORKS, new FireworksComponent(1, List.of(ex)));
            double a = PirateLoot.RANDOM.nextDouble() * Math.PI * 2;
            double d = 2 + PirateLoot.RANDOM.nextDouble() * 3;
            w.spawnEntity(new FireworkRocketEntity(w, p.getX() + Math.cos(a) * d, p.getY(), p.getZ() + Math.sin(a) * d, rocket));
        }
    }
}
