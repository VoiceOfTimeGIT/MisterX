package io.github.voiceoftimegit.misterx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import org.joml.Quaternionf;

/** Client-only school memory. Position and yaw use the vanilla display renderer. */
public final class Schoolboy {
    public static final class Anchor extends Display.BlockDisplay {
        Anchor(ClientLevel level) { super(EntityTypes.BLOCK_DISPLAY,level); }
    }
    private record Vertex(float x,float y,float z,float u,float v,int color,float nx,float ny,float nz) {}
    private record Ring(double y,double x,double z,double width,double depth) {}
    private static final List<Vertex> BODY=new ArrayList<>(), HEAD=new ArrayList<>(), EARS=new ArrayList<>();
    private static final int NAVY=0x4a6485,SLATE=0x38465c,INK=0x243041,SKIN=0xe6bfa4;
    private static final int WHITE=0xedfaff;
    private static Ring row(double y,double x,double z,double w,double d) { return new Ring(y,x,z,w,d); }
    private static Vertex vertex(Ring r,int i,int n,int color) {
        double a=2*Math.PI*i/n, nx=Math.sin(a),nz=Math.cos(a);
        // Wrap the weave around each section of clothing.
        return new Vertex((float)(r.x+nx*r.width),(float)r.y,(float)(r.z+nz*r.depth),
            (float)i/n,(float)(r.y*4%1),color,(float)nx,.12f,(float)nz);
    }
    private static void loft(List<Vertex> mesh,int color,Ring... rows) {
        int n=20;
        for(int k=1;k<rows.length;k++) for(int i=0;i<n;i++) {
            mesh.add(vertex(rows[k-1],i,n,color));
            mesh.add(vertex(rows[k-1],i+1,n,color));
            mesh.add(vertex(rows[k],i+1,n,color));
            mesh.add(vertex(rows[k],i,n,color));
        }
    }
    private static void oval(List<Vertex> mesh,int color,double x,double y,double z,double w,double h,double d) {
        var rings=new Ring[7];
        for(int i=0;i<7;i++) {
            double a=(i-3)*Math.PI/6;
            rings[i]=row(y+h*Math.sin(a),x,z,w*Math.cos(a),d*Math.cos(a));
        }
        loft(mesh,color,rings);
    }
    private static void panel(int color,double y,double z,double x,double w,double y2,double z2,double x2,double w2) {
        for(double[] p:new double[][]{{x-w,y,z},{x+w,y,z},{x2+w2,y2,z2},{x2-w2,y2,z2}})
            BODY.add(new Vertex((float)p[0],(float)p[1],(float)p[2],.72f,.55f,color,0,0,1));
    }
    private static double bump(double x,double y,double rx,double ry) {
        return Math.exp(-x*x/(rx*rx)-y*y/(ry*ry));
    }
    private static Vertex face(int i,int j) {
        double a=Math.PI*2*i/48, t=j/32.0, nx=Math.sin(a),nz=Math.cos(a);
        double jaw=Math.min(1,.86+.45*t);
        double radius=Math.sqrt(Math.max(0,1-Math.pow(Math.abs(2*t-1),2.35)));
        double x=.123*nx*radius*jaw,y=.316*t;
        double z=.133*nz*radius+.061*(1-t);
        double u=.5+x*3.39, v=1.015-1.18*t;
        boolean front=nz>.04;
        if (front) {
            z+=nz*(.035*bump(u-.5,v-.61,.072,.119)+.012*bump(u-.5,v-.76,.14,.07)
                -.013*bump(Math.abs(u-.5)-.165,v-.41,.103,.054));
        }
        if (!front || t>.85 || (t<.46 && Math.abs(nx)>.95)) {
            u=.08+.065*nx;
            v=.11+.05*nz;
        }
        return new Vertex((float)x,(float)y,(float)z,(float)u,(float)v,0xffffff,(float)(nx*.65),(float)(t-.42),(float)nz);
    }
    static {
        for(int i=0;i<48;i++) for(int j=0;j<32;j++) {
            HEAD.add(face(i,j)); HEAD.add(face(i+1,j)); HEAD.add(face(i+1,j+1)); HEAD.add(face(i,j+1));
        }
        for(int s:new int[]{-1,1}) {
            oval(EARS,0xbb907b,.112*s,.149,.014,.017,.035,.017);

            double x=s*.085;
            oval(BODY,INK,x,.053,.041,.069,.054,.13);
            oval(BODY,0x111723,x,.022,.04,.071,.022,.134);
            loft(BODY,SLATE,row(.07,x,0,.058,.069),row(.11,x,0,.065,.077),
                row(.36,x,.009,.057,.067),row(.42,x,.014,.065,.074),row(.74,x*.88,0,.083,.094));
            loft(BODY,NAVY,row(.635,.215*s,.05,.045,.05),row(.88,.217*s,.006,.052,.061),
                row(1.103,.181*s,0,.069,.078),row(1.155,.16*s,0,.062,.064),row(1.196,.147*s,0,.008,.01));
            oval(BODY,WHITE,.215*s,.637,.05,.046,.023,.05);
            oval(BODY,SKIN,.215*s,.565,.064,.036,.074,.046);
            oval(BODY,SKIN,.186*s,.58,.097,.014,.039,.017);
            panel(0x516382,.85,.129,0,.005,1.13,.121,s*.109,.039);
            panel(WHITE,1.075,.135,s*.055,.002,1.2,.104,s*.045,.044);
            panel(INK,.742,.115,s*.103,.048,.76,.115,s*.1,.047);
        }
        loft(BODY,NAVY,row(.629,0,0,.17,.111),row(.81,0,0,.152,.112),
            row(1.09,0,0,.185,.12),row(1.161,0,0,.182,.113),row(1.21,0,0,.08,.084));
        loft(BODY,SKIN,row(1.17,0,0,.065,.062),row(1.31,0,0,.062,.063));
        panel(WHITE,.89,.123,0,.002,1.2,.106,0,.088);
        panel(0x782c3b,.916,.14,0,.013,1.125,.14,0,.022);
        panel(0x99404b,1.122,.142,0,.016,1.168,.129,0,.027);
        for(int i=0;i<3;i++) oval(BODY,0xe3bd77,0,.693+i*.084,.117,.008,.008,.005);
        panel(0xbda36b,.961,.123,-.11,.009,1.003,.123,-.11,.022);
    }
    private static void render(List<Vertex> mesh,PoseStack.Pose pose,VertexConsumer out) {
        for(var v:mesh) {
            int rgb=v.color;
            out.addVertex(pose,v.x,v.y,v.z).setColor(rgb>>16,(rgb>>8)&255,rgb&255,255)
                .setUv(v.u,v.v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0)
                .setNormal(pose,v.nx,v.ny,v.nz);
        }
    }
    public static void draw(PoseStack pose,SubmitNodeCollector nodes,float age) {
        var material=RenderTypes.entityCutout(Archive.id("textures/entity/weave.png"));
        pose.pushPose();
        float breath=(float)Math.sin(age*.085);
        pose.scale(1,1+.003f*breath,1);
        nodes.submitCustomGeometry(pose,material,(p,v)->render(BODY,p,v));
        pose.translate(0,1.23f,.016f);
        float nod=.23f-.41f*Math.clamp((age-15)/70f,0f,1f);
        pose.rotate(new Quaternionf().rotationYXZ(.04f*breath,nod,.035f));
        nodes.submitCustomGeometry(pose,material,(p,v)->render(EARS,p,v));
        nodes.submitCustomGeometry(pose,RenderTypes.entityCutout(Archive.id("textures/entity/boy.png")),(p,v)->render(HEAD,p,v));
        pose.popPose();
    }
}
