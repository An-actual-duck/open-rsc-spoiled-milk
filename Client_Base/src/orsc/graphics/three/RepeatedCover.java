package orsc.graphics.three;

import java.util.ArrayList;
import java.util.List;

/** Tile a flat 128-unit mesh at its authored scale over the two terrain triangles.
 * X and Z are centered on the tile. H is positive up, in native model units.
 * The shared diagonal is the hinge of the unfolded pattern, so even a ridge
 * through the middle of a placement uses the same pattern on both sides. */
final class RepeatedCover {
    static final class Point {
        final double x, z, h;
        Point(double x, double z, double h) { this.x=x; this.z=z; this.h=h; }
        double dot(Point p) { return x*p.x + z*p.z + h*p.h; }
        Point unit() { return scale(1/Math.sqrt(dot(this))); }
        Point scale(double k) { return new Point(x*k,z*k,h*k); }
        Point plus(Point p) { return new Point(x+p.x,z+p.z,h+p.h); }
        double distance(int side, int edge) {
            return edge==0 ? side*(x+z) : 64-side*(edge==1 ? x : z);
        }
    }

    // A horizontal rounding error of half a unit can bury several units of
    // relief on a cliff. Keep the nearest height unless it enters the ground.
    private static Point snap(Point p,double a,double b,double c,double d) {
        double x=Math.round(p.x), z=Math.round(p.z);
        double ground=x+z<=0 ? a+((b-a)*(64+x)+(c-a)*(64+z))/128
                              : d+((c-d)*(64-x)+(b-d)*(64-z))/128;
        return new Point(x,z,Math.max(Math.round(p.h),Math.floor(ground)+1));
    }

    static final class Triangle {
        final Point a,b,c;
        final int face;
        Triangle(Point a, Point b, Point c, int face) {
            this.a=a; this.b=b; this.c=c; this.face=face;
        }
    }

    private static Point across(Point u, double rise) {
        Point w=new Point(64,64,rise);
        return w.plus(u.scale(-w.dot(u))).unit();
    }

    static List<Triangle> build(Point[] mesh, int[][] faces, int dir,
                                double h00, double h10, double h01, double h11, boolean harvested) {
        List<Triangle> result=new ArrayList<>();
        // Cut one pattern length measured uphill. Use the steeper triangle to
        // choose a single waterline across the hinge, independent of rotation.
        // Test ground height, so leaf tips cannot float below the cut.
        double cut=0;
        if(harvested) {
            double rise=Math.max(Math.hypot(h10-h00,h01-h00),Math.hypot(h11-h01,h11-h10));
            if(rise==0) return result;
            cut=Math.min(Math.min(h00,h11),Math.min(h10,h01))+128*rise/Math.hypot(128,rise);
        }
        double mid=(h10+h01)*.5;
        Point u=new Point(128,-128,h10-h01).unit();
        Point low=across(u,mid-h00), high=across(u,h11-mid);
        // Align the pattern with the placement's compass heading on average.
        double angle=dir*Math.PI/4 + Math.atan2(2*u.z-low.x-high.x,2*u.x+low.z+high.z);
        double c=Math.cos(angle), s=Math.sin(angle);
        for(int side=-1;side<=1;side+=2) {
            double dx=(side<0 ? h10-h00 : h11-h01)/128;
            double dz=(side<0 ? h01-h00 : h11-h10)/128;
            Point v=side<0 ? low : high;
            Point xAxis=u.scale(c).plus(v.scale(-s)), zAxis=u.scale(s).plus(v.scale(c));
            Point end=new Point(64,-64,h10-mid);
            Point tip=new Point(side*64,side*64,(side<0?h00:h11)-mid);
            int x0=first(end.dot(xAxis),tip.dot(xAxis)), x1=-first(end.dot(xAxis),-tip.dot(xAxis));
            int z0=first(end.dot(zAxis),tip.dot(zAxis)), z1=-first(end.dot(zAxis),-tip.dot(zAxis));
            if ((long)(x1-x0+1)*(z1-z0+1)*(mesh.length+faces.length)>500000)
                throw new IllegalArgumentException("Ground cover work limit");
            Point[] projected=new Point[mesh.length];
            Point[] a=new Point[8], b=new Point[8];
            for(int i=x0;i<=x1;i++) for(int j=z0;j<=z1;j++) {
                for(int k=0;k<mesh.length;k++) {
                    Point p=mesh[k];
                    double x=p.x+128*i, z=p.z+128*j;
                    projected[k]=new Point(x*xAxis.x+z*zAxis.x,x*xAxis.z+z*zAxis.z,
                        mid+x*xAxis.h+z*zAxis.h+p.h);
                }
                for(int f=0;f<faces.length;f++) {
                    int[] ids=faces[f];
                    for(int k=2;k<ids.length;k++) {
                        a[0]=projected[ids[0]]; a[1]=projected[ids[k-1]]; a[2]=projected[ids[k]];
                        int n=clip(a,b,3,side,0);
                        if(n>=3) n=clip(b,a,n,side,1);
                        if(n>=3) n=clip(a,b,n,side,2);
                        if(harvested && n>=3) {
                            n=clip(b,a,n,side,3,dx,dz,mid-cut);
                            Point[] tmp=a; a=b; b=tmp;
                        }
                        for(int t=2;t<n;t++) {
                            if(result.size()>=32000) throw new IllegalArgumentException("Ground cover triangle limit");
                            result.add(new Triangle(snap(b[0],h00,h10,h01,h11),
                                snap(b[t-1],h00,h10,h01,h11),snap(b[t],h00,h10,h01,h11),f));
                        }
                    }
                }
            }
        }
        return result;
    }

