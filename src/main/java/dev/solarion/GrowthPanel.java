package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.EnumMap;
import java.util.Locale;
import java.util.function.Consumer;

import static dev.solarion.Growth.*;
import static dev.solarion.GuideScreen.text;
import static dev.solarion.MagicClient.color;

final class GrowthPanel {
    private final EnumMap<Stat, Button> stats = new EnumMap<>(Stat.class);
    private final EnumMap<Node, Button> nodes = new EnumMap<>(Node.class);
    private final java.util.Map<Button, Component> hints = new java.util.HashMap<>();
    private final GuideButton allocate, tree;
    private final int x, y, w, step;
    private boolean passive;
    private int group, branch;
    private final GuideButton[] branches=new GuideButton[4];
    private final GuideButton[] groups = new GuideButton[7];
    private final int height;

    GrowthPanel(int x, int y, int width, int height, Consumer<Button> add) {
        this.x = x;
        this.y = y;
        w = width;
        step = Math.min(29, (height - 32) / Stat.values().length);
        allocate = new GuideButton(text("allocate"), 1, x, y, w/2-2, 20, b -> passive = false);
        tree = new GuideButton(text("passives"), 8, x+w/2+2, y, w/2-2, 20, b -> passive = true);
        add.accept(allocate);
        add.accept(tree);
        for (var stat : Stat.values()) {
            var button = new GuideButton(text("plus"), 19, x+w-26, row(stat), 26, step-2,
                    b -> ClientPlayerData.current().ifPresent(d -> PlayerSync.allocate(stat, stat.rank(d))));
            button.compact = true;
            stats.put(stat, button);
            add.accept(button);
        }
        int[] icons = {3,7,11,9,6,10,8};
        for (int i=0; i<groups.length; i++) {
            int index = i;
            groups[i] = new GuideButton(text("group"+i),icons[i],x+i*w/7,y+24,w/7-3,21,b->group=index).small();
            add.accept(groups[i]);
        }
        for(int i=0;i<branches.length;i++){
            int index=i;
            var stat=Stat.values()[Stat.NATURE.ordinal()+i];
            var b=new GuideButton(text(stat.name().toLowerCase(Locale.ROOT)),8+i,
                    x+i*w/4,y+48,w/4-2,19,button->branch=index);
            if(w<260) b.small();
            branches[i]=b;
            add.accept(b);
        }
        this.height=height;
        int[] slots=new int[groups.length];
        for (var node : Node.values()) {
            int slot=slots[node.group]++;
            int columns=node.group==1 || node.group==6 ? 4 : 3;
            if (node.group==0) slot=switch(node) {
                case HARVEST,VITALS -> 0;
                case SCAN,TREASURE -> 1;
                default -> 2;
            };
            int cx=x+(2*slot+1)*w/(2*columns);
            int cy=node.group==0 && !node.needsScan() ? rootY() : leafY();
            if(node.affinity!=null){
                cx=x+(2*node.tier-1)*w/12;
                cy=y+height/2+9;
            }
            var button=new SkillButton(node,label(node),cx,cy,height<195 || node.affinity!=null && w<246,w/6-3);
            nodes.put(node,button);
            add.accept(button);
        }
        show(false);
    }

    private int row(Stat stat) { return y + 28 + step * stat.ordinal(); }
    private Component label(Node node) {
        return text("node."+node.name());
    }

    private void show(boolean visible) {
        allocate.visible = tree.visible = visible;
        allocate.active = passive;
        tree.active = !passive;
        allocate.selected = !passive;
        tree.selected = passive;
        stats.values().forEach(b -> b.visible = visible && !passive);
        for (int i=0; i<groups.length; i++) {
            groups[i].visible = visible && passive;
            groups[i].selected = i==group;
        }
        for(int i=0;i<branches.length;i++){
            branches[i].visible=visible && passive && group==6;
            branches[i].selected=i==branch;
        }
        nodes.forEach((node,b)->b.visible = visible && passive && node.group==group
                && (node.affinity==null || node.branchIndex()==branch));
    }

    void render(GuiGraphics g, boolean visible, PlayerData data) {
        show(visible && data != null);
        if (!allocate.visible) return;
        var rules = GrowthConfig.rules();
        if (passive) renderTree(g, data, rules);
        else renderStats(g, data, rules);
    }

