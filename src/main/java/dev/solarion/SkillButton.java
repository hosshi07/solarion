package dev.solarion;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static dev.solarion.Growth.Node;
import static dev.solarion.GuideScreen.text;
import static dev.solarion.MagicClient.color;

/** The node stays interactive at max rank and with zero points so it can still be switched off. */
final class SkillButton extends Button {
    private final Node node;
    private final ItemStack symbol;
    private final int cx, cy, radius;
    private PlayerData snapshot;
    private int rank,price;
    private boolean locked,canBuy,on;

    SkillButton(Node node,Component title,int cx,int cy,boolean compact) {
        super(cx-(compact?12:16),cy-(compact?12:16),compact?24:32,compact?24:32,title,
                b->((SkillButton)b).upgrade(),DEFAULT_NARRATION);
        this.node=node;
        this.cx=cx;
        this.cy=cy;
        radius=getWidth()/2;
        symbol=new ItemStack(symbol(node));
    }

    private static Item symbol(Node node) {
        return switch(node) {
            case SCAN -> Items.ENDER_EYE;
            case VITALS -> Items.GLISTERING_MELON_SLICE;
            case TREASURE -> Items.CHEST;
            case FORECAST -> Items.SPYGLASS;
            case HARVEST -> Items.DIAMOND_PICKAXE;
            case VISION -> Items.GOLDEN_CARROT;
            case REGEN -> Items.HEART_OF_THE_SEA;
            case ECONOMY -> Items.LAPIS_LAZULI;
            case HASTE -> Items.CLOCK;
            case SWIFT -> Items.ECHO_SHARD;
            case CRITICAL -> Items.DIAMOND_SWORD;
            case STEADY -> Items.SHIELD;
            case LAST -> Items.BLAZE_POWDER;
            case SPRINT -> Items.DIAMOND_BOOTS;
            case FALL -> Items.FEATHER;
            case JUMP -> Items.RABBIT_FOOT;
            case MEND -> Items.GOLDEN_APPLE;
            case SATIETY -> Items.BREAD;
            case LOOT -> Items.EMERALD;
            case CHARGE -> Items.AMETHYST_CLUSTER;
            case POWER -> Items.BLAZE_ROD;
            case WARD -> Items.TOTEM_OF_UNDYING;
            case NATURE -> Items.AZALEA;
            case SPACE -> Items.ENDER_PEARL;
            case ORDER -> Items.NETHER_STAR;
            case CHAOS -> Items.FIRE_CHARGE;
        };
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
        locked=!rules.unlocked(data,node);
        price=rank==node.limit()?0:rules.cost(node,rank);
        canBuy=!locked && price>0 && data.points()>=price;
        var key=Component.keybind("key.solarion.research");
        Component action=node.affinity==null ? text("use."+node.name(),key,
                Component.keybind("key.solarion.next"),Component.keybind("key.jump")) : text("placeholder");
        var tip=Component.empty().append(action.copy().withStyle(ChatFormatting.WHITE));
        if (rank<node.limit()) {
            var next=node.affinity!=null ? text("branch_open")
                    : node==Node.VITALS || node==Node.FORECAST ? text("effect."+node.name()+"."+(rank+1))
                    : text("effect."+node.name(),node.at(rank+1));
            tip.append("\n").append(text("upgrade",next,price).copy().withStyle(ChatFormatting.YELLOW));
            if (locked) {
                Component why=node.needsScan()?text("need_scan"):node.affinity.rank(data)<rules.required()
                        ?text("need_affinity",getMessage(),rules.required()):text("need_trunk");
                tip.append("\n").append(why.copy().withStyle(ChatFormatting.GRAY));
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
        g.renderItem(symbol,cx-8,cy-9);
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
        int width=font.width(title);
        g.fill(cx-width/2-2,y+s+1,cx+width/2+3,y+s+11,color("well"));
        g.drawCenteredString(font,title,cx,y+s+2,color(on?"current":locked?"dim":"paper"));
        g.pose().popPose();
    }
}
