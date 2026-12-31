package dev.solarion;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;
import static dev.solarion.AbilitySheet.tr;
import static dev.solarion.GuideButton.*;
import static dev.solarion.MagicClient.color;

/** An ordinary notebook panel. Undiscovered entries only resolve their source hint. */
final class AbilityGuide {
    private final Minecraft minecraft=Minecraft.getInstance();
    private final CompoundTag book;
    private final List<String> ids;
    private final List<GuideButton> entries=new ArrayList<>();
    private final GuideButton back,previous,next;
    private final int left,top,width,height;
    private int index,detail,limit;
    private String selected;
    private final SummonGuide summons=new SummonGuide();
    private List<SummonGuide.Page> profiles=List.of();
    private int portraitWidth;
    private float rotation;
    private boolean dragging;

    boolean startDrag(double x,double y){
        dragging=portraitWidth>0 && x>=left && x<left+portraitWidth && y>=top+22 && y<top+height-24;
        return dragging;
    }

    boolean drag(double dx){
        if(dragging)rotation+=(float)dx*0.025f;
        return dragging;
    }

    void release(){dragging=false;}

    AbilityGuide(CompoundTag book,int left,int top,int width,int height,Consumer<GuideButton> add){
        this.book=book;
        ids=AbilityCatalog.DATA.items().keySet().stream()
                .sorted(Comparator.comparing(id->!known(id))).toList();
        this.left=left;
        this.top=top;
        this.width=width;
        this.height=height;
        int bottom=top+height-20;
        back=new GuideButton(tr("back"),-1,left,bottom,48,20,b->list());
        previous=new GuideButton(tr("previous"),-1,left+width-94,bottom,45,20,b->page(-1));
        next=new GuideButton(tr("next"),-1,left+width-45,bottom,45,20,b->page(1));
        add.accept(back);
        add.accept(previous);
        add.accept(next);
        int slots=Math.max(1,(height-46)/22);
        for(int i=0;i<slots;i++){
            int row=i;
            var button=new GuideButton(Component.empty(),-1,left,top+21+i*22,width,20,b->{
                int position=index*entries.size()+row;
                if(position<ids.size() && known(ids.get(position))){
                    selected=ids.get(position);
                    detail=0;
                }
            });
            entries.add(button);
            add.accept(button);
        }
    }

    void list(){
        selected=null;
        profiles=List.of();
        portraitWidth=0;
        rotation=0;
        dragging=false;
        detail=0;
        limit=Math.max(0,(ids.size()-1)/entries.size());
    }

    void page(int delta){
        if(selected==null)index=Math.max(0,Math.min(limit,index+delta));
        else detail=Math.max(0,Math.min(limit,detail+delta));
    }

    boolean keyPressed(int key){
        if(key==GLFW.GLFW_KEY_ESCAPE && selected!=null){list();return true;}
        if(key==GLFW.GLFW_KEY_LEFT || key==GLFW.GLFW_KEY_PAGE_UP){page(-1);return true;}
        if(key==GLFW.GLFW_KEY_RIGHT || key==GLFW.GLFW_KEY_PAGE_DOWN){page(1);return true;}
        return false;
    }

    private boolean known(String id){
        return book.getCompound("materials").getBoolean(id);
    }

    private ItemStack owned(String id){
        var item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(id));
        if(item==null || minecraft.player==null)return ItemStack.EMPTY;
        var p=minecraft.player;
        if(p.getMainHandItem().is(item))return p.getMainHandItem();
        if(p.getOffhandItem().is(item))return p.getOffhandItem();
        for(var s:p.getInventory().items)if(s.is(item))return s;
        for(var s:p.getArmorSlots())if(s.is(item))return s;
        return ItemStack.EMPTY;
    }

    void render(GuiGraphics g,boolean visible){
        for(var entry:entries)entry.visible=false;
        back.visible=visible && selected!=null;
        previous.visible=next.visible=visible;
        if(!visible)return;

        if(selected==null)renderList(g);
        else renderDetail(g);
        int current=selected==null?index:detail;
        previous.active=current>0;
        next.active=current<limit;
        previous.visible=next.visible=limit>0;
        if(limit>0)fit(g,tr("index",current+1,limit+1),left+width-147,top+height-14,50,color("paper"));
    }

    private void renderList(GuiGraphics g){
        list();
        fit(g,tr("journal"),left+2,top+4,width-110,color("gold"));
        fit(g,tr("recorded",ids.stream().filter(this::known).count(),ids.size()),
                left+width-103,top+4,102,color("paper"));
        for(int i=0;i<entries.size();i++){
            int position=index*entries.size()+i;
            if(position>=ids.size())break;
            String id=ids.get(position);
            var button=entries.get(i);
            int y=button.getY();
            if(known(id)){
                var item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(id));
                button.visible=true;
                button.labelIcon=item==null?ItemStack.EMPTY:item.getDefaultInstance();
                button.setMessage(item==null?tr("no_data"):item.getDescription());
            }else{
                var hint=Component.translatable(AbilityCatalog.DATA.items().get(id).hint());
                icon(g,12,left+5,y+3,14);
                fit(g,hint,left+25,y+6,width-29,color("neighbor"));
                g.fill(left+24,y+19,left+width-4,y+20,color("track"));
            }
        }
    }

    private void renderDetail(GuiGraphics g){
        var stack=owned(selected);
        boolean preview=stack.isEmpty();
        if(preview){
            var item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(selected));
            if(item==null){list();return;}
            stack=item.getDefaultInstance();
        }
        var font=minecraft.font;
        int step=font.lineHeight+(height<200?1:2);
        int count=Math.max(1,(height-48)/step);
        var summon=CastleRewards.Summoner.of(stack);
        portraitWidth=summon==null?0:Math.min(122,width/3);
        int textWidth=width-12-portraitWidth;
        if(summon!=null && profiles.isEmpty())profiles=summons.pages(summon,textWidth,count);
        var pages=AbilityTooltip.pages(font,AbilitySheet.describe(stack.getItem() instanceof Katana ? stack : stack.getItem().getDefaultInstance(),true,preview),textWidth,count);
        if(pages.isEmpty()){list();return;}
        limit=pages.size()+profiles.size()-1;
        detail=Math.min(detail,limit);
        int profileIndex=detail-pages.size();
        var lines=profileIndex<0?pages.get(detail):profiles.get(profileIndex).lines();
        g.renderItem(stack,left+2,top);
        if(profileIndex<0 && !lines.isEmpty() && lines.get(0).getStyle().isBold())
            CombatHud.guideIcon(g,stack.getItem(),lines.get(0),left+width-18,top);
        fit(g,stack.getHoverName(),left+23,top+4,width-46,color("gold"));
        g.fill(left,top+18,left+width,top+19,color("rim"));
        int y=top+23;
        if(!profiles.isEmpty()){
            var model=profiles.get(Math.max(0,profileIndex)).model();
            SummonGuide.portrait(g,model,left,y,portraitWidth,height-48,rotation);
        }
        for(var line:lines){
            g.drawString(font,line,left+portraitWidth+5,y,color("paper"));
            y+=step;
        }
    }
}
