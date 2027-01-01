package io.github.voiceoftimegit.misterx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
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
        resetThird();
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
                var base=Encounter.base(mc.player.blockPosition(),door);
                eyes=base.add(0,2.24,0);
                father.project(mc,base,220,2);
                fatherTime=220;
                gaze=0;
            }
            case "midnight" -> midnight();
            case "peek" -> { peek=12; sound("scratch"); }
            case "lunge" -> { lunge=10; sound("gasp"); }
            case "caught" -> {
                sound("chorus");
                blackout=48;
                chase=false;
                hunter.clear();
                pursuer=null;
            }
            case "displaced" -> { blackout=38; father.clear(); gaze=fatherTime=0; }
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
        resetThird();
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
        if (delta.length()>.1) {
            pursuer=pursuer.add(delta.normalize().scale(.088));
            hunter.move(pursuer);
        }
    }

    void tick(Minecraft client) {
        if (door==null || mc.player==null || mc.level==null || mc.isPaused()) return;
        ticks++;
        tickThird();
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

    private static final Identifier PEEK = Archive.id("textures/gui/scare_left.png");
    private static final Identifier LUNGE = Archive.id("textures/gui/scare_right.png");

    // Keep the portraits at 2:3. Only the capture blackout uses the center.
    private void drawFace(GuiGraphicsExtractor g,int w,int h) {
        boolean caught=blackout>39;
        boolean right=lunge>0;
        int width=caught ? h*6/5 : Math.min(h*7/10,w*3/4);
        int height=width*3/2;
        int x=(w-width)/2;
        if (!caught) {
            int remaining=right?lunge:peek;
            int visible=Math.min(w*(right?34:23)/100,width*(right?86:58)/100);
            visible=visible*Math.min(remaining,4)/4;
            x=right?w-visible:visible-width;
        }
        int y=caught?h/2-height*2/5:(h-height)/2;
        g.blit(GuiPipeline.TEXTURED,right || caught?LUNGE:PEEK,x,y,0,0,width,height,width,height);
    }

    void draw(GuiGraphicsExtractor g) {
        if (door==null || mc.level==null) return;
        int w=g.guiWidth(), h=g.guiHeight();
        long t=mc.level.getOverworldClockTime();
        boolean night=t%24000>=12000;
        if (!inside && distance<75 && t>=26000 && t<48000) g.fill(0,0,w,h,0x24a3aab0);
        if (blackout>0 || flash%14>8 || gaze>0) {
            int alpha=blackout>0?245:gaze>0?gaze*5:160;
            g.fill(0,0,w,h,alpha<<24);
        }
        if (peek>0 || lunge>0 || blackout>39) drawFace(g,w,h);
        if (arrival>0) {
            String text="ЛІКАРНЯ №29 • Психіатричне відділення";
            g.text(mc.font,text,(w-mc.font.width(text))/2,h/3,0xffebdfcf);
        }
        drawThird(g,w,h);
        String display=lie>0?"Знищ рецепт сироватки":objective;
        if (display.isEmpty()) return;
        String[] lines=display.split("\n");
        String line=lines[0].substring(0,Math.min(lie>0?100:typed,lines[0].length()));
        int bottom=(guide?60:36)+12*(lines.length-1);
        int end=151;
        for (var row:lines) end=Math.max(end,mc.font.width(row)+26);
        g.fill(5,5,end,bottom,0xcc151317);
        g.fill(5,5,7,bottom,0xffb0403a);
        g.text(mc.font,(night?"НІЧ ":"ДЕНЬ ")+(t/24000+1)+"   /   MISTER X",13,10,night?0xffff645e:0xffefa090,false);
        g.text(mc.font,"› "+line,13,23,chase?0xffff584b:0xfff9ede1,false);
        for (int i=1;i<lines.length;i++) g.text(mc.font,lines[i],13,23+12*i,0xffd3c6bc,false);
        if (guide) {
            g.text(mc.font,"X "+door.getX()+"   Z "+door.getZ(),13,35,0xffd3c6bc,false);
            g.text(mc.font,"Відстань  "+distance+" м",13,47,0xffd3c6bc,false);
        }
    }

    private final DoubleVision doubleVision=new DoubleVision();
    private static int reversal,broken;
    private int lie,drink,delirium,red,stare,carrier;
    private boolean knocking;
    private void resetThird() {
        doubleVision.clear();
        knocking=false;
        reversal=broken=lie=drink=delirium=red=stare=carrier=0;
    }
    static int clock(int time) {
        if (broken>0) return broken>120?240:broken>100?241:239;
        return reversal>0?Math.floorMod(1260-(240-reversal)/3,1440):time;
    }
    void scare() { blackout=48; sound("gasp"); }
    private void knocks(Vec3 at,int start) {
        for (int i=0;i<3;i++) later(start+16*i,()->{ if (knocking) Reader.sound("knock",at); });
    }
    private Vec3 window() {
        var p=mc.player;
        for (var block:BlockPos.withinManhattan(p.blockPosition().above(),7)) {
            var state=mc.level.getBlockState(block);
            if (!(state.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock)
                && !state.is(net.minecraft.world.level.block.Blocks.GLASS)
                && !(state.getBlock() instanceof net.minecraft.world.level.block.StainedGlassBlock)) continue;
            var direction=Vec3.atCenterOf(block).subtract(p.getEyePosition()).multiply(1,0,1).normalize();
            if (direction.dot(p.getViewVector(1))>.3) return Vec3.atBottomCenterOf(block.below()).add(direction);
        }
        return ahead(3,-1);
    }

    void third(String name,BlockPos at) {
        Vec3 pos=Vec3.atCenterOf(at);
        switch (name) {
            case "morning" -> {
                Voice.X.say("Ти вижив... Я думав, вони тебе забрали.");
                later(80,()->Voice.X.say("У підвалі залишилося дещо важливе. Лікар хотів мені допомогти."));
            }
            case "serum" -> {
                Voice.X.say("Ти справді це зробив... Тепер у мене є шанс.");
                later(80,()->{ Voice.O.say("Велика помилка."); blackout=20; });
            }
            case "lies" -> {
                Reader.sound("lies",ahead(-2,0));
                Voice.M.say("Він знову тобі бреше. Ти нічого про нього не знаєш.");
                lie=145;
                later(63,()->Voice.M.say("Ми намагалися його врятувати."));
                later(145,()->Voice.X.say("Не слухай її!"));
            }
            case "gift" -> {
                sound("knock");
                Voice.M.say("Я залишила тобі гостинець. "+at.getX()+" / "+at.getY()+" / "+at.getZ());
            }
            case "drink" -> {
                drink=1200;
                mc.player.sendOverlayMessage(Component.literal("Позначений").withColor(Voice.O.color));
                Voice.M.say("Розумничка...");
                later(70,()->Voice.O.say("Тепер ми бачимо тебе краще."));
            }
            case "echo" -> Reader.sound("distant_whisper",ahead(-2,0));
            case "strong" -> { sound("pulse"); child.project(mc,ahead(4,1),45,0); }
            case "rain" -> Voice.M.say("Я знаю, де ти живеш.");
            case "knock" -> {
                knocking=true;
                knocks(pos,1);
                knocks(pos,200);
                later(238,()->{
                    if (knocking) {
                        Reader.sound("cold",pos);
                        Voice.M.say("Відчини... Мені холодно...");
                    }
                });
                later(289,()->{ if (knocking) Voice.X.say("ЦЕ НЕ Я. НЕ ВІДЧИНЯЙ."); });
            }
            case "ignored" -> {
                knocking=false;
                Voice.M.say("Невихований хлопчик.");
                audio.footsteps(true);
            }
            case "opened" -> {
                knocking=false;
                mother.project(mc,pos.add(0,-.5,0),26,1);
                sound("slam");
                later(20,this::scare);
            }
            case "delirium" -> {
                delirium=reversal=240;
                audio.footsteps(false);
                imitate("block.chest.open",ahead(-2,1));
                later(45,()->imitate("block.wood.step",mc.player.position().add(0,4,0)));
                later(83,()->imitate("entity.creeper.primed",ahead(-1,0)));
                later(112,()->child.project(mc,window(),56,0));
            }
            case "mirror" -> doubleVision.start(mc,ahead(5,0),false);
            case "eyes" -> { stare=85; Voice.O.say("Дивись мені в очі."); sound("tension"); }
            case "safe" -> { stare=0; sound("distorted_echo"); }
            case "taken" -> { stare=0; blackout=35; sound("slam"); Voice.X.say("Чорний король. Зроби хід."); }
            case "free" -> { sound("incident_2"); Voice.X.say("Ходімо звідси."); }
            case "family" -> {
                red=225;
                Voice.M.say("Він наш син.");
                later(38,()->Voice.O.say("А ти будеш наступним."));
                later(76,()->Voice.X.say("Залиште його в спокої!"));
                later(117,()->Voice.M.say("Мовчи. Ти завжди був невдячним."));
                later(160,()->{
                    Voice.X.say("Я НЕ ХОЧУ БІЛЬШЕ БУТИ З ВАМИ!");
                    sound("cry");
                    child.project(mc,ahead(3,0),65,3);
                    mother.project(mc,ahead(4,-1),65,1);
                    father.project(mc,ahead(4,1),65,2);
                });
            }
            case "carrier","witness" -> {
                audio.quiet(180);
                broken=140;
                for (int n=0;n<5;n++) later(n*32+1,()->mc.getSoundManager().play(
                    new net.minecraft.client.resources.sounds.SimpleSoundInstance(Archive.id("pulse"),
                    net.minecraft.sounds.SoundSource.PLAYERS,.8f,1,net.minecraft.util.RandomSource.create(),
                    false,0,net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE,0,0,0,true)));
                Voice.O.say("Цей підійде.");
                later(35,()->Voice.M.say("Так... Він достатньо сильний."));
                later(69,()->Voice.X.say("НІ! ТІЛЬКИ НЕ ЙОГО!"));
                if (name.equals("carrier")) {
                    carrier=160;
                    later(80,()->doubleVision.start(mc,ahead(4,0),true));
                    later(205,()->Voice.X.say("Тепер ти розумієш? Їм потрібне нове тіло. Твоє."));
                } else {
                    mother.project(mc,pos.add(1,-.5,1),160,1);
                    father.project(mc,pos.add(-1,-.5,1),160,2);
                    for (int i=0;i<160;i++) later(i,()->mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,
                        pos.x+Math.random()-.5,pos.y+Math.random(),pos.z+Math.random()-.5,0,.04,0));
                }
            }
            case "dawn" -> Voice.X.say("Я довго не зможу їх стримувати. Залишилося дві ночі. Підготуйся.");
        }
    }
    private void imitate(String id,Vec3 at) {
        mc.getSoundManager().play(new net.minecraft.client.resources.sounds.SimpleSoundInstance(
            Identifier.withDefaultNamespace(id),net.minecraft.sounds.SoundSource.HOSTILE,.85f,1,
            net.minecraft.util.RandomSource.create(),false,0,net.minecraft.client.resources.sounds.SoundInstance.Attenuation.LINEAR,
            at.x,at.y,at.z,false));
    }
    private void tickThird() {
        if (doubleVision.tick(mc)) scare();
        if (lie>0 && --lie%24==0) SecondDay.glitch=5;
        if (drink>0) {
            drink--;
            if (drink>1100) mc.player.setXRot(mc.player.getXRot()+(float)Math.sin(drink*.19)*.28f);
            if (drink<=900 && drink>600 && drink%80==0) sound("reverse_whisper");
            if (drink<=600 && drink>300 && drink%90==0) child.project(mc,ahead(4,1),40,0);
            if (drink==220) scare();
        }
        if (carrier>0 && --carrier<90) mc.player.setXRot(mc.player.getXRot()+(carrier%2==0?.48f:-.48f));
        if (broken>0 && --broken==80) SecondDay.glitch=81;
        if (reversal>0) reversal--;
        if (delirium>0) delirium--;
        if (red>0) red--;
        if (stare>0) stare--;
    }
    private void drawThird(GuiGraphicsExtractor g,int w,int h) {
        int x=w/2,y=h/2;
        if (drink>900 && drink<=1100) g.fill(0,0,w,h,0x55338562);
        if (red>0) g.fill(0,0,w,h,0x78a20000);
        if (delirium>120) {
            g.fill(x-93,h-24,x+93,h,0xff090709);
            g.text(mc.font,"Чуже тіло",x-25,h-19,0xffdd9999);
        } else if (delirium>60) {
            g.fill(0,0,w,h,0xac5a0000);
            g.text(mc.font,"Ви померли!",x-33,y-20,0xffffffff);
        }
        if (stare>0) {
            g.fill(0,0,w,h,0xe9040306);
            for (int side:new int[]{-1,1}) {
                int u=x+side*30;
                g.fill(u-12,y-3,u+12,y+3,0xffffffff);
                g.fill(u-3,y-3,u+3,y+3,0xff171216);
            }
        }
        if (carrier>0) {
            var rng=new java.util.Random(2917241632L);
            for (int i=0;i<22;i++) {
                int d=rng.nextInt(h), slope=rng.nextInt(3)-1;
                int length=26+rng.nextInt(45);
                for (int j=0;j<length;j++) {
                    int u=i%2==0?j:w-1-j;
                    if (j%6==0) slope=rng.nextInt(3)-1;
                    d+=slope;
                    if (j*160<length*(160-carrier)) {
                        g.fill(u,d,u+1,d+(j<length/3?3:2),0xed070308);
                        if (j%17==9) for (int b=0;b<8;b++)
                            g.fill(u+b,d-b,u+b+1,d-b+1,0xbb080208);
                    }
                }
            }
        }
    }
}
