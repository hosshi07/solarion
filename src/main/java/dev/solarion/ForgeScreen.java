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
    private int choice=-1,recipe;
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
            choice=-1;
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
    private void inputPanel(GuiGraphics g,ItemStack stack){
        well(g,10,36,140,73);
        box(g,15,40,28,28,!stack.isEmpty(),false);
        if(stack.isEmpty())glyph(g,5,22,48);
        line(g,stack.isEmpty()?text("insert"):stack.getHoverName(),96,43,96,IVORY);
    }
    private void upgrade(GuiGraphics g,ItemStack stack){
        inputPanel(g,stack);
        var rules=Allocation.DATA;
        var plan=EquipmentUpgrades.plan(stack,choice);
        var options=plan.choices();
        boolean reset=choice==-2;
        line(g,stack.isEmpty()?text("eligible"):text("rank",plan.rank(),rules.limit()),96,57,96,GOLD);
        well(g,154,36,136,73);
        if(stack.isEmpty()){
            line(g,text("unsupported_hint"),222,60,124,IVORY);
            line(g,text("compare_hint"),222,81,124,PALE);
        }else{
            line(g,text("bonus"),182,41,47,GOLD);
            line(g,text("before"),225,41,32,PALE);
            line(g,text("after"),267,41,38,MINT);
            g.fill(160,52,284,53,0xff694131);
        }
        var tag=EquipmentUpgrades.state(stack);
        for(int i=0;i<options.size();i++){
            int id=i,x=81-options.size()*13+26*i,y=55+i*10;
            String key=options.get(i);
            var stat=rules.stats().get(key);
            boolean hot=control(x,72,24,34,()->choice=id);
            box(g,x,72,24,34,i==choice,hot);
            var item=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(net.minecraft.resources.ResourceLocation.tryParse(stat.material()));
            if(item!=null)g.renderItem(new ItemStack(item),x+4,74);
            int count=Allocation.count(tag,key)+Collections.frequency(selected(stack),key);
            line(g,Component.literal(count+"/"+rules.perStat()),x+12,94,19,GOLD);
            if(hot){
                hints.add(label(key,stat.value()));
                hints.add(text("rank",count,rules.perStat()));
            }
            double before=rules.bonus(tag,key);
            double after=reset?0:before+(choice==i && plan.allowed(i)?stat.value():0);
            line(g,text("stat."+key),182,y,47,i==choice?GOLD:IVORY);
            line(g,amount(key,before),225,y,32,PALE);
            line(g,Component.literal("→"),245,y,10,before==after?PALE:GOLD);
            line(g,amount(key,after),268,y,34,before==after?PALE:MINT);
        }
        well(g,154,111,136,28);
        if(plan.rank()>0){
            boolean hot=control(222,114,64,22,()->choice=reset?-1:-2);
            box(g,222,114,64,22,reset,hot);
            line(g,text(reset?"cancel":"reset"),254,121,57,IVORY);
            if(hot || reset && mx>=181 && mx<290 && my>=162 && my<186)hints.add(text("reset_hint",DATA.reset()));
        }
        line(g,choice>=0?label(options.get(choice),rules.stats().get(options.get(choice)).value()):
                text(reset?"no_refund":"select"),plan.rank()>0?188:222,121,plan.rank()>0?62:124,GOLD);
        materials(g,reset?List.of(new Cost(HEARTH.get(),1,menu.have(HEARTH.get())),
                new Cost(CATALYST.get(),DATA.reset(),menu.have(CATALYST.get()))):menu.costs(plan));
        Component reason=stack.isEmpty()?text("insert"):reset?menu.resetReason():menu.reason(plan,choice);
        if(!menu.getCarried().isEmpty() && EquipmentUpgrades.options(menu.getCarried()).isEmpty())reason=text("unsupported");
        confirm(g,reason,reset?text("reset_confirm"):text("confirm_step",plan.target()),reset?RESET:CHOOSE+choice);
    }
    private Component amount(String key,double value){
        return Component.literal(number(flat(key)?value:value*100)+(flat(key)?"":"%"));
    }
    private void materials(GuiGraphics g,List<Cost> costs){
        well(g,10,111,140,28);
        if(costs.isEmpty())line(g,text("choose_first"),80,121,124,PALE);
        int x=costs.size()==1?51:16;
        for(var cost:costs){
            if(mx>=x && mx<x+64 && my>=111 && my<139)
                hints.add(text("cost",cost.item().getDescription(),cost.available(),cost.required()));
            g.renderItem(new ItemStack(cost.item()),x,117);
            line(g,Component.literal(cost.available()+" / "+cost.required()),x+40,121,44,
                    cost.available()>=cost.required()?MINT:RED);
            x+=66;
        }
    }
    private void craft(GuiGraphics g){
        inputPanel(g,menu.input.getItem(0));
        line(g,text("catalog"),96,57,96,GOLD);
        well(g,154,36,136,103);
        for(int i=0;i<=RECIPES.size();i++){
            int id=i,x=17+32*i;
            var gear=new ItemStack(i==RECIPES.size()?HEARTH.get():GEAR.get(RECIPES.get(i)).get());
            if(i!=RECIPES.size()){
                var input=menu.input.getItem(0);
                gear=FurnaceCore.transform(input.is(gear.getItem())?input:gear);
            }
            boolean hot=control(x,76,29,27,()->recipe=id);
            box(g,x,76,29,27,i==recipe,hot);
            g.renderItem(gear,x+6,81);
            if(hot)hints.add(gear.getHoverName());
            if(i!=recipe)continue;
            if(i!=RECIPES.size()){
                g.fill(156,38,288,137,0xff24132d);
                g.fill(158,39,286,40,0xffff8438);
                backlight(g,171,55,12);
                g.renderItem(gear,163,47);
                line(g,gear.getItem().getName(gear),232,46,99,0xffffec8a);
                line(g,text("core_title"),232,58,100,0xffffa757);
                var rows=FurnaceCore.comparison(gear,menu.inventory.player);
                int step=64/rows.size();
                for(int j=0;j<rows.size();j++)
                    line(g,rows.get(j),222,69+j*step+(step-9)/2,124,j%2==0?IVORY:MINT);
                if(mx>=154 && mx<290 && my>=36 && my<139){
                    hints.addAll(rows);
                    hints.add(text("base_hint"));
                }
                continue;
            }
            line(g,gear.getHoverName(),222,44,124,IVORY);
            backlight(g,222,77,20);
            g.pose().pushPose();
            g.pose().translate(206,61,0);
            g.pose().scale(2,2,1);
            g.renderItem(gear,0,0);
            g.pose().popPose();
        }
        boolean hearth=recipe==RECIPES.size();
        if(hearth){
            line(g,text("remake"),222,103,124,GOLD);
            line(g,text("hearth_hint"),222,120,124,PALE);
        }
        materials(g,List.of(menu.craftCost(recipe)));
        confirm(g,menu.craftReason(recipe),text(hearth?"create":"infuse"),MAKE+recipe);
    }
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
        if(!ItemStack.matches(stack,last)){last=stack.copy();choice=-1;}
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        surround(g,imageWidth,imageHeight);
        tab(g,10,false);
        tab(g,151,true);
        if(menu.crafting)craft(g);else upgrade(g,stack);
        g.pose().popPose();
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
