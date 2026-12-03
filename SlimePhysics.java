package com.example.neonwater;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Slime: splats on impact, coats whatever touches it (sticky + dripping),
 * and washes off quickly in water.
 */
final class SlimePhysics {
    private static final int COAT_TICKS = 300;
    private final Map<UUID, Integer> coated = new HashMap<>();
    private final Map<UUID, Double> prevVy = new HashMap<>();

    static boolean touchingBlock(ServerWorld w, Entity e, net.minecraft.block.Block block) {
        BlockPos p = e.getBlockPos();
        return w.getBlockState(p).isOf(block) || w.getBlockState(p.down()).isOf(block)
            || w.getBlockState(p.north()).isOf(block) || w.getBlockState(p.south()).isOf(block)
            || w.getBlockState(p.east()).isOf(block) || w.getBlockState(p.west()).isOf(block);
    }

    void entity(ServerWorld w, Entity e) {
        if (!(e instanceof LivingEntity) && !(e instanceof ItemEntity)) return;
        UUID id = e.getUuid();
        double vy = e.getVelocity().y;
        double last = prevVy.getOrDefault(id, 0.0);
        prevVy.put(id, vy);

        boolean touching = touchingBlock(w, e, Blocks.SLIME_BLOCK);
        if (touching) {
            // Impact splat: was falling fast, now bounced/stopped
            if (last < -0.3 && vy >= -0.05) {
                int n = (int) Math.min(40, 6 + Math.abs(last) * 25);
                w.spawnParticles(ParticleTypes.ITEM_SLIME, e.getX(), e.getY() + 0.1, e.getZ(), n, 0.4, 0.05, 0.4, 0.15);
            }
            coated.put(id, COAT_TICKS);
        }

        Integer ticks = coated.get(id);
        if (ticks == null) return;

        if (e.isTouchingWater()) {
            // Wash-off: green cloud, bubbles, coating gone
            w.spawnParticles(ParticleTypes.ITEM_SLIME, e.getX(), e.getY() + 0.5, e.getZ(), 12, 0.4, 0.4, 0.4, 0.05);
            w.spawnParticles(ParticleTypes.BUBBLE, e.getX(), e.getY() + 0.5, e.getZ(), 6, 0.4, 0.4, 0.4, 0.05);
            coated.remove(id);
            return;
        }

        // Sticky: drag horizontal movement on the ground
        if (e.isOnGround()) {
            Vec3d v = e.getVelocity();
            e.setVelocity(v.x * 0.9, v.y, v.z * 0.9);
            e.velocityModified = true;
        }
        // Fast movement flings slime off faster
        int decay = e.getVelocity().horizontalLength() > 0.25 ? 4 : 1;
        if (w.random.nextInt(6) == 0) {
            w.spawnParticles(ParticleTypes.ITEM_SLIME, e.getX(), e.getY() + e.getHeight() * 0.5, e.getZ(), 1, 0.25, 0.3, 0.25, 0.0);
        }
        if (ticks - decay <= 0) coated.remove(id); else coated.put(id, ticks - decay);
    }

    void prune(Set<UUID> alive) { coated.keySet().retainAll(alive); prevVy.keySet().retainAll(alive); }
}
