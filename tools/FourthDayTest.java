package io.github.voiceoftimegit.misterx;

import io.github.voiceoftimegit.misterx.mixin.ChatAccess;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.clock.WorldClocks;

public class FourthDayTest implements FabricClientGameTest {
    private ClientGameTestContext c;
    private TestServerContext server;

    private void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        System.out.println("HOSPITAL_OK " + name);
    }

    private void time(long tick) {
        server.runOnServer(s -> s.clockManager().setTotalTicks(s.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow(), tick));
        c.waitTicks(6);
    }

    private boolean chat(Minecraft mc, String text) {
        return ((ChatAccess)mc.gui.hud.getChat()).misterx$messages().stream()
            .anyMatch(line -> line.content().getString().contains(text));
    }
    private BlockPos door;
    private void visit(int x,int z,float yaw) {
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            p.teleportTo(s.overworld(),door.getX()+x+.5,door.getY(),door.getZ()+z+.5,java.util.Set.of(),yaw,10,true);
        });
        c.waitTicks(30);
    }
    private void click(BlockPos pos) {
        c.runOnClient(mc->mc.gameMode.useItemOn(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND,
            new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                net.minecraft.core.Direction.UP,pos,false)));
        c.waitTicks(6);
    }
    private net.minecraft.nbt.CompoundTag data() {
        return server.computeOnServer(s->s.getCommandStorage().get(FourthDay.KEY).copy());
    }
    private void approach(BlockPos pos) {
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            boolean exit=pos.equals(door.offset(MemoryRooms.EXIT));
            p.teleportTo(s.overworld(),pos.getX()+.5,door.getY(),pos.getZ()+(exit?3.5:-1.5),java.util.Set.of(),exit?180:0,18,true);
        });
        c.waitTicks(15);
        click(pos);
    }
    private void select(int dx,int dy) {
        c.runOnClient(mc->{
            var gui=(FourthScreen)mc.gui.screen();
            gui.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(gui.width/2+dx,gui.height/2+dy,
                new net.minecraft.client.input.MouseButtonInfo(1,0)),false);
        });
        c.waitTicks(10);
    }
    private void rate(float rate,boolean paused) {
        server.runOnServer(s->{
            var clock=s.clockManager().getInstance(s.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow());
            check(clock.rate()==rate && clock.isPaused()==paused,"rate "+clock.rate()+" paused "+clock.isPaused());
        });
    }
    public void runTest(ClientGameTestContext context) {
        c=context;
        try(var world=c.worldBuilder().create()) {
            server=world.getServer();
            door=server.computeOnServer(s->Hospital.entrance(s).orElseThrow());
            String id=c.computeOnClient(mc->mc.player.getUUID().toString());
            visit(0,4,0);
            if ("1".equals(System.getenv("PORTRAIT_ONLY"))) {
                time(90000); c.waitTicks(50);
                door=BlockPos.of(data().getLongOr("school",0));
                for(var f:MemoryRooms.STOPS) approach(door.offset(f));
                approach(door.offset(MemoryRooms.EXIT));
                c.waitTicks(100);
                c.runOnClient(mc->mc.options.chatOpacity().set(0.0));
                c.waitTicks(5);
                System.out.println(c.takeScreenshot("portrait"));
                check(true,"tour"); return;
            }
            time(72000);
            rate(.4f,false);
            time(73500);
            time(75000);
            c.waitTicks(35);
            check(data().contains("lab"),"lab");
            server.runOnServer(s->{
                var box=(net.minecraft.world.Container)s.overworld().getBlockEntity(BlockPos.of(s.getCommandStorage().get(FourthDay.KEY).getLongOr("gift/"+id,0)));
                check(box!=null && box.getItem(16).is(Archive.KEY),"package");
                for (int i:new int[]{16,12}) s.overworld().players().getFirst().addItem(box.getItem(i).copy());
            });
            time(76000);
            var entrance=door;
            door=door.below(6);
            approach(entrance.offset(MemoryRooms.LIFT));
            check(data().contains("lab/"+id),"lift");
            door=BlockPos.of(data().getLongOr("lab",0));
            c.waitTicks(50);
            System.out.println(c.takeScreenshot("B07"));
            approach(door.offset(MemoryRooms.RADIO));
            check(data().contains("played"),"audio");
            for(var f:MemoryRooms.FILES) {
                approach(door.offset(f));
                c.runOnClient(mc->{
                    Reader file=(Reader)mc.gui.screen();
                    for(int j=1;j<file.pages();j++) file.mouseScrolled(0,0,0,-1);
                });
                if (f.equals(MemoryRooms.FILES[3])) { c.waitTicks(5); System.out.println(c.takeScreenshot("sketch")); }
                c.runOnClient(mc->{
                    Reader file=(Reader)mc.gui.screen();
                    file.onClose();
                });
                c.waitTicks(6);
            }
            check(server.computeOnServer(s->(s.getCommandStorage().get(Archive.id("archive")).getIntOr("read",0)&30720)==30720),"files");
            time(80000);
            approach(door.offset(MemoryRooms.BOARD));
            System.out.println(c.takeScreenshot("mate"));
            select(50,-46);
            check(data().contains("won"),"memory");
            time(82000);
            c.waitTicks(38);
            System.out.println(c.takeScreenshot("alarm"));
            c.waitTicks(22);
            approach(door.offset(MemoryRooms.EXIT));
            check(!data().contains("lab/"+id),"escape");
            time(84000);
            rate(.5f,false);
            time(85000);
            time(86500);
            c.waitTicks(35);
            System.out.println(c.takeScreenshot("control"));
            c.waitTicks(125);
            check(data().contains("resisted/"+id),"control");
            time(88000);
            c.waitTicks(35);
            time(90000);
            c.waitTicks(65);
            rate(.5f,true);
            door=BlockPos.of(data().getLongOr("school",0));
            System.out.println(c.takeScreenshot("school"));
            for(var f:MemoryRooms.STOPS) approach(door.offset(f));
            check(data().contains("escape"),"school key");
            approach(door.offset(MemoryRooms.EXIT));
            check(data().contains("talk/"+id),"boy");
            c.waitTicks(105);
            System.out.println(c.takeScreenshot("boy"));
            c.waitTicks(110);
            System.out.println(c.takeScreenshot("dialog"));
            select(0,-8);
            check(data().getIntOr("trust/"+id,0)==1 && data().contains("done"),"choice");
            rate(.25f,false);
            time(94000);
            c.waitTicks(203);
            System.out.println(c.takeScreenshot("transfer"));
            c.waitTicks(68);
            c.runOnClient(mc->check(chat(mc,"НЕ ЧІПАТИ"),"transfer"));
            time(95500);
            time(96000);
            rate(1,false);
            c.waitTicks(40);
            System.out.println(c.takeScreenshot("fifth"));
            check(true,"tour");
        }
    }
}
