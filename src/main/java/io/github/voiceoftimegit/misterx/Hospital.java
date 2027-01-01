package io.github.voiceoftimegit.misterx;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.BlockTags;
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

    private record Search(ArrayDeque<Site> sites, boolean repair) {}
    private static final IdentityHashMap<MinecraftServer,Search> searches = new IdentityHashMap<>();

    static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(Hospital::generate);
        ServerLifecycleEvents.SERVER_STOPPED.register(searches::remove);
        ServerTickEvents.END_SERVER_TICK.register(Hospital::advance);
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
        if (level.getGameTime() != 0 || entrance(server).isPresent()) return;
        start(server,false);
    }

    static String status(MinecraftServer server) {
        return entrance(server).map(pos -> "Вхід до лікарні (Верхній світ): "+pos.toShortString())
            .orElseGet(() -> searches.containsKey(server) ? "Триває пошук місця для лікарні..."
                : "Лікарню не знайдено. Для відновлення власник світу або оператор може виконати /misterx hospital repair");
    }

    static void repair(MinecraftServer server,ServerPlayer player) {
        if (!server.isSingleplayerOwner(player.nameAndId()) &&
            !player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            player.sendSystemMessage(Component.literal("Відновлення доступне власнику світу або оператору."));
            return;
        }
        if (entrance(server).isEmpty() && !searches.containsKey(server)) start(server,true);
        player.sendSystemMessage(Component.literal(status(server)));
    }

    private static void start(MinecraftServer server,boolean repair) {
        var level=server.overworld();
        BlockPos spawn=level.getRespawnData().pos();
        var queue=new ArrayDeque<Site>();
        for (int radius:new int[]{250,320,420,560}) {
            var ring=new ArrayList<Site>();
            for (int i=0;i<16;i++) {
                double angle=(i+(radius==250?0:.5))*Math.PI/8;
                ring.add(sample(level,spawn.getX()+(int)Math.round(radius*Math.sin(angle)),
                    spawn.getZ()+(int)Math.round(radius*Math.cos(angle))));
            }
            ring.sort(Comparator.comparingInt(Site::score));
            queue.addAll(ring);
        }
        searches.put(server,new Search(queue,repair));
        if (!repair) advance(server);
    }

    // At most one candidate per tick, so a difficult seed does not load every ring at startup.
    private static void advance(MinecraftServer server) {
        var search=searches.get(server);
        if (search==null) return;
        if (entrance(server).isPresent()) {
            searches.remove(server);
            return;
        }
        var level=server.overworld();
        var site=search.sites().removeFirst();
        BlockPos origin=check(level,site,search.repair());
        if (origin==null && !search.sites().isEmpty()) return;
        searches.remove(server);
        String message;
        if (origin==null) {
            message="Не знайдено придатного місця для лікарні в радіусі 560 блоків.";
            MisterX.LOGGER.warn("No safe hospital site near {}",level.getRespawnData().pos());
        } else {
            new HospitalBuilding(level,origin).build();
            var record=new CompoundTag();
            record.putLong("entrance",origin.above().asLong());
            server.getCommandStorage().set(KEY,record);
            MisterX.LOGGER.info("Hospital entrance {}",origin.above());
            message=status(server);
        }
        if (search.repair() || origin==null)
            for (var player:server.getPlayerList().getPlayers()) player.sendSystemMessage(Component.literal(message));
    }

    static int terrain(ServerLevel level,int x,int z) {
        int y=level.getHeight(Heightmap.Types.OCEAN_FLOOR,x,z)-1;
        while (y>level.getMinY()) {
            var block=level.getBlockState(new BlockPos(x,y,z));
            if (!block.isAir() && !block.is(BlockTags.LOGS) && !block.is(BlockTags.LEAVES)
                    && !block.canBeReplaced()) break;
            y--;
        }
        return y;
    }

    private static BlockPos check(ServerLevel level, Site site, boolean repair) {
        int x = site.x(), z = site.z();
        if (!level.getWorldBorder().isWithinBounds(new BlockPos(x-20,0,z-12))
                || !level.getWorldBorder().isWithinBounds(new BlockPos(x+20,0,z+26))) return null;
        // Level.getHeight returns minY for an unloaded column. Load the approach first.
        level.getChunk(x >> 4, (z-8) >> 4);
        int ground = terrain(level,x,z-8);
        int floor = Math.max(ground+2, level.getMinY()+7);
        if (floor+19 > level.getMaxY() || floor-ground>8) return null;
        for (int cx=(x-20)>>4; cx<=(x+20)>>4; cx++) {
            for (int cz=(z-12)>>4; cz<=(z+26)>>4; cz++) {
                var chunk = level.getChunk(cx,cz);
                if (repair && chunk.getInhabitedTime()>0) return null;
                for (var start : level.structureManager().startsForStructure(cx, cz, structure -> true)) {
                    if (start.getBoundingBox().intersects(x-20,floor-18,z-12,x+20,floor+18,z+26)) return null;
                }
                for (BlockPos pos : chunk.getBlockEntitiesPos()) {
                    if (Math.abs(pos.getX()-x)<=20 && pos.getZ()>=z-12 && pos.getZ()<=z+26
                            && pos.getY()>=floor-18) return null;
                }
            }
        }
        for (int dx=-20; dx<=20; dx+=4) {
            for (int dz=-12; dz<=26; dz+=2) {
                int y = terrain(level,x+dx,z+dz);
                if (Math.abs(y-ground)>8 || y <= level.getMinY()
                    || !level.getFluidState(new BlockPos(x+dx,y+4,z+dz)).isEmpty()) return null;
            }
        }
        return new BlockPos(x, floor, z);
    }
}
