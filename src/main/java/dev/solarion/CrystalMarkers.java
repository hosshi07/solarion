package dev.solarion;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

final class CrystalMarkers {
    record Stop(BlockPos pos, UUID id, String name) {}
    record Icon(Stop stop, int x, int y) {}

    static List<Stop> read(CompoundTag entries) {
        var stops=new ArrayList<Stop>();
        for(var key:entries.getAllKeys()) {
            var row=entries.getCompound(key);
            stops.add(new Stop(BlockPos.of(row.getLong("pos")),row.getUUID("id"),row.contains("translation")?
                    net.minecraft.network.chat.Component.translatable(row.getString("translation")).getString():row.getString("name")));
        }
        stops.sort(Comparator.comparing(Stop::name).thenComparing(Stop::pos));
        return stops;
    }

    // Use the same projected positions for painting, hover and clicks, including displaced icons.
    static Stop at(List<Icon> icons,int x,int y) {
        for(int i=icons.size()-1;i>=0;i--) {
            var icon=icons.get(i);
            if(Math.abs(icon.x-x)<=7 && Math.abs(icon.y-y)<=7) return icon.stop;
        }
        return null;
    }

    private static final int[][] OFFSETS={{0,0},{16,0},{-16,0},{0,16},{0,-16}};
    static List<Icon> project(Atlas.View view,List<Stop> stops,CompoundTag chart) {
        if(stops.isEmpty()) return List.of();
        var icons=new ArrayList<Icon>();
        var occupied=new ArrayList<int[]>();
        var pins=chart.getCompound("pins");
        for(var key:pins.getAllKeys()) {
            var p=BlockPos.of(pins.getLong(key));
            occupied.add(new int[]{view.px(p.getX()+.5),view.py(p.getZ()+.5)-4});
        }
        for(var key:List.of("death","warp","templeWarp","volcanoWarp","deep_sea")) if(chart.contains(key)) {
            var p=BlockPos.of(chart.getLong(key));
            occupied.add(new int[]{view.px(p.getX()+.5),view.py(p.getZ()+.5)});
        }
        for(var stop:stops) {
            int a=view.px(stop.pos.getX()+.5), b=view.py(stop.pos.getZ()+.5);
            if(!view.inside(a,b)) continue;
            int x=a,y=b;
            candidate: for(var offset:OFFSETS) {
                int u=a+offset[0],v=b+offset[1];
                if(!view.inside(u,v)) continue;
                if((u!=a || v!=b) && (!view.inside(u-7,v-7) || !view.inside(u+7,v+7))) continue;
                for(var other:occupied)
                    if(Math.abs(other[0]-u)<14 && Math.abs(other[1]-v)<16) continue candidate;
                x=u; y=v;
                break;
            }
            icons.add(new Icon(stop,x,y));
            occupied.add(new int[]{x,y});
        }
        return icons;
    }

    static List<Icon> draw(GuiGraphics g,Atlas.View view,List<Stop> stops,CompoundTag chart) {
        var icons=project(view,stops,chart);
        for(var icon:icons) {
            var pos=icon.stop.pos;
            int a=view.px(pos.getX()+.5),b=view.py(pos.getZ()+.5);
            if(icon.x!=a || icon.y!=b)
                g.fill(Math.min(icon.x,a),Math.min(icon.y,b),Math.max(icon.x,a)+1,Math.max(icon.y,b)+1,0xffffdc86);
        }
        for(var icon:icons) drawGem(g,icon.x,icon.y);
        return icons;
    }

    // Golden, two-tone faceted gem with a turquoise orbit and a dark silhouette.
    private static void drawGem(GuiGraphics g,int x,int y) {
        int ink=0xff20132f;
        g.fill(x-7,y-1,x+8,y+3,ink);
        g.fill(x-6,y,x+7,y+2,0xff65f5ed);
        for(int i=-6;i<=6;i++) {
            int r=Math.min(4,6-Math.abs(i));
            g.fill(x-r-1,y+i,x+r+2,y+i+1,ink);
            g.fill(x-r,y+i,x+1,y+i+1,i<0?0xfffff6ad:0xffffca37);
            g.fill(x+1,y+i,x+r+1,y+i+1,i<0?0xffffbb22:0xffee791a);
        }
        g.fill(x,y-7,x+1,y-6,ink);
        g.fill(x,y+7,x+1,y+8,ink);
        g.fill(x-1,y-4,x,y+2,0xffffffff);
        g.fill(x-4,y+2,x+5,y+3,0xffadfff9);
    }
}
