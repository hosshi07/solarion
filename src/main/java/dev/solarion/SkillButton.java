package dev.solarion;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import static dev.solarion.Growth.Node;
import static dev.solarion.GuideScreen.text;
import static dev.solarion.MagicClient.color;

/** The node stays interactive at max rank and with zero points so it can still be switched off. */
final class SkillButton extends Button {
    private final Node node;
    private static final ResourceLocation SYMBOLS=Meadow.id("textures/gui/passives.png");
    private final int cx, cy, radius, labelWidth;
    private PlayerData snapshot;
    private int rank,price;
    private boolean locked,canBuy,on;

    SkillButton(Node node,Component title,int cx,int cy,boolean compact,int labelWidth) {
        super(cx-(compact?12:16),cy-(compact?12:16),compact?24:32,compact?24:32,title,
                b->((SkillButton)b).upgrade(),DEFAULT_NARRATION);
        this.node=node;
        this.labelWidth=labelWidth;
        this.cx=cx;
        this.cy=cy;
        radius=getWidth()/2;
    }

    private void upgrade() {
        if (canBuy) PlayerSync.learn(node,rank);
    }

    boolean toggle(double mx,double my) {
        if (rank==0 || !isMouseOver(mx,my)) return false;
        PlayerSync.toggle(node,!node.enabled(snapshot));
        playDownSound(Minecraft.getInstance().getSoundManager());
        return true;
    }

    void update(PlayerData data,Growth.Rules rules) {
        if (data==snapshot) return;
        snapshot=data;
        rank=node.rank(data);
        on=node.active(data);
        locked=rank==0 && !rules.unlocked(data,node);
        price=rank==node.limit()?0:rules.cost(node,rank);
        canBuy=!locked && price>0 && data.points()>=price;
        var tip=Component.empty();
        if(node.affinity!=null){
            var affinity=text(node.affinity.name().toLowerCase(java.util.Locale.ROOT));
            tip.append(getMessage().copy().withStyle(ChatFormatting.GOLD))
                    .append("\n").append(text("branch."+node.name()))
                    .append("\n").append(text("branch_info",affinity,node.affinity.rank(data),
                            rules.requirement(node),rules.cost(node,0)).copy().withStyle(ChatFormatting.AQUA));
            if(rank>0) tip.append("\n").append(text("branch_owned",text(on?"on":node.enabled(data)?"paused":"off"))
                    .copy().withStyle(on?ChatFormatting.GREEN:ChatFormatting.YELLOW));
            else {
                if(node.affinity.rank(data)<rules.requirement(node))
                    tip.append("\n").append(text("need_affinity",affinity,rules.requirement(node)));
                if(node.previous()!=null && !node.previous().owned(data))
                    tip.append("\n").append(text("branch_prev",text("node."+node.previous().name())));
                if(data.points()<price) tip.append("\n").append(text("short",price-data.points()));
                if(canBuy) tip.append("\n").append(text("branch_ready").copy().withStyle(ChatFormatting.YELLOW));
            }
        }else{
            var key=Component.keybind("key.solarion.research");
            tip.append(text("use."+node.name(),key,Component.keybind("key.solarion.next"),
                    Component.keybind("key.jump")).copy().withStyle(ChatFormatting.WHITE));
            if (rank<node.limit()) {
                var next=node==Node.SCAN && rank==1 ? text("effect.SCAN.2",node.at(2))
                        : node==Node.VITALS || node==Node.FORECAST ? text("effect."+node.name()+"."+(rank+1))
                        : text("effect."+node.name(),node.at(rank+1));
                tip.append("\n").append(text("upgrade",next,price).copy().withStyle(ChatFormatting.YELLOW));
                if (locked) tip.append("\n").append(text("need_scan").copy().withStyle(ChatFormatting.GRAY));
            }
        }
        setTooltip(Tooltip.create(tip));
    }

    @Override public void renderWidget(GuiGraphics g,int mx,int my,float partial) {
        if (snapshot==null) return;
        var font=Minecraft.getInstance().font;
        int x=getX(),y=getY(),s=getWidth();
        int edge=color(isHoveredOrFocused()?"mana":on?"gold":rank>0?"rose":canBuy?"lavender":"rim");
        GuideButton.frame(g,x,y,s,s,edge,color(on?"chosen":canBuy?"button":"well"),color("ink"));
        int size=radius==12?18:24;
        int index=node.ordinal();
        g.blit(SYMBOLS,cx-size/2,cy-size/2-1,size,size,(index%6)*24f,(index/6)*24f,24,24,144,192);
        g.pose().pushPose();
        g.pose().translate(0,0,250);
        if (locked || rank>0 && !on) g.fill(x+2,y+2,x+s-2,y+s-2,0x99171635);
        if (rank>0 && !on) {
            var off=text(node.enabled(snapshot) ? "paused" : "off");
            int width=font.width(off);
            g.fill(cx-width/2-1,cy-5,cx+width/2+2,cy+4,color("ink"));
            g.drawCenteredString(font,off,cx,cy-4,color("rose"));
        } else if (locked) GuideButton.icon(g,12,x+s-9,y-1,10);
        else if (canBuy) GuideButton.diamond(g,x+s-2,y+2,color("mana"));
        int length=(s-5)/node.limit();
        int left=cx-(length*node.limit())/2;
        for (int i=0;i<node.limit();i++)
            g.fill(left+i*length,y+s-4,left+(i+1)*length-1,y+s-2,
                    color(i<rank?(on?"gold":"rose"):"rim"));
        var title=getMessage();
        if(node.tier>0){
            float scale=Math.min(1,labelWidth/(float)Math.max(1,font.width(title)));
            g.pose().translate(cx,y+s+2,0);
            g.pose().scale(scale,scale,1);
            g.drawCenteredString(font,title,0,0,color(on?"current":locked?"dim":"paper"));
            g.pose().popPose();
            return;
        }
        int width=font.width(title);
        g.fill(cx-width/2-2,y+s+1,cx+width/2+3,y+s+11,color("well"));
        g.drawCenteredString(font,title,cx,y+s+2,color(on?"current":locked?"dim":"paper"));
        g.pose().popPose();
    }
}
