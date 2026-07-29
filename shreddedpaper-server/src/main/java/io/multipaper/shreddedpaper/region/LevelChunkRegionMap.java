package io.multipaper.shreddedpaper.region;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import io.multipaper.shreddedpaper.threading.ShreddedPaperRegionLocker;
import io.multipaper.shreddedpaper.util.SimpleStampedLock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.slf4j.Logger;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

public class LevelChunkRegionMap {

    private static final Logger LOGGER = LogUtils.getClassLogger();

    private final ServerLevel level;
    private final SimpleStampedLock regionsLock = new SimpleStampedLock();
    private final Long2ObjectOpenHashMap<LevelChunkRegion> regions = new Long2ObjectOpenHashMap<>(2048, 0.5f);
    private volatile LevelChunkRegion[] regionsSnapshot = new LevelChunkRegion[0];

    public LevelChunkRegionMap(ServerLevel level) {
        this.level = level;
    }

    public LevelChunkRegion getOrCreate(RegionPos regionPos) {
        LevelChunkRegion levelChunkRegion = get(regionPos);

        if (levelChunkRegion != null) {
            levelChunkRegion.resetRemovalCounter();
            return levelChunkRegion;
        }

        return regionsLock.write(() -> {
            LevelChunkRegion region = regions.computeIfAbsent(regionPos.longKey, k -> new LevelChunkRegion(level, regionPos));
            region.resetRemovalCounter();
            refreshSnapshot();
            return region;
        });
    }

    public LevelChunkRegion get(RegionPos regionPos) {
        return regionsLock.optimisticRead(() -> regions.get(regionPos.longKey));
    }

    public void remove(RegionPos regionPos) {
        regionsLock.write(() -> {
            LevelChunkRegion region = regions.remove(regionPos.longKey);
            if (!region.isEmpty()) {
                // Guess this region has been modified by another thread, re-add it
                regions.put(regionPos.longKey, region);
            }
            refreshSnapshot();
        });
    }

    public void addTickingChunk(LevelChunk levelChunk) {
        getOrCreate(RegionPos.forChunk(levelChunk.getPos())).add(levelChunk);
    }

    public void removeTickingChunk(LevelChunk levelChunk) {
        getOrCreate(RegionPos.forChunk(levelChunk.getPos())).remove(levelChunk);
    }

    public void forEach(Consumer<LevelChunkRegion> consumer) {
        // Iterate the lock-free snapshot: forEach is called on every ServerChunkCache
        // MainThreadExecutor.pollTask while the server thread waits on a chunk, so it must not
        // allocate a copy or spin on the regions lock. The snapshot is refreshed under the write
        // lock whenever the regions map changes.
        for (LevelChunkRegion region : regionsSnapshot) {
            consumer.accept(region);
        }
    }

    // Must be called while holding the regions write lock
    private void refreshSnapshot() {
        this.regionsSnapshot = regions.values().toArray(new LevelChunkRegion[0]);
    }

    public void addTickingEntity(Entity entity) {
        if (entity.previousTickingChunkPosRegion != null) {
            throw new IllegalStateException("Entity has already been added to a ticking list " + entity);
        }

        entity.previousTickingChunkPosRegion = entity.chunkPosition();
        getOrCreate(RegionPos.forChunk(entity.chunkPosition())).addTickingEntity(entity);
    }

    public void removeTickingEntity(Entity entity) {
        if (entity.previousTickingChunkPosRegion == null) {
            throw new IllegalStateException("Entity has not been added to a ticking list " + entity);
        }

        getOrCreate(RegionPos.forChunk(entity.previousTickingChunkPosRegion)).removeTickingEntity(entity);
        entity.previousTickingChunkPosRegion = null;
    }

    public void moveTickingEntity(Entity entity) {
        if (entity.previousTickingChunkPosRegion == null) {
            // Not ticking, ignore
            return;
        }

        ChunkPos newChunkPos = entity.chunkPosition();
        RegionPos fromRegion = RegionPos.forChunk(entity.previousTickingChunkPosRegion);
        RegionPos toRegion = RegionPos.forChunk(newChunkPos);

        if (!fromRegion.equals(toRegion)) {
            entity.previousTickingChunkPosRegion = newChunkPos;
            getOrCreate(fromRegion).removeTickingEntity(entity);
            getOrCreate(toRegion).addTickingEntity(entity);
        }
    }

    public void addTrackedEntity(Entity entity) {
        if (entity.previousTrackedChunkPosRegion != null) {
            throw new IllegalStateException("Entity is already tracked " + entity);
        }

        entity.previousTrackedChunkPosRegion = entity.chunkPosition();
        getOrCreate(RegionPos.forChunk(entity.chunkPosition())).addTrackedEntity(entity);

        if (entity instanceof Mob mob) {
            getOrCreate(RegionPos.forChunk(entity.chunkPosition())).addNavigationMob(mob);
        }
    }

    public void removeTrackedEntity(Entity entity) {
        if (entity.previousTrackedChunkPosRegion == null) {
            throw new IllegalStateException("Entity is not being tracked " + entity);
        }

        if (entity instanceof Mob mob) {
            getOrCreate(RegionPos.forChunk(entity.chunkPosition())).removeNavigationMob(mob);
        }

        getOrCreate(RegionPos.forChunk(entity.previousTrackedChunkPosRegion)).removeTrackedEntity(entity);
        entity.previousTrackedChunkPosRegion = null;
    }

