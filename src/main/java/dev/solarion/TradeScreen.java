package dev.solarion;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import org.joml.Quaternionf;
import static dev.solarion.GuideButton.*;

/** A merchant's illustrated catalogue. All prices, stacks and remaining stock come from the server. */
final class TradeScreen extends AbstractContainerScreen<TradeMenu> {
    private record Theme(int base,int panel,int edge,int accent,Item emblem){}
    private static final int INK=0xff110f19,GOLD=0xffebc07b,IVORY=0xfffff1d2,MINT=0xff84f5bd,RED=0xffff978b;
    private static final ItemStack EMERALD=new ItemStack(Items.EMERALD);
    private final Theme theme;
    private final ResourceLocation scene;
    private final boolean hasSell;
    private final List<Integer> rows=new ArrayList<>();
    private final List<Target> controls=new ArrayList<>();
    private record Target(int x,int y,int w,int h,Runnable click){
        boolean contains(double a,double b){return a>=x && b>=y && a<x+w && b<y+h;}
    }
    private TradeMerchantEntity portrait;
    private int page,columns,lines,side,mx,my;
    private boolean selling;
    private ItemStack tip;
    private Component reason;
    private int previousBalance=-1,delta,flash;

    TradeScreen(TradeMenu menu,Inventory inventory,Component title){
        super(menu,inventory,title);
        theme=switch(menu.merchant){
            case "consumables"->new Theme(0xff102a29,0xff21463e,0xff467867,0xffa4df90,Items.LILY_OF_THE_VALLEY);
            case "materials"->new Theme(0xff111d32,0xff263d59,0xff486e91,0xff85d8ff,Items.AMETHYST_SHARD);
            case "books"->new Theme(0xff231731,0xff412c55,0xff795889,0xffdfb4ff,Items.WRITABLE_BOOK);
            default->new Theme(0xff301c1b,0xff553328,0xff936044,0xffffbc76,Items.COMPASS);
        };
        scene=Meadow.id("textures/gui/trade_"+menu.merchant+".png");
        hasSell=menu.prices.stream().anyMatch(price->price.sell()>0);
        select(false);
    }

    @Override protected void init(){
        imageWidth=Math.min(480,width-10);
        imageHeight=Math.min(268,height-10);
        side=Math.min(112,imageWidth/4);
        columns=imageWidth>=406?3:2;
        lines=Math.max(1,Math.min(4,(imageHeight-96)/38));
        super.init();
        page=Math.min(page,last());
        if(portrait==null && minecraft.level!=null){
            portrait=TradeTownContent.MERCHANT.get().create(minecraft.level);
            if(portrait!=null){
                portrait.setup(menu.merchant,minecraft.player.blockPosition());
                portrait.setCustomNameVisible(false);
                portrait.setCustomName(null);
            }
        }
    }