    private static int first(double end,double tip) {
        return (int)Math.floor((Math.min(-Math.abs(end),tip)+64+1e-7)/128);
    }

    private static int clip(Point[] in,Point[] out,int n,int side,int edge) {
        return clip(in,out,n,side,edge,0,0,0);
    }

    private static int clip(Point[] in,Point[] out,int n,int side,int edge,double dx,double dz,double offset) {
        int count=0;
        Point prev=in[n-1];
        double d=edge==3 ? prev.x*dx+prev.z*dz+offset : prev.distance(side,edge);
        for(int i=0;i<n;i++) {
            Point p=in[i];
            double e=edge==3 ? p.x*dx+p.z*dz+offset : p.distance(side,edge);
            if((d < -1e-8 && e > 1e-8) || (d > 1e-8 && e < -1e-8)) {
                double t=d/(d-e);
                out[count++]=prev.scale(1-t).plus(p.scale(t));
            }
            if(e>=-1e-8) out[count++]=p;
            prev=p; d=e;
        }
        return count;
    }

    // Work in tile coordinates after clipping, so every repeat shares one crest.
    // Gather the runners over the last 48 surface units and bury their tips.
    static final class Crest {
        final double a,b,c,d,scale,sign;
        final boolean alongX;
        Crest(double a,double b,double c,double d) {
            this.a=a; this.b=b; this.c=c; this.d=d;
            double x=((b-a)+(d-c))*.5, z=((c-a)+(d-b))*.5;
            alongX=Math.abs(x)>Math.abs(z);
            double rise=alongX ? x : z;
            sign=Math.signum(rise);
            scale=Math.hypot(128,rise)/128;
        }
        private double ground(double x,double z) {
            return x+z<=0 ? a+((b-a)*(64+x)+(c-a)*(64+z))/128
                          : d+((c-d)*(64-x)+(b-d)*(64-z))/128;
        }
        Point finish(Point p) {
            double remaining=(64-sign*(alongX?p.x:p.z))*scale;
            if(remaining>=48) return p;
            double t=1-remaining/48;
            // Limit sideways travel on a slanted lip to avoid bending a
            // short stem across a large change in elevation.
            double cross=alongX ? (sign>0 ? d-b : c-a) : (sign>0 ? d-c : b-a);
            double gather=1-.94*t*t*(3-2*t)/Math.hypot(1,cross/48);
            double x=alongX?p.x:Math.round(p.x*gather);
            double z=alongX?Math.round(p.z*gather):p.z;
            double relief=p.h-ground(p.x,p.z);
            double height=ground(x,z)+relief*(1-t*t)-Math.max(4,scale)*t*t*t;
            return new Point(x,z,Math.round(height));
        }
    }
}
