package dev.senses;

/** One gesture per visible tool and recipe. The board still validates and performs the action. */
public final class BoardMotion {
    private Object tool;
    private String action;
    private double travel, direction, elapsed;
    private boolean returning;

    public void reset() {
        tool=null;
        action=null;
        travel=direction=elapsed=0;
        returning=false;
    }

    public float height(Object visible,float y) {
        if (visible!=tool || tool==null) return y;
        double depth=switch (action) {
            case "CUT","SMASH" -> travel;
            case "PRY" -> -travel;
            case "CHOP" -> returning ? travel-.10 : -travel;
            case "DIG" -> returning ? .10-travel : travel;
            case "SPLIT" -> returning ? travel : 0;
            default -> 0;
        };
        return y-(float)depth*12;
    }

    public boolean update(Object visible,String stroke,Stations.Motion delta,boolean ready) {
        if (visible==null || stroke==null || delta==null) { reset(); return false; }
        if (visible!=tool || !stroke.equals(action)) {
            reset();
            tool=visible;
            action=stroke;
        }
        double down=delta.down();
        elapsed+=delta.seconds();
        // Consume strokes during an animation so they never fire later when the tool is idle.
        boolean trigger=switch(stroke) {
            case "CUT" -> press(down,.15,false);
            case "SMASH" -> {
                // Allow slow positioning, but reserve the impact for a deliberate strike.
                if (down>0 && delta.downSpeed()<1.5 && !returning)
                    down=Math.max(0,Math.min(down,.085-travel));
                yield press(down,.10,false);
            }
            case "PRY" -> press(-down,.14,false);
            case "STRIP" -> press(delta.turn(),.15,true);
            case "CHOP" -> sequence(-down,down,.10,.14,false);
            case "DIG" -> sequence(down,-down,.11,.12,false);
            case "SNIP" -> sequence(delta.roll(),-delta.roll(),.07,.055,true);
            case "GRATE" -> sequence(delta.turn(),-delta.turn(),.11,.11,true);
            case "SPLIT" -> sequence(delta.roll(),down,.10,.14,true);
            default -> false;
        };
        return trigger && ready;
    }

    // Integrate angular travel, never frame counts. Reverse the motion to rearm.
    private boolean press(double delta,double limit,boolean eitherSide) {
        double lower=eitherSide ? -limit : ("CUT".equals(action) ? -.08 : 0);
        travel=Math.max(lower,Math.min(limit,travel+delta));
        if (returning) {
            if (travel*direction<=limit*.2) {
                travel=0;
                returning=false;
            }
            return false;
        }
        if (Math.abs(travel)<limit) return false;
        returning=true;
        direction=Math.signum(travel);
        return true;
    }

    private boolean sequence(double first,double second,double start,double finish,boolean eitherSide) {
        if (elapsed>1.2) {
            returning=false;
            travel=elapsed=0;
        }
        if (!returning) {
            if (travel==0) elapsed=0;
            travel=Math.max(eitherSide?-start:0,Math.min(start,travel+first));
            if (Math.abs(travel)>=start) {
                direction=Math.signum(travel);
                returning=true;
                travel=elapsed=0;
            }
            return false;
        }
        // A split always ends downwards, regardless of the direction of the wind-up.
        travel=Math.max(0,travel+second*("SPLIT".equals(action)?1:direction));
        if (travel<finish) return false;
        returning=false;
        travel=0;
        return true;
    }
}
