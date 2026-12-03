package com.example.neonwater;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Honey: very sticky, long-lasting coating that drips, strongly slows movement
 * (including jumps), and only washes off slowly in water.
 */
final class HoneyPhysics {
    private static final int COAT_TICKS = 600;
    private final Map<UUID, Integer> coated = new HashMap<>();

    void entity(ServerWorld w, Entity e) {
        if (!(e instanceof LivingEntity) && !(e instanceof ItemEntity)) return;
        UUID id = e.getUuid();

        if (SlimePhysics.touchingBlock(w, e, Blocks.HONEY_BLOCK)) {
            if (!coated.containsKey(id)) {
                w.spawnParticles(ParticleTypes.LANDING_HONEY, e.getX(), e.getY() + 0.3, e.getZ(), 8, 0.3, 0.2, 0.3, 0.0);
            }
            coated.put(id, COAT_TICKS);
        }
        Integer ticks = coated.get(id);
        if (ticks == null) return;

        Vec3d v = e.getVelocity();
        // Thick drag; upward motion (jumping) is damped extra
        double dy = (v.y > 0 && !e.isTouchingWater()) ? v.y * 0.88 : v.y;
        double h = e.isOnGround() ? 0.8 : 0.93;
        e.setVelocity(v.x * h, dy, v.z * h);
        e.velocityModified = true;

        // Dripping strands
        if (w.random.nextInt(8) == 0) {
            w.spawnParticles(ParticleTypes.DRIPPING_HONEY, e.getX(), e.getY() + e.getHeight() * 0.6, e.getZ(), 1, 0.25, 0.2, 0.25, 0.0);
        }
        if (w.random.nextInt(25) == 0) {
            w.spawnParticles(ParticleTypes.FALLING_HONEY, e.getX(), e.getY() + e.getHeight() * 0.5, e.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
        }

        // Honey dissolves slowly in water (about 7 seconds), unlike slime
        int decay = e.isTouchingWater() ? 4 : 1;
        if (ticks - decay <= 0) coated.remove(id); else coated.put(id, ticks - decay);
    }

    void prune(Set<UUID> alive) { coated.keySet().retainAll(alive); }
}