    private static Component label(String key,Object... args){
        return Component.translatable("trade.solarion."+key,args);
    }
    private void select(boolean sell){
        selling=sell;
        page=0;
        rows.clear();
        for(int i=0;i<menu.prices.size();i++)if(price(i)>0)rows.add(i);
        controls.clear();
    }
    private int price(int i){var p=menu.prices.get(i);return selling?p.sell():p.buy();}
    private int last(){return Math.max(0,rows.size()-1)/(columns*lines);}
    private void turn(int by){
        page=Math.max(0,Math.min(last(),page+by));
        controls.clear();
    }
    private int owned(ItemStack sample){
        int count=0;
        for(var stack:menu.inventory.items)if(ItemStack.isSameItemSameTags(stack,sample))count+=stack.getCount();
        return count;
    }
    private boolean control(int x,int y,int w,int h,Runnable click){
        var t=new Target(x,y,w,h,click);
        if(click!=null)controls.add(t);
        return t.contains(mx,my);
    }
    private void button(GuiGraphics g,int x,int y,int w,int h,Component text,boolean active,Runnable click){
        boolean hover=control(x,y,w,h,click) && click!=null;
        frame(g,x,y,w,h,active?GOLD:hover?theme.accent:theme.edge,
                active?theme.edge:hover?theme.panel:theme.base,active?theme.panel:INK);
        if(active)g.fill(x+6,y+h-2,x+w-6,y+h-1,GOLD);
        g.drawCenteredString(font,text,x+w/2,y+(h-8)/2,active?IVORY:click==null?theme.edge:theme.accent);
    }
    private void icon(GuiGraphics g,ItemStack stack,int x,int y,int size){
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        float scale=size/16f;
        g.pose().scale(scale,scale,1);
        g.renderItem(stack,0,0);
        g.pose().popPose();
    }
    private void portrait(GuiGraphics g,int x,int y,int h){
        int cx=x+side/2;
        frame(g,x,y,side,h,GOLD,theme.panel,INK);
        g.blit(scene,x+2,y+2,side-4,h-4,0,0,108,168,108,168);
        int foot=y+h-21;
        if(portrait!=null){
            portrait.tickCount=minecraft.player.tickCount;
            portrait.yBodyRot=portrait.yBodyRotO=0;
            portrait.yHeadRot=portrait.yHeadRotO=0;
            int scale=Math.min((h-52)/2,(int)(side*.68));
            float yaw=(float)Math.atan((mx-cx)/400.0)*.32f;
            g.enableScissor(x+2,y+2,x+side-2,foot);
            try{
                InventoryScreen.renderEntityInInventory(g,cx,foot+3,scale,
                        new Quaternionf().rotateZ((float)Math.PI).rotateY((float)Math.PI+yaw),null,portrait);
            }finally{g.disableScissor();}
        }
        frame(g,x+1,foot,side-2,20,theme.edge,theme.panel,theme.base);
        g.drawCenteredString(font,label("role."+menu.merchant),cx,foot+6,IVORY);
        diamond(g,x+6,foot+10,GOLD);
        diamond(g,x+side-7,foot+10,GOLD);
    }

