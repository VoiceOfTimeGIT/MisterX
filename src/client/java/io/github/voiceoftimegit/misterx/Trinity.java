package io.github.voiceoftimegit.misterx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.voiceoftimegit.misterx.mixin.BlockAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import static java.lang.Math.*;

public final class Trinity {
    public static final class Anchor extends Display.BlockDisplay {
        public Frame frame;
        Anchor(ClientLevel l) { super(EntityTypes.BLOCK_DISPLAY,l); }
    }
    private Anchor anchor;
    private Frame frame;
    private int life,id;
    private float yaw;
    void update(String cue,BlockPos b) {
        frame=new Frame(cue.charAt(1)-48,cue.charAt(2)-48,b.getY());
        id=b.getX(); yaw=b.getZ(); life=14;
    }
    // A short lease lets a destroyed target disappear even when its owner disconnects.
    private final java.util.Map<String,Trinity> effects=new java.util.HashMap<>();
    private net.minecraft.world.phys.Vec3 fixed;
    void effect(String cue,BlockPos pos) {
        int split=cue.indexOf('/');
        String name=cue.substring(0,split);
        int time=Integer.parseInt(cue.substring(split+1));
        int kind=switch(name) {
            case "hand" -> 4;
            case "eye" -> 5;
            case "rift" -> 6;
            case "mother","motherX" -> 7;
            default -> 8;
        };
        var fx=effects.computeIfAbsent(kind+":"+(kind>=7?0:pos.asLong()),k->new Trinity());
        fx.fixed=net.minecraft.world.phys.Vec3.atBottomCenterOf(pos);
        fx.frame=new Frame(kind,name.endsWith("X")?1:0,time);
        fx.life=7;
    }
    void clear() {
        effects.values().forEach(Trinity::clear);
        effects.clear();
        if(anchor!=null) anchor.discard();
        anchor=null; life=0;
    }
    void tick(Minecraft mc) {
        effects.values().removeIf(fx->{ fx.tick(mc); return fx.life<=0; });
        if(life<=0) return;
        if(--life==0) { clear(); return; }
        var e=mc.level.getEntity(id);
        if(fixed==null&&e==null) return;
        var at=fixed!=null?fixed:e.position();
        if(fixed!=null && frame.f!=6)
            yaw=(float)toDegrees(atan2(at.x-mc.player.getX(),mc.player.getZ()-at.z));
        if(fixed==null && e instanceof net.minecraft.world.entity.animal.golem.IronGolem) e.setInvisible(true);
        if(anchor==null||anchor.isRemoved()) {
            anchor=new Anchor(mc.level);
            int n=-18000;
            while(mc.level.getEntity(n)!=null) n--;
            anchor.setId(n);
            ((BlockAccess)(Display.BlockDisplay)anchor).misterx$block(Blocks.BLACKSTONE.defaultBlockState());
            anchor.setPos(at); anchor.setYRot(yaw); anchor.setOldPosAndRot();
            mc.level.addEntity(anchor);
        }
        anchor.setPos(at); anchor.setYRot(yaw); anchor.frame=frame;
    }

