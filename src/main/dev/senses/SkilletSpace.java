package dev.senses;

import java.util.ArrayList;
import java.util.List;
import static dev.senses.Access.*;

/** Collision boxes in Diegesis scene pixels, relative to the pan pivot at (8,0,8). */
final class SkilletSpace {
    record Box(double x0,double y0,double z0,double x1,double y1,double z1) {
        boolean overlaps(Box b) {
            return x0<b.x1 && x1>b.x0 && y0<b.y1 && y1>b.y0 && z0<b.z1 && z1>b.z0;
        }
        // The nearest separating face at first contact. Sign points away
        // from the obstacle, and 1/2/3 correspond to station X/Y/Z.
        int normal(Box b) {
            double x=Math.min(x1-b.x0,b.x1-x0);
            double y=Math.min(y1-b.y0,b.y1-y0);
            double z=Math.min(z1-b.z0,b.z1-z0);
            if (x<=y && x<=z) return x1-b.x0<=b.x1-x0 ? -1 : 1;
            if (y<=z) return y1-b.y0<=b.y1-y0 ? -2 : 2;
            return z1-b.z0<=b.z1-z0 ? -3 : 3;
        }
    }
    record Pose(double x,double y,double z,double pitch,double yaw,double roll) {
        static final Pose REST=new Pose(0,0,0,0,0,0);
        Pose scale(double fraction) {
            return new Pose(x*fraction,y*fraction,z*fraction,pitch*fraction,yaw*fraction,roll*fraction);
        }
        Pose toward(Pose to,double amount) {
            return new Pose(x+(to.x-x)*amount,y+(to.y-y)*amount,z+(to.z-z)*amount,
                    pitch+(to.pitch-pitch)*amount,yaw+(to.yaw-yaw)*amount,roll+(to.roll-roll)*amount);
        }
    }

    private final List<Box> blocks=new ArrayList<>();
    private double age;

    void reset() { blocks.clear(); age=0; }

    void refresh(Object view,double dt) throws ReflectiveOperationException {
        age-=dt;
        if (age>0) return;
        blocks.clear();
        Object level=call(view,"level"), pos=call(view,"pos");
        Object origin=call(view,"toWorld",8f,0f,8f), right=call(view,"toWorld",24f,0f,8f);
        double x=(double)field(origin,"x/f_82479_"), z=(double)field(origin,"z/f_82481_");
        double y=(double)field(origin,"y/f_82480_");
        double cos=(double)field(right,"x/f_82479_")-x, sin=(double)field(right,"z/f_82481_")-z;
        double length=Math.hypot(cos,sin);
        if (!(length>.5)) throw new IllegalStateException("Missing skillet orientation");
        cos/=length;
        sin/=length;
        double bx=(int)call(pos,"getX/m_123341_")-x;
        double by=(int)call(pos,"getY/m_123342_")-y;
        double bz=(int)call(pos,"getZ/m_123343_")-z;
        for (int i=-1;i<=1;i++) for (int j=-1;j<=1;j++) for (int k=-1;k<=1;k++) {
            if (i==0 && j==0 && k==0) continue;
            Object at=call(pos,"offset/m_7918_",i,j,k);
            Object state=call(level,"getBlockState/m_8055_",at);
            if ((boolean)call(state,"isAir/m_60795_")) continue;
            Object shape=call(state,"getCollisionShape/m_60812_",level,at);
            for (Object box : (List<?>)call(shape,"toAabbs/m_83299_")) {
                double x0=bx+i+(double)field(box,"minX/f_82288_"), x1=bx+i+(double)field(box,"maxX/f_82291_");
                double z0=bz+k+(double)field(box,"minZ/f_82290_"), z1=bz+k+(double)field(box,"maxZ/f_82293_");
                double y0=by+j+(double)field(box,"minY/f_82289_"), y1=by+j+(double)field(box,"maxY/f_82292_");
                if (y1<=0) continue;
                double cx=8*((x0+x1)*cos+(z0+z1)*sin), cz=8*((z0+z1)*cos-(x0+x1)*sin);
                double dx=8*(Math.abs(cos)*(x1-x0)+Math.abs(sin)*(z1-z0));
                double dz=8*(Math.abs(sin)*(x1-x0)+Math.abs(cos)*(z1-z0));
                blocks.add(new Box(cx-dx,16*y0,cz-dz,cx+dx,16*y1,cz+dz));
            }
        }
        age=.05;
    }

    // Pan body [-7,7] x [0,4] x [-7,7], handle [-1,1] x [1,3] x [7,19].
    // Rotate each box around the common pivot in the station's Y-X-Z order.
    private int contact(Pose p) {
        double cp=Math.cos(p.pitch), sp=Math.sin(p.pitch), cy=Math.cos(p.yaw), sy=Math.sin(p.yaw);
        double cr=Math.cos(p.roll), sr=Math.sin(p.roll);
        // Project the local axes onto the station axes, including the offset of
        // the box centres two pixels above the pivot.
        double xx=cy*cr+sy*sp*sr, xy=sy*sp*cr-cy*sr, xz=sy*cp;
        double yx=cp*sr, yy=cp*cr, yz=-sp;
        double zx=cy*sp*sr-sy*cr, zy=sy*sr+cy*sp*cr, zz=cy*cp;
        for (int part=0;part<2;part++) {
            boolean handle=part==1;
            double w=handle?1:7, h=handle?1:2, l=handle?6:7, z=handle?13:0;
            double x=p.x+2*xy+z*xz, y=p.y+2*yy+z*yz, depth=p.z+2*zy+z*zz;
            double dx=Math.abs(xx)*w+Math.abs(xy)*h+Math.abs(xz)*l;
            double dy=Math.abs(yx)*w+Math.abs(yy)*h+Math.abs(yz)*l;
            double dz=Math.abs(zx)*w+Math.abs(zy)*h+Math.abs(zz)*l;
            Box bounds=new Box(x-dx,y-dy,depth-dz,x+dx,y+dy,depth+dz);
            for (Box block : blocks) {
                if (!bounds.overlaps(block)) continue;
                // A placed handle can already protrude into a block behind the stove.
                if (handle && block.z0>=7 && block.z0<19 && block.z1>19 && block.x0<1 &&
                        block.x1>-1 && block.y0<3 && block.y1>1 && bounds.z1<=19) continue;
                return bounds.normal(block);
            }
        }
        return 0;
    }

    record Sweep(Pose pose,int normal) {}

    Pose limit(Pose desired) { return sweep(desired).pose(); }

    Sweep sweep(Pose desired) {
        if (blocks.isEmpty()) return new Sweep(desired,0);
        // Sweep outward from the stove, including the handle arc, even on a slow frame.
        double reach=Math.abs(desired.x)+Math.abs(desired.y)+Math.abs(desired.z)
                +20*(Math.abs(desired.pitch)+Math.abs(desired.yaw))+9*Math.abs(desired.roll);
        int steps=Math.max(1,(int)Math.ceil(reach*2));
        for (int i=1;i<=steps;i++) {
            int normal=contact(desired.scale((double)i/steps));
            if (normal==0) continue;
            double low=(i-1.0)/steps, high=(double)i/steps;
            for (int n=0;n<6;n++) {
                double mid=(low+high)*.5;
                int face=contact(desired.scale(mid));
                if (face==0) low=mid;
                else { high=mid; normal=face; }
            }
            return new Sweep(desired.scale(low),normal);
        }
        return new Sweep(desired,0);
    }
}
