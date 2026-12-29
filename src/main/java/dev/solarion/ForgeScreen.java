package dev.solarion;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import static dev.solarion.ForgeGear.*;
import static dev.solarion.ForgeMenu.*;
import static dev.solarion.ForgeArt.*;
import static dev.solarion.ForgingRules.DATA;

final class ForgeScreen extends AbstractContainerScreen<ForgeMenu> {
    private static final int PAGE=5;
    private int choice=-1,recipe,first;
    private ItemStack last=ItemStack.EMPTY;
    private final List<Component> hints=new ArrayList<>();
    private final List<Control> controls=new ArrayList<>();
    private int mx,my;
    private record Control(int x,int y,int w,int h,Runnable action){
        boolean contains(int a,int b){return a>=x && a<x+w && b>=y && b<y+h;}
    }

    ForgeScreen(ForgeMenu menu,Inventory inv,Component title){
        super(menu,inv,title);
        imageWidth=300;
        imageHeight=232;
    }
    private boolean control(int x,int y,int w,int h,Runnable action){
        var b=new Control(x,y,w,h,action);
        controls.add(b);
        return b.contains(mx,my);
    }
    private void send(int action){
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);
    }
    private void line(GuiGraphics g,Component c,int x,int y,int max,int color){
        float scale=Math.min(1,max/(float)Math.max(1,font.width(c)));
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale,scale,1);
        g.drawCenteredString(font,c,0,0,color);
        g.pose().popPose();
    }
    private void tab(GuiGraphics g,int x,boolean craft){
        boolean active=menu.crafting==craft;
        boolean hot=control(x,9,139,22,()->{
            if(menu.crafting==craft)return;
            menu.crafting=craft;
            send(craft?TAB_CRAFT:TAB_UPGRADE);
        });
        box(g,x,9,139,22,active,hot);
        glyph(g,craft?6:5,x+16,14);
        line(g,text(craft?"craft_tab":"upgrade_tab"),x+78,16,94,active?IVORY:PALE);
    }
    private void well(GuiGraphics g,int x,int y,int w,int h){
        plate(g,x,y,w,h,0xff634133,0xff18131d,0xff281b22);
    }
    private void upgrade(GuiGraphics g,ItemStack stack){
        boolean empty=stack.isEmpty();
        var plan=EquipmentUpgrades.plan(stack);
        var track=EquipmentUpgrades.track(stack);
        int rank=plan.rank();
        var options=plan.choices();
        well(g,10,36,140,103);
        box(g,15,40,28,28,!empty,false);
        if(empty)glyph(g,5,22,48);
        line(g,empty?text("insert"):stack.getHoverName(),96,43,96,IVORY);
        if(!empty){
            line(g,text("ranks",rank,plan.target()),96,56,94,GOLD);
            int count=Math.min(40,track.size());
            for(int i=0;i<count;i++){
                int from=17+126*i/count,to=17+126*(i+1)/count;
                g.fill(from,72,to-1,75,i<rank?GOLD:i<plan.target()?0xffe6632e:0xff53323a);
            }
        }else line(g,text("eligible"),96,57,96,PALE);

        var known=selected(stack);
        boolean selectable=!options.isEmpty();
        var icons=selectable?options:known;
        line(g,text(selectable?"select":"equipped"),52,81,74,GOLD);
        if(!known.isEmpty()){
            boolean hot=control(93,79,53,13,()->send(RESET));
            box(g,93,79,53,13,false,hot);
            line(g,text("reset",DATA.reset()),119,81,48,PALE);
            if(hot)hints.add(text("reset_hint",DATA.reset()));
        }
        int size=Math.min(PAGE,icons.size());
        if(icons.size()>PAGE && mx>=15 && mx<146 && my>=94 && my<120)hints.add(Gamepad.icons()?GamepadScreen.label("scroll",PadHints.icon(4),PadHints.icon(5)):text("scroll"));
        for(int i=0;i<size;i++){
            int id=first+i,x=80-size*13+26*i+1;
            String key=icons.get(id);
            var trait=UpgradeRules.DATA.traits().get(key);
            boolean hot=control(x,95,24,24,()->{if(selectable)choice=id;});
            box(g,x,95,24,24,selectable && id==choice,hot);
            if(trait!=null && trait.icon()>=0 && trait.icon()<5)glyph(g,trait.icon(),x+5,100);
            if(hot)hints.add(label(key));
        }
        Component note=choice>=0?label(options.get(choice)):selectable?text("choose_first"):
                known.isEmpty()?text("no_trait"):text("trait_count",known.size());
        line(g,note,80,124,130,choice>=0?MINT:PALE);
        if(empty){
            well(g,154,36,136,103);
            glyph(g,5,215,55);
            line(g,text("unsupported_hint"),222,79,124,IVORY);
            line(g,text("compare_hint"),222,96,124,PALE);
        }else{
            compare(g,stack,plan,track);
            materials(g,menu.costs(plan),plan.target()==rank && plan.error()==null);
        }
        Component reason=empty?text("insert"):menu.reason(plan,choice);
        if(!menu.getCarried().isEmpty() && EquipmentUpgrades.track(menu.getCarried()).isEmpty())reason=text("unsupported");
        confirm(g,reason,text(plan.target()==rank?"apply_trait":"confirm_step",plan.target()),
                choice<0?UPGRADE:CHOOSE+choice);
    }
    private static String amount(String key,double value){
        boolean armor=key.equals("armor");
        return java.math.BigDecimal.valueOf(armor?value:value*100).setScale(2,java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString()+(armor?"":"%");
    }
    private void compare(GuiGraphics g,ItemStack s,UpgradeRules.Plan plan,List<UpgradeRules.Step> track){
        well(g,154,36,136,73);
        line(g,text("bonus"),181,41,46,GOLD);
        line(g,text("before"),222,41,32,PALE);
        line(g,text("after"),267,41,38,MINT);
        g.fill(160,52,284,53,0xff694131);
        var before=EquipmentUpgrades.state(s);
        // Show guaranteed stat changes before a trait is chosen, without committing that choice.
        var after=before.copy();
        after.putInt("rank",plan.target());
        if(plan.allowed(choice))after=UpgradeRules.apply(before,plan,choice);
        var rows=new ArrayList<String>();
        for(String key:UpgradeRules.STATS){
            if(UpgradeRules.DATA.bonus(track,before,key)!=0 || UpgradeRules.DATA.bonus(track,after,key)!=0)
                rows.add(key);
        }
        int step=rows.size()>5?9:Math.min(15,52/Math.max(1,rows.size()));
        int y=55+(52-step*rows.size())/2;
        for(String key:rows){
            double a=UpgradeRules.DATA.bonus(track,before,key),b=UpgradeRules.DATA.bonus(track,after,key);
            line(g,text("stat."+key),181,y,45,IVORY);
            line(g,Component.literal(amount(key,a)),222,y,32,PALE);
            line(g,Component.literal("→"),243,y,10,a==b?PALE:GOLD);
            line(g,Component.literal(amount(key,b)),267,y,36,a==b?PALE:MINT);
            y+=step;
        }
    }
    private void materials(GuiGraphics g,List<Cost> costs,boolean paid){
        well(g,154,111,136,28);
        if(costs.isEmpty()){
            line(g,text(paid?"paid":"no_cost"),222,121,124,PALE);
            return;
        }
        boolean hot=mx>=154 && mx<290 && my>=111 && my<139;
        int count=Math.min(3,costs.size());
        if(count==1)line(g,text("materials"),182,121,46,GOLD);
        for(int i=0;i<costs.size();i++){
            var cost=costs.get(i);
            if(hot)hints.add(text("cost",cost.item().getDescription(),cost.available(),cost.required()));
            if(i>=count)continue;
            int x=count==1?210:158+i*129/count;
            g.renderItem(new ItemStack(cost.item()),x,117);
            line(g,Component.literal(cost.available()+" / "+cost.required()),count==1?257:x+8+64/count,
                    121,count==1?52:129/count-18,cost.available()>=cost.required()?MINT:RED);
        }
    }
    private void craft(GuiGraphics g){
        well(g,10,36,140,103);
        line(g,text("catalog"),80,43,124,GOLD);
        int have=ingots();
        for(int i=0;i<RECIPES.size();i++){
            int id=i,x=20+i%3*42,y=58+i/3*39;
            var gear=new ItemStack(GEAR.get(RECIPES.get(i)).get());
            boolean hot=control(x,y,36,35,()->recipe=id);
            box(g,x,y,36,35,i==recipe,hot);
            backlight(g,x+18,y+12,10);
            g.renderItem(gear,x+10,y+5);
            int price=DATA.recipes().get(RECIPES.get(i));
            line(g,Component.literal("×"+price),x+18,y+23,30,have>=price?GOLD:RED);
            if(hot)hints.add(gear.getHoverName());
        }
        var id=RECIPES.get(recipe);
        var out=new ItemStack(GEAR.get(id).get());
        int required=DATA.recipes().get(id);
        boolean needCore=DATA.requiresCore(id);
        int cores=needCore?menu.inventory.items.stream().filter(s->s.is(TROPHIES.get(2).get())).mapToInt(ItemStack::getCount).sum():0;
        well(g,154,36,136,73);
        line(g,out.getHoverName(),222,42,122,IVORY);
        g.pose().pushPose();
        backlight(g,222,71,19);
        g.pose().translate(206,55,0);
        g.pose().scale(2,2,1);
        g.renderItem(out,0,0);
        g.pose().popPose();
        line(g,text("durability",out.getMaxDamage()),222,94,122,GOLD);
        var matList=new ArrayList<Cost>();
        matList.add(new Cost(INGOT.get(),required,have));
        if(needCore)matList.add(new Cost(TROPHIES.get(2).get(),1,cores));
        materials(g,matList,false);
        Component reason=have<required?text("missing",INGOT.get().getDescription(),required-have):
                needCore && cores<1?text("missing",TROPHIES.get(2).get().getDescription(),1):
                menu.inventory.getFreeSlot()<0?text("full"):null;
        confirm(g,reason,text("create"),MAKE+recipe);
    }
    private int ingots(){return menu.inventory.items.stream().filter(s->s.is(INGOT.get())).mapToInt(ItemStack::getCount).sum();}
    private void confirm(GuiGraphics g,Component reason,Component title,int action){
        boolean hot=control(181,162,109,24,()->{if(reason==null)send(action);});
        line(g,reason==null?text("ready"):reason,235,148,109,reason==null?MINT:RED);
        box(g,181,162,109,24,reason==null,hot && reason==null);
        line(g,title,235,170,96,reason==null?IVORY:PALE);
        if(hot && reason!=null)hints.add(reason);
        boolean smelt=control(181,191,109,31,()->send(SMELT));
        box(g,181,191,109,31,false,smelt);
        int have=menu.inventory.items.stream().filter(s->s.is(SHARD.get())).mapToInt(ItemStack::getCount).sum();
        g.renderItem(new ItemStack(SHARD.get()),187,199);
        line(g,Component.literal(have+"/"+DATA.shardsPerIngot()),217,203,27,have>=DATA.shardsPerIngot()?MINT:RED);
        line(g,Component.literal("→"),237,203,10,GOLD);
        g.renderItem(new ItemStack(INGOT.get()),244,199);
        line(g,text("refine"),274,203,25,IVORY);
        if(smelt)hints.add(text("smelt",DATA.shardsPerIngot()));
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int x,int y){
        mx=x-leftPos;my=y-topPos;
        controls.clear();hints.clear();
        var stack=menu.input.getItem(0);
        if(!ItemStack.matches(stack,last)){last=stack.copy();choice=-1;first=0;}
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        surround(g,imageWidth,imageHeight);
        tab(g,10,false);
        tab(g,151,true);
        if(menu.crafting)craft(g);else upgrade(g,stack);
        g.pose().popPose();
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){
        if(!menu.crafting && x-leftPos>=10 && x-leftPos<150 && y-topPos>=94 && y-topPos<121){
            var s=menu.input.getItem(0);
            var plan=EquipmentUpgrades.plan(s);
            int n=plan.needsChoice()?plan.choices().size():selected(s).size();
            first=Math.max(0,Math.min(n-PAGE,first-(int)Math.signum(delta)));
            return true;
        }
        return super.mouseScrolled(x,y,delta);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0 && menu.getCarried().isEmpty()){
            for(int i=controls.size()-1;i>=0;i--){
                var b=controls.get(i);
                if(b.contains((int)x-leftPos,(int)y-topPos)){
                    if(ItemStack.matches(last,menu.input.getItem(0)))b.action.run();
                    controls.clear();
                    return true;
                }
            }
        }
        return super.mouseClicked(x,y,button);
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y){}
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        renderBackground(g);
        super.render(g,x,y,partial);
        renderTooltip(g,x,y);
        if(!hints.isEmpty())g.renderComponentTooltip(font,hints,x,y);
    }
}
