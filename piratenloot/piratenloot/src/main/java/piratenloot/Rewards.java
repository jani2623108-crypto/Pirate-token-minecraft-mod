package piratenloot;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.function.Consumer;

public class Rewards {
    record Reward(int weight, Formatting color, String name, Consumer<ServerPlayerEntity> action) {}

    private static final List<Reward> REWARDS = List.of(
        // --- gut ---
        new Reward(14, Formatting.AQUA,   "Diamantensegen! (3 Diamanten)", p -> give(p, new ItemStack(Items.DIAMOND, 3))),
        new Reward(18, Formatting.GOLD,   "Goldregen!", Rewards::goldRain),
        new Reward(14, Formatting.GREEN,  "Volle Heilung & Sättigung", p -> {
            p.setHealth(p.getMaxHealth());
            p.getHungerManager().setFoodLevel(20);
            p.getHungerManager().setSaturationLevel(20f);
        }),
        new Reward(12, Formatting.YELLOW, "Turbo! (Speed III, 30s)", p -> effect(p, StatusEffects.SPEED, 600, 2)),
        new Reward(10, Formatting.BLUE,   "Nachtsicht (3 Minuten)", p -> effect(p, StatusEffects.NIGHT_VISION, 3600, 0)),
        new Reward(8,  Formatting.WHITE,  "Supersprung (20s)", p -> effect(p, StatusEffects.JUMP_BOOST, 400, 4)),
        new Reward(8,  Formatting.GOLD,   "Piratenproviant: Truhenboot + Goldbarren", p -> {
            give(p, new ItemStack(Items.OAK_CHEST_BOAT));
            give(p, new ItemStack(Items.GOLD_INGOT, 5));
        }),
        new Reward(3,  Formatting.LIGHT_PURPLE, "Verzauberter Goldapfel!", p -> give(p, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE))),
        new Reward(8,  Formatting.RED,    "Feuerwerk-Party!", p -> PirateAnimation.fireworks(p, 4)),
        // --- lustig ---
        new Reward(10, Formatting.YELLOW, "Hühnerregen!", p -> spawnAround(p, EntityType.CHICKEN, 8)),
        new Reward(8,  Formatting.WHITE,  "Zeus ist dir gnädig (harmloser Blitz)", PirateAnimation::cosmeticLightning),
        // --- fies ---
        new Reward(7,  Formatting.GREEN,  "Ein Creeper hat dich gefunden...", p -> spawnAround(p, EntityType.CREEPER, 1)),
        new Reward(6,  Formatting.DARK_GRAY, "Blindheit (6s)", p -> effect(p, StatusEffects.BLINDNESS, 120, 0)),
        new Reward(6,  Formatting.DARK_GREEN, "Hunger (15s)", p -> effect(p, StatusEffects.HUNGER, 300, 2)),
        new Reward(5,  Formatting.GRAY,   "Zeitlupe (10s)", p -> effect(p, StatusEffects.SLOWNESS, 200, 2))
    );

    public static void giveRandom(ServerPlayerEntity p) {
        int total = REWARDS.stream().mapToInt(Reward::weight).sum();
        int pick = PirateLoot.RANDOM.nextInt(total);
        for (Reward r : REWARDS) {
            pick -= r.weight();
            if (pick < 0) {
                p.sendMessage(Text.literal("\u2728 " + r.name()).formatted(r.color()), true);
                r.action().accept(p);
                return;
            }
        }
    }

    public static void give(ServerPlayerEntity p, ItemStack stack) {
        if (!p.giveItemStack(stack) && !stack.isEmpty()) {
            p.dropItem(stack, false);
        }
    }

    private static void effect(ServerPlayerEntity p, net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> e, int ticks, int amp) {
        p.addStatusEffect(new StatusEffectInstance(e, ticks, amp));
    }

    private static void goldRain(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        for (int i = 0; i < 20; i++) {
            double vx = (PirateLoot.RANDOM.nextDouble() - 0.5) * 0.3;
            double vz = (PirateLoot.RANDOM.nextDouble() - 0.5) * 0.3;
            w.spawnEntity(new ItemEntity(w, p.getX(), p.getY() + 2.5, p.getZ(), new ItemStack(Items.GOLD_NUGGET), vx, 0.1, vz));
        }
    }

    private static void spawnAround(ServerPlayerEntity p, EntityType<?> type, int count) {
        ServerWorld w = p.getServerWorld();
        for (int i = 0; i < count; i++) {
            Entity e = type.create(w);
            if (e == null) continue;
            double a = PirateLoot.RANDOM.nextDouble() * Math.PI * 2;
            double d = 2.5 + PirateLoot.RANDOM.nextDouble() * 1.5;
            e.refreshPositionAndAngles(p.getX() + Math.cos(a) * d, p.getY(), p.getZ() + Math.sin(a) * d,
                    PirateLoot.RANDOM.nextFloat() * 360f, 0f);
            w.spawnEntity(e);
        }
    }
}
