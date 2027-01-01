package io.github.voiceoftimegit.misterx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import java.util.ArrayList;
import java.util.List;

final class Scenes {
    private record Cue(int due,Runnable action) {}
    private final List<Cue> queue=new ArrayList<>();
    private final Haunting audio;
    private final Watcher child=new Watcher(), mother=new Watcher(), father=new Watcher(), hunter=new Watcher();
    private final Minecraft mc=Minecraft.getInstance();
    BlockPos door;
    private int ticks,typed,distance,flash,blackout,gaze,fatherTime,alarm,arrival;
    private int peek, lunge;
    private String objective="";
    private boolean inside,guide,ringing,chase,chessStarted,choiceMade;
    private Vec3 eyes,pursuer;

    Scenes(Haunting audio) { this.audio=audio; }
    void hide() {
        if (door!=null) reset();
    }

    void reset() {
        queue.clear();
        child.clear(); mother.clear(); father.clear(); hunter.clear();
        door=null;
        eyes=pursuer=null;
        objective="";
        inside=guide=ringing=chase=chessStarted=choiceMade=false;
        peek=lunge=0;
        ticks=typed=flash=blackout=gaze=fatherTime=alarm=arrival=SecondDay.frozen=SecondDay.glitch=0;
    }

    void update(String goal,int distance,boolean inside,boolean guide,boolean ringing,boolean chase) {
        this.distance=distance;
        this.inside=inside;
        this.guide=guide;
        this.ringing=ringing;
        if (this.chase && !chase) {
            hunter.clear();
            pursuer=null;
        }
        if (!inside || chase) peek=0;
        if (!chase) lunge=0;
        this.chase=chase;
        if (!goal.equals(objective)) {
            objective=goal;
            typed=0;
            if (!goal.isEmpty()) sound("signal");
        }
    }

    private void later(int delay,Runnable action) { queue.add(new Cue(ticks+delay,action)); }
    private void sound(String name) { Reader.sound(name,null); }
    private Vec3 ahead(double d,double side) {
        var f=Vec3.directionFromRotation(0,mc.player.getYRot());
        return mc.player.position().add(f.scale(d)).add(f.z*side,0,-f.x*side);
    }

    void event(String name) {
        if (name.equals("yes") || name.equals("no")) choiceMade=true;
        switch(name) {
            case "morning" -> {
                audio.quiet(110);
                Voice.X.say("Ти ще тут?");
                later(100,()->Voice.X.say("Добре..."));
            }
            case "signal" -> {
                Vec3 p=mc.player.getEyePosition();
                Reader.sound("incident_9",p.add(Vec3.atCenterOf(door).subtract(p).normalize().scale(6)));
            }
            case "photo" -> sound("unfold");
            case "near200" -> sound("pulse");
            case "near150" -> Reader.sound("incident_5",ahead(5,0));
            case "near100" -> child.start(true);
            case "near50" -> mc.getMusicManager().stopPlaying();
            case "near25", "ring", "wake" -> sound("incident_4");
            case "near10" -> { Voice.X.say("Ти знайшов..."); arrival=75; }
            case "entered" -> {
                flash=42;
                Reader.sound("slam",ahead(-2,0));
                later(30,()->audio.footsteps(false));
                later(75,()->{
                    if (!chessStarted && !choiceMade) Voice.X.say("Вони ніколи не хотіли зі мною грати...");
                });
            }
            case "chess" -> {
                chessStarted=true;
                sound("incident_2");
                later(36,()->{ if (!choiceMade) Voice.X.say("А ти будеш?"); });
            }
            case "yes" -> { sound("incident_5"); Voice.X.say("Дякую..."); later(50,()->sound("slam")); }
            case "no" -> {
                blackout=26;
                child.project(mc,ahead(-3,0),140,0);
                Voice.X.say("Ти такий самий, як вони.");
                later(50,()->sound("slam"));
            }
            case "evening" -> {
                SecondDay.glitch=20;
                flash=48;
                Voice.X.say("Тобі треба йти.");
                later(65,()->Voice.X.say("Вона прокинулась."));
            }
            case "call" -> {
                sound("telephone");
                Voice.M.say("Добрий вечір. Ви часом не бачили мого сина?");
                later(130,()->Voice.M.say("Він дуже слухняний хлопчик."));
                later(210,()->Voice.M.say("Просто іноді його потрібно..."));
                later(310,()->{
                    Voice.M.say("...змусити.");
                    sound("slam");
                    if (inside) mother.project(mc,Vec3.atBottomCenterOf(door.offset(-4,0,4)),160,1);
                });
            }
            case "father" -> {
                audio.footsteps(false);
                sound("incident_6");
                var rel=mc.player.blockPosition().subtract(door);
                int floor=rel.getY()>=6?6:rel.getY()<0?-6:0;
                int x=rel.getX(),z=rel.getZ();
                var point=Math.abs(x)>4?door.offset(x<0?-4:4,floor,4+8*Math.min(2,z/8))
                    :door.offset(0,floor,z>10?3:14);
                var base=Vec3.atBottomCenterOf(point);
                eyes=base.add(0,2.24,0);
                father.project(mc,base,220,2);
                fatherTime=220;
                gaze=0;
            }
            case "midnight" -> midnight();
            case "peek" -> { peek=12; sound("scratch"); }
            case "lunge" -> { lunge=10; sound("gasp"); }
            case "escape" -> { flash=50; sound("alarm"); }
            case "sorry" -> {
                Voice.X.say("Вибач...");
                later(100,()->Voice.X.say("Я не завжди можу їх контролювати."));
            }
            case "dawn" -> mc.player.sendOverlayMessage(Component.literal("День 3 • Ти пережив другу ніч."));
        }
    }

