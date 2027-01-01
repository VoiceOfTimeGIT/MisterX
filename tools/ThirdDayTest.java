package io.github.voiceoftimegit.misterx;

import io.github.voiceoftimegit.misterx.mixin.ChatAccess;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.clock.WorldClocks;

public class ThirdDayTest implements FabricClientGameTest {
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
    private void flag(String key) {
        check(server.computeOnServer(s->s.getCommandStorage().get(Archive.id("third_day")).getBooleanOr(key,false)),key);
    }
    private void alternate() {
        for (int i:new int[]{9,10}) {
            var pos=ThirdDay.file(door,i);
            server.runOnServer(s->s.overworld().players().getFirst().teleportTo(pos.getX()+.5,pos.getY()-1,pos.getZ()-1.5));
            c.waitTicks(24);
            click(pos);
            System.out.println(c.takeScreenshot("record"+i));
            c.runOnClient(mc->{
                var screen=(Reader)mc.gui.screen();
                for (int j=1;j<screen.pages();j++) screen.mouseScrolled(0,0,0,-1);
                screen.onClose();
            });
            c.waitTicks(12);
        }
        server.runOnServer(s->{
            check((s.getCommandStorage().get(Archive.id("archive")).getIntOr("read",0)&1536)==1536,"both records");
            s.overworld().players().getFirst().addItem(new net.minecraft.world.item.ItemStack(Archive.SERUM));
        });
        c.waitTicks(25);
        flag("serum");
        visit(0,4,0);
        time(61500);
        c.waitFor(mc->chat(mc,"Невихований"),800);
        c.runOnClient(mc->check(chat(mc,"ЦЕ НЕ Я"),"ignored door"));
        time(66000);
        c.runOnClient(mc->mc.player.setYRot(mc.player.getYRot()+120));
        c.waitTicks(100);
        server.runOnServer(s->{
            var data=s.getCommandStorage().get(ThirdDay.KEY);
            check(data.contains("eyes") && !data.contains("captive") && ThirdDay.infection(data,s.overworld().players().getFirst())==0,"averted gaze");
        });
        check(true,"tour");
    }
    public void runTest(ClientGameTestContext context) {
        c=context;
        try (var world=c.worldBuilder().create()) {
            server=world.getServer();
            door=server.computeOnServer(s->Hospital.entrance(s).orElseThrow());
            visit(0,4,0);
            time(48000);
            c.waitTicks(20);
            c.runOnClient(mc->check(chat(mc,"Ти вижив"),"morning"));
            flag("aged");
            if ("1".equals(System.getenv("ALTERNATE"))) {
                alternate();
                return;
            }
            server.runOnServer(s->{
                for (int i=9;i<=10;i++) check(s.overworld().getBlockState(ThirdDay.file(door,i)).is(Archive.FILES.get(i)),"file "+i);
                Archive.markRead(s,8);
            });
            c.waitTicks(30);
            System.out.println(c.takeScreenshot("supplies"));
            time(50000);
            c.waitTicks(12);
            System.out.println(c.takeScreenshot("lie"));
            time(52000);
            c.waitTicks(24);
            server.runOnServer(s->{
                var p=s.overworld().players().getFirst();
                var data=s.getCommandStorage().get(ThirdDay.KEY);
                var box=(net.minecraft.world.Container)s.overworld().getBlockEntity(BlockPos.of(data.getLongOr("gift/"+p.getUUID(),0)));
                check(box!=null && box.getItem(12).getCount()==2 && box.getItem(16).is(Archive.FAMILY),"gift");
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,box.getItem(16).copy());
            });
            c.waitTicks(10);
            c.runOnClient(mc->mc.gameMode.useItem(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND));
            c.waitTicks(10);
            c.runOnClient(mc->check(mc.gui.screen() instanceof FamilyPhoto,"portrait"));
            System.out.println(c.takeScreenshot("portrait"));
            c.waitTicks(120);
            System.out.println(c.takeScreenshot("look"));
            c.runOnClient(mc->mc.gui.screen().onClose());
            server.runOnServer(s->s.overworld().players().getFirst().setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(Archive.BOTTLE)));
            c.waitTicks(15);
            c.runOnClient(mc->mc.gameMode.useItem(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND));
            c.waitTicks(10);
            server.runOnServer(s->check(ThirdDay.infection(s.getCommandStorage().get(ThirdDay.KEY),s.overworld().players().getFirst())==25,"drink"));
            time(60000);
            flag("rain");
            var front=door.offset(0,0,6);
            server.runOnServer(s->{
                var block=net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState();
                s.overworld().setBlock(front,block,2);
                s.overworld().setBlock(front.above(),block.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER),2);
            });
            c.waitTicks(12);
            time(61500);
            c.waitTicks(45);
            click(front);
            c.waitTicks(20);
            server.runOnServer(s->{
                check(ThirdDay.infection(s.getCommandStorage().get(ThirdDay.KEY),s.overworld().players().getFirst())==40,"opened");
                s.overworld().setBlockAndUpdate(front,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            });
            flag("storm");
            time(63000);
            c.waitTicks(22);
            time(64500);
            c.waitTicks(40);
            System.out.println(c.takeScreenshot("mirror"));
            time(66000);
            c.waitTicks(20);
            System.out.println(c.takeScreenshot("eyes"));
            c.waitTicks(80);
            server.runOnServer(s->check(s.getCommandStorage().get(ThirdDay.KEY).contains("captive"),"captive"));
            click(door.offset(13,-6,19));
            c.waitTicks(15);
            server.runOnServer(s->check(!s.getCommandStorage().get(ThirdDay.KEY).contains("captive"),"escape"));
            visit(0,4,0);
            time(68000);
            c.waitTicks(172);
            System.out.println(c.takeScreenshot("family"));
            time(70000);
            c.waitTicks(130);
            System.out.println(c.takeScreenshot("carrier"));
            c.waitTicks(100);
            c.runOnClient(mc->check(chat(mc,"Твоє."),"finale"));
            time(71500);
            c.runOnClient(mc->check(chat(mc,"дві ночі"),"dawn"));
            time(72000);
            c.waitTicks(45);
            System.out.println(c.takeScreenshot("dawn"));
            check(true,"tour");
        }
    }
}
