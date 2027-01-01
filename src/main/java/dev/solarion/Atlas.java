package dev.solarion;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import java.util.*;
import static dev.solarion.GuideButton.*;
import static dev.solarion.ViewPreferences.Feature.*;
import static dev.solarion.MagicClient.color;

final class Atlas {
    static CompoundTag data=new CompoundTag();
    static List<CrystalMarkers.Stop> stops=List.of();
    private static final Minecraft MC=Minecraft.getInstance();
    static Component text(String key,Object... args) { return Component.translatable("map.solarion."+key,args); }
    static boolean home() { return MC.level!=null && MC.level.dimension()==Level.OVERWORLD; }
    static void receive(CompoundTag tag) {
        if (MC.level==null || !MC.level.dimension().location().toString().equals(tag.getString("dim"))) return;
        data=tag;
        if(MC.player!=null)MC.player.getPersistentData().put(Wards.KEY,tag.getCompound(Wards.KEY));
        if(MC.player!=null)MC.player.getPersistentData().putInt(ForgeSeal.CLIENT_STAGE,tag.getInt("forgeStage"));
        stops=CrystalMarkers.read(tag.getCompound("crystals"));
        Terrain.open(data.getUUID("id"),MC.level.dimension().location());
    }
    static void tick(Minecraft mc) {
        if (data.isEmpty()) return;
        if (mc.player==null || mc.level==null || !mc.level.dimension().location().toString().equals(data.getString("dim"))) {
            Terrain.close();
            data=new CompoundTag();
            stops=List.of();
        } else {
            Terrain.sample(mc);
            if(data.contains("death") && mc.player.isAlive() && !mc.player.isSpectator()) {
                var window=mc.getWindow();
                int normal=ViewPreferences.side(window.getGuiScaledWidth(),window.getGuiScaledHeight(),100);
                int side=VISIBLE.on()?miniSide(window.getGuiScaledWidth(),window.getGuiScaledHeight()):normal;
                var p=mc.player;
                // Zooming out or hiding the HUD must not clear a distant death marker.
                double scale=Math.max(normal/(2.0*AtlasRules.DATA.radius()),VISIBLE.on()?side/(2.0*miniRadius()):0);
                var mini=new View(0,0,side,side,p.getX(),p.getZ(),scale);
                var death=point("death");
                if(mini.hits(death,mini.px(p.getX()),mini.py(p.getZ()))) {
                    PlayerSync.editMap(new PlayerSync.MapEdit(PlayerSync.MapAction.REACHED,mc.level.dimension().location(),death.asLong()));
                    data.remove("death");
                }
            }
        }
    }
    static CompoundTag style(BlockPos pin) {
        return data.getCompound("styles").getCompound(Long.toString(pin.asLong()));
    }
    static int tint(BlockPos pin) {
        int index=style(pin).getInt("tint");
        return Navigation.PALETTE[index>=0 && index<Navigation.PALETTE.length?index:0];
    }
    static boolean personalRoute() {
        return "PIN".equals(data.getString("route")) || "DEATH".equals(data.getString("route"));
    }
    static BlockPos destination() {
        if (!home() && !personalRoute()) return null;
        String key=data.getString("route").toLowerCase(Locale.ROOT);
        return data.contains(key)?BlockPos.of(data.getLong(key)):null;
    }
    static Component place() {
        if(MC.level.dimension()==PocketSpace.KEY) return Component.translatable("dimension.solarion.pocket_space");
        if(MC.level.dimension()==Castle.KEY) return Component.translatable("dimension.solarion.elisabeth_castle");
        var p=MC.player;
        if(home() && data.getBoolean("inDeepSea"))return text("deep_sea");
        if(home() && data.contains("librarySite") && WorldLibraryRules.DATA.inside(point("librarySite"),p.blockPosition()))
            return text("chart_library");
        if(home() && data.getBoolean("inTemple"))return text("law_site");
        for (var key:List.of("vault","cave","warp","templeWarp","temple","volcano","town")) {
            if (home() && data.contains(key) && BlockPos.of(data.getLong(key)).closerToCenterThan(p.position(),AtlasRules.DATA.arrival()))
                return text(key.equals("warp")?"cave":key);
        }
        return Component.translatable(Terrain.biome(MC.level,p.blockPosition()));
    }
    static void arrow(GuiGraphics g,int x,int y,float radians,int tint) {
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().mulPose(Axis.ZP.rotation(radians));
        for (int i=0;i<=6;i++) {
            int w=i/2;
            g.fill(-w-1,i-4,w+2,i-1,0xff201837);
        }
        for (int i=0;i<=6;i++) {
            int w=i/2;
            g.fill(-w,i-3,w+1,i-2,tint);
        }
        g.fill(0,1,1,4,0xff312540);
        g.pose().popPose();
    }

