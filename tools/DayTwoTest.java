package io.github.voiceoftimegit.misterx;

import io.github.voiceoftimegit.misterx.mixin.ChatAccess;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.clock.WorldClocks;

public class DayTwoTest implements FabricClientGameTest {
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
        check(server.computeOnServer(s->s.getCommandStorage().get(Archive.id("second_day")).getBooleanOr(key,false)),key);
    }
    public void runTest(ClientGameTestContext context) {
        c=context;
        try (var world=c.worldBuilder().create()) {
            server=world.getServer();
            door=server.computeOnServer(s->Hospital.entrance(s).orElseThrow());
            time(24000);
            c.waitTicks(105);
            c.runOnClient(mc->check(chat(mc,"Добре..."),"morning reply"));
            time(26000);
            flag("signal");
            time(27000);
            flag("photo");
            server.runOnServer(s->s.overworld().players().getFirst().setItemInHand(
                net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(Archive.PHOTO)));
            c.waitTicks(12);
            c.runOnClient(mc->mc.gameMode.useItem(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND));
            c.waitTicks(5);
            System.out.println(c.takeScreenshot("photo"));
            c.runOnClient(mc->{
                check(mc.gui.screen() instanceof ClueScreen,"photo gui");
                mc.gui.screen().mouseClicked(new net.minecraft.client.input.MouseButtonEvent(120,120,
                    new net.minecraft.client.input.MouseButtonInfo(1,0)),false);
            });
            c.waitTicks(4);
            System.out.println(c.takeScreenshot("back"));
            c.runOnClient(mc->mc.gui.screen().onClose());
            c.waitTicks(32);
            flag("seen");
            System.out.println(c.takeScreenshot("guide"));
            server.runOnServer(s->s.overworld().players().getFirst().setItemInHand(
                net.minecraft.world.InteractionHand.MAIN_HAND,net.minecraft.world.item.ItemStack.EMPTY));
            visit(0,-7,0);
            flag("found");
            visit(-8,19,90);
            flag("chess");
            click(door.offset(-11,0,19));
            System.out.println(c.takeScreenshot("chess"));
            c.runOnClient(mc->{
                var gui=mc.gui.screen();
                check(gui instanceof ClueScreen,"chess gui");
                gui.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(gui.width/2-40,gui.height/2+12,
                    new net.minecraft.client.input.MouseButtonInfo(1,0)),false);
            });
            c.waitTicks(10);
            flag("yes");
            time(36000);
            flag("evening");
            c.waitTicks(66);
            visit(-7,4,90);
            time(38000);
            System.out.println(c.takeScreenshot("phone"));
            click(door.offset(-10,1,4));
            flag("call");
            c.waitTicks(315);
            c.runOnClient(mc->check(chat(mc,"...змусити."),"phone ending"));
            visit(0,4,0);
            time(40000);
            flag("father");
            System.out.println(c.takeScreenshot("father"));
            c.waitTicks(65);
            time(42000);
            c.waitTicks(163);
            System.out.println(c.takeScreenshot("voices"));
            c.runOnClient(mc->{
                for (var voice:Voice.values()) {
                    check(((ChatAccess)mc.gui.hud.getChat()).misterx$messages().stream()
                        .anyMatch(m->m.content().getStyle().getColor()!=null &&
                          m.content().getStyle().getColor().getValue()==voice.color),"color "+voice);
                }
                check(chat(mc,"ЗАМОВКНИ."),"midnight");
            });
            var sounds=new java.util.concurrent.CopyOnWriteArrayList<String>();
            c.runOnClient(mc->mc.getSoundManager().addListener((sound,event,range,relative)->
                sounds.add(sound.getIdentifier().toString())));
            time(42800);
            System.out.println(c.takeScreenshot("peek"));
            flag("peek");
            time(43000);
            c.waitTicks(33);
            System.out.println(c.takeScreenshot("lunge"));
            c.waitTicks(80);
            flag("lunge");
            for (String sound:java.util.List.of("scratch","gasp"))
                check(java.util.Collections.frequency(sounds,"misterx:"+sound)==1,sound);
            flag("caught");
            time(45000);
            flag("sorry");
            time(48000);
            c.runOnClient(mc->mc.player.connection.sendCommand("misterx voices"));
            c.waitTicks(8);
            c.runOnClient(mc->check(((ChatAccess)mc.gui.hud.getChat()).misterx$messages().getFirst().content().getString().contains("Дивись мені в очі."),"voices preview"));
            flag("dawn");
            check(true,"tour");
        }
    }
}
