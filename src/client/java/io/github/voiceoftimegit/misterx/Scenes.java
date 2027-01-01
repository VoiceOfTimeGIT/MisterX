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
        trinity.clear();
        eclipse=0;
        queue.clear();
        resetFourth();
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
        resetFourth();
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
        tickFourth();
        trinity.tick(mc);
        if(eclipse>0) eclipse--;
        typed++;
        if (SecondDay.glitch>0) SecondDay.glitch--;
        if (SecondDay.frozen>0) SecondDay.frozen--;
        if (blackout>0) blackout--;
        if (flash>0) flash--;
        if (arrival>0) arrival--;
        if (peek>0) peek--;
        if (lunge>0) lunge--;
        for (var cue:List.copyOf(queue)) {
            if (cue.due()<=ticks && queue.remove(cue)) cue.action().run();
        }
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
        if(eclipse>0) g.fill(0,0,w,h,0x4802000c);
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
        drawFourth(g,w,h);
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
    private int control,effort,heading,fade,transfer,aid,sickness,risk,flight,shock;
    private String caption="";
    private BlockPos campus;
    private Vec3 circle,enemy;
    private boolean victim, female, escaping;

    private final Watcher spirit=new Watcher();
    private Vec3 spiritAt;
    private final Watcher[] pupils={new Watcher(),new Watcher(),new Watcher()};
    private void resetFourth() {
        control=effort=heading=fade=transfer=aid=sickness=risk=flight=shock=0;
        campus=null; circle=enemy=null; escaping=false;
        spirit.clear(); spiritAt=null;
        for (var pupil:pupils) pupil.clear();
    }
    private void banner(String text,int duration) { caption=text; heading=duration; }
    private void heartbeat() {
        mc.getSoundManager().play(new net.minecraft.client.resources.sounds.SimpleSoundInstance(Archive.id("pulse"),
            net.minecraft.sounds.SoundSource.PLAYERS,.7f,1,net.minecraft.util.RandomSource.create(),false,0,
            net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE,0,0,0,true));
    }
    private void trio() {
        blackout=20;
        child.project(mc,ahead(-3,0),105,0);
        mother.project(mc,ahead(-4,-1),105,1);
        father.project(mc,ahead(-4,1),105,2);
    }
    void fourth(String cue,BlockPos at) {
        switch (cue) {
            case "morning" -> {
                audio.quiet(1200);
                for (int i=0;i<20;i++) later(i*60+1,this::heartbeat);
                Voice.X.say("Ти ще пам’ятаєш своє ім’я?");
                later(65,()->Voice.X.say("Вони вже почали."));
                later(120,()->Voice.X.say("У мене залишилося зовсім мало часу."));
            }
            case "symptoms" -> {
                risk=at.getX(); sickness=95;
                Reader.sound("distant_whisper",ahead(-2,0));
                if (risk>=25) audio.footsteps(false);
                if (risk>=50) { carrier=90; child.project(mc,ahead(6,0),60,0); }
                if (risk>=75) { doubleVision.start(mc,ahead(5,0),false); Voice.M.say("Він уже пішов."); sound("distorted_echo"); }
            }
            case "box" -> { sound("knock"); Voice.O.say("Забери посилку. "+at.getX()+" / "+at.getY()+" / "+at.getZ()); }
            case "look" -> {
                Reader.sound("look",ahead(-2,0));
                Voice.O.say("Подивись на мене.");
                father.project(mc,ahead(-15,0),280,2);
            }
            case "return" -> {
                Voice.X.say("Звідки в тебе цей ключ?");
                later(65,()->Voice.X.say("Я думав, лікар знищив його..."));
                later(120,()->Voice.X.say("Тобі доведеться повернутися туди востаннє."));
            }
            case "locked" -> banner("Потрібен ключ B07",70);
            case "diary" -> Voice.X.say("Подивись у мій щоденник. Зіграєш зі мною ще раз?");
            case "enter" -> { blackout=18; sound("slam"); banner("B07  /  НЕ ВХОДИТИ",95); }
            case "read" -> sound("tension");
            case "needTape" -> banner("Забери касету з коробки",80);
            case "audio" -> { sound("tape"); later(598,this::trio); }
            case "chess" -> mc.gui.setScreen(new FourthScreen("chess"));
            case "thanks" -> {
                Voice.X.say("Ти справді захотів зі мною зіграти?");
                later(60,()->Voice.X.say("Навіть після всього, що я зробив?.."));
                later(125,()->Voice.X.say("Дякую."));
            }
            case "chase" -> {
                Voice.M.say("ЩО ТИ ЙОМУ СКАЗАВ?!");
                later(32,()->Voice.O.say("Поклади це на місце."));
                later(65,()->Voice.X.say("БІЖИ! До ліфта в кінці коридору!"));
                flight=1; escaping=true;
            }
            case "out" -> { blackout=15; if (escaping) Voice.X.say("Вихід нагорі. Не озирайся!"); }
            case "outside" -> { escaping=false; flight=0; mother.clear(); father.clear(); audio.quiet(45); }
            case "night" -> banner("ЧЕТВЕРТА НІЧ  •  До перенесення одна доба",140);
            case "inside" -> {
                imitate("block.chest.open",ahead(-2,0));
                later(38,()->audio.footsteps(false));
                later(78,()->sound("scratch"));
                later(118,()->sound("cry"));
                later(175,()->Reader.sound("lies",ahead(-1,0)));
                later(226,()->sound("incident_2"));
            }
            case "control" -> {
                control=150; effort=0;
                father.project(mc,ahead(9,4),147,2);
                Voice.O.say("Тепер слухай мене.");
                later(38,()->Voice.O.say("Зроби крок уперед."));
            }
            case "bar" -> effort=at.getX();
            case "safe","fail" -> { control=0; father.clear(); if (cue.equals("fail")) { female=false; shock=16; blackout=32; sound("gasp"); } else sound("fold"); }
            case "fake" -> {
                doubleVision.start(mc,ahead(5,0),false);
                if (mc.player.connection.getOnlinePlayers().size()==1)
                    mc.gui.hud.getChat().addClientSystemMessage(Component.literal("<"+mc.player.getGameProfile().name()+"> Я вже проходив це. Не використовуй сироватку. Він обманює тебе."));
            }
            case "school" -> {
                flight=0; escaping=false;
                campus=at; blackout=32; doubleVision.clear(); sound("slam");
                banner("ШКОЛА  /  Знайди три спогади",120);
            }
            case "scene0","scene1","scene2" -> {
                campus=at;
                int n=cue.charAt(5)-'0';
                var b=Vec3.atBottomCenterOf(campus.offset(MemoryRooms.STOPS[n]));
                if (n==1) {
                    sound("knock"); later(30,()->sound("trip"));
                    later(70,()->{ sound("incident_4"); if (spiritAt==null) banner("МАМА ВСЕ ВИРІШИТЬ",100); });
                    Voice.X.say("Я тоді навіть не зрозумів, що зробив не так.");
                } else {
                    sound("classroom");
                    for (int i=0;i<3;i++) pupils[i].project(mc,b.add(-3+i*2,0,1.6),115,3);
                    child.project(mc,b.add(-3,0,-2),115,3);
                    if (n==0) Voice.X.say("Я просто хотів, щоб мене покликали.");
                    else {
                        Voice.X.say("Вони сміються з мене... Чому вони знову сміються з мене?");
                        for (int i=1;i<80;i++) {
                            int offset=i;
                            later(i,()->child.move(b.add(-3+.09*Math.sin(offset*2),0,-2)));
                        }
                        later(72,()->{
                            for (int i=0;i<3;i++) pupils[i].project(mc,b.add(-3+i*2,0,1.6),50,0);
                        });
                        later(84,()->{ blackout=17; sound("slam"); });
                    }
                }
            }
            case "office" -> { campus=at; Voice.O.say("Я пам’ятаю кожного, хто був у цій кімнаті. Вони теж думали, що можуть мені відмовити. Дивись мені в очі."); }
            case "position" -> {
                father.project(mc,Vec3.atBottomCenterOf(at),220,2);
                hunter.project(mc,Vec3.atBottomCenterOf(at.south()),90,2);
            }
            case "caughtEye" -> { female=false; shock=15; blackout=30; sound("gasp"); }
            case "run" -> { hunter.clear(); flight=1; Voice.X.say("Ключ у нас! До виходу!"); }
            case "boy" -> {
                campus=at;
                flight=0; father.clear(); mother.clear();
                child.clear();
                heading=0;
                spiritAt=ahead(1.45,.18);
                spirit.project(mc,spiritAt,340,4);
                Voice.X.say("Я знаю, що ти боїшся мене. Я теж себе боюся.");
                later(78,()->{ if (campus!=null) Voice.X.say("Завтра вони спробують забрати твоє тіло."); });
                later(145,()->{ if (campus!=null) Voice.X.say("Якщо я перестану себе контролювати... Пообіцяй, що зупиниш мене."); });
                later(200,()->{ if (campus!=null) mc.gui.setScreen(new FourthScreen("dialog")); });
            }
            case "reject" -> { sound("chorus"); lunge=14; }
            case "home" -> { spirit.clear(); spiritAt=null; hunter.clear(); if (mc.gui.screen() instanceof FourthScreen screen) screen.onClose(); campus=null; flight=0; child.clear(); mother.clear(); father.clear(); blackout=25; }
            case "target","help" -> {
                victim=cue.equals("target"); transfer=1; circle=Vec3.atBottomCenterOf(at);
                Voice.M.say("Навіщо чекати до завтра?");
                later(65,()->Voice.O.say("Він уже майже готовий."));
                later(241,()->{ Voice.X.say("Я СКАЗАВ НЕ ЧІПАТИ ЙОГО!"); sound("slam"); fade=16; });
                later(258,()->audio.quiet(90));
            }
            case "aid" -> aid=35;
            case "warning" -> {
                imitate("entity.lightning_bolt.thunder",ahead(7,0));
                Voice.X.say("Я більше не зможу їх стримувати.");
                later(75,()->Voice.X.say("Коли сонце зайде наступного разу, все закінчиться."));
                later(155,()->Voice.X.say("Візьми із собою сироватку. І, будь ласка... Не забудь мене."));
            }
            case "last" -> banner("ДЕНЬ 5  /  ОСТАННІЙ ДЕНЬ",155);
        }
    }
    private void tickFourth() {

        if (heading>0) heading--;
        if (fade>0) fade--;
        if (aid>0) aid--;
        if (shock>0) shock--;
        spirit.tick(mc);
        if (spiritAt!=null && ticks%9==0) {
            mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME,
                spiritAt.x+Math.cos(ticks)*.39,spiritAt.y+Math.random()*.65,spiritAt.z+Math.sin(ticks)*.25,0,.008,0);
        }
        for (var pupil:pupils) pupil.tick(mc);
        if (control>0) {
            if (--control>110) mc.player.setYRot(mc.player.getYRot()-.6f);
        }
        if (sickness>0) {
            sickness--;
            if (risk>=25) mc.player.setXRot(mc.player.getXRot()+(sickness%2==0?.12f:-.12f));
            if (risk==100 && sickness<18) mc.player.setYRot(mc.player.getYRot()+2);
        }
        if (flight>0) {
            if (flight%110==1) {
                enemy=ahead(-5,0);
                mother.clear(); father.clear();
                boolean m=flight%220==1;
                (m?mother:father).project(mc,enemy,110,m?1:2);
                sound("siren");
            }
            if (flight==42) { female=true; shock=13; sound("scratch"); }
            if (flight==153) { female=false; shock=16; sound("gasp"); }
            if (flight==86) Voice.M.say("Вихід праворуч. Залишайся тут.");
            enemy=enemy.add(mc.player.position().subtract(enemy).normalize().scale(.074));
            mother.move(enemy); father.move(enemy);
            if (enemy.distanceTo(mc.player.position())<.8) { scare(); enemy=ahead(-7,0); }
            if (++flight>1100) flight=0;
        }
        if (transfer>0) {
            if (victim) circle=mc.player.position();
            for (int i=0;i<10;i++) {
                double a=transfer*.09+i*.6283;
                mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,circle.x+2*Math.cos(a),circle.y+.12,circle.z+2*Math.sin(a),0,.025,0);
            }
            if (transfer%28==1 || transfer%Math.max(28,40-transfer/16)==0) heartbeat();
            if (victim && transfer>70) {
                SecondDay.glitch=4;
                carrier=155-transfer/2;
                mc.player.setXRot(mc.player.getXRot()+(transfer%2==0?.42f:-.42f));
            }
            if (++transfer>242) { transfer=0; carrier=0; }
        }
    }
    private void drawFourth(GuiGraphicsExtractor g,int w,int h) {
        if (flight>0) g.fill(0,0,w,h,flight%30<15?0x6ab10000:0x35b10000);
        if (shock>0) {
            int size=h+Math.max(0,16-shock)*h/45;
            g.fill(0,0,w,h,0xee000000);
            g.blit(GuiPipeline.TEXTURED,Archive.id("textures/gui/parents.png"),(w-size)/2,h/2-size*3/5,
                female?0:size,0,size,size*3/2,size*2,size*3/2);
        }
        if (fade>0) g.fill(0,0,w,h,0xfaffffff);
        String label=heading>0?caption:"";
        if (control>0) label="Утримуй Shift • опір";
        if (transfer>0) label=victim?"ПЕРЕНЕСЕННЯ СВІДОМОСТІ":"Утримуй Shift біля носія";
        int progress=transfer>0?Math.min(99,transfer/2):Math.min(100,effort);
        if (transfer>0||control>0) {
            g.fill(w/2-101,h/2+20,w/2+101,h/2+29,0xdd171117);
            g.fill(w/2-100,h/2+21,w/2-100+progress*2,h/2+28,aid>0?0xff79dcff:0xffb44242);
            label+="  "+progress+"%";
        }
        if (!label.isEmpty()) {
            int x=(w-mc.font.width(label))/2;
            g.fill(x-8,h/2-14,w-x+8,h/2+9,0xd50e090d);
            g.text(mc.font,label,x,h/2-7,0xffffded0);
        }
    }
    private int eclipse;
    private final Trinity trinity=new Trinity();
    void fifth(String cue,BlockPos at) {
        if(cue.contains("/")) { trinity.effect(cue,at); return; }
        if(cue.matches("b[123][0-3]")) { trinity.update(cue,at); if(cue.equals("b33")) eclipse=7; return; }
        if(cue.startsWith("warn")) {
            String warning=switch(cue) {
                case "warn12" -> { Voice.M.say("Я краще знаю, що для тебе добре."); sound("grip"); yield "Руки • тікай від захвату!"; }
                case "warn22" -> { Voice.O.say("Від мене нічого не приховаєш."); sound("vigil"); yield "Збий очі стрілами або відвернись!"; }
                case "warn32" -> { Voice.X.say("ПЕРЕСТАНЬТЕ СМІЯТИСЯ З МЕНЕ!"); sound("classroom"); sound("fit"); yield "Тріщини • рухайся!"; }
                case "warn33" -> { sound("three"); yield "Три особистості • ухиляйся!"; }
                case "warn10" -> "Печатка • відійди за коло!";
                case "warn11" -> "Клітка • стань усередині!";
                case "warn20" -> "Не дивись йому в очі!";
                case "warn21" -> "Ривок • ухились убік!";
                case "warn30" -> "Спазми • відійди!";
                default -> "Перестрибни хвилю!";
            };
            mc.player.sendOverlayMessage(Component.literal(warning).withColor(0xffdbab));
            sound("pulse");
            return;
        }
        switch(cue) {
            case "blind" -> { SecondDay.glitch=36; sound("distorted_echo"); }
            case "burst" -> sound("rupture");
            case "shatter" -> sound("scratch");
            case "caught" -> mc.player.sendOverlayMessage(Component.literal("Удар по руках звільнить друга!"));
            case "spent" -> mc.player.sendOverlayMessage(Component.literal("Виснаження • +50% шкоди на 4 с"));
            case "together" -> mc.player.sendOverlayMessage(Component.literal("Вийди з печатки • відвернись • стрибай!"));
            case "99000" -> Voice.M.say("Сьогодні в палаті звільниться ліжко. Ми вже вписали твоє ім’я.");
            case "102000" -> Voice.X.say("Пам’ятаєш партію? Білий король зупинить маму. Чорний — тата.");
            case "106000" -> { sound("telephone_o"); Voice.O.say("О шостій. Хол лікарні. Коли скло потемніє, торкнись його."); }
            case "108000" -> { sound("slam"); Voice.X.say("За склом ми всі троє. Коли мене почне трясти, покажи мені наш останній спогад."); }
            case "enter1" -> Voice.M.say("Я тільки хотіла, щоб у нього завжди був друг.");
            case "enter2" -> { sound("slam"); Voice.O.say("Дивись мені в очі. Тепер ти будеш нашим сином."); }
            case "enter3" -> { sound("slam"); Voice.X.say("Я відчуваю їх обох... Зараз! Введи сироватку!"); }
            case "break1" -> Voice.M.say("Хто дозволив тобі зробити хід?");
            case "break2" -> Voice.O.say("Не смій відводити погляд!");
            case "break3" -> Voice.X.say("Я пам’ятаю... Ти залишився зі мною.");
            case "serum" -> { sound("gasp"); Voice.X.say("Їхні голоси стихають. Допоможи мені вийти."); }
            case "free" -> {
                trinity.clear();
                child.project(mc,ahead(3,0),170,4);
                Voice.X.say("Чуєш? Вперше в голові тільки мій голос.");
                later(85,()->Voice.X.say("Дякую... Тепер я сам."));
            }
            case "silence" -> { trinity.clear(); Voice.X.say("Я просто хотів, щоб зі мною пограли..."); }
            case "left" -> mc.gui.hud.getChat().addClientSystemMessage(Component.literal("MisterX left the game").withColor(0xffff55));
        }
    }
}