    private void midnight() {
        queue.clear();
        fatherTime=gaze=0;
        father.clear();
        SecondDay.frozen=180;
        audio.quiet(157);
        Voice.X.say("Допоможи мені.");
        later(40,()->Voice.M.say("Не слухай його."));
        later(80,()->Voice.O.say("Дивись мені в очі."));
        later(120,()->Voice.X.say("Я не хочу бути з ними."));
        later(160,()->{
            Voice.O.say("ЗАМОВКНИ.");
            sound("chorus");
            child.project(mc,ahead(3,0),45,0);
            mother.project(mc,ahead(3,-1.3),45,1);
            father.project(mc,ahead(3,1.3),45,2);
        });
    }

    private void consequence(boolean caught) {
        var server=mc.getSingleplayerServer();
        if (server==null) return;
        var id=mc.player.getUUID();
        var entrance=door;
        server.execute(()->{
            var p=server.getPlayerList().getPlayer(id);
            var level=server.overworld();
            if (p==null || p.level()!=level || !p.isAlive()) return;
            if (caught) {
                var store=server.getCommandStorage();
                var key=Archive.id("second_day");
                var data=store.get(key);
                if (data.getBooleanOr("caught",false)) return;
                data.putBoolean("caught",true);
                store.set(key,data);
                if (!p.isCreative() && !p.isSpectator() && p.getHealth()>1)
                    p.setHealth(Math.max(1,p.getHealth()-3));
            } else {
                for (int dx:new int[]{7,-7,6,-6}) {
                    var point=entrance.offset(dx,0,4);
                    if (p.position().distanceTo(Vec3.atBottomCenterOf(point))<5) continue;
                    if (level.isEmptyBlock(point) && level.isEmptyBlock(point.above())
                        && level.getBlockState(point.below()).isSolid()) {
                        p.teleportTo(point.getX()+.5,point.getY(),point.getZ()+.5);
                        break;
                    }
                }
            }
        });
    }

    private void stare() {
        Vec3 eye=mc.player.getEyePosition(), delta=eyes.subtract(eye);
        boolean looking=mc.player.getViewVector(1).dot(delta.normalize())>.995 &&
            mc.level.clip(new ClipContext(eye,eyes,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player))
                .getType()==HitResult.Type.MISS;
        if (looking) {
            if (++gaze==5) sound("tension");
            if (gaze>12) mc.player.setXRot(mc.player.getXRot()+(ticks%2==0?.35f:-.35f));
        }
        if ((!looking && gaze>0) || gaze>=40 || --fatherTime<=0) {
            if (gaze>=40) { blackout=38; consequence(false); }
            gaze=fatherTime=0;
            father.clear();
        }
    }

    private void pursue() {
        if (pursuer==null) {
            pursuer=ahead(-9,0);
            hunter.project(mc,pursuer,2100,0);
            alarm=0;
        }
        if (++alarm%70==0) {
            sound("alarm");
            audio.footsteps(false);
            flash=35;
        }
        Vec3 delta=mc.player.position().subtract(pursuer);
        if (delta.length()<1.15) {
            consequence(true);
            sound("chorus");
            blackout=48;
            chase=false;
            hunter.clear();
            pursuer=null;
        } else {
            pursuer=pursuer.add(delta.normalize().scale(.088));
            hunter.move(pursuer);
        }
    }

