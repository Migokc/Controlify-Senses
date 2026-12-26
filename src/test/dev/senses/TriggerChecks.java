package dev.senses;

import java.util.List;
import java.util.Optional;
import java.util.Set;

final class TriggerChecks {
    static final String L="controlify:axis/left_trigger", R="controlify:axis/right_trigger";
    public record AxisInput(String axis) {}
    public record Binding(String id,AxisInput boundInput) {}
    public record Legacy(List<Binding> getAllBindings) {
        public Optional<Legacy> input(){ return Optional.of(this); }
    }
    public record Single(String physicalInput) {}
    public record Action(String id,Set<Single> boundInputs) {
        public Action spec(){ return this; }
    }
    public record Modern(List<Action> getAllActions) {
        public Modern input(){ return this; }
        public Modern inputPipeline(){ return this; }
        public Modern stageInputDomainExpansion(){ return this; }
    }
    public record Event(String input) {}

    static void run() {
        var attack=new Binding("controlify:attack",new AxisInput(R));
        var use=new Binding("controlify:use",new AxisInput(L));
        var pad=new Legacy(List.of(attack,use));
        var axe=Effects.melee("iron_axe");
        var shield=Effects.profile("iron_axe","shield",0,false,0).use();
        TriggerGate.update(pad,axe,shield,false);
        assert TriggerGate.legacy(use,.599f)==0;
        assert TriggerGate.legacy(use,.60f)==1;
        assert TriggerGate.legacy(attack,.699f)==0;
        assert TriggerGate.legacy(attack,.70f)==1;
        TriggerGate.update(pad,axe,Effects.profile("","shield",1,false,0).use(),false);
        assert TriggerGate.legacy(use,.501f)==1;
        assert TriggerGate.legacy(use,.50f)==0;
        assert TriggerGate.legacy(use,.55f)==0;
        assert TriggerGate.legacy(attack,.65f)==1;
        assert TriggerGate.legacy(attack,.60f)==0;
        assert TriggerGate.legacy(attack,.69f)==0;
        assert TriggerGate.legacy(new Object(),.42f)==.42f;
        TriggerGate.update(pad,axe,Effects.OFF,false);
        assert TriggerGate.legacy(use,.53f)==.53f : "Chest/food must retain normal use";
        TriggerGate.update(pad,axe,shield,true);
        assert TriggerGate.legacy(use,.55f)==.55f : "Wrong physical trigger";
        assert TriggerGate.travel(Effects.melee("stone_sword")).press()==.6f;
        assert TriggerGate.travel(Effects.melee("mace")).press()==.8f;
        assert TriggerGate.travel(Effects.melee("copper_spear")).press()==.6f;
        assert TriggerGate.travel(Effects.melee("iron_pickaxe"))==null;
        assert TriggerGate.travel(Effects.profile("","crossbow",0,true,0).use()).press()==.6f;
        for (String item:List.of("bow","trident","crossbow","spear"))
            for(int i=0;i<=24;i++) assert TriggerGate.travel(Effects.profile("",item,i,false,0).use())==null;

        var modern=new Modern(List.of(new Action("controlify:attack",Set.of(new Single(L))),
                new Action("controlify:use",Set.of(new Single(R)))));
        TriggerGate.update(modern,Effects.melee("mace"),shield,true);
        assert TriggerGate.threshold(modern,new Event(L),true,.3)==.80f;
        assert TriggerGate.threshold(modern,new Event(R),true,.3)==.60f;
        assert TriggerGate.threshold(modern,new Event(R),false,.3)==.50f;
        assert TriggerGate.threshold(modern,new Event("stick"),true,.3)==.3;
        assert TriggerGate.threshold(new Object(),new Event(L),true,.3)==.3;
        TriggerGate.clear();
        assert TriggerGate.threshold(modern,new Event(L),true,.3)==.3;
        assert TriggerGate.legacy(attack,.42f)==.42f;
        System.out.println("Shield 60/50, melee and loaded crossbow clicks, draw controls and swapped triggers passed");
    }
}
