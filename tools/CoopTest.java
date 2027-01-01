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
    private void earlierGuest(ClientGameTestContext c) {
        c.waitFor(mc->chat(mc,"joined the game"),600);
        mark("first");
        c.waitFor(mc->chat(mc,"А ти будеш?"),1200);
        c.runOnClient(mc->SecondDay.answer("yes"));
        c.waitFor(mc->chat(mc,"Дякую..."),400);
        mark("choice");
        c.waitFor(mc->chat(mc,"ЗАМОВКНИ."),1200);
        System.out.println(c.takeScreenshot("guest"));
        mark("voices");
        c.waitFor(mc->chat(mc,"Ти вижив"),3000);
        mark("third");
        c.waitFor(mc->chat(mc,"Твоє."),3000);
        mark("carrier");
        c.waitFor(mc->chat(mc,"своє ім’я"),1800);
        mark("day4");
        c.waitFor(mc->chat(mc,"НЕ ЧІПАТИ"),3000);
        mark("fourth");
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
        if (!"1".equals(System.getenv("FINALE_ONLY"))) earlierGuest(c);
        c.waitFor(mc->chat(mc,"завжди був друг"),1800);
        c.waitTicks(30);
        mark("arena");
        c.waitFor(mc->chat(mc,"Я просто хотів"),1200);
        mark("silent");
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
            if (!"1".equals(System.getenv("FINALE_ONLY"))) {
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
                time.accept(48000);
                c.waitFor(mc->chat(mc,"Ти вижив") && Files.exists(dir.resolve("third")),1800);
                server.runOnServer(s->{
                    for (var p:s.overworld().players()) {
                        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                        if (!p.getUUID().equals(host)) ThirdDay.change(s,p,70);
                    }
                });
                var front=server.computeOnServer(s->Hospital.entrance(s).orElseThrow().offset(0,0,6));
                server.runOnServer(s->{
                    for (var p:s.overworld().players()) p.teleportTo(front.getX()+.5,front.getY(),front.getZ()-2.5);
                    var block=net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState();
                    s.overworld().setBlock(front,block,2);
                    s.overworld().setBlock(front.above(),block.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER),2);
                });
                c.waitTicks(40);
                time.accept(61500);
                c.waitTicks(30);
                c.runOnClient(mc->mc.gameMode.useItemOn(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(front),
                        net.minecraft.core.Direction.UP,front,false)));
                c.waitTicks(25);
                server.runOnServer(s->{
                    var data=s.getCommandStorage().get(ThirdDay.KEY);
                    for (var p:s.overworld().players()) if (ThirdDay.infection(data,p)!=(host.equals(p.getUUID())?15:70))
                        throw new AssertionError("shared door affected wrong player");
                    s.overworld().setBlockAndUpdate(front,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                });
                mark("door");
                time.accept(64500);
                c.waitTicks(50);
                time.accept(66000);
                c.waitTicks(120);
                server.runOnServer(s->{
                    var data=s.getCommandStorage().get(ThirdDay.KEY);
                    if (!data.contains("captive")) throw new AssertionError("missing captive");
                    var tile=Hospital.entrance(s).orElseThrow().offset(13,-6,19);
                    for (var p:s.overworld().players()) if (!p.getUUID().toString().equals(data.getStringOr("captive",""))) {
                        p.teleportTo(tile.getX()+1.5,tile.getY(),tile.getZ()+1.5);
                        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(p,p.level(),
                            net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(
                                net.minecraft.world.phys.Vec3.atCenterOf(tile),net.minecraft.core.Direction.UP,tile,false));
                    }
                    if (s.getCommandStorage().get(ThirdDay.KEY).contains("captive")) throw new AssertionError("rescue");
                });
                mark("rescue");
                time.accept(70000);
                c.waitFor(mc->Files.exists(dir.resolve("carrier")),1800);
                c.runOnClient(mc->{ if (chat(mc,"Твоє.")) throw new AssertionError("two carriers"); });
                server.runOnServer(s->{
                    var data=s.getCommandStorage().get(ThirdDay.KEY);
                    if (host.toString().equals(data.getStringOr("carrier",""))) throw new AssertionError("selection");
                });
                time.accept(72000);
                c.waitFor(mc->Files.exists(dir.resolve("day4")),1200);
                time.accept(83999);
                c.waitTicks(25);
                server.runOnServer(s->{
                    var clock=s.clockManager().getInstance(s.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow());
                    if (!clock.isPaused()) throw new AssertionError("B07 extension");
                });
                time.accept(86500);
                c.runOnClient(mc->mc.options.keyShift.setDown(true));
                for(int i=0;i<60 && !server.computeOnServer(s->s.getCommandStorage().get(FourthDay.KEY).contains("resisted/"+host));i++) c.waitTicks(10);
                c.runOnClient(mc->mc.options.keyShift.setDown(false));
                server.runOnServer(s->{
                    var d=s.getCommandStorage().get(FourthDay.KEY);
                    var data=s.getCommandStorage().get(ThirdDay.KEY);
                    if (!d.contains("resisted/"+host) || ThirdDay.infection(data,s.getPlayerList().getPlayer(host))!=15)
                        throw new AssertionError("Shift resistance");
                });
                mark("resist");
                time.accept(90000);
                c.waitTicks(70);
                server.runOnServer(s->{
                    var store=s.getCommandStorage();
                    var state=store.get(FourthDay.KEY);
                    var school=net.minecraft.core.BlockPos.of(state.getLongOr("school",0));
                    var players=s.overworld().players();
                    int i=0;
                    for (var tile:MemoryRooms.STOPS) {
                        var p=players.get(i++%2);
                        var point=school.offset(tile);
                        p.teleportTo(point.getX()+.5,school.getY(),point.getZ()-1.5);
                        interact(p,point);
                    }
                    if (!store.get(FourthDay.KEY).contains("escape")) throw new AssertionError("shared memories");
                    for (var p:players) {
                        p.teleportTo(school.getX()+.5,school.getY(),school.getZ()+3.5);
                        interact(p,school.offset(MemoryRooms.EXIT));
                    }
                    FourthDay.answer(s,s.getPlayerList().getPlayer(host),"4/0");
                });
                c.waitTicks(20);
                server.runOnServer(s->{
                    var clock=s.clockManager().getInstance(s.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow());
                    if (!clock.isPaused()) throw new AssertionError("school resumed too early");
                    for (var p:s.overworld().players()) if (!p.getUUID().equals(host)) FourthDay.answer(s,p,"4/2");
                });
                c.waitTicks(25);
                server.runOnServer(s->{
                    var d=s.getCommandStorage().get(FourthDay.KEY);
                    if (!d.contains("done")) throw new AssertionError("return");
                    for (var p:s.overworld().players()) if (d.getIntOr("trust/"+p.getUUID(),0)!=(p.getUUID().equals(host)?1:-1))
                        throw new AssertionError("individual dialogs");
                });
                mark("school");
                c.runOnClient(mc->mc.options.keyShift.setDown(true));
                time.accept(94000);
                c.waitFor(mc->Files.exists(dir.resolve("fourth")),1800);
                c.runOnClient(mc->mc.options.keyShift.setDown(false));
                server.runOnServer(s->{
                    if (!s.getCommandStorage().get(FourthDay.KEY).contains("aid/"+host)) throw new AssertionError("assistance");
                });
                mark("aid");
                server.runOnServer(s->{
                    if (!s.getCommandStorage().get(FourthDay.KEY).getStringOr("target","").equals(
                        s.getCommandStorage().get(ThirdDay.KEY).getStringOr("carrier","?"))) throw new AssertionError("carrier changed");
                });
            }
            time.accept(108000);
            server.runOnServer(s->{
                var b=Hospital.entrance(s).orElseThrow();
                for(var p:s.overworld().players()) p.teleportTo(b.getX()+.5,b.getY(),b.getZ()+5.5);
            });
            c.waitTicks(45);
            server.runOnServer(s->{
                var l=s.overworld();
                var d=s.getCommandStorage().get(Finale.KEY);
                var b=net.minecraft.core.BlockPos.of(d.getLong("gate").orElseThrow());
                for(var p:l.players()) {
                    p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                    p.teleportTo(b.getX()+.5,b.getY(),b.getZ()-1.5);
                    net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(p,l,
                        net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(
                        net.minecraft.world.phys.Vec3.atCenterOf(b),net.minecraft.core.Direction.NORTH,b,false));
                }
            });
            c.waitFor(mc->Files.exists(dir.resolve("arena")),900);
            server.runOnServer(s->{
                var l=s.overworld();
                var d=s.getCommandStorage().get(Finale.KEY);
                var b=net.minecraft.core.BlockPos.of(d.getLong("arena").orElseThrow());
                if(d.getIntOr("max",0)!=800||l.players().size()!=2) throw new AssertionError("party");
                var bosses=l.getEntitiesOfClass(net.minecraft.world.entity.animal.golem.IronGolem.class,new net.minecraft.world.phys.AABB(b).inflate(18));
                if(bosses.size()!=1) throw new AssertionError("duplicate");
                for(var p:l.players()) {
                    if(!p.blockPosition().closerThan(b,16)) throw new AssertionError("portal");
                    bosses.getFirst().hurtServer(l,l.damageSources().playerAttack(p),10);
                }
                if(s.getCommandStorage().get(Finale.KEY).getFloatOr("hp",0)!=780) throw new AssertionError("shared HP");
            });
            boolean freed=false;
            for(int attempt=0;attempt<110&&!freed;attempt++) {
                c.waitTicks(4);
                freed=server.computeOnServer(s->{
                    var l=s.overworld();
                    var b=net.minecraft.core.BlockPos.of(s.getCommandStorage().get(Finale.KEY).getLong("arena").orElseThrow());
                    for(var hand:l.getEntitiesOfClass(Nightmare.Target.class,new net.minecraft.world.phys.AABB(b).inflate(19))) {
                        if(!hand.gripping) continue;
                        var victim=s.getPlayerList().getPlayer(hand.victim);
                        hand.hurtServer(l,l.damageSources().playerAttack(victim),3);
                        if(hand.isRemoved()) throw new AssertionError("self release");
                        for(var friend:l.players()) if(friend!=victim) {
                            friend.teleportTo(hand.getX()+1.5,hand.getY(),hand.getZ());
                            hand.hurtServer(l,l.damageSources().playerAttack(friend),3);
                        }
                        return hand.isRemoved();
                    }
                    return false;
                });
            }
            if(!freed) throw new AssertionError("hand rescue");
            mark("freed");
            for (int phase=1;phase<=3;phase++) {
                if(phase==3) {
                    server.runOnServer(s->{
                        var d=s.getCommandStorage().get(Finale.KEY);
                        d.putFloat("hp",240);
                        s.getCommandStorage().set(Finale.KEY,d);
                    });
                    c.waitTicks(160);
                    if(!server.computeOnServer(s->s.getCommandStorage().get(Finale.KEY).contains("ultimateAge")))
                        throw new AssertionError("full duration");
                    for(int n=0;n<100&&server.computeOnServer(s->s.getCommandStorage().get(Finale.KEY).contains("ultimateAge"));n++)
                        c.waitTicks(5);
                    if(server.computeOnServer(s->s.getCommandStorage().get(Finale.KEY).contains("ultimateAge")))
                        throw new AssertionError("ultimate repeated");
                    mark("ultimate");
                }
                c.waitTicks(20);
                int index=phase;
                server.runOnServer(s->{
                    var l=s.overworld();
                    var d=s.getCommandStorage().get(Finale.KEY);
                    if(d.getIntOr("phase",0)!=index) throw new AssertionError("phase "+index);
                    var b=net.minecraft.core.BlockPos.of(d.getLong("arena").orElseThrow());
                    d.putFloat("hp",index==1?401:1);
                    s.getCommandStorage().set(Finale.KEY,d);
                    var boss=l.getEntitiesOfClass(net.minecraft.world.entity.animal.golem.IronGolem.class,
                        new net.minecraft.world.phys.AABB(b).inflate(18)).getFirst();
                    boss.hurtServer(l,l.damageSources().playerAttack(l.players().get(index%2)),10);
                });
            }
            c.waitFor(mc->chat(mc,"Я просто хотів")&&Files.exists(dir.resolve("silent")),900);
            c.waitTicks(200);
            server.runOnServer(s->{
                var door=Hospital.entrance(s).orElseThrow();
                for(var p:s.overworld().players()) if(!p.blockPosition().closerThan(door,10)) throw new AssertionError("return");
            });
            mark("passed");
            c.waitFor(mc->Files.exists(dir.resolve("finished")),600);
        }
    }

    private void interact(net.minecraft.server.level.ServerPlayer p,net.minecraft.core.BlockPos point) {
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(p,p.level(),
            net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(point),net.minecraft.core.Direction.UP,point,false));
    }
}
