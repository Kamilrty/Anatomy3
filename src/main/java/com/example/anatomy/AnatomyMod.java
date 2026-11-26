package com.example.anatomy;

import com.example.anatomy.net.BodySyncPayload;
import com.example.anatomy.net.CombatActionPayload;
import com.example.anatomy.net.AnimPayload;
import com.example.anatomy.net.LimbPayload;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;

public class AnatomyMod implements ModInitializer {
    public static final String MOD_ID = "anatomy";

    /** Тело игрока. Не копируется при смерти — после респавна тело новое. */
    public static final AttachmentType<Body> BODY = AttachmentRegistry.<Body>builder()
            .persistent(Body.CODEC)
            .initializer(Body::new)
            .buildAndRegister(Identifier.of(MOD_ID, "body"));

    public static final RegistryKey<DamageType> BLEEDING =
            RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of(MOD_ID, "bleeding"));

    /** true, пока мы сами убиваем игрока — чтобы не перехватывать свою же смерть. */
    private static boolean killing = false;

    public static Body body(ServerPlayerEntity player) {
        return player.getAttachedOrCreate(BODY);
    }

    public static boolean isVulnerable(ServerPlayerEntity p) {
        return !p.isCreative() && !p.isSpectator();
    }

    public static DamageSource bleedingSource(ServerPlayerEntity p) {
        return new DamageSource(p.getWorld().getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(BLEEDING));
    }

    /** Настоящая смерть игрока — когда так решило тело. */
    public static void kill(ServerPlayerEntity p, DamageSource source) {
        if (!p.isAlive()) return;
        killing = true;
        try {
            p.setHealth(0f);
            p.onDeath(source);
        } finally {
            killing = false;
        }
    }

    @Override
    public void onInitialize() {
        ModItems.init();
        PayloadTypeRegistry.playS2C().register(BodySyncPayload.ID, BodySyncPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(CombatActionPayload.ID, CombatActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(AnimPayload.ID, AnimPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(LimbPayload.ID, LimbPayload.CODEC);
        EntityTrackingEvents.START_TRACKING.register(Animations::onStartTracking);
        ServerPlayNetworking.registerGlobalReceiver(CombatActionPayload.ID,
                (payload, context) -> context.server().execute(() -> Combat.handle(context.player(), payload)));
        ServerTickEvents.END_WORLD_TICK.register(MobKicks::tick);

        // Ванильное здоровье — просто "буфер". Ванильная смерть отменяется,
        // решает только состояние тела.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayerEntity p)) return true;
            if (killing) return true;
            if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true; // /kill, пустота
            p.setHealth(p.getMaxHealth());
            return false;
        });

        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (!(entity instanceof ServerPlayerEntity p) || killing || !p.isAlive()) return;
            OrganRipping.interrupt(p); // если игрок сам вырывал орган — его сбили
            if (damageTaken <= 0) return;
            DamageRouter.route(p, source, damageTaken);
            MobKicks.onPlayerHit(p, source);
            p.setHealth(p.getMaxHealth());
            if (body(p).isDead()) kill(p, source);
        });

        ServerTickEvents.END_SERVER_TICK.register(BodyTicker::tick);

        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClient || hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity sp)) {
                return TypedActionResult.pass(player.getStackInHand(hand));
            }
            return Treatment.use(sp);
        });

        UseEntityCallback.EVENT.register((player, world, hand, target, hit) -> {
            if (world.isClient || hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity sp)) {
                return ActionResult.PASS;
            }
            return OrganRipping.onInteract(sp, target);
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> body(handler.player).dirty = true);

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                CommandManager.literal("anatomy")
                        .then(CommandManager.literal("status").executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            Body b = body(p);
                            StringBuilder sb = new StringBuilder("— Тело —\n");
                            for (BodyPart part : BodyPart.VALUES) {
                                sb.append(String.format("%s: %.1f/%.0f%s%s\n", part.title, b.part[part.ordinal()], part.maxHp,
                                        b.bleeding[part.ordinal()] ? " [кровотечение]" : "",
                                        b.sutured[part.ordinal()] ? " [швы]" : ""));
                            }
                            sb.append("— Органы —\n");
                            for (Organ o : Organ.VALUES) {
                                sb.append(o.title).append(": ").append(b.missing[o.ordinal()] ? "ВЫРВАН"
                                        : String.format("%.1f/%.0f", b.organ[o.ordinal()], o.maxHp)).append('\n');
                            }
                            ctx.getSource().sendFeedback(() -> Text.literal(sb.toString()), false);
                            return 1;
                        }))
                        .then(CommandManager.literal("heal").requires(s -> s.hasPermissionLevel(2)).executes(ctx -> {
                            body(ctx.getSource().getPlayerOrThrow()).reset();
                            ctx.getSource().sendFeedback(() -> Text.literal("Тело полностью восстановлено."), false);
                            return 1;
                        }))
        ));
    }
}