    private void card(GuiGraphics g,int index,int x,int y,int w,int h,int balance){
        var goods=menu.goods(index);
        if(goods.isEmpty())return;
        int cost=price(index),count=owned(goods),stock=menu.stock(index);
        boolean shortfall=selling?count<goods.getCount():balance<cost;
        boolean enabled=stock!=0 && !shortfall;
        boolean hover=control(x,y,w,h,enabled?()->minecraft.gameMode.handleInventoryMouseClick(
                menu.containerId,index,selling?1:0,ClickType.PICKUP,minecraft.player):null);
        int edge=hover?GOLD:enabled?theme.edge:theme.panel;
        frame(g,x,y,w,h,edge,hover?theme.edge:enabled?theme.panel:theme.base,theme.base);
        int cy=y+h/2;
        frame(g,x+4,cy-13,26,26,hover?GOLD:theme.edge,INK,theme.base);
        icon(g,goods,x+7,cy-10,20);
        if(goods.getCount()>1){
            String amount=String.valueOf(goods.getCount());
            g.pose().pushPose();
            g.pose().translate(0,0,210);
            g.drawString(font,amount,x+29-font.width(amount),cy+5,IVORY);
            g.pose().popPose();
        }
        int left=x+34;
        Component name=goods.getHoverName();
        if(goods.getItem() instanceof TownChart map)name=map.shortName();
        if(goods.hasTag() && goods.getTag().contains(TradeCatalog.BOOK_ID)){
            String key="trade.solarion.short."+goods.getTag().getString(TradeCatalog.BOOK_ID);
            if(net.minecraft.client.resources.language.I18n.exists(key))name=Component.translatable(key);
        }
        fit(g,name,left,cy-11,w-38,stock==0?0xffa59991:IVORY);
        if(stock==0){
            g.drawString(font,label("sold_out"),left,cy+3,RED);
        }else{
            icon(g,EMERALD,left-1,cy+1,12);
            String value=(selling?"+":"")+cost;
            g.drawString(font,value,left+13,cy+3,shortfall?RED:selling?GOLD:MINT);
            if(selling || stock>0){
                var amount=label(selling?"owned":"left",selling?count:stock);
                int start=left+16+font.width(value);
                fit(g,amount,Math.max(start,x+w-5-font.width(amount)),cy+3,
                        Math.max(1,x+w-start-4),selling && shortfall?RED:theme.accent);
            }
        }
        if(hover){
            tip=goods;
            reason=stock==0?label("sold_out"):shortfall?label(selling?"need_goods":"need_money"):null;
        }
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mouseX,int mouseY){
        controls.clear();
        mx=mouseX;my=mouseY;tip=null;reason=null;
        int x=leftPos,y=topPos,w=imageWidth,h=imageHeight;
        int l=x+side+15,r=x+w-10,top=y+39;
        int balance=owned(EMERALD);
        if(previousBalance>=0 && balance!=previousBalance){delta=balance-previousBalance;flash=24;}
        previousBalance=balance;
        frame(g,x-2,y-2,w+4,h+4,INK,INK,INK);
        frame(g,x,y,w,h,GOLD,theme.panel,theme.base);
        frame(g,x+3,y+3,w-6,h-6,theme.edge,theme.base,INK);
        g.fillGradient(x+5,y+5,x+w-5,y+32,theme.panel,theme.base);
        g.fill(x+7,y+33,x+w-7,y+34,theme.edge);
        for(int a:new int[]{x+5,x+w-6})for(int b:new int[]{y+5,y+h-6})diamond(g,a,b,GOLD);
        icon(g,new ItemStack(theme.emblem),x+12,y+10,18);
        fit(g,label("shop."+menu.merchant),x+36,y+15,w-200,IVORY);
        frame(g,r-115,y+8,90,22,theme.edge,INK,theme.base);
        icon(g,EMERALD,r-110,y+11,16);
        String purse=String.valueOf(balance);
        g.drawString(font,purse,r-32-font.width(purse),y+15,MINT);
        if(flash>0){
            String change=(delta>0?"+":"")+delta;
            g.drawString(font,change,r-120-font.width(change),y+15,delta>0?MINT:GOLD);
        }
        button(g,r-20,y+9,20,20,Component.literal("×"),false,this::onClose);
        portrait(g,x+9,top,h-49);
        if(hasSell){
            int tw=Math.min(82,(r-l-5)/2);
            button(g,l,top,tw,21,label("purchase"),!selling,()->select(false));
            button(g,l+tw+4,top,tw,21,label("sale"),selling,()->select(true));
        }else{
            diamond(g,l+4,top+10,theme.accent);
            g.drawString(font,title,l+13,top+7,theme.accent);
        }
        var total=label("entries",rows.size());
        if(r-l>242 || !hasSell)g.drawString(font,total,r-3-font.width(total),top+7,GOLD);
        int gridY=top+26,cellH=(y+h-32-gridY)/lines;
        for(int i=0;i<columns*lines;i++){
            int at=page*columns*lines+i;
            if(at>=rows.size())break;
            int col=i%columns;
            int a=l+col*(r-l+4)/columns,b=l+(col+1)*(r-l+4)/columns;
            card(g,rows.get(at),a,gridY+i/columns*cellH,b-a-4,cellH-4,balance);
        }
        if(rows.isEmpty())g.drawCenteredString(font,label("empty"),(l+r)/2,y+h/2,theme.accent);
        int bottom=y+h-30;
        button(g,l,bottom,22,19,Component.literal("<"),false,page>0?()->turn(-1):null);
        button(g,r-22,bottom,22,19,Component.literal(">"),false,page<last()?()->turn(1):null);
        g.drawCenteredString(font,label("page",page+1,last()+1),(l+r)/2,bottom+6,GOLD);
    }
    @Override protected void containerTick(){if(flash>0)flash--;}
    @Override protected void renderLabels(GuiGraphics g,int x,int y){}
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        renderBackground(g);
        renderBg(g,partial,x,y);
        if(tip!=null){
            var text=new ArrayList<>(getTooltipFromContainerItem(tip));
            text.add(label("owned",owned(tip)).copy().withStyle(net.minecraft.ChatFormatting.AQUA));
            if(reason!=null)text.add(reason.copy().withStyle(net.minecraft.ChatFormatting.RED));
            g.renderComponentTooltip(font,text,x,y);
        }
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button!=0)return false;
        for(var control:controls)if(control.contains(x,y)){
            control.click.run();
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK,1f));
            return true;
        }
        return false;
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){
        if(delta!=0)turn(delta>0?-1:1);
        return true;
    }
}
