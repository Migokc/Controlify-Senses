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
            // Interpolate at the handle so a partial turn stays on its arc.
            // Linearly blending the pan centres would leave it off-axis at contact.
            double p=pitch+(to.pitch-pitch)*amount, a=yaw+(to.yaw-yaw)*amount;
            if (x==to.x && y==to.y && z==to.z)
                return new Pose(x,y,z,p,a,roll+(to.roll-roll)*amount);
            double pivotX=x+13*Math.sin(yaw), pivotZ=z+13*Math.cos(yaw)*Math.cos(pitch);
            pivotX+=(to.x+13*Math.sin(to.yaw)-pivotX)*amount;
            pivotZ+=(to.z+13*Math.cos(to.yaw)*Math.cos(to.pitch)-pivotZ)*amount;
            return new Pose(pivotX-13*Math.sin(a),y+(to.y-y)*amount,pivotZ-13*Math.cos(a)*Math.cos(p),
                    p,a,roll+(to.roll-roll)*amount);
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

    // Retain contact across stationary frames, including the small clearance
    // left by the sweep. Recheck the actual geometry if a block disappears.
    boolean touching(Pose p,int normal) {
        double probe=-Math.copySign(.025,normal);
        return normal!=0 && contact(new Pose(p.x+(Math.abs(normal)==1?probe:0),
                p.y+(Math.abs(normal)==2?probe:0),p.z+(Math.abs(normal)==3?probe:0),
                p.pitch,p.yaw,p.roll))==normal;
    }

    Pose limit(Pose desired) { return sweep(Pose.REST,desired).pose(); }

    // A combined sweep stops at the first obstruction. Try the remaining
    // turns separately so a blocked yaw still allows a lift or bank.
    Pose slide(Pose p,Pose goal) {
        if (p.pitch!=goal.pitch) {
            double z=p.z+13*Math.cos(p.yaw)*(Math.cos(p.pitch)-Math.cos(goal.pitch));
            p=sweep(p,new Pose(p.x,goal.y,z,goal.pitch,p.yaw,p.roll)).pose;
        }
        if (p.yaw!=goal.yaw) {
            double z=p.z+13*Math.cos(p.pitch)*(Math.cos(p.yaw)-Math.cos(goal.yaw));
            p=sweep(p,new Pose(goal.x,p.y,z,p.pitch,goal.yaw,p.roll)).pose;
        }
        if (p.roll!=goal.roll) p=sweep(p,new Pose(p.x,p.y,p.z,p.pitch,p.yaw,goal.roll)).pose;
        return p;
    }

    // Angular spring travel uses the displaced centre as its pivot. Check
    // the handle as well as the rim, even when the grip hit an invisible stop.
    Pose twist(Pose p,double pitch,double yaw,double roll) {
        if (pitch!=0) p=sweep(p,new Pose(p.x,p.y,p.z,p.pitch+pitch,p.yaw,p.roll)).pose;
        if (yaw!=0) p=sweep(p,new Pose(p.x,p.y,p.z,p.pitch,p.yaw+yaw,p.roll)).pose;
        if (roll!=0) p=sweep(p,new Pose(p.x,p.y,p.z,p.pitch,p.yaw,p.roll+roll)).pose;
        return p;
    }

    Sweep sweep(Pose from,Pose desired) {
        if (blocks.isEmpty()) return new Sweep(desired,0);
        // Only a newly placed obstacle can invalidate the previous contact-free pose.
        if (from!=Pose.REST && contact(from)!=0) from=Pose.REST;
        // Sweep just this frame's motion so a sideways collision never undoes an existing tilt.
        double reach=Math.abs(desired.x-from.x)+Math.abs(desired.y-from.y)+Math.abs(desired.z-from.z)
                +20*(Math.abs(desired.pitch-from.pitch)+Math.abs(desired.yaw-from.yaw))
                +9*Math.abs(desired.roll-from.roll);
        int steps=Math.max(1,(int)Math.ceil(reach*2));
        for (int i=1;i<=steps;i++) {
            int normal=contact(i==steps ? desired : from.toward(desired,(double)i/steps));
            if (normal==0) continue;
            double low=(i-1.0)/steps, high=(double)i/steps;
            for (int n=0;n<6;n++) {
                double mid=(low+high)*.5;
                int face=contact(from.toward(desired,mid));
                if (face==0) low=mid;
                else { high=mid; normal=face; }
            }
            return new Sweep(from.toward(desired,low),normal);
        }
        return new Sweep(desired,0);
    }
}