    public void moveTrackedEntity(Entity entity) {
        if (entity.previousTrackedChunkPosRegion == null) {
            // Not tracked, ignore
            return;
        }

        ChunkPos newChunkPos = entity.chunkPosition();
        RegionPos fromRegion = RegionPos.forChunk(entity.previousTrackedChunkPosRegion);
        RegionPos toRegion = RegionPos.forChunk(newChunkPos);

        if (!fromRegion.equals(toRegion)) {
            entity.previousTrackedChunkPosRegion = newChunkPos;
            getOrCreate(fromRegion).removeTrackedEntity(entity);
            getOrCreate(toRegion).addTrackedEntity(entity);

            if (entity instanceof Mob mob) {
                getOrCreate(fromRegion).removeNavigationMob(mob);
                getOrCreate(toRegion).addNavigationMob(mob);
            }
        }
    }

    /**
     * Schedule a task to run on the given region's thread at the beginning of the next tick
     */
    public void scheduleTask(RegionPos regionPos, Runnable task) {
        scheduleTask(regionPos, task, 0);
    }

    /**
     * Schedule a task to run on the given region's thread after a certain number of ticks
     */
    public void scheduleTask(RegionPos regionPos, Runnable task, long delayInTicks) {
        // getOrCreate returns without holding the map lock, so an empty region can be
        // concurrently removed (see _tickRegion's isEmpty() removal) between the lookup
        // and the add — the task then sits on an orphaned region object and never runs.
        // remove() re-adds a region that gained tasks before the removal, but it cannot
        // see an add that happens after; re-validate membership and retry into the live
        // region object. The orphaned copy is unreachable, so no task can run twice.
        while (true) {
            LevelChunkRegion region = getOrCreate(regionPos);
            region.scheduleTask(task, delayInTicks);
            if (get(regionPos) == region) {
                return;
            }
        }
    }

    /**
     * Execute a task on the given region's thread at the next given opportunity.
     * These tasks must <strong>NOT</strong> modify the chunk (blocks, entities, etc). These
     * tasks must be read-only. Eg loading a chunk, saving data, sending packets, etc.
     */
    public void execute(RegionPos regionPos, Runnable task) {
        // Same lookup/removal race as scheduleTask: re-validate membership after the add.
        while (true) {
            LevelChunkRegion region = getOrCreate(regionPos);
            region.getInternalTaskQueue().queueTask(task);
            if (get(regionPos) == region) {
                return;
            }
        }
    }

    /**
     * Executor that executes a task on the given region's thread at the next given opportunity.
     * These tasks must <strong>NOT</strong> modify the chunk (blocks, entities, etc). These
     * tasks must be read-only. Eg loading a chunk, saving data, sending packets, etc.
     */
    public Executor executorFor(RegionPos regionPos) {
        return runnable -> execute(regionPos, runnable);
    }

    public void addPlayer(ServerPlayer player) {
        player.previousChunkPosRegion = player.chunkPosition();
        getOrCreate(RegionPos.forChunk(player.chunkPosition())).addPlayer(player);
    }

    public void removePlayer(ServerPlayer player) {
        getOrCreate(RegionPos.forChunk(player.chunkPosition())).removePlayer(player);
    }

    public void movePlayer(ServerPlayer player) {
        RegionPos fromRegion = RegionPos.forChunk(player.previousChunkPosRegion);
        RegionPos toRegion = RegionPos.forChunk(player.chunkPosition());

        if (!fromRegion.equals(toRegion)) {
            player.previousChunkPosRegion = player.chunkPosition();
            getOrCreate(fromRegion).removePlayer(player);
            getOrCreate(toRegion).addPlayer(player);
        }
    }

    public void addBlockEvent(BlockEventData blockEvent) {
        getOrCreate(RegionPos.forBlockPos(blockEvent.pos())).addBlockEvent(blockEvent);
    }

    public void forEachRegionInBoundingBox(BoundingBox box, Consumer<LevelChunkRegion> consumer) {
        RegionPos minPos = RegionPos.forBlockPos(box.minX(), box.minZ(), box.minZ());
        RegionPos maxPos = RegionPos.forBlockPos(box.maxX(), box.maxZ(), box.maxZ());

        for (int x = minPos.x; x <= maxPos.x; x++) {
            for (int z = minPos.z; z <= maxPos.z; z++) {
                LevelChunkRegion region = get(new RegionPos(x, z));
                if (region != null) {
                    consumer.accept(region);
                }
            }
        }
    }

    public List<Mob> collectRelevantNavigatingMobs(RegionPos regionPos) {
        if (!level.chunkScheduler.getRegionLocker().hasLock(regionPos)) {
            // We care about the navigating mobs in at least this region, ensure it's locked
            throw new IllegalStateException("Collecting navigating mobs outside of region's thread");
        }

        ObjectArrayList<Mob> navigatingMobs = new ObjectArrayList<>();

        for (int x = -ShreddedPaperRegionLocker.REGION_LOCK_RADIUS; x <= ShreddedPaperRegionLocker.REGION_LOCK_RADIUS; x++) {
            for (int z = -ShreddedPaperRegionLocker.REGION_LOCK_RADIUS; z <= ShreddedPaperRegionLocker.REGION_LOCK_RADIUS; z++) {
                RegionPos i = new RegionPos(regionPos.x + x, regionPos.z + z);

                // Only collect mobs from regions that are locked - if it's not locked, it should be too far away to matter
                if (!level.chunkScheduler.getRegionLocker().hasLock(i)) continue;

                LevelChunkRegion region = get(i);
                if (region == null) continue;

                region.collectNavigatingMobs(navigatingMobs);
            }
        }

        return navigatingMobs;
    }
}
