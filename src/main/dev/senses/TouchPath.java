package dev.senses;

/** Fixed storage for the cursor's recent rendered frames, oldest first. */
final class TouchPath {
    static final int CAPACITY=64;
    private static final long LIFE=125_000_000L;
    private final double[] x=new double[CAPACITY], y=new double[CAPACITY];
    private final long[] time=new long[CAPACITY];
    private int start, size;

    int size() { return size; }
    void clear() { start=size=0; }
    private int slot(int i) { return (start+i)%CAPACITY; }
    double x(int i) { return x[slot(i)]; }
    double y(int i) { return y[slot(i)]; }
    double opacity(int i,long now) {
        double remaining=Math.max(0,1-(now-time[slot(i)])/(double)LIFE);
        return .34*remaining*remaining;
    }
    void frame(double px,double py,long now) {
        while (size>0 && (size==CAPACITY || now-time[start]>=LIFE)) {
            start=slot(1);
            size--;
        }
        int p=slot(size++);
        x[p]=px;
        y[p]=py;
        time[p]=now;
    }

    static double pixel(double fraction,double extent) {
        return Math.max(0,Math.min(extent-1,fraction*extent));
    }

    static final class Motion {
        double x,y;
        boolean sample(boolean down,double px,double py) {
            if (!down || !(px>=0 && px<=1 && py>=0 && py<=1)) return false;
            x=px;
            y=py;
            return true;
        }
    }
}
