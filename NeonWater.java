package com.example.neonwater;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Neon Water: lightweight water-realism effects (server side).
 *  1. Splashes scaled by impact speed when entities hit water
 *  2. Boat wakes (V-shaped spray + bubbles behind moving boats)
 *  3. TNT detonating in water throws up a plume and launches nearby boats
 *  4. Lava, slime and honey physics (see LavaPhysics, SlimePhysics, HoneyPhysics)
 *  5. Whirlpool: a boat that is sinking (fully submerged) spins nearby entities
 */
public class NeonWater implements ModInitializer {
    private final Set<UUID> inWater = new HashSet<>();
    private final LavaPhysics lava = new LavaPhysics();
    private final SlimePhysics slime = new SlimePhysics();
    private final HoneyPhysics honey = new HoneyPhysics();

    @Override
    public void onInitialize() {
        ServerTickEvents.END_WORLD_TICK.register(this::tick);
    }

    private void tick(ServerWorld world) {
        Set<UUID> seen = new HashSet<>();
        Set<UUID> wetNow = new HashSet<>();
        for (Entity e : world.iterateEntities()) {
            boolean wet = e.isTouchingWater();
            seen.add(e.getUuid());
            lava.entity(world, e);
            slime.entity(world, e);
            honey.entity(world, e);
            if (wet) wetNow.add(e.getUuid());

            if ((e instanceof LivingEntity || e instanceof ItemEntity) && wet && !inWater.contains(e.getUuid())) {
                splash(world, e);
            }
            if (e instanceof AbstractBoatEntity boat) {
                wake(world, boat);
                whirlpool(world, boat);
            }
            if (e instanceof TntEntity tnt && wet && tnt.getFuse() <= 1) {
                shockwave(world, tnt);
            }
        }
        inWater.clear();
        inWater.addAll(wetNow);
        lava.ambient(world);
        lava.prune(seen);
        slime.prune(seen);
        honey.prune(seen);
    }

    private void splash(ServerWorld w, Entity e) {
        double speed = Math.abs(e.getVelocity().y) + e.getVelocity().horizontalLength();
        int n = (int) Math.min(60, 6 + speed * 40);
        w.spawnParticles(ParticleTypes.SPLASH, e.getX(), e.getY() + 0.2, e.getZ(), n, 0.3, 0.1, 0.3, 0.2 + speed * 0.3);
        w.spawnParticles(ParticleTypes.BUBBLE, e.getX(), e.getY(), e.getZ(), n / 2, 0.3, 0.2, 0.3, 0.05);
    }

    private void wake(ServerWorld w, AbstractBoatEntity boat) {
        if (!boat.isTouchingWater()) return;
        Vec3d v = boat.getVelocity();
        double s = v.horizontalLength();
        if (s < 0.08) return;
        Vec3d back = new Vec3d(-v.x, 0, -v.z).normalize();
        Vec3d side = new Vec3d(-back.z, 0, back.x);
        for (int i = -1; i <= 1; i += 2) {
            Vec3d p = boat.getPos().add(back.multiply(1.0)).add(side.multiply(0.6 * i));
            w.spawnParticles(ParticleTypes.SPLASH, p.x, boat.getY() + 0.3, p.z, 3, 0.1, 0.02, 0.1, 0.1 + s);
        }
        w.spawnParticles(ParticleTypes.BUBBLE, boat.getX() + back.x, boat.getY() + 0.1, boat.getZ() + back.z, 2, 0.2, 0.05, 0.2, 0.02);
    }

    private void whirlpool(ServerWorld w, AbstractBoatEntity boat) {
        // "Sinking" = water above the boat's head
        if (!w.getFluidState(boat.getBlockPos().up(2)).isIn(net.minecraft.registry.tag.FluidTags.WATER)) return;
        Vec3d c = boat.getPos();
        for (Entity e : w.getOtherEntities(boat, new Box(c.x - 5, c.y - 3, c.z - 5, c.x + 5, c.y + 3, c.z + 5))) {
            if (!e.isTouchingWater()) continue;
            Vec3d d = e.getPos().subtract(c);
            double r = Math.max(0.5, Math.hypot(d.x, d.z));
            // tangential spin + gentle inward + downward pull
            Vec3d tangent = new Vec3d(-d.z / r, 0, d.x / r).multiply(0.08);
            Vec3d inward = new Vec3d(-d.x / r, -0.02, -d.z / r).multiply(0.03);
            e.addVelocity(tangent.add(inward));
            e.velocityModified = true;
        }
        double a = (w.getTime() % 40) / 40.0 * Math.PI * 2;
        for (int i = 0; i < 4; i++) {
            double ang = a + i * Math.PI / 2;
            w.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP, c.x + Math.cos(ang) * 2, c.y + 1.5, c.z + Math.sin(ang) * 2, 1, 0, 0, 0, 0);
        }
    }

    private void shockwave(ServerWorld w, TntEntity tnt) {
        Vec3d c = tnt.getPos();
        w.spawnParticles(ParticleTypes.SPLASH, c.x, c.y + 1, c.z, 200, 1.5, 1.5, 1.5, 0.6);
        w.spawnParticles(ParticleTypes.BUBBLE, c.x, c.y, c.z, 120, 1.5, 1.0, 1.5, 0.3);
        for (AbstractBoatEntity b : w.getEntitiesByClass(AbstractBoatEntity.class,
                new Box(c.x - 8, c.y - 8, c.z - 8, c.x + 8, c.y + 8, c.z + 8), x -> true)) {
            Vec3d d = b.getPos().subtract(c);
            double dist = Math.max(1.0, d.length());
            Vec3d push = d.normalize().multiply(1.6 / dist).add(0, 1.2 / dist + 0.4, 0);
            b.addVelocity(push);
            b.velocityModified = true;
        }
    }
}
