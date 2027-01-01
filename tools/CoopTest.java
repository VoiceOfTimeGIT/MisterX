package io.github.voiceoftimegit.misterx;

import io.github.voiceoftimegit.misterx.mixin.ChatAccess;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.clock.WorldClocks;

public class CoopTest implements FabricClientGameTest {
    private final Path dir=Path.of(System.getenv("COOP_DIR"));

    private boolean chat(Minecraft mc,String text) {
        return mc.player!=null && ((ChatAccess)mc.gui.hud.getChat()).misterx$messages().stream()
            .anyMatch(m->m.content().getString().contains(text));
    }
    private void mark(String key) {
        try { Files.writeString(dir.resolve(key),"ok"); }
        catch (Exception e) { throw new RuntimeException(e); }
        System.out.println("COOP_OK "+key);
    }
    private void guest(ClientGameTestContext c) {
        c.waitFor(mc->Files.exists(dir.resolve("ready")),6000);
        String address="127.0.0.1:"+System.getenv("COOP_PORT");
        c.runOnClient(mc->ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString(address),
            new ServerData("Coop",address,ServerData.Type.LAN),false,null));
        c.waitFor(mc->mc.player!=null && mc.gui.screen()==null,2400);
        c.runOnClient(mc->mc.player.connection.sendCommand("misterx hospital"));
        c.waitFor(mc->chat(mc,"Вхід до лікарні"),400);
        mark("joined");
        c.waitFor(mc->chat(mc,"joined the game"),600);
        mark("first");
        c.waitFor(mc->chat(mc,"А ти будеш?"),1200);
        c.runOnClient(mc->SecondDay.answer("yes"));
        c.waitFor(mc->chat(mc,"Дякую..."),400);
        mark("choice");
        c.waitFor(mc->chat(mc,"ЗАМОВКНИ."),1200);
        System.out.println(c.takeScreenshot("guest"));
        mark("voices");
        c.waitFor(mc->Files.exists(dir.resolve("passed")),1800);
        c.runOnClient(mc->mc.disconnect(new TitleScreen(),false));
        c.waitFor(mc->mc.getConnection()==null,300);
        mark("finished");
    }

    public void runTest(ClientGameTestContext c) {
        if ("guest".equals(System.getenv("COOP_ROLE"))) { guest(c); return; }
        try (var world=c.worldBuilder().create()) {
            var server=world.getServer();
            server.runOnServer(s->{
                try {
                    // Test profiles are local only, in a temporary game with a loopback listener.
                    s.setUsesAuthentication(false);
                    s.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"),
                        Integer.parseInt(System.getenv("COOP_PORT")));
                } catch (Exception ex) { throw new RuntimeException(ex); }
            });
            mark("ready");
            c.waitFor(mc->Files.exists(dir.resolve("joined")),6000);
            var host=c.computeOnClient(mc->mc.player.getUUID());
            java.util.function.LongConsumer time=t->server.runOnServer(s->s.clockManager().setTotalTicks(
                s.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow(),t));
            time.accept(6000);
            c.waitFor(mc->chat(mc,"joined the game") && Files.exists(dir.resolve("first")),500);
            mark("both");
            server.runOnServer(s->{
                var door=Hospital.entrance(s).orElseThrow();
                for (var p:s.overworld().players()) if (!p.getUUID().equals(host))
                    p.teleportTo(door.getX()-8.5,door.getY(),door.getZ()+19.5);
            });
            time.accept(28000);
            c.waitFor(mc->chat(mc,"Дякую...") && Files.exists(dir.resolve("choice")),1800);
            server.runOnServer(s->{
                var state=s.getCommandStorage().get(Archive.id("second_day"));
                if (!state.getBooleanOr("yes",false) || s.overworld().players().size()!=2) throw new AssertionError();
                Campaign.answer(s,s.getPlayerList().getPlayer(host),"no");
                if (s.getCommandStorage().get(Archive.id("second_day")).getBooleanOr("no",false)) throw new AssertionError();
            });
            mark("shared");
            time.accept(42000);
            c.waitFor(mc->chat(mc,"ЗАМОВКНИ.") && Files.exists(dir.resolve("voices")),1800);
            System.out.println(c.takeScreenshot("host"));
            time.accept(43000);
            c.waitTicks(155);
            server.runOnServer(s->{
                var state=s.getCommandStorage().get(Archive.id("second_day"));
                for (var p:s.overworld().players()) {
                    if (state.getBooleanOr(Campaign.personal(s,p,"caught"),false)==p.getUUID().equals(host))
                        throw new AssertionError("chase scope");
                }
            });
            mark("passed");
            c.waitFor(mc->Files.exists(dir.resolve("finished")),600);
        }
    }
}