    record View(int x,int y,int w,int h,double cx,double cz,double scale) {
        int px(double a) { return (int)Math.round(x+w*.5+(a-cx)*scale); }
        int py(double b) { return (int)Math.round(y+h*.5+(b-cz)*scale); }
        boolean inside(int a,int b) { return a>=x && a<x+w && b>=y && b<y+h; }

        BlockPos location(double mx,double my) {
            return BlockPos.containing(cx+(mx-x-w*.5)/scale,0,cz+(my-y-h*.5)/scale);
        }
        boolean hits(BlockPos pos,int mx,int my) {
            return Math.abs(px(pos.getX()+.5)-mx)<=5 && Math.abs(py(pos.getZ()+.5)-my)<=5;
        }
        BlockPos pinAt(int mx,int my) {
            var pins=data.getCompound("pins");
            BlockPos best=null;
            double distance=Double.MAX_VALUE;
            for(var key:pins.getAllKeys()) {
                var pin=BlockPos.of(pins.getLong(key));
                if(!hits(pin,mx,my+4) && !hits(pin,mx,my)) continue;
                double d=Math.hypot(px(pin.getX()+.5)-mx,py(pin.getZ()+.5)-my);
                if(d<distance) {best=pin;distance=d;}
            }
            return best;
        }
        private void personal(GuiGraphics g,BlockPos pos,boolean death) {
            int a=px(pos.getX()+.5),b=py(pos.getZ()+.5);
            if(!inside(a,b)) return;
            if(pos.equals(destination()) && (death?"DEATH":"PIN").equals(data.getString("route"))) {
                for(int dx:new int[]{-1,1}) for(int dy:new int[]{-1,1}) {
                    int sx=a+dx*8,sy=b+dy*8-(death?0:3);
                    g.fill(sx,sy,sx-dx*4,sy-dy,0xffffffff);
                    g.fill(sx,sy,sx-dx,sy-dy*4,0xffffffff);
                }
            }
            if(death) {
                for(int sign:new int[]{-1,1}) for(int i=-4;i<=4;i++)
                    g.fill(a+i-2,b+sign*i-2,a+i+3,b+sign*i+3,0xff240d20);
                for(int sign:new int[]{-1,1}) for(int i=-4;i<=4;i++)
                    g.fill(a+i-1,b+sign*i-1,a+i+2,b+sign*i+2,0xffff4257);
                g.fill(a-1,b-1,a+2,b+2,0xffffb898);
            } else {
                for(int i=0;i<=6;i++) {
                    int r=i<2?2:i<5?4:3;
                    g.fill(a-r-1,b+i-8,a+r+2,b+i-5,0xff24112e);
                }
                int fill=tint(pos);
                for(int i=0;i<9;i++) {
                    int r=i<1?2:i<=4?3:8-i;
                    g.fill(a-r,b+i-7,a+r+1,b+i-6,fill);
                }
                g.fill(a-1,b-5,a+2,b-2,0xff512242);
                g.fill(a-1,b-5,a,b-4,0xfffffadd);
            }
        }