    void tick(Minecraft client) {
        if (door==null || mc.player==null || mc.level==null || mc.isPaused()) return;
        ticks++;
        typed++;
        if (SecondDay.glitch>0) SecondDay.glitch--;
        if (SecondDay.frozen>0) SecondDay.frozen--;
        if (blackout>0) blackout--;
        if (flash>0) flash--;
        if (arrival>0) arrival--;
        if (peek>0) peek--;
        if (lunge>0) lunge--;
        queue.removeIf(cue->{
            if (cue.due()>ticks) return false;
            cue.action().run();
            return true;
        });
        child.tick(mc); mother.tick(mc); father.tick(mc); hunter.tick(mc);
        if (fatherTime>0) stare();
        if (chase) pursue();
        if (inside && ticks%250==0) sound("dark_ambience");
        if (ringing && inside && ticks%125==0) Reader.sound("incident_4",Vec3.atCenterOf(door.offset(-10,1,4)));
    }

    // Draw inward from the edge. Keep the crosshair and escape route visible.
    private void drawFace(GuiGraphicsExtractor g,int w,int h) {
        boolean right=lunge>0;
        int left=right?lunge:peek;
        int scale=Math.max(1,Math.min(h/32,w/58));
        int slide=Math.max(0,4-left)*5;
        if (!right) slide+=7;
        for (int row=0;row<FACE.length;row++) {
            String line=FACE[row];
            for (int i=0;i<line.length();i++) {
                int color=switch(line.charAt(i)) {
                    case '#' -> 0xff080609;
                    case '+' -> 0xff30252c;
                    case 'o' -> 0xfff6e5be;
                    case 'x' -> 0xffbc4338;
                    case 'v' -> right?0xffc1aa92:0xff080609;
                    default -> 0;
                };
                if (color==0) continue;
                int offset=(i-slide)*scale;
                int x=right?w-offset-scale:offset;
                int y=h/2+(row-10)*scale;
                g.fill(x,y,x+scale,y+scale,color);
            }
        }
    }

    private static final String[] FACE={
        "######++++", "##########++", "############++", "##############+",
        "##+++##########+", "######++###++++#", "################+",
        "##ooo######oooo#+", "##oxo#######oxo##", "###+#########+##+",
        "####+####+######", "########++#####+", "##v###########v#",
        "###vv######vvv#", "####vvvvvvvv##+", "#####xxxx###++",
        "######vvv###+", "###########+", "########++", "######",
        "########+", "##########++", "##############++", "#################++"
    };

    void draw(GuiGraphicsExtractor g) {
        if (door==null || mc.level==null) return;
        int w=g.guiWidth(), h=g.guiHeight();
        long t=mc.level.getOverworldClockTime();
        boolean night=t%24000>=12000;
        if (!inside && distance<75 && t>=26000 && t<48000) g.fill(0,0,w,h,0x24a3aab0);
        if (blackout>0 || flash%14>8 || gaze>0) {
            int alpha=blackout>0?245:gaze>0?gaze*5:160;
            g.fill(0,0,w,h,alpha<<24);
            if (blackout>39) {
                for (int side:new int[]{-1,1}) {
                    int x=w/2+side*45;
                    g.fill(x-18,h/2-7,x+18,h/2+7,0xffeceaea);
                }
            }
        }
        if (peek>0 || lunge>0) drawFace(g,w,h);
        if (arrival>0) {
            String text="ЛІКАРНЯ №29 • Психіатричне відділення";
            g.text(mc.font,text,(w-mc.font.width(text))/2,h/3,0xffebdfcf);
        }
        if (objective.isEmpty()) return;
        String line=objective.substring(0,Math.min(typed,objective.length()));
        int bottom=guide?60:36;
        int end=Math.max(151,mc.font.width(objective)+24);
        g.fill(5,5,end,bottom,0xcc151317);
        g.fill(5,5,7,bottom,0xffb0403a);
        g.text(mc.font,(night?"НІЧ ":"ДЕНЬ ")+(t/24000+1)+"   /   MISTER X",13,10,night?0xffff645e:0xffefa090,false);
        g.text(mc.font,"› "+line,13,23,chase?0xffff584b:0xfff9ede1,false);
        if (guide) {
            g.text(mc.font,"X "+door.getX()+"   Z "+door.getZ(),13,35,0xffd3c6bc,false);
            g.text(mc.font,"Відстань  "+distance+" м",13,47,0xffd3c6bc,false);
        }
    }
}
