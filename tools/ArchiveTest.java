package io.github.voiceoftimegit.misterx;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import java.util.Set;

public class ArchiveTest implements FabricClientGameTest {
    private static void check(boolean pass, String label) {
        if (!pass) throw new AssertionError(label);
        System.out.println("HOSPITAL_OK " + label);
    }

    public void runTest(ClientGameTestContext c) {
        try (var world = c.worldBuilder().setUseConsistentSettings(true).create()) {
            var server = world.getServer();
            var heard = new java.util.concurrent.CopyOnWriteArrayList<String>();
            c.runOnClient(mc -> mc.getSoundManager().addListener((sound,events,range,relative) -> heard.add(sound.getIdentifier().toString())));
            var door = server.computeOnServer(s -> Hospital.entrance(s).orElseThrow());
            server.runOnServer(s -> {
                var level = s.overworld();
                var locations = java.util.List.of(door.offset(-11,6,10),door.offset(-9,-6,6),door.offset(8,-6,2));
                int i = 0;
                for (var item : java.util.List.of(Archive.BOTTLE,Archive.STABILIZER,Archive.INJECTOR)) {
                    var barrel = (net.minecraft.world.Container)level.getBlockEntity(locations.get(i++));
                    check(barrel.countItem(item)==3,"stock "+item);
                }
                var grid = net.minecraft.world.item.crafting.CraftingInput.of(3,3,java.util.List.of(
                    net.minecraft.world.item.Items.REDSTONE, Archive.INJECTOR, net.minecraft.world.item.Items.REDSTONE,
                    net.minecraft.world.item.Items.GOLD_INGOT, Archive.STABILIZER, net.minecraft.world.item.Items.GOLD_INGOT,
                    net.minecraft.world.item.Items.GLASS, net.minecraft.world.item.Items.IRON_INGOT, net.minecraft.world.item.Items.GLASS
                ).stream().map(net.minecraft.world.item.ItemStack::new).toList());
                var recipe = s.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,grid,level).orElseThrow();
                check(recipe.value().assemble(grid).is(Archive.SERUM),"craft");
            });
            for (int n=0;n<=9;n++) {
                int i=n%9;
                BlockPos pos = i==8 ? door.offset(-8,-5,14) : door.offset(-12+i%2,7,19+i/2);
                if (i==0 || i==8) {
                    server.runOnServer(s -> {
                        var player = s.overworld().players().getFirst();
                        player.setGameMode(GameType.CREATIVE);
                        player.teleportTo(s.overworld(),door.getX()+(i==8?-5.5:-8.5),door.getY()+(i==8?-6:6),
                            door.getZ()+(i==8?14.5:20.5),Set.of(),90,23,true);
                    });
                    c.waitTicks(45);
                }
                if(n==0) System.out.println(c.takeScreenshot("desk"));
                c.runOnClient(mc -> {
                    check(mc.level.getBlockState(pos).is(Archive.FILES.get(i)),"file "+i);
                    mc.gameMode.useItemOn(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),net.minecraft.core.Direction.UP,pos,false));
                    check(mc.gui.screen() instanceof Reader,"opened "+i);
                });
                c.waitTicks(5);
                if (n==0 || n==7) System.out.println(c.takeScreenshot("case"+i));
                c.runOnClient(mc -> {
                    Reader screen = (Reader)mc.gui.screen();
                    for(int j=1;j<screen.pages();j++) screen.mouseScrolled(0,0,0,-1);
                });
                c.waitTicks(3);
                if (i==8) System.out.println(c.takeScreenshot("recipe"));
                c.runOnClient(mc -> ((Reader)mc.gui.screen()).onClose());
                c.waitTicks(9);
                server.runOnServer(s -> check(!Archive.markRead(s,i),"read "+i));
                if(i==6) {
                    System.out.println(c.takeScreenshot("blackout"));
                    c.waitTicks(60);
                }
                if(i==7) {
                    c.runOnClient(mc -> {
                        check(mc.level.getEntity(-10000) instanceof net.minecraft.world.entity.Display.BlockDisplay,"figure");
                        mc.player.setYRot(-90);
                        mc.player.setXRot(4);
                    });
                    c.waitTicks(5);
                    System.out.println(c.takeScreenshot("door"));
                }
            }
            check(java.util.Collections.frequency(heard,"misterx:fold")==10,"fold");
            check(java.util.Collections.frequency(heard,"misterx:unfold")>10,"unfold");
            for(int i : new int[]{1,2,3,4,5,6,9}) check(java.util.Collections.frequency(heard,"misterx:incident_"+i)==1,"sound "+i);
            check(true,"tour");
        }
    }
}