        List<CrystalMarkers.Icon> draw(GuiGraphics g,boolean full) {
            return draw(g,full,false);
        }
        List<CrystalMarkers.Icon> draw(GuiGraphics g,boolean full,boolean hud) {
            g.enableScissor(x,y,x+w,y+h);
            g.fillGradient(x,y,x+w,y+h,0xff211d40,0xff100f23);
            var names=new LinkedHashMap<String,BlockPos>();
            if (!data.isEmpty()) {
                int span=Terrain.SPAN;
                int minX=(int)Math.floor((cx-w*.5/scale)/span),minZ=(int)Math.floor((cz-h*.5/scale)/span);
                for (int a=minX;px(a*span)<x+w;a++) for (int b=minZ;py(b*span)<y+h;b++) {
                    var tile=Terrain.tile(a,b);
                    var tex=tile.texture();
                    if (tex==null) continue;
                    int l=px(a*span),t=py(b*span);
                    com.mojang.blaze3d.systems.RenderSystem.enableBlend();
                    g.blit(tex,l,t,px((a+1)*span)-l,py((b+1)*span)-t,0f,0f,128,128,128,128);
                    if (full) for (var key:tile.labels.getAllKeys()) {
                        var pos=BlockPos.of(tile.labels.getLong(key));
                        if(home() && data.contains("librarySite")){
                        var center=point("librarySite");
                        if(WorldLibraryRules.DATA.inside(center,pos.atY(center.getY())))continue;
                    }
                    if (inside(px(pos.getX()),py(pos.getZ()))) names.putIfAbsent(key,pos);
                    }
                }
            }
            var used=new ArrayList<int[]>();
            var goal=hud && !ROUTE.on()?null:destination();
            String route=hud && !ROUTE.on()?"":data.getString("route");
            if(home() && data.contains("deep_sea") && !"DEEP_SEA".equals(route) && (!hud || TRAVEL.on()))
                mark(g,point("deep_sea"),full?text("deep_sea"):null,0xff54dbeb,used,1);
            if(full && home() && data.contains("librarySite") && !"CHART_LIBRARY".equals(route))
                mark(g,point("librarySite"),text("chart_library"),0xffffdf92,used,3);
            if (home() && (!hud || TRAVEL.on())) {
                if(data.contains("town") && !"TOWN".equals(route))
                    mark(g,point("town"),full?text("town"):null,0xff56eda0,used,1);
                if(data.contains("volcano") && !"VOLCANO".equals(route))
                    mark(g,point("volcano"),full?text("volcano"):null,0xffff8237,used,data.contains("volcanoWarp")?0:1);
                if(data.contains("lawSite"))mark(g,point("lawSite"),full?text("law_site"):null,0xffffedb0,used,1);
                if(data.getBoolean("inTemple") || full){
                    for(int i=0;i<3;i++)if(data.contains("trial"+i))
                        mark(g,point("trial"+i),full?text("law_task_"+i):null,WardLight.color(i),used,2);
                }
                if(data.contains("templeWarp"))mark(g,point("templeWarp"),full?text("templeWarp"):null,0xffffde84,used,0);
                if (data.contains("warp")) mark(g,point("warp"),full && !"CAVE".equals(route)?text("warp"):null,0xff69fff1,used,0);
                if (data.contains("vault") && !"VAULT".equals(route)) mark(g,point("vault"),full?text("vault"):null,0xffffb67b,used,5);
                if (data.getBoolean("meadowFound") && data.contains("meadow") && !"MEADOW".equals(route))
                    mark(g,point("meadow"),full?text("meadow"):null,0xff9dffaf,used,6);
            }
            var bosses=data.getCompound("bosses");
            if(!hud || BOSSES.on()) for (String key:bosses.getAllKeys()) {
                var marker=bosses.getCompound(key);
                mark(g,BlockPos.of(marker.getLong("pos")),full?Component.translatable(marker.getString("name")):null,0xffff8c96,used,4);
            }
            var peers=data.getCompound("peers");
            if(!hud || PLAYERS.on()) for (String name:peers.getAllKeys()) mark(g,BlockPos.of(peers.getLong(name)),full?Component.literal(name):null,0xff8fefff,used,2);
            if (goal!=null) {
                int gx=px(goal.getX()+.5),gy=py(goal.getZ()+.5);
                if (full || inside(gx,gy)) {
                    if(!personalRoute()) mark(g,goal,full?text(route.toLowerCase(Locale.ROOT)):null,0xffffd46d,used,1);
                }
                else {
                    double dx=goal.getX()+.5-cx,dz=goal.getZ()+.5-cz;
                    double k=(w*.5-6)/Math.max(.01,Math.max(Math.abs(dx),Math.abs(dz)));
                    arrow(g,x+w/2+(int)(dx*k),y+h/2+(int)(dz*k),(float)Math.atan2(dx,-dz),
                            "PIN".equals(route)?tint(goal):"DEATH".equals(route)?0xffff4257:color("gold"));
                }
            }
            if(full) {
                for(String key:data.getCompound("pins").getAllKeys()) {
                    var pin=BlockPos.of(data.getCompound("pins").getLong(key));
                    var name=style(pin).getString("name");
                    if(!name.isEmpty()) mark(g,pin,Component.literal(name),tint(pin),used,7);
                }
            }
            if (full) names.forEach((name,pos)->mark(g,pos,Component.translatable(name),0xfff5efd6,used,3));
            List<CrystalMarkers.Icon> crystals=hud && !TRAVEL.on()?List.of():CrystalMarkers.draw(g,this,stops,data);
            var pins=data.getCompound("pins");
            for(var key:pins.getAllKeys()){
                var pin=BlockPos.of(pins.getLong(key));
                if(!hud || PINS.on() || "PIN".equals(route) && pin.equals(goal))personal(g,pin,false);
            }
            if(data.contains("death")) personal(g,point("death"),true);
            var p=MC.player;
            arrow(g,px(p.getX()),py(p.getZ()),(float)Math.toRadians(p.getYRot()+180),0xffffffff);
            g.disableScissor();
            return crystals;
        }

