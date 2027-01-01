package io.github.voiceoftimegit.misterx;

import io.github.voiceoftimegit.misterx.mixin.ChatAccess;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.clock.WorldClocks;

public class FinaleTest implements FabricClientGameTest {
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
        return server.computeOnServer(s->s.getCommandStorage().get(Finale.KEY).copy());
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
    private void strike(int phase) {
        server.runOnServer(s->{
            var l=s.overworld();
            var p=l.players().getFirst();
            var d=s.getCommandStorage().get(Finale.KEY);
            d.putFloat("hp",phase==1?301:1);
            s.getCommandStorage().set(Finale.KEY,d);
            var boss=l.getEntitiesOfClass(net.minecraft.world.entity.animal.golem.IronGolem.class,
                new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(24)).getFirst();
            boss.hurtServer(l,l.damageSources().playerAttack(p),10);
        });
        c.waitTicks(16);
        check(data().getIntOr("phase",0)==phase+1,"transition "+phase);
    }
    private void use(net.minecraft.world.item.Item item) {
        server.runOnServer(s->{
            var p=s.overworld().players().getFirst();
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(item));
        });
        c.waitTicks(6);
        c.runOnClient(mc->mc.gameMode.useItem(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND));
        c.waitTicks(8);
    }
    public void runTest(ClientGameTestContext context) {
        c=context;
        var rotations=new Nightmare();
        int last=-1;
        for(int i=0;i<100;i++) {
            int mask=0;
            for(int j=0;j<3;j++) {
                int next=rotations.draw();
                if(next==last) throw new AssertionError("repeated move");
                last=next;
                mask|=1<<next;
            }
            if(mask!=7) throw new AssertionError("incomplete rotation");
        }
        try(var world=c.worldBuilder().create()) {
            server=world.getServer();
            door=server.computeOnServer(s->Hospital.entrance(s).orElseThrow());
            visit(0,4,0);
            c.runOnClient(mc->mc.options.chatOpacity().set(0.0));
            time(96000);
            var entrance=door;
            door=door.below(6);
            approach(entrance.offset(MemoryRooms.LIFT));
            door=server.computeOnServer(s->BlockPos.of(s.getCommandStorage().get(FourthDay.KEY).getLong("lab").orElseThrow()));
            c.waitTicks(25);
            check(c.computeOnClient(mc->mc.player.blockPosition().closerThan(door,8)),"B07 day five");
            time(108000);
            for(int i=0;i<3;i++) {
                approach(door.offset(MemoryRooms.FILES[i]));
                c.runOnClient(mc->{
                    Reader file=(Reader)mc.gui.screen();
                    for(int j=1;j<file.pages();j++) file.mouseScrolled(0,0,0,-1);
                    file.onClose();
                });
                c.waitTicks(6);
                boolean done=server.computeOnServer(s->Finale.goal(s,s.overworld().players().getFirst(),108000).startsWith("✓ Дізнатися правду"));
                check(done==(i==2),"protocol "+(12+i));
            }
            approach(door.offset(MemoryRooms.EXIT));
            door=entrance;
            check(c.computeOnClient(mc->mc.player.blockPosition().closerThan(door.offset(MemoryRooms.LIFT),6)),"B07 return");
            c.waitTicks(24);
            var gate=BlockPos.of(data().getLong("gate").orElseThrow());
            approach(gate);
            c.waitTicks(38);
            check(data().getIntOr("phase",0)==1,"portal");
            System.out.println(c.takeScreenshot("mother"));
            use(Archive.SERUM);
            check(!data().contains("serum"),"early");
            use(Archive.KING);
            check(data().contains("used1"),"white");
            strike(1);
            check(data().getFloatOr("hp",0)==300,"half");
            c.waitTicks(50);
            System.out.println(c.takeScreenshot("father"));
            c.waitFor(mc->chat(mc,"нічого не приховаєш"),700);
            c.waitTicks(10);
            System.out.println(c.takeScreenshot("eyes"));
            server.runOnServer(s->{
                var l=s.overworld();
                var player=l.players().getFirst();
                var eyes=l.getEntitiesOfClass(Nightmare.Target.class,new net.minecraft.world.phys.AABB(player.blockPosition()).inflate(36));
                check(eyes.size()==4,"four eyes");
                var eye=eyes.getFirst();
                eye.hurtServer(l,l.damageSources().playerAttack(player),5);
                check(!eye.isRemoved(),"eye ignores melee");
                var arrow=net.minecraft.world.entity.EntityTypes.ARROW.create(l,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
                eye.hurtServer(l,l.damageSources().arrow(arrow,player),5);
                check(eye.isRemoved(),"eye shot");
            });
            use(Archive.BLACK);
            check(data().contains("used2"),"black");
            visit(0,4,0);
            c.runOnClient(mc->mc.options.chatOpacity().set(0.0));
            approach(gate);
            c.waitTicks(25);
            check(data().getIntOr("phase",0)==2,"reentry");
            strike(2);
            check(data().getFloatOr("hp",0)==600,"regeneration");
            c.waitTicks(49);
            System.out.println(c.takeScreenshot("trinity"));
            c.waitFor(mc->chat(mc,"ПЕРЕСТАНЬТЕ"),700);
            c.waitTicks(15);
            System.out.println(c.takeScreenshot("rupture"));
            int start=server.computeOnServer(s->s.getTickCount());
            while(server.computeOnServer(s->s.getTickCount())-start<104) c.waitTicks(4);
            server.runOnServer(s->{
                var l=s.overworld();
                var player=l.players().getFirst();
                var boss=l.getEntitiesOfClass(net.minecraft.world.entity.animal.golem.IronGolem.class,
                    new net.minecraft.world.phys.AABB(player.blockPosition()).inflate(34)).getFirst();
                boss.hurtServer(l,l.damageSources().playerAttack(player),10);
                check(s.getCommandStorage().get(Finale.KEY).getFloatOr("hp",0)==585,"vulnerable after fit");
            });
            use(Archive.MEMORY);
            check(data().contains("used3"),"memory");
            var b=BlockPos.of(data().getLong("arena").orElseThrow());
            server.runOnServer(s->{
                var l=s.overworld();
                var boss=l.getEntitiesOfClass(net.minecraft.world.entity.animal.golem.IronGolem.class,
                    new net.minecraft.world.phys.AABB(b).inflate(18)).getFirst();
                l.players().getFirst().teleportTo(boss.getX(),boss.getY(),boss.getZ()-3.8);
            });
            c.waitTicks(12);
            c.runOnClient(mc->{
                var boss=mc.level.getEntitiesOfClass(net.minecraft.world.entity.animal.golem.IronGolem.class,
                    new net.minecraft.world.phys.AABB(b).inflate(18)).getFirst();
                check(boss.isInvisible(),"hidden proxy");
                mc.gameMode.attack(mc.player,boss);
            });
            c.waitTicks(12);
            check(data().getFloatOr("hp",600)<585,"melee");
            float before=data().getFloatOr("hp",600);
            use(Archive.SERUM);
            c.waitTicks(24);
            check(data().contains("serum")&&data().getFloatOr("hp",600)<before,"injection");
            c.waitTicks(75); // Let the six-second memory stun finish.
            server.runOnServer(s->{
                var d=s.getCommandStorage().get(Finale.KEY);
                d.putFloat("hp",180);
                s.getCommandStorage().set(Finale.KEY,d);
                s.overworld().players().getFirst().teleportTo(b.getX()+.5,b.getY(),b.getZ()-12.5);
            });
            c.waitTicks(36);
            check(data().contains("ultimateAge"),"three personalities");
            System.out.println(c.takeScreenshot("three"));
            c.waitTicks(130);
            check(data().contains("ultimate")&&!data().contains("ultimateAge"),"short ultimate ends once");
            strike(3);
            c.waitTicks(190);
            check(c.computeOnClient(mc->chat(mc,"left the game")&&mc.player.blockPosition().closerThan(door,8)),"tour");
        }
    }
}