    public record Frame(int f,int move,int step) {
        public void draw(PoseStack pose,SubmitNodeCollector nodes,float age) {
            if(f>=4 && f<=6) {
                String texture=f==4?"grip":f==5?"vigil":"rift";
                nodes.submitCustomGeometry(pose,RenderTypes.entityCutout(Archive.id("textures/entity/"+texture+".png")),
                    (p,v)->new Mesh(p,v,255).effect(f,step,age));
                return;
            }
            if(f>=7) {
                int parent=f-6;
                nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucent(Archive.id("textures/entity/trinity.png")),
                    (p,v)->new Mesh(p,v,move==1?134:178).body(parent,0,step,age));
                if(move==1) nodes.submitCustomGeometry(pose,RenderTypes.entityCutout(Archive.id("textures/entity/fracture.png")),
                    (p,v)->new Mesh(p,v,255).scar());
                nodes.submitCustomGeometry(pose,RenderTypes.entityCutout(Archive.id("textures/entity/seals.png")),
                    (p,v)->new Mesh(p,v,255).seal(parent,0,step,age));
                return;
            }
            pose.pushPose();
            if(f==3 && move==2 && step>=0) {
                float bend=Math.min(1,step/15f);
                pose.translate(0,-1.09f*bend,0);
                pose.rotate(new org.joml.Quaternionf().rotationZ(step<110?.17f*(float)sin(age*2.3):.09f));
            }
            nodes.submitCustomGeometry(pose,RenderTypes.entityCutout(Archive.id("textures/entity/trinity.png")),
                (p,v)->new Mesh(p,v,255).body(f,move,step,age));
            pose.popPose();
            if(move==3 || (move<2 && step>=0&&step<=(f==3?70:50)))
                nodes.submitCustomGeometry(pose,RenderTypes.entityCutout(Archive.id("textures/entity/seals.png")),
                    (p,v)->new Mesh(p,v,255).seal(f,move==3?1:move,move==3?step%75:step,age));
        }
    }
    private record Mesh(PoseStack.Pose pose,VertexConsumer out,int alpha) {
        void vertex(double x,double y,double z,double u,double v,int rgb,double nx,double nz) {
            out.addVertex(pose,(float)x,(float)y,(float)z).setColor(rgb>>16,(rgb>>8)&255,rgb&255,alpha)
                .setUv((float)u,(float)v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0)
                .setNormal(pose,(float)nx,.3f,(float)nz);
        }
        // Tapered, sheared limbs and curved masks use the four quadrants of the skin.
        void part(int mask,int color,double x,double y,double z,double w,double h,double d,double dx,double dz,double taper) {
            int n=mask>0?32:10,m=mask>0?18:5;
            for(int j=0;j<m;j++) for(int i=0;i<n;i++) for(int k=0;k<4;k++) {
                double t=(j+(k>=2?1:0))/(double)m,s=(i+(k==1||k==2?1:0))/(double)n;
                double a=(s-.5)*2*PI,nx=sin(a),nz=cos(a);
                double r=sqrt(max(0,4*t*(1-t)))*(1+taper*(2*t-1));
                boolean face=mask>0&&nz>=0;
                double u=face?(mask==2?.75:.25)+nx*r*.246:.505+s*.49;
                double v=face?(mask==3?.995:.495)-t*.49:.995-t*.49;
                vertex(x+dx*t+w*r*nx,y+h*t,z+dz*t+d*r*nz,u,v,color,nx,nz);
            }
        }
        void scar() {
            for(int i=0;i<4;i++) {
                double u=i==1||i==2?1:0,v=i<2?1:0;
                vertex(2*u-1,6.2-2*v,1.24,u,v,0xffffff,0,1);
            }
        }
        void effect(int f,int step,float age) {
            if(f==4) {
                double h=Math.min(1,(step+2)/40.);
                for(int s:new int[]{-1,1}) {
                    double x=s*(1-.48*h);
                    part(0,0xffccff,s*.84,-.35,0,.36,.4+h,.26,x-s*.84,0,.3);
                    for(int j=-2;j<=2;j++)
                        part(0,0xffddff,x+j*.12,h*.73,0,.082,.3+h*(.63-.09*abs(j)),.095,-s*.18*h,.16*sin(age*.22+j),-.56);
                }
            } else if(f==5) {
                double lid=step>=80?1:.3+.36*step/80.+.06*sin(age*.25);
                for(int i=0;i<40;i++) for(int j=0;j<12;j++) for(int k=0;k<4;k++) {
                    double a=(i+(k==1||k==2?1:0))*PI/20,b=((j+(k>=2?1:0))/12.-.5)*PI;
                    double x=sin(a)*cos(b),y=sin(b),z=cos(a)*cos(b);
                    vertex(x*1.35,1.15+y*1.15*lid,z*1.04,.5+.49*x,.5-.49*y,0xffffff,x,z);
                }
            } else {
                for(int i=0;i<4;i++) {
                    double u=i==1||i==2?1:0,v=i<2?1:0;
                    vertex(5*u-2.5,.065,5*v-2.5,u,v,step>=20?0xff9999:0xffffff,0,1);
                }
            }
        }
        void body(int f,int move,int step,float a) {
            int skin=f==1?0xffbaa9:f==2?0xb6a8a5:0x9edfff;
            double spasm=f==3&&((move==0&&step>=30&&step<=69)||(move==2&&step<110)||move==3)?.24*sin(a*4):0;
            double lift=step<0?-.54:step<40?step/40.:max(0,1-(step-40)/7.)*-.7;
            if(move==2 && f==1) lift=1.75*min(1,step/35.);
            double sway=.09*sin(a*.12)+spasm,b=.08*sin(a*.1)+lift*.28;
            part(0,skin,0,1.3,0,.98,3.45+b,.75,sway,0,.52);
            part(0,0xffffff,sway,3.8+b,0,.57,1.55,.55,0,.25,0);
            for(int s:new int[]{-1,1}) {
                double kneel=f==3 && move==2 ? max(0,min(1,step/15.)):0;
                double walk=step>65 && move<2?.35*s*sin(a*.5):0;
                if(kneel>0) {
                    // The shin folds back while the knee moves in front of the descending hips.
                    double ground=1.09*kneel;
                    part(0,skin,.7*s,ground,.7*kneel,.37,2.24-ground,.43,-s*.3,-.7*kneel,.2);
                    part(0,skin,.7*s,ground,-.86*kneel,.35,1.17-.63*kneel,.4,0,1.62*kneel,.1);
                } else {
                    part(0,skin,.74*s,0,walk,.39,2.24,.43,-s*.3,-walk,.2);
                    part(0,skin,.74*s,0,walk+.22,.4,.42,.62,0,0,0);
                }
                for(int i=0;i<5;i++)
                    part(0,0xffedc8,.13*s,2.68+i*.24+b,.56,.22,.48,.14,s*(.65+i*.065),-.28,-.35);
                double reach=lift*(f==2?1.6:.95)+spasm*s+kneel;
                part(0,skin,1.61*s,2.4+reach,0,.46,2.16+b-reach,.46,sway-.68*s,0,.28);
                part(0,skin,1.94*s,.91+reach,.67,.34,1.87,.38,-.33*s,-.67,.31);
                for(int j=-2;j<=2;j++)
                    part(0,0xffebcf,1.94*s+j*.16,.15+reach+abs(j)*.08,1.16,.074,1,.1,-j*.05,-.48,.85);
                if(f==1) for(int j=0;j<8;j++)
                    part(0,0xff7744,s*(.62+j*.106+.15*sin(a*.11+j)),1.45+j*.21,-.49,.18,4.29+b-j*.21,.26,-s*.56,.45,.28);
                if(f>=2) for(int j=0;j<4;j++)
                    part(0,skin,s*(.58+j*.23),4+b,-.15,.2,2.54-j*.34,.21,s*.65,-.45,-.9);
                if(f==3) part(s<0?1:2,0xdbd3da,s*1.14,3.73+b,.24,.55,1.26,.52,spasm,.2,0);
            }
            part(f,0xffffff,sway,4.26+b,.43,.87,1.89,.78,spasm,-.1,0);
        }
        void seal(int f,int move,int step,float age) {
            double radius=f==1?(move==0?7:6):f==2?2:move==0?6:step<40?1:(step-40)*.65;
            for(int i=0;i<96;i++) for(int j=0;j<4;j++) {
                double t=(i+(j>=2?1:0))/96.,a=t*PI*2+age*.032;
                boolean outer=j==1||j==2;
                double r=radius+(outer?.38:-.38);
                double x=sin(a)*r,z=cos(a)*r,y=.06;
                if(f==2&&move==0) { y=4.8+z; z=1.36; }
                if(f==2&&move==1) { x=(outer?1:-1)*2.5; z=t*16; }
                vertex(x,y,z,(i%8+(j>=2?1:0))/8.,(f-1+(outer?.99:.01))/3.,0xffffff,0,1);
            }
        }
    }
}
