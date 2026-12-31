package io.github.voiceoftimegit.misterx;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.GameType;
import java.util.Set;

public class HospitalTest implements FabricClientGameTest {
    private static void check(boolean pass, String label) {
        if (!pass) throw new AssertionError(label);
        System.out.println("HOSPITAL_OK " + label);
    }

    private void shot(ClientGameTestContext c, TestServerContext server, BlockPos door,
                      String name, int x, int y, int z, float yaw, float pitch) {
        server.runOnServer(s -> {
            var player = s.overworld().players().getFirst();
            player.setGameMode(GameType.SPECTATOR);
            player.teleportTo(s.overworld(), door.getX()+x+.5,door.getY()+y,door.getZ()+z+.5,
                Set.of(), yaw, pitch, true);
        });
        c.waitTicks(65);
        System.out.println(c.takeScreenshot(name));
    }

    public void runTest(ClientGameTestContext c) {
        try (var world = c.worldBuilder().setUseConsistentSettings(!Boolean.getBoolean("misterx.natural")).create()) {
            var server = world.getServer();
            var door = server.computeOnServer(s -> Hospital.entrance(s).orElseThrow());
            server.runOnServer(s -> {
                var level = s.overworld();
                var spawn = level.getRespawnData().pos();
                double distance = Math.hypot(door.getX()-spawn.getX(),door.getZ()-spawn.getZ());
                check(distance>248 && distance<252, "spawn distance");
                check(level.isEmptyBlock(door) && level.isEmptyBlock(door.above()),"entrance");
                check(level.getBlockState(door.offset(0,10,-2)).is(Blocks.SEA_LANTERN), "cross");
                check(level.getBlockState(door.offset(-12,6,20)).is(Blocks.DARK_OAK_PLANKS), "office desk");
                check(level.getBlockState(door.offset(-7,-6,14)).is(Blocks.LECTERN), "treatment lectern");
                check(level.getBlockState(door.offset(11,-6,18)).is(Blocks.IRON_BARS), "isolation bars");
                check(level.getBlockState(door.offset(-14,1,18)).is(Blocks.DYED_CANDLE.black()), "chess");
                check(level.getBlockState(door.offset(8,0,11)).is(Blocks.BED.white()), "ward");
                check(level.getBlockState(door.offset(-3,2,5)).is(Blocks.DARK_OAK_WALL_SIGN), "sign");
                System.out.println("FLAT_WORLD " + level.isFlat());
                for (int floor : new int[]{-6,0,6}) {
                    for (int side : new int[]{-4,4}) for (int z : new int[]{4,12,20}) {
                        var pos=door.offset(side,floor,z);
                        check(level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above()),"room "+pos);
                    }
                }
                for (int y : new int[]{-6,0}) for (int step=0;step<6;step++) {
                    var pos = door.offset(y==0?-2:2,y+step,16+step);
                    check(level.getBlockState(pos).is(Blocks.STONE_BRICK_STAIRS)
                        && level.isEmptyBlock(pos.above()) && level.isEmptyBlock(pos.above(2)), "flight "+pos);
                }
            });
            c.runOnClient(mc -> mc.player.connection.sendCommand("misterx hospital"));
            c.waitTicks(10);
            shot(c,server,door,"facade",-13,9,-31,-22,7);
            shot(c,server,door,"hall",0,0,1,0,0);
            shot(c,server,door,"office",-6,6,18,72,6);
            shot(c,server,door,"basement",6,-6,10,-75,5);
            shot(c,server,door,"ward",6,0,13,-102,5);
            shot(c,server,door,"theatre",-6,-6,10,75,7);
            shot(c,server,door,"chess",-7,0,17,63,8);
            check(true,"tour");
        }
    }
}