    private void renderStats(GuiGraphics g, PlayerData data, Rules rules) {
        var font = Minecraft.getInstance().font;
        for (var stat : Stat.values()) {
            int top = row(stat);
            var button = stats.get(stat);
            int rank = stat.rank(data);
            int cost = rules.cost(stat,rank);
            boolean capped = rank >= rules.limit();
            button.active = !capped && data.points() >= cost;
            var name = text(stat.name().toLowerCase(Locale.ROOT));
            int baseline = top + (step - font.lineHeight) / 2 - 1;
            g.fill(x, top, x + w - 30, top + step - 2, color("row"));
            GuideButton.icon(g, 6 + stat.ordinal(), x+3, baseline-3, 14);
            g.drawString(font, name, x + 21, baseline, color("paper"));
            int extra = stat.effective(data) - rank;
            g.drawString(font, extra == 0 ? text("rank", rank, rules.limit()) : text("rank_bonus", rank, extra), x + w / 3, baseline, color("current"));
            var price = capped ? text("max") : text("cost", cost);
            int start = x + w/3 + 54, end = x + w - 82;
            if (end > start) {
                g.fill(start, baseline+2, end, baseline+6, color("track"));
                g.fill(start, baseline+2, start + (int)((end-start)*Math.min(1, rank/(double)rules.limit())), baseline+6, color("mana"));
            }
            g.drawString(font, price, x + w - 36 - font.width(price), baseline,
                    button.active ? color("mana") : color("dim"));
            Component effect = switch (stat) {
                case HP -> text("hp_effect", GrowthConfig.HP.get());
                case MP -> text("mp_effect", GrowthConfig.MP.get());
                default -> text("affinity_effect", name);
            };
            setHint(button, capped ? text("max") : !button.active ? text("short", cost - data.points()) : effect);
        }
    }

    private void setHint(Button button, Component message) {
        if (!message.equals(hints.put(button, message)))
            button.setTooltip(Tooltip.create(message));
    }

    private int rootY() { return y+72+Math.max(0,height-169)/5; }
    private int leafY() { return y+height-(height<195?46:56); }

    boolean toggle(double mx,double my) {
        for (var button : nodes.values()) {
            if (button.visible && ((SkillButton)button).toggle(mx,my)) return true;
        }
        return false;
    }

    private void renderTree(GuiGraphics g, PlayerData data, Rules rules) {
        var font=Minecraft.getInstance().font;
        int cx=x+w/2;
        int accent=color(group==0 && !Node.SCAN.active(data)?"rim":"gold");
        int radius=height<195?12:16;
        int joint=leafY()-radius-Math.max(4,(leafY()-rootY()-2*radius-13)/2);
        int cols=group==1 || group==6 ? 4 : 3;
        g.fill(x,y+46,x+w,y+height-16,0x40110e27);
        if(group==6){
            int line=y+height/2+9;
            for(var entry:nodes.entrySet()){
                var node=entry.getKey();
                var button=(SkillButton)entry.getValue();
                if(!button.visible) continue;
                button.update(data,rules);
                int mid=button.getX()+button.getWidth()/2;
                if(node.previous()!=null){
                    int tint=color(node.previous().active(data)?"gold":"rim");
                    int prev=x+(2*node.tier-3)*w/12;
                    g.fill(prev,line,mid,line+1,tint);
                    GuideButton.diamond(g,(prev+mid)/2,line,tint);
                }
                g.drawCenteredString(font,text("cost",rules.cost(node,0)),mid,line+button.getHeight()/2+14,
                        color(node.owned(data)?"gold":"paper"));
                g.drawCenteredString(font,text("branch_req",rules.requirement(node)),mid,line-button.getHeight()/2-11,
                        color(node.affinity.effective(data)>=rules.requirement(node)?"mana":"rose"));
            }
        }else{
            int gap=font.width(text("group"+group))/2+9;
            for (int side:new int[]{-1,1}) {
                int a=cx+side*gap,b=cx+side*(w/2-10);
                g.fill(Math.min(a,b),y+52,Math.max(a,b),y+53,color("rim"));
                GuideButton.diamond(g,a,y+52,color("gold"));
            }
            g.drawCenteredString(font,text("group"+group),cx,y+48,color("current"));
            if (group!=0) {
                int size=height<195?22:32;
                g.blit(GuideButton.SEAL,cx-size/2,rootY()-size/2,size,size,0,0,72,72,72,72);
                GuideButton.anna(g,cx-size/2,rootY()-size/3,size);
            }
            int from=rootY()+radius+(group==0?12:0);
            g.fill(cx,from,cx+1,joint+1,accent);
            int first=x+w/(2*cols),last=x+(2*cols-1)*w/(2*cols);
            g.fill(first,joint,last+1,joint+1,accent);
            for (int i=0;i<cols;i++) {
                int bx=x+(2*i+1)*w/(2*cols);
                g.fill(bx,joint,bx+1,leafY()-radius+1,accent);
                GuideButton.diamond(g,bx,joint,accent);
            }
            for (var entry:nodes.entrySet()) if (entry.getKey().group==group)
                ((SkillButton)entry.getValue()).update(data,rules);
        }
        var hint=text("controls");
        int half=font.width(hint)/2+5;
        g.fill(cx-half,y+height-14,cx+half,y+height,color("well"));
        g.drawCenteredString(font,hint,cx,y+height-11,color("paper"));
    }
}
