package dev.solarion;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.joml.Quaternionf;
import static dev.solarion.AbilitySheet.*;
import static dev.solarion.GuideButton.*;
import static dev.solarion.MagicClient.color;

/** Client-only, disposable previews. Never spawn or tick a creature in the world. */
final class SummonGuide {
    record Page(LivingEntity model,List<Component> lines) {}
    private final Map<CastleRewards.RetainerKind,BestiaryFace> faces=new EnumMap<>(CastleRewards.RetainerKind.class);
    private final List<Component> skills=new ArrayList<>();
    private static String seconds(double ticks){return number(ticks/net.minecraft.SharedConstants.TICKS_PER_SECOND);}
    private void skill(String key,int delay,double... values){
        Object[] args=Arrays.stream(values).mapToObj(AbilitySheet::number).toArray();
        skills.add(tr("ally.timing",tr("ally."+key,args).withStyle(ChatFormatting.GOLD),seconds(delay)));
    }
    private void abilities(CastleRewards.RetainerKind kind){
        var rules=CastleMobs.CFG;
        skills.clear();
        switch(kind){
            case SATARAT -> {
                var s=rules.satarat();
                skill("normal",s.slashCooldownTicks(),s.damage());
                skill("pounce",s.pounceCooldownTicks(),s.pounceDamage());
                skill("clone",s.illusionCooldownTicks(),s.maxClones(),s.cloneHp(),s.cloneDamage());
            }
            case ABYSSAL_DEMON -> {
                var s=rules.abyssalDemon();
                skill("slam",s.slamCooldownTicks(),s.damage());
                skill("nova",s.novaCooldownTicks(),s.novaDamage(),s.novaRadius());
                skill("fissure",s.fissureCooldownTicks(),s.fissureDamage(),s.fissureLength());
            }
            case AGRA -> {
                var s=rules.agra();
                skill("bolt",s.boltDelay(),s.orbDamage());
                skill("barrage",s.barrageCooldownTicks(),s.orbDamage());
                skill("sigil",s.sigilCooldownTicks(),s.sigilDamage(),s.sigilRadius(),s.sigilWarningTicks()/20d);
            }
            case GUAPAL -> {
                var s=rules.guapal();
                skill("cleave",s.meleeCooldownTicks(),s.damage(),s.debuffTicks()/20d);
                skill("blink",s.blinkCooldownTicks(),s.blinkDamage());
                skill("scythe",s.scytheCooldownTicks(),s.scytheDamage(),s.debuffTicks()/20d);
            }
            case ELISABETH -> {
                var s=rules.elisabeth();
                skill("orb",s.bloodOrbCooldownTicks(),s.bloodOrbDamage(),s.bloodOrbRange());
                skill("mist",s.mistCooldownTicks(),s.mistTouchDamage(),s.mistTravelTicks()/20d);
                skill("sea",s.bloodSeaCooldownTicks(),s.bloodSeaDamage(),s.bloodSeaRadius());
                skill("sword",s.vampireSwordCooldownTicks(),s.vampireSwordDamage(),s.vampireSwordCount());
                skill("devil",s.redDevilCooldownTicks(),s.redDevilDamage(),s.redDevilBlastRadius());
                skill("rain",s.apocalypseCooldownTicks(),s.apocalypsePillarDamage(),s.apocalypseAreaRadius(),s.apocalypseHpThreshold()*100,s.apocalypseDurationTicks()/20d);
            }
        }
    }

    List<Page> pages(CastleRewards.Summoner summon,int width,int rows){
        var result=new ArrayList<Page>();
        var font=Minecraft.getInstance().font;
        for(var kind:summon.kinds){
            var face=faces.computeIfAbsent(kind,k->new BestiaryFace("solarion:"+k.name().toLowerCase(Locale.ROOT)+"_ally"));
            var model=face.model();
            if(model==null){
                result.add(new Page(null,List.of(face.name(),GuideScreen.text("unavailable"))));
                continue;
            }
            var info=new ArrayList<Component>();
            info.add(face.name().copy().withStyle(ChatFormatting.GOLD,ChatFormatting.BOLD));
            info.add(tr("ally.life",number(model.getMaxHealth()),number(model.getAttributeValue(Attributes.ATTACK_DAMAGE)),model.getArmorValue()));
            info.add(tr("ally.motion",number(model.getAttributeValue(Attributes.MOVEMENT_SPEED)),number(model.getAttributeValue(Attributes.FOLLOW_RANGE))));
            info.add(tr("ally.knock",number(100*model.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE))));
            info.add(tr("ally.defence").withStyle(ChatFormatting.GRAY));
            for(var a:PlayerData.Affinity.values())
                info.add(tr("ally.factor",attribute(a),number(Encounters.factor(model,a))));
            if(kind==CastleRewards.RetainerKind.ELISABETH)info.add(tr("ally.immune"));
            abilities(kind);
            info.add(face.name().copy().append("  ").append(tr("ally.tech")).withStyle(ChatFormatting.AQUA,ChatFormatting.BOLD));
            info.addAll(skills);
            info.add(tr("ally.unit").withStyle(ChatFormatting.GRAY));
            for(var lines:AbilityTooltip.pages(font,info,width,rows))result.add(new Page(model,lines));
        }
        return result;
    }

    static void portrait(GuiGraphics g,LivingEntity model,int x,int y,int w,int h,float angle){
        if(model==null)return;
        frame(g,x,y,w,h,color("rim"),color("well"),color("chosenBase"));
        int cx=x+w/2,base=y+h-20;
        g.blit(GLADE,x+2,y+2,w-4,h-4,218f,0f,150,112,384,112);
        g.blit(SEAL,x+6,base-4,w-12,10,0f,0f,72,72,72,72);
        g.drawCenteredString(Minecraft.getInstance().font,GuideScreen.text("rotate"),cx,base+6,color("paper"));
        // Wings and hats extend beyond the collision box.
        float span=model instanceof CastleStage3.ElisabethAlly ? 4.2f : 2.45f;
        int scale=(int)Math.max(1,Math.min((h-33)/(model.getBbHeight()*1.36),(w-10)/(model.getBbWidth()*span)));
        model.tickCount=Minecraft.getInstance().player.tickCount;
        g.enableScissor(x+2,y+2,x+w-2,base+5);
        try{
            InventoryScreen.renderEntityInInventory(g,cx,base,scale,
                    new Quaternionf().rotateZ((float)Math.PI).rotateY(angle),null,model);
        }finally{g.disableScissor();}
    }
}