        private void mark(GuiGraphics g,BlockPos pos,Component label,int tint,List<int[]> used,int kind) {
            int a=px(pos.getX()+.5),b=py(pos.getZ()+.5);
            if (!inside(a,b)) return;
            if (kind!=3 && kind!=7) {
                int r=kind==2?3:5;
                g.fill(a-r,b-r,a+r+1,b+r+1,0xde19142e);
                if (kind==1) {
                    g.fill(a-1,b-5,a+1,b+5,tint);
                    g.fill(a,b-5,a+6,b-1,tint);
                } else if (kind==4) {
                    g.fill(a-3,b-3,a+4,b+2,tint);
                    g.fill(a-2,b+2,a+3,b+4,tint);
                    for (int dx:new int[]{-2,1}) g.fill(a+dx,b-1,a+dx+2,b+1,color("ink"));
                } else if (kind==5) {
                    g.fill(a-4,b-3,a+5,b-1,tint);
                    for (int dx:new int[]{-3,2}) g.fill(a+dx,b-1,a+dx+2,b+4,tint);
                } else if (kind==6) {
                    for (int i=-1;i<=1;i+=2) {
                        g.fill(a+i*3-1,b-1,a+i*3+2,b+2,tint);
                        g.fill(a-1,b+i*3-1,a+2,b+i*3+2,tint);
                    }
                    diamond(g,a,b,color("gold"));
                } else {
                    diamond(g,a,b,tint);
                    if (kind==0) g.fill(a,b-4,a+1,b+5,tint);
                }
            }
            if (label==null) return;
            int width=MC.font.width(label)+6;
            int left=Math.max(x,Math.min(x+w-width,a-width/2));
            for (int offset:new int[]{kind==7?-25:-18,8,kind==7?-39:-32,22,36}) {
                int top=b+offset;
                if (top<y || top+12>y+h || used.stream().anyMatch(v->v[0]<left+width && v[1]>left && Math.abs(v[2]-top)<13)) continue;
                used.add(new int[]{left,left+width,top});
                g.fill(left,top,left+width,top+12,kind==3?0x80251e36:0xe619142e);
                g.drawString(MC.font,label,left+3,top+2,tint);
                break;
            }
        }
    }
    static BlockPos point(String key) { return BlockPos.of(data.getLong(key)); }

