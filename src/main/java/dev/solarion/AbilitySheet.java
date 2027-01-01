package dev.solarion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import static dev.solarion.AbilityCatalog.*;

/** Shared semantic rows. Layout, line breaking and pagination are handled by the two views. */
final class AbilitySheet {
    private final List<Component> rows=new ArrayList<>();
    private final ItemStack stack;
    private final PlayerData data;
    private final net.minecraft.world.entity.player.Player player;
    private final int credit;
    private final double passive;
    private final boolean detailed;
    private final boolean preview;
    private final boolean debug;
    private final List<Component> actions=new ArrayList<>();
    private Component primary;

    static MutableComponent tr(String key,Object... args) {
        return Component.translatable("ability_info.solarion."+key,args);
    }
    static String number(double v) {
        return BigDecimal.valueOf(v).setScale(3,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    private static Component time(double ticks){return tr("seconds",number(ticks/net.minecraft.SharedConstants.TICKS_PER_SECOND));}
    private static Component blocks(double amount){return tr("meters",number(amount));}

    static List<Component> describe(ItemStack stack,boolean detailed,boolean preview){
        var item=stack.getItem();
        var entry=entry(item);
        if(entry==null || Minecraft.getInstance().player==null)return List.of();
        var data=ClientPlayerData.current();
        if(data.isEmpty() || ClientPlayerData.magic==null)return List.of(tr("unknown_value"));
        var sheet=new AbilitySheet(stack,data.get(),detailed,preview);
        if(!detailed || item instanceof FormItem)
            sheet.rows.add(Component.translatable(entry.role()).withStyle(ChatFormatting.AQUA));
        if(detailed && item instanceof FormItem){
            sheet.rows.add(tr("subtitle").withStyle(ChatFormatting.GRAY));
            sheet.rows.add(tr("context").withStyle(ChatFormatting.GRAY));
            if(preview)sheet.rows.add(tr("preview").withStyle(ChatFormatting.GRAY));
        }
        var summon=CastleRewards.Summoner.of(item);
        if(summon!=null)sheet.summon(summon);
        else if(item instanceof Katana blade)sheet.katana(blade);
        else if(item instanceof FormItem token)sheet.form(token.definition());
        else if(item instanceof SpellUser wand)sheet.spells(wand.book());
        else if(item instanceof ButterflyWand)sheet.starter();
        else if(entry.skills()!=null)for(var skill:entry.skills())sheet.basic(skill);
        if(!detailed){
            if(sheet.primary!=null)sheet.rows.add(tr("normal",sheet.primary));
            if(!sheet.actions.isEmpty()){
                var list=Component.empty();
                for(var action:sheet.actions){
                    if(!list.getSiblings().isEmpty())list.append(tr("separator"));
                    list.append(action);
                }
                sheet.rows.add(tr("choices",list));
            }
            sheet.rows.add(tr("shift").withStyle(ChatFormatting.YELLOW));
        }
        return sheet.rows;
    }

    private AbilitySheet(ItemStack stack,PlayerData data,boolean detailed,boolean preview) {
        this.stack=stack;
        this.data=data;
        this.detailed=detailed;
        this.preview=preview;
        player=Minecraft.getInstance().player;
        credit=ClientPlayerData.magic.credit();
        passive=Passives.power(data,player.getHealth(),player.getMaxHealth());
        debug=ClientPlayerData.magic.capacity()==MagicConfig.DEBUG_MP.get() && player.isCreative();
    }

    private void field(String label,Object value){
        var tint=switch(label){
            case "mana","cooldown","gauge","charge" -> ChatFormatting.BLUE;
            case "attribute","control","exit","form" -> ChatFormatting.YELLOW;
            case "target","effect" -> ChatFormatting.LIGHT_PURPLE;
            default -> ChatFormatting.GRAY;
        };
        var name=tr("field."+label).withStyle(tint);
        if(tint==ChatFormatting.BLUE)name.withStyle(style->style.withColor(0x9dcaff));
        rows.add(tr("line",name,value));
    }

    private void pair(String label,Object base,Object current){
        var now=current instanceof Component component ? component.copy() : Component.literal(current.toString());
        field(label,tr("change",base,now.withStyle(ChatFormatting.AQUA)));
    }
    private void pairPower(String key,double base,double current) {pair(key,number(base),number(current));}
    private void area(String label,double base,double current){pair(label,blocks(base),blocks(current));}
    private void period(String label,int base,int current){pair(label,time(base),time(current));}

    private Detail start(String key,PlayerData.Affinity affinity,Component operation,boolean normal,int cost) {
        var title=Component.translatable(key);
        if(affinity!=null)title.setStyle(attribute(affinity).getStyle());
        if(normal)primary=title;
        else actions.add(actions.isEmpty() || ForgeGear.rank(stack)>0?tr("first",title,cost):title);
        if(!detailed)return null;
        var meta=DATA.abilities().get(key);
        rows.add(title.copy().withStyle(ChatFormatting.BOLD));
        if(meta==null || meta.description()==null || meta.effect()==null || meta.target()==null || meta.metric()==null){
            rows.add(tr("no_data"));
            return null;
        }
        rows.add(Component.translatable(meta.description()).withStyle(ChatFormatting.WHITE));
        if(!(stack.getItem() instanceof FormItem)){
            boolean estimate=preview && !"call".equals(meta.metric());
            rows.add(tr(estimate?"estimate":"subtitle").withStyle(ChatFormatting.GRAY));
        }
        field("attribute",affinity==null?tr("none"):attribute(affinity));
        field("control",operation);
        return meta;
    }
    private void costs(int mana,int current,int delay,int adjusted){
        pair("mana",mana,current);
        period("cooldown",delay,debug?0:adjusted);
    }
    private void finish(Detail meta) {
        field("target",Component.translatable(meta.target()));
        field("effect",Component.translatable(meta.effect()));
    }
    private Component use(){return Minecraft.getInstance().options.keyUse.getTranslatedKeyMessage();}
    private Component attack(){return Minecraft.getInstance().options.keyAttack.getTranslatedKeyMessage();}
    private Component control(boolean normal) {
        return normal ? attack() : tr("control.select",MagicClient.NEXT.getTranslatedKeyMessage(),use());
    }
    private int price(PlayerData.Affinity affinity,int mana) {
        return AbilityNumbers.price(data,credit,stack,affinity,mana).cost();
    }
    static MutableComponent attribute(PlayerData.Affinity a){
        var tint=switch(a){
            case NATURE -> ChatFormatting.GREEN;
            case SPACE -> ChatFormatting.AQUA;
            case ORDER -> ChatFormatting.YELLOW;
            case CHAOS -> ChatFormatting.LIGHT_PURPLE;
        };
        return Component.translatable("guide.solarion."+a.name().toLowerCase(Locale.ROOT)).withStyle(tint);
    }

    private void summon(CastleRewards.Summoner summon){
        var a=summon.affinity();
        int cost=MagicState.price(AffinityScaling.mana(data,a,summon.mana()),data,credit).cost();
        var meta=start(summon.label(),a,use(),false,cost);
        if(meta==null)return;
        pair("mana",summon.mana(),cost);
        field("cooldown",tr("none"));
        field("start",time(summon.delay()));
        field("exit",tr("dismiss",MagicClient.DISMISS.getTranslatedKeyMessage()));
        finish(meta);
    }

    private void starter(){
        for(var skill:Ability.values()){
            var a=skill.affinity();
            int cost=price(a,skill.cost());
            var meta=start("ability.solarion."+skill.id(),a,control(false),false,cost);
            if(meta==null)continue;
            boolean heal="heal".equals(meta.metric());
            if(heal)pairPower("heal",MagicConfig.HEAL.get(),AbilityNumbers.healing(data,stack,a));
            else pairPower("attack",MagicConfig.DAMAGE.get(),AffinityScaling.damage(data,player,a,
                    MagicConfig.DAMAGE.get()*ForgeGear.power(stack),1,passive));
            costs(skill.cost(),cost,skill.cooldown(),AbilityNumbers.cooldown(data,stack,a,skill.cooldown()));
            if(!heal)area("range",MagicConfig.RANGE.get(),AbilityNumbers.arrowRange(data,stack));
            else {
                double r=AbilityNumbers.pollenRadius(data,stack);
                if(r>0)pair("radius",tr("self"),blocks(r));
                else field("area",tr("self"));
            }
            finish(meta);
        }
    }
    private void spells(SpellBook book){
        if(book.normal()!=null)spell(book.normal(),true);
        for(var spell:book.skills())spell(spell,false);
    }
    private void spell(SpellBook.Spell s,boolean normal) {
        var a=s.affinity();
        int cost=price(a,s.mana());
        var meta=start(spellKey(s),a,control(normal),normal,cost);
        if(meta==null)return;
        double power=AbilityNumbers.spellPower(data,stack,s);
        double reach=AbilityNumbers.spellReach(data,stack,s);
        boolean ward=s.kind()==SpellBook.Kind.BARRIER;
        boolean buff="buff".equals(meta.metric());
        boolean pillar="pillar".equals(meta.metric());
        if(buff) {
            // Self-buff spell reuses BARRIER timing/duration rules without rendering a barrier HP row.
        } else if(ward)pairPower("ward",s.hp(),(float)(s.hp()*power));
        else {
            // Bell area attacks are resolved by the projectile and pillar handlers, not by a generic bolt.
            double hit=("volley".equals(meta.metric()) || pillar || s.kind()==SpellBook.Kind.NEBULA || "arms_rain".equals(s.id()))
                    ? AffinityScaling.damage(data,player,a,(float)(s.damage()*ForgeGear.power(stack)),1,passive)
                    : AbilityNumbers.hit(s.damage()*power,1,passive);
            pairPower("attack",s.damage(),(float)hit);
        }
        costs(s.mana(),cost,s.cooldown(),AbilityNumbers.cooldown(data,stack,a,s.cooldown()));
        if(s.kind()==SpellBook.Kind.NEBULA) {
            area("radius",s.radius(),AbilityNumbers.nebulaRadius(data,stack,s));
            field("start",time(s.duration()));
            finish(meta);
            return;
        }
        if(!ward && !buff)area("range",s.range(),s.range()*reach);
        if(pillar) {
            field("number",LawTempleContent.JudgmentBellItem.PILLARS);
            area("radius",s.width(),s.width());
            field("start",time(LawTempleContent.JudgmentBellItem.WINDUP));
        }else if(s.kind()==SpellBook.Kind.RIFT){
            area("width",s.width(),AbilityNumbers.laserWidth(data,s,reach));
        }else if(s.kind()==SpellBook.Kind.LASER){
            area("width",s.width(),AbilityNumbers.laserWidth(data,s,reach));
            field("interval",time(s.interval()));
        }else if(!ward && !buff){
            area("width",s.width(),AbilityNumbers.boltWidth(data,s));
            if(s.kind()==SpellBook.Kind.CIRCLES) {
                field("number","arms_rain".equals(s.id())?FurnaceCore.blades(stack):s.circles()*s.shots());
                if(!"volley".equals(meta.metric()))field("interval",time(s.interval()));
            }
        }
        if(s.duration()>0)period("duration",s.duration(),AbilityNumbers.duration(player,data,s));
        finish(meta);
    }

    private void form(FormDefinitions.Definition form) {
        var g=form.gauge().get();
        int ticks=form.duration().getAsInt();
        if(!preview && (g.charge()>0 || !g.consumable().isEmpty()))
            rows.add(tr("gauge_summary",FormItem.charge(stack,g),g.capacity()).withStyle(ChatFormatting.AQUA));
        if(detailed){
            field("form",Component.translatable(form.label()));
            rows.add(tr("control.select",MagicClient.NEXT.getTranslatedKeyMessage(),use()));
            field("control",tr("control.cast",use()));
            field("duration_form",ticks<0?tr("endless"):time(ticks));
            field("exit",form.removable()?tr("control.cancel",MagicClient.END_FORM.getTranslatedKeyMessage()):tr("control.locked"));
            if(!g.consumable().isEmpty()){
                field("gauge",tr("index",g.cost(),g.capacity()));
                field("charge",tr("charge.item",FormItem.consumableName(g.consumable()),MagicClient.REFILL.getTranslatedKeyMessage()));
            }else if(g.charge()>0){
                field("gauge",tr("index",g.cost(),g.capacity()));
                field("charge",tr(g.heldOnly()?"charge.held":"charge.carried",number(g.interval()/(double)net.minecraft.SharedConstants.TICKS_PER_SECOND),g.charge()));
            }else field("charge",tr("charge.auto"));
        }
        if(form.normal()!=null)skill(form.normal(),true,attack());
        else if(detailed)rows.add(tr("no_normal",attack(),use()));
        for(int i=0;i<form.skills().size();i++){
            var slots=Minecraft.getInstance().options.keyHotbarSlots;
            Component operation=i<slots.length ? tr("control.slot",i+1,slots[i].getTranslatedKeyMessage(),use()) : control(false);
            skill(form.skills().get(i),false,operation);
        }
    }
    private void skill(FormDefinitions.Skill k,boolean normal,Component operation) {
        var base=k.base().get();
        var now=k.effective(data,normal);
        int mana=MagicState.price(now.mana(),data,credit).cost();
        var meta=start(k.label(),k.affinity(),operation,normal,mana);
        if(meta==null)return;
        String mode=meta.metric();
        boolean summon="summon".equals(mode);
        double power=summon?1:passive;
        switch(mode){
            case "sea" -> pairPower("pulse",QueensRoseForm.waveDamage(base,k),QueensRoseForm.waveDamage(now,k)*power);
            case "rain" -> pairPower("rain",QueensRoseForm.pillarDamage(base,k),QueensRoseForm.pillarDamage(now,k)*power);
            default -> pairPower(summon?"summon":"attack",base.damage(),AbilityNumbers.hit(now.damage(),1,power));
        }
        costs(base.mana(),mana,base.delay(),now.delay());
        switch(mode){
            case "area","sea","mist","rain" -> area("radius",base.range(),now.range());
            case "slash" -> area("range",NobleBloodForm.slashReach(base.range()),NobleBloodForm.slashReach(now.range()));
            case "summon" -> field("area",tr("self"));
            default -> area("range",base.range(),now.range());
        }
        if(summon || mode.equals("multi") || mode.equals("sea"))field("number",k.count());
        switch(mode) {
            case "sigil" -> {
                double r=NobleBloodForm.SIGIL_RADIUS;
                area("radius",r,r*AffinityScaling.range(data,k.affinity()));
                field("start",time(NobleBloodForm.SIGIL_WARNING_TICKS));
            }
            case "illusion" -> {
                field("radius",blocks(ShrineFoxForm.ILLUSION_RADIUS));
                field("debuff",time(ShrineFoxForm.ILLUSION_TICKS));
            }
            case "blast" -> {
                double r=QueensRoseForm.RED_DEVIL_BASE_BLAST;
                double scaled=r*AffinityScaling.range(data,k.affinity());
                area("blast",r,scaled);
                area("wave",QueensRoseForm.waveRadius(r),QueensRoseForm.waveRadius(scaled));
                field("start",time(QueensRoseForm.RED_DEVIL_CHARGE_TICKS));
            }
            case "mist","rain" -> {
                field("duration",time(QueensRoseForm.durationTicks(k)));
                if(mode.equals("mist"))field("interval",time(QueensRoseForm.pulseInterval(k)));
                else {
                    field("radius",blocks(QueensRoseForm.APOCALYPSE_PILLAR_RADIUS));
                    field("start",time(QueensRoseForm.APOCALYPSE_DEPLOY_TICKS));
                }
            }
        }
        finish(meta);
    }

    // Data-only entries also work on regular items, e.g. a single-action weapon or passive armor.
    private void katana(Katana blade) {
        var rules=blade.rules;
        if (!detailed) {
            rows.add(tr("katana.cuts",number(rules.draw()*ForgeGear.attack(stack)),number(rules.normal()*ForgeGear.attack(stack))));
        } else {
            for (boolean draw:new boolean[]{true,false}) {
                var meta=start(draw?rules.drawKey():rules.normalKey(),null,tr("katana.left"),true,0);
                if (meta==null) continue;
                double base=draw?rules.draw():rules.normal();
                pairPower("attack",base,base*ForgeGear.attack(stack));
                field("duration",time(rules.sheatheTicks()));
                finish(meta);
            }
        }
        var meta=start(rules.flashKey(),rules.affinity(),tr("katana.release"),false,
                blade.price(data,credit,stack,rules.stages().get(0)).cost());
        if (meta==null) return;
        int i=0;
        for (var stage:rules.stages()) {
            rows.add(tr("katana.stage",++i,time(stage.ticks())).withStyle(ChatFormatting.GOLD));
            field("duration",time(stage.dashTicks()));
            pairPower("attack",stage.power(),AffinityScaling.damage(data,player,rules.affinity(),
                    blade.power(stack,stage),1,passive));
            pair("mana",stage.mana(),blade.price(data,credit,stack,stage).cost());
            area("range",stage.distance(),blade.distance(stack,stage));
        }
        period("cooldown",rules.cooldown(),debug?0:blade.cooldown(data,stack));
        field("radius",blocks(rules.radius()));
        finish(meta);
    }

    private void basic(Basic b){
        if(!missingBasic(b,k->true).isEmpty() || b.name()==null){
            rows.add(tr("no_data"));
            return;
        }
        if (b.attackSpeed()!=null) {
            var meta=start(b.name(),null,attack(),true,0);
            if (meta!=null) {
                field("attack",number(b.power()));
                field("attack_speed",number(b.attackSpeed()));
                finish(meta);
            }
            return;
        }
        int cost=price(b.affinity(),b.mana());
        var meta=start(b.name(),b.affinity(),Component.translatable(b.control()),false,cost);
        if(meta==null)return;
        if(stack.getItem() instanceof VolcanoCoreWeapons.GreathammerItem){
            var hammer=VolcanoCoreWeapons.DATA.hammer();
            boolean blast=b.name().equals("ability.solarion.hammer_blast");
            double base=blast?hammer.attackDamage():hammer.eruptionDamage();
            int mana=blast?0:hammer.eruptionMana();
            int ticks=blast?b.cooldown():hammer.eruptionCooldownTicks();
            double damage=base*(blast?ForgeGear.attack(stack):ForgeGear.power(stack));
            pairPower("attack",base,AffinityScaling.damage(data,player,b.affinity(),(float)damage,1,passive));
            costs(mana,price(b.affinity(),mana),ticks,blast?ticks:AbilityNumbers.cooldown(data,stack,b.affinity(),ticks));
            if(!blast){
                field("number",FurnaceCore.directions(stack)*hammer.eruptionStepsPerDir());
                double reach=hammer.eruptionSpacing()*hammer.eruptionStepsPerDir();
                area("range",reach,reach*ForgeGear.reach(stack));
            }
            if(blast)area("radius",hammer.blastRadius(),hammer.blastRadius()*ForgeGear.reach(stack));
            else field("area",blocks(hammer.eruptionRadius()));
            if(!blast)field("duration",time(hammer.eruptionDurationTicks()));
            finish(meta);
            return;
        }
        pairPower("attack",b.power(),b.power()*AffinityScaling.power(data,b.affinity())*ForgeGear.power(stack)*passive);
        costs(b.mana(),cost,b.cooldown(),AbilityNumbers.cooldown(data,stack,b.affinity(),b.cooldown()));
        if(b.range()>0)area("range",b.range(),b.range()*AffinityScaling.range(data,b.affinity())*ForgeGear.reach(stack));
        if(b.area()>0)field("area",blocks(b.area()));
        if(b.duration()>0)field("duration",time(b.duration()));
        finish(meta);
    }
}
