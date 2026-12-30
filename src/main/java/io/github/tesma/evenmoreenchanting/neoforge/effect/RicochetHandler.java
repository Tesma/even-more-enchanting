package io.github.tesma.evenmoreenchanting.neoforge.effect;

import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import io.github.tesma.evenmoreenchanting.EvenMoreEnchanting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import org.slf4j.Logger;

/** Sends blocked attacks back. An attack that was already sent back is never returned again, so it cannot go on forever. */
final class RicochetHandler {
    /** Marks projectiles that were already returned once. */
    private static final String RETURNED_TAG = EvenMoreEnchanting.MOD_ID + ".ricocheted";
    /** How far an arrow drops per tick, squared and halved, used to aim slightly upwards. */
    private static final double DROP = 0.025;

    private static final Logger LOGGER = LogUtils.getLogger();

    private RicochetHandler() {}

    static void onBlock(LivingShieldBlockEvent event) {
        LivingEntity blocker = event.getEntity();
        ItemStack shield = blocker.getItemBlockingWith();
        if (!event.getBlocked() || shield == null || !(blocker.level() instanceof ServerLevel level)) {
            return;
        }
        Pair<Ricochet, Integer> ricochet = EnchantmentHelper.getHighestLevel(shield, ModEnchantmentEffects.RICOCHET.get());
        if (ricochet == null) {
            return;
        }

        DamageSource source = event.getDamageSource();
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile projectile) {
            if (ricochet.getFirst().returnsProjectiles() && projectile.addTag(RETURNED_TAG)) {
                returnProjectile(level.getServer(), projectile, blocker);
            }
        } else if (direct instanceof LivingEntity attacker && direct == source.getEntity()
                && !source.is(DamageTypes.THORNS) && !source.is(DamageTypeTags.IS_EXPLOSION)) {
            float damage = event.getBlockedDamage() * ricochet.getFirst().returnedMeleeDamage().calculate(ricochet.getSecond());
            if (damage > 0) {
                // Thorns damage: other effects already know not to answer it with more damage.
                attacker.hurtServer(level, level.damageSources().thorns(blocker), damage);
            }
        }
    }

    /**
     * Waits until the hit is over, because the projectile then bounces off the shield and loses its speed.
     * Projectiles that break on impact, such as fireballs, are gone by then and do not return.
     */
    private static void returnProjectile(MinecraftServer server, Projectile projectile, LivingEntity blocker) {
        Entity shooter = projectile.getOwner();
        Vec3 velocity = projectile.getDeltaMovement();
        server.schedule(new TickTask(server.getTickCount(), () -> {
            if (!projectile.isAlive() || !blocker.isAlive() || velocity.lengthSqr() == 0) {
                return;
            }
            double speed = velocity.length();
            Vec3 direction = velocity.reverse().normalize();
            if (shooter != null && shooter.isAlive() && shooter.level() == projectile.level()) {
                Vec3 path = shooter.getEyePosition().subtract(blocker.getEyePosition());
                double flightTime = path.length() / speed;
                direction = path.add(0, DROP * flightTime * flightTime, 0).normalize();
            }
            Projectile returned = projectile instanceof ThrownTrident trident ? withoutEarlierHit(trident) : projectile;
            // In front of the blocker, so that it does not hit them.
            returned.setPos(blocker.getEyePosition().add(direction.scale(blocker.getBbWidth())));
            changeOwner(returned, blocker);
            returned.shoot(direction.x, direction.y, direction.z, (float) speed, 0);
            returned.needsSync = true;
            if (returned != projectile) {
                projectile.discard();
                blocker.level().addFreshEntity(returned);
            }
        }));
    }

    /** Minecraft makes projectiles of players collectable. Without this, a shield could collect tridents from Drowned. */
    private static void changeOwner(Projectile projectile, LivingEntity owner) {
        if (projectile instanceof AbstractArrow arrow) {
            AbstractArrow.Pickup pickup = arrow.pickup;
            arrow.setOwner(owner);
            arrow.pickup = pickup;
        } else {
            projectile.setOwner(owner);
        }
    }

    /**
     * A trident only hurts the first thing it touches, and the shield was that. Server and clients both remember it,
     * so the trident is replaced by a copy that has not hit anything.
     */
    private static Projectile withoutEarlierHit(ThrownTrident trident) {
        try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(trident.problemPath(), LOGGER)) {
            TagValueOutput output = TagValueOutput.createWithContext(problems, trident.registryAccess());
            trident.saveWithoutId(output);
            CompoundTag data = output.buildResult();
            data.putBoolean("DealtDamage", false);
            data.remove("UUID");
            Entity copy = trident.getType().create(trident.level(), EntitySpawnReason.TRIGGERED);
            if (!(copy instanceof Projectile projectile)) {
                return trident;
            }
            copy.load(TagValueInput.create(problems, trident.registryAccess(), data));
            return projectile;
        }
    }
}
