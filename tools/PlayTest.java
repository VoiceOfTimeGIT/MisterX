package io.github.voiceoftimegit.misterx;

import io.github.voiceoftimegit.misterx.mixin.ChatAccess;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;

public class PlayTest implements FabricClientGameTest {
    private final List<String> heard = new ArrayList<>();
    private ClientGameTestContext c;
    private TestServerContext server;

    private void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name + " " + heard);
        System.out.println("STORY_OK " + name);
    }

    private void time(long tick) {
        server.runOnServer(s -> s.clockManager().setTotalTicks(s.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow(), tick));
        c.waitTicks(6);
    }

    private boolean chat(Minecraft mc, String text) {
        return ((ChatAccess)mc.gui.hud.getChat()).misterx$messages().stream()
            .anyMatch(line -> line.content().getString().contains(text));
    }

    private void listen() {
        heard.clear();
        c.runOnClient(mc -> mc.getSoundManager().addListener(listener));
    }

    private final net.minecraft.client.sounds.SoundEventListener listener = (sound, events, range, relative) -> {
        if (sound.getSource() == SoundSource.HOSTILE) heard.add(sound.getIdentifier().toString());
    };

    private List<Display.BlockDisplay> parts(Minecraft mc) {
        List<Display.BlockDisplay> parts = new ArrayList<>();
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity instanceof Display.BlockDisplay part) parts.add(part);
        }
        return parts;
    }

    // Check the mixer's temporary gain without changing the player's saved options.
    private void checkGain(Minecraft mc, float expected) {
        try {
            verifyGain(mc, expected);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    private void verifyGain(Minecraft mc, float expected) throws ReflectiveOperationException {
        var manager = mc.getSoundManager();
        var engineField = manager.getClass().getDeclaredField("soundEngine");
        engineField.setAccessible(true);
        var engine = engineField.get(manager);
        var gainsField = engine.getClass().getDeclaredField("gainBySource");
        gainsField.setAccessible(true);
        var gains = (java.util.Map<?, ?>) gainsField.get(engine);
        check(Float.valueOf(expected).equals(gains.get(SoundSource.AMBIENT))
            && !Float.valueOf(0).equals(gains.get(SoundSource.PLAYERS)), "ambient gain " + expected);
    }

    private void sleep(BlockPos pos) {
        server.runOnServer(s -> {
            var level = s.overworld();
            var player = level.players().getFirst();
            var state = level.getBlockState(pos);
            var bed = (AbstractBedBlock) state.getBlock();
            var result = player.startSleepInBed(bed, state, bed.getBedRule(level, pos), pos);
            if (result.left().isPresent()) throw new AssertionError(result);
        });
    }

    public void runTest(ClientGameTestContext context) {
        c = context;
        check(StoryClock.minutes(0) == 360 && StoryClock.minutes(6000) == 720
            && StoryClock.minutes(17999) == 1439 && StoryClock.minutes(18000) == 0
            && StoryClock.minutes(24000) == 360, "clock rollover");
        try (var world = c.worldBuilder().create()) {
            server = world.getServer();
            listen();
            time(5900);
            c.runOnClient(mc -> check(!chat(mc, "joined the game"), "quiet"));
            time(6000);
            c.runOnClient(mc -> check(chat(mc,"MisterX joined"), "join"));
            c.waitTicks(41);
            c.runOnClient(mc -> check(chat(mc,"??????? joined"), "mask"));
            time(7000);
            c.waitTicks(735);
            check(heard.size()==9,"activity");
            time(8100);
            c.waitTicks(25);
            c.runOnClient(mc -> mc.level.playLocalSound(mc.player.getX(),mc.player.getY(),mc.player.getZ(),
                SoundEvent.createVariableRangeEvent(Identifier.parse("block.wood.break")), SoundSource.BLOCKS,1,1,false));
            c.waitTicks(98);
            check(heard.size()>=10 && heard.get(9).endsWith("wood.break"),"echo");
            time(10000);
            c.waitTicks(20);
            c.runOnClient(mc -> {
                var parts = parts(mc);
                check(parts.size()==6, "silhouette");
                var vector = parts.getFirst().position().add(0,1.45,0).subtract(mc.player.getEyePosition());
                mc.player.setYRot((float)Math.toDegrees(Math.atan2(-vector.x,vector.z)));
                mc.player.setXRot((float)-Math.toDegrees(Math.atan2(vector.y, vector.horizontalDistance())));
            });
            c.waitTicks(22);
            c.runOnClient(mc -> check(parts(mc).size()==6,"longer gaze"));
            c.waitTicks(24);
            c.runOnClient(mc -> check(parts(mc).isEmpty(),"gaze"));
            check(heard.contains("misterx:presence_1"),"signature");
            time(13000);
            c.waitTicks(60);
            c.runOnClient(mc -> checkGain(mc, 0));
            c.waitTicks(225);
            c.runOnClient(mc -> checkGain(mc, 1));
            check(heard.stream().filter(s->s.endsWith("gravel.step")).count()==3,"three steps");
            int count = heard.size();
            time(14500);
            c.waitTicks(105);
            check(heard.size()==count+10,"circling");
            time(18000);
            c.runOnClient(mc -> check(chat(mc,"Привіт..."),"greeting"));
            c.waitTicks(65);
            c.runOnClient(mc -> check(!chat(mc,"Привіт..."),"removed"));
            time(23500);
            c.runOnClient(mc -> check(chat(mc,"MisterX left"),"departure"));

            time(6000);
            c.runOnClient(mc -> check(!chat(mc, "MisterX joined"), "no replay on rewind"));
            for (int day=1; day<=4; day++) {
                time(day*24000+11100);
                check(heard.contains("misterx:presence_"+(day+1)), "signature "+(day+1));
            }
            c.runOnClient(mc -> {
                mc.player.setXRot(0);
                mc.player.connection.sendCommand("misterx shadow");
            });
            c.waitTicks(55);
            c.runOnClient(mc -> {
                var shadow = parts(mc);
                check(shadow.size()==6 && shadow.getFirst().distanceTo(mc.player)<15, "shadow command");
            });
            System.out.println("SHADOW_IMAGE " + c.takeScreenshot("shadow"));
            c.waitTicks(155);
            c.runOnClient(mc -> {
                check(parts(mc).isEmpty(), "preview expires");
                mc.gui.hud.getChat().clearMessages(false);
                mc.player.connection.sendCommand("misterx story");
            });
            c.waitTicks(12);
            c.runOnClient(mc -> check(chat(mc,"MisterX joined"),"story command"));
            c.waitTicks(730);
            c.runOnClient(mc -> check(chat(mc,"Привіт..."),"preview greeting"));
            c.waitTicks(70);
            c.runOnClient(mc -> check(!chat(mc,"Привіт...") && chat(mc,"MisterX left"),"preview end"));
            c.runOnClient(mc -> mc.getSoundManager().removeListener(listener));
        }
        try (var world = c.worldBuilder().create()) {
            server = world.getServer();
            listen();
            server.runOnServer(s -> {
                var rules = s.overworld().getGameRules();
                System.out.println("TEST_CLOCK " + rules.get(GameRules.ADVANCE_TIME));
                rules.set(GameRules.ADVANCE_TIME, true, s);
                rules.set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, 100, s);
            });
            time(6000);
            server.runOnServer(s -> {
                var level=s.overworld();
                var pos=level.players().getFirst().blockPosition();
                level.setBlock(pos.above(3),Blocks.STONE.defaultBlockState(),2);
                level.setBlock(pos.east(3),Blocks.OAK_DOOR.defaultBlockState(),2);
            });
            c.waitTicks(15);
            time(14500);
            c.waitTicks(55);
            check(heard.stream().filter(s->s.endsWith("knock")).count()==3,"door");
            BlockPos bed=server.computeOnServer(s -> {
                var level=s.overworld();
                var pos=level.players().getFirst().blockPosition().west();
                var state=Blocks.BED.red().defaultBlockState();
                level.setBlock(pos.south(),state.setValue(AbstractBedBlock.PART,BedPart.FOOT),2);
                level.setBlock(pos,state.setValue(AbstractBedBlock.PART,BedPart.HEAD),2);
                return pos;
            });
            sleep(bed);
            c.waitTicks(98);
            server.runOnServer(s -> {
                var p=s.overworld().players().getFirst();
                check(!p.isSleeping() && s.overworld().getOverworldClockTime()<24000,"wake");
            });
            sleep(bed);
            check(heard.stream().filter(s->s.endsWith("gravel.step")).count()==6,"retreat");
            c.waitTicks(8);
            server.runOnServer(s -> check(!s.overworld().players().getFirst().isSleeping(),"sleep blocked"));
            c.runOnClient(mc -> check(!chat(mc,"Привіт..."),"wake delay"));
            c.waitTicks(42);
            c.runOnClient(mc -> check(chat(mc,"Привіт..."),"wake greeting"));
            c.waitTicks(52);
            c.runOnClient(mc -> check(!chat(mc,"Привіт..."),"wake greeting gone"));
            time(18000);
            c.runOnClient(mc -> check(!chat(mc,"Привіт..."),"no duplicate at midnight"));
            server.waitFor(s -> s.overworld().getGameTime() >= s.getCommandStorage()
                .get(Identifier.parse("misterx:story")).getLongOr("blockedUntil",0L), 750);
            sleep(bed);
            c.waitTicks(15);
            server.runOnServer(s -> check(s.overworld().players().getFirst().isSleeping(),"sleep resumed"));
            c.waitTicks(140);
            server.runOnServer(s -> System.out.println("MORNING " + s.overworld().getOverworldClockTime()
                + " timer=" + s.overworld().players().getFirst().getSleepTimer()));
            server.runOnServer(s -> check(s.overworld().getOverworldClockTime()>=24000,"sleep allowed"));
            c.runOnClient(mc -> check(chat(mc,"MisterX left") && !chat(mc,"Привіт..."),"sleep ending"));
            c.runOnClient(mc -> mc.getSoundManager().removeListener(listener));
        }
    }
}