    static Component distance() {
        var goal=destination();
        if (data.getString("route").isEmpty()) return text("inactive");
        if (goal!=null) {
            var range=text("distance",Math.round(Math.hypot(
                    goal.getX()+.5-MC.player.getX(),goal.getZ()+.5-MC.player.getZ())));
            if(!personalRoute()) return range;
            String name=style(goal).getString("name");
            Component label="DEATH".equals(data.getString("route"))?text("death_short"):
                    name.isEmpty()?text("pin_short"):Component.literal(name);
            var window=MC.getWindow();
            int room=miniSide(window.getGuiScaledWidth(),window.getGuiScaledHeight())-4
                    -MC.font.width(text("personal_distance",Component.empty(),range));
            if(MC.font.width(label)>room) {
                var dots=GuideScreen.text("ellipsis");
                if(room<MC.font.width(dots)+10) return range;
                label=Component.literal(MC.font.plainSubstrByWidth(label.getString(),room-MC.font.width(dots))).append(dots);
            }
            return text("personal_distance",label,range);
        }
        if(home() && "DEEP_SEA".equals(data.getString("route")) && data.contains("seaStep"))
            return text("sea_search",data.getInt("seaStep"),data.getInt("seaLimit"));
        if(personalRoute()) return text("other_dimension");
        if(data.getString("route").startsWith("CHART_")) return text(home() ? "search" : "overworld");
        boolean failed=data.getBoolean("DEEP_SEA".equals(data.getString("route"))?"seaFailed":"TEMPLE".equals(data.getString("route"))?"templeFailed":"MEADOW".equals(data.getString("route"))?"meadowFailed":"failed");
        return text(!home()?"overworld":failed?"failed":"search");
    }

    static int miniSide(int width,int height) {
        return VISIBLE.on()?ViewPreferences.side(width,height,ViewPreferences.SIZE.get()):0;
    }
    static int miniRadius(){
        return Math.max(1,Math.round(AtlasRules.DATA.radius()*ViewPreferences.RANGE.get()/100f));
    }
    private static int footer(){
        return 4+(BIOME.on()?12:0)+(COORDS.on()?12:0);
    }
    static int miniBottom(int width,int height) {
        if(!VISIBLE.on() || MC.options.renderDebug || data.isEmpty() || (MC.level!=null && MC.level.dimension()==PocketSpace.KEY))return 0;
        return 9+miniSide(width,height)+footer()+(showRoute()?14:0);
    }
    private static boolean showRoute() {
        return ROUTE.on() && MC.level!=null && (MC.level.dimension()!=Castle.KEY || personalRoute()) && !data.getString("route").isEmpty();
    }

    static void mini(ForgeGui gui,GuiGraphics g,float partial,int width,int height) {
        if (!VISIBLE.on() || MC.options.hideGui || MC.options.renderDebug || MC.player==null || MC.level==null || MC.screen!=null || data.isEmpty()) return;
        if(MC.level.dimension()==PocketSpace.KEY) return;
        gui.setupOverlayRenderState(true,false);
        int side=miniSide(width,height);
        drawMini(g,width-side-8,9,side);
    }
    static void drawMini(GuiGraphics g,int x,int y,int side) {
        var p=MC.player;
        frame(g,x-4,y-4,side+8,side+4+footer(),color("gold"),color("panel"),color("ink"));
        new View(x,y,side,side,p.getX(),p.getZ(),side/(2.0*miniRadius())).draw(g,false,true);
        for (int i:new int[]{x-1,x+side}) for (int j:new int[]{y-1,y+side}) diamond(g,i,j,color("gold"));
        if(NORTH.on()){
            g.fill(x+side/2-5,y-3,x+side/2+6,y+7,color("ink"));
            g.drawCenteredString(MC.font,text("north"),x+side/2,y-2,color("gold"));
        }
        int top=y+side+4;
        if(BIOME.on()){
            var name=home() && data.getBoolean("inDeepSea") ? text("deep_sea_short") : place();
            fit(g,name,x+Math.max(1,(side-MC.font.width(name))/2),top,side,color("paper"));
            top+=12;
        }
        if(COORDS.on()){
            var label=text("mini_coords_display",p.getBlockX(),p.getBlockY(),p.getBlockZ());
            float scale=Math.min(1f,(side-2)/(float)MC.font.width(label));
            g.pose().pushPose();
            g.pose().translate(x+side/2,top,0);
            g.pose().scale(scale,scale,1);
            g.drawCenteredString(MC.font,label,0,0,color("mana"));
            g.pose().popPose();
            top+=12;
        }
        if (!showRoute()) return;
        Component info=distance();
        frame(g,x-2,top,side+4,14,color("rim"),color("button"),color("well"));
        fit(g,info,x+Math.max(0,(side-MC.font.width(info))/2),top+3,side,color("gold"));
    }
}
