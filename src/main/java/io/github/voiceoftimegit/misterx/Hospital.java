package io.github.voiceoftimegit.misterx;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

public final class Hospital {
    private static final Identifier KEY = Identifier.fromNamespaceAndPath("misterx", "hospital");

    static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(Hospital::generate);
    }

    public static Optional<BlockPos> entrance(MinecraftServer server) {
        var record = server.getCommandStorage().get(KEY);
        return record.contains("entrance") ? Optional.of(BlockPos.of(record.getLongOr("entrance", 0))) : Optional.empty();
    }

    private record Site(int x, int z, int score) {}

    // Score terrain from noise before loading full chunks. Coordinates refer to the entrance.
    private static Site sample(ServerLevel level, int x, int z) {
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        int low = level.getMaxY(), high = level.getMinY(), water = 0;
        for (int dx : new int[]{-18, 0, 18}) {
            for (int dz : new int[]{-8, 8, 24}) {
                int floor = generator.getFirstFreeHeight(x+dx, z+dz, Heightmap.Types.OCEAN_FLOOR_WG,
                    level, source.randomState());
                low = Math.min(low, floor);
                high = Math.max(high, floor);
                if (!level.isFlat()) water += Math.max(0, level.getSeaLevel()-floor);
            }
        }
        return new Site(x, z, high-low + water*3);
    }

    static void generate(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (!server.isSingleplayer() || level.getGameTime() != 0 || entrance(server).isPresent()) return;
        BlockPos spawn = level.getRespawnData().pos();
        var sites = new ArrayList<Site>();
        for (int i = 0; i < 16; i++) {
            double angle = i * Math.PI / 8;
            sites.add(sample(level, spawn.getX() + (int)Math.round(250*Math.sin(angle)),
                spawn.getZ() + (int)Math.round(250*Math.cos(angle))));
        }
        sites.sort(Comparator.comparingInt(Site::score));
        for (Site site : sites) {
            BlockPos origin = check(level, site);
            if (origin == null) continue;
            new HospitalBuilding(level, origin).build();
            var record = new CompoundTag();
            record.putLong("entrance", origin.above().asLong());
            server.getCommandStorage().set(KEY, record);
            MisterX.LOGGER.info("Hospital entrance {}", origin.above());
            return;
        }
        MisterX.LOGGER.warn("No safe hospital site near {}", spawn);
    }

    private static BlockPos check(ServerLevel level, Site site) {
        int x = site.x(), z = site.z();
        if (!level.getWorldBorder().isWithinBounds(new BlockPos(x-20,0,z-12))
                || !level.getWorldBorder().isWithinBounds(new BlockPos(x+20,0,z+26))) return null;
        // Level.getHeight returns minY for an unloaded column. Load the approach first.
        level.getChunk(x >> 4, (z-8) >> 4);
        int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z-8)-1;
        int floor = Math.max(ground+2, level.getMinY()+7);
        if (floor+19 > level.getMaxY() || floor-ground>8) return null;
        for (int cx=(x-20)>>4; cx<=(x+20)>>4; cx++) {
            for (int cz=(z-12)>>4; cz<=(z+26)>>4; cz++) {
                var chunk = level.getChunk(cx,cz);
                for (var start : level.structureManager().startsForStructure(cx, cz, structure -> true)) {
                    if (start.getBoundingBox().intersects(x-20,ground-10,z-12,x+20,floor+18,z+26)) return null;
                }
                for (BlockPos pos : chunk.getBlockEntitiesPos()) {
                    if (Math.abs(pos.getX()-x)<=20 && pos.getZ()>=z-12 && pos.getZ()<=z+26
                            && pos.getY()>=ground-10) return null;
                }
            }
        }
        for (int dx=-20; dx<=20; dx+=4) {
            for (int dz=-12; dz<=26; dz+=2) {
                int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR,x+dx,z+dz)-1;
                if (Math.abs(y-ground)>8 || y <= level.getMinY()
                    || level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x+dx,z+dz)>y+4) return null;
            }
        }
        return new BlockPos(x, floor, z);
    }
}
