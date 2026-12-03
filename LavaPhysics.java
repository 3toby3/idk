package com.example.neonwater;

import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Lava feels thick and heavy, spits embers, and boils violently where it meets water. */
final class LavaPhysics {
    private final Set<UUID> inLava = new HashSet<>();

    void entity(ServerWorld w, Entity e) {
        if (!e.isInLava()) { inLava.remove(e.getUuid()); return; }

        // Syrupy drag on top of vanilla's lava slowdown
        Vec3d v = e.getVelocity();
        e.setVelocity(v.x * 0.85, v.y * 0.92, v.z * 0.85);
        e.velocityModified = true;

        if (inLava.add(e.getUuid())) {
            double speed = Math.abs(v.y) + v.horizontalLength();
            int n = (int) Math.min(50, 8 + speed * 30);
            w.spawnParticles(ParticleTypes.LAVA, e.getX(), e.getY() + 0.5, e.getZ(), n, 0.3, 0.2, 0.3, 0.4);
            w.spawnParticles(ParticleTypes.FLAME, e.getX(), e.getY() + 0.5, e.getZ(), n / 2, 0.3, 0.2, 0.3, 0.1);
            w.playSound(null, e.getBlockPos(), SoundEvents.BLOCK_LAVA_POP, SoundCategory.BLOCKS, 0.6f, 0.7f);
        }
        if (w.random.nextInt(6) == 0) {
            w.spawnParticles(ParticleTypes.LAVA, e.getX(), e.getY() + 0.8, e.getZ(), 1, 0.3, 0.1, 0.3, 0.0);
        }
    }

    /** Ambient effects near players: steam/boil where lava meets water, shimmer over open lava. */
    void ambient(ServerWorld w) {
        if (w.getTime() % 5 != 0) return;
        for (ServerPlayerEntity p : w.getPlayers()) {
            BlockPos o = p.getBlockPos();
            for (int i = 0; i < 20; i++) {
                BlockPos pos = o.add(w.random.nextInt(25) - 12, w.random.nextInt(13) - 6, w.random.nextInt(25) - 12);
                if (!w.getFluidState(pos).isIn(FluidTags.LAVA)) continue;
                BlockPos up = pos.up();
                if (w.getFluidState(up).isIn(FluidTags.WATER)) {
                    // Lava under water: violent boil + steam
                    w.spawnParticles(ParticleTypes.BUBBLE, up.getX() + 0.5, up.getY() + 0.3, up.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.15);
                    w.spawnParticles(ParticleTypes.CLOUD, up.getX() + 0.5, up.getY() + 0.5, up.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.05);
                    if (w.random.nextInt(8) == 0)
                        w.playSound(null, up, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 0.3f, 1.2f);
                } else if (w.isAir(up)) {
                    w.spawnParticles(ParticleTypes.SMOKE, up.getX() + 0.5, up.getY() + 0.1, up.getZ() + 0.5, 1, 0.3, 0.05, 0.3, 0.01);
                    if (w.isRaining() && w.isSkyVisible(up)) {
                        w.spawnParticles(ParticleTypes.LARGE_SMOKE, up.getX() + 0.5, up.getY() + 0.3, up.getZ() + 0.5, 2, 0.3, 0.2, 0.3, 0.02);
                    }
                }
            }
        }
    }

    void prune(Set<UUID> alive) { inLava.retainAll(alive); }
}
