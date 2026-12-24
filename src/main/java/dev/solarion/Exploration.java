package dev.solarion;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;
import static dev.solarion.Growth.Node.*;
import static dev.solarion.MagicClient.color;
import static dev.solarion.PassiveRules.DATA;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
public final class Exploration {
    record Drop(ItemStack stack, boolean rare) {}
    private record Seen(boolean boss,int level,List<Drop> items,long until) {}
    private record Popup(Vec3 pos,long tick,boolean crit,String amount) {}
    private static final Map<UUID,Seen> seen = new HashMap<>();
    private static final List<Popup> hits = new ArrayList<>();
    private static long start;
    private static Vec3 origin;
    private static int radius;
    private static int popIndex;

    private static void clear() {
        highlights.clear();
        seen.clear();
        hits.clear();
        origin=null;
    }

    static boolean scanned(LivingEntity mob) {
        var entry=seen.get(mob.getUUID());
        return entry!=null && (entry.level()<0 || SCAN.active(ClientPlayerData.current().orElse(null)));
    }

    static int level(LivingEntity mob) {
        return seen.get(mob.getUUID()).level();
    }

    static boolean boss(LivingEntity mob) {
        var entry=seen.get(mob.getUUID());
        return entry!=null && entry.boss();
    }

    static List<Drop> drops(LivingEntity mob) {
        var entry=seen.get(mob.getUUID());
        int rank=FORECAST.value(ClientPlayerData.current().orElse(null));
        if (entry==null || world==null || world.getGameTime()>=entry.until() || rank==0 || entry.items().isEmpty()) return List.of();
        return rank==1 ? entry.items().subList(0,1) : entry.items();
    }

    private static List<Drop> items(CompoundTag table) {
        var rates=table.getCompound("rates");
        return table.getList("drops",Tag.TAG_STRING).stream().map(Tag::getAsString)
                .sorted(Comparator.comparingDouble((String id)->rates.getDouble(id)).reversed())
                .map(id->new Drop(CraftPanel.stack(id),rates.contains(id) && rates.getDouble(id)<=DATA.rareChance()))
                .filter(d->!d.stack().isEmpty()).toList();
    }

    static void receive(CompoundTag result) {
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null) return;
        if(world!=mc.level) clear();
        world=mc.level;
        if(result.hasUUID("nameOnly")) {
            seen.put(result.getUUID("nameOnly"),new Seen(false,-1,List.of(),0));
            return;
        }
        long until=result.getBoolean("restore")?0:world.getGameTime()+DATA.treasureTicks();
        var tables=result.getCompound("tables");
        var cache=new HashMap<String,List<Drop>>();
        for (var tag : result.getList("targets",Tag.TAG_COMPOUND)) {
            var target=(CompoundTag)tag;
            var items=cache.computeIfAbsent(target.getString("table"),key->items(tables.getCompound(key)));
            seen.put(target.getUUID("id"),new Seen(target.getBoolean("boss"),target.getInt("level"),items,until));
        }
        if(result.getBoolean("restore")) return;
        highlights.clear();
        origin=mc.player.position();
        start=world.getGameTime();
        radius=result.getInt("range");
        int reach=result.getInt("treasure");
        if (reach>0) {
            findTreasure(BlockPos.of(result.getLong("origin")),reach);
            radius=Math.max(radius,reach);
        }
    }

    static void damage(Survey.Hit hit) {
        if (world==null || !seen.containsKey(hit.id())) return;
        for (var entity : world.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || !entity.getUUID().equals(hit.id())) continue;
            var pos=entity.position().add(0,entity.getBbHeight()+.06,0);
            var offset=Minecraft.getInstance().gameRenderer.getMainCamera().getLeftVector();
            double offsetWidth=Math.min(6,drops(living).size())*.19;
            double side=(popIndex++%2==0 ? 1 : -1)*(.75+offsetWidth);
            String value=new java.text.DecimalFormat("0.##").format(hit.amount());
            hits.add(new Popup(pos.add(offset.x()*side,0,offset.z()*side),world.getGameTime(),hit.critical(),value));
            break;
        }
    }
    // Read physical press edges before vanilla movement. Sampling at tick END consumed
    // the air jump on the same frame that the player left the ground.
    @SubscribeEvent public static void jumpKey(net.minecraftforge.client.event.InputEvent.Key event) {
        if (event.getAction()==org.lwjgl.glfw.GLFW.GLFW_PRESS &&
                Minecraft.getInstance().options.keyJump.matches(event.getKey(),event.getScanCode())) requestJump();
    }

    @SubscribeEvent public static void jumpMouse(net.minecraftforge.client.event.InputEvent.MouseButton.Post event) {
        if (event.getAction()==org.lwjgl.glfw.GLFW.GLFW_PRESS &&
                Minecraft.getInstance().options.keyJump.matchesMouse(event.getButton())) requestJump();
    }

    private static void requestJump() {
        var mc=Minecraft.getInstance();
        if (mc.screen==null && mc.player!=null && !mc.player.onGround()
                && JUMP.active(ClientPlayerData.current().orElse(null))) PlayerSync.jump();
    }

    static void lift(double speed) {
        var player=Minecraft.getInstance().player;
        if (player==null || !player.isAlive() || player.getAbilities().flying) return;
        var v=player.getDeltaMovement();
        player.setDeltaMovement(v.x,speed,v.z);
        player.fallDistance=0;
    }
    private static final List<BlockPos> highlights = new ArrayList<>();
    private static final Set<Block> treasures = new HashSet<>();
    private static net.minecraft.client.multiplayer.ClientLevel world;

    @SubscribeEvent public static void leave(net.minecraftforge.event.entity.EntityLeaveLevelEvent event) {
        if(event.getLevel()==world) seen.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
        world=null;
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase!=TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.player==null || mc.level==null || mc.isPaused()) return;
        var p = mc.player;
        if (world!=mc.level) {
            clear();
            world=mc.level;
        }
        long now=world.getGameTime();
        hits.removeIf(hit->now-hit.tick()>=DATA.damageTicks());
        if (now-start>=DATA.treasureTicks()) highlights.clear();
        else highlights.removeIf(pos->!world.hasChunkAt(pos) || !treasures.contains(world.getBlockState(pos).getBlock()));
    }

    private static void findTreasure(BlockPos center,int radius) {
        if (treasures.isEmpty()) for (String id : DATA.treasures()) {
            var block = ForgeRegistries.BLOCKS.getValue(ResourceLocation.tryParse(id));
            if (block!=null && block!=net.minecraft.world.level.block.Blocks.AIR) treasures.add(block);
        }
        // Skip unloaded chunks and sections whose palette contains no treasure.
        for (int x=(center.getX()-radius)>>4; x<=(center.getX()+radius)>>4; x++)
            for (int z=(center.getZ()-radius)>>4; z<=(center.getZ()+radius)>>4; z++) {
                var chunk = world.getChunkSource().getChunkNow(x,z);
                if (chunk==null) continue;
                for (int y=Math.max(world.getMinSection(),(center.getY()-radius)>>4);
                     y<=Math.min(world.getMaxSection()-1,(center.getY()+radius)>>4); y++) {
                    var section = chunk.getSection(world.getSectionIndexFromSectionY(y));
                    if (section.hasOnlyAir() || !section.maybeHas(s->treasures.contains(s.getBlock()))) continue;
                    for (int i=0;i<4096;i++) {
                        int dx=i&15, dy=i>>8, dz=(i>>4)&15;
                        if (!treasures.contains(section.getBlockState(dx,dy,dz).getBlock())) continue;
                        var pos = new BlockPos(x*16+dx,y*16+dy,z*16+dz);
                        if (pos.distSqr(center)<=radius*radius) highlights.add(pos);
                    }
                }
            }
    }

    @SubscribeEvent public static void glow(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || world==null
                || Minecraft.getInstance().options.hideGui) return;
        var data=ClientPlayerData.current().orElse(null);
        if (!SCAN.active(data)) return;
        float age=(world.getGameTime()-start+e.getPartialTick())/DATA.auraTicks();
        boolean pulse=origin!=null && age>=0 && age<1;
        boolean treasure=TREASURE.active(data) && !highlights.isEmpty();
        var camera = e.getCamera().getPosition();
        var pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x,-camera.y,-camera.z);
        if (!hits.isEmpty() && VITALS.value(data)==VITALS.limit()) drawHits(pose,e.getPartialTick());
        if (!pulse && !treasure) {
            pose.popPose();
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
        RenderSystem.lineWidth(2);
        var tess = Tesselator.getInstance();
        var buffer = tess.getBuilder();
        buffer.begin(VertexFormat.Mode.LINES,DefaultVertexFormat.POSITION_COLOR_NORMAL);
        float alpha = .53f+.2f*(float)Math.sin((world.getGameTime()+e.getPartialTick())*.13);
        if (pulse) wave(pose,buffer,age);
        if (treasure) for (var pos : highlights)
            LevelRenderer.renderLineBox(pose,buffer,new AABB(pos).inflate(.01),1,.81f,.33f,alpha);
        tess.end();
        RenderSystem.lineWidth(1);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    // Lift the current frame's light map only. Never change gamma or add a potion to the player.
    @SubscribeEvent public static void vision(TickEvent.RenderTickEvent e) {
        if (e.phase!=TickEvent.Phase.START) return;
        var mc = Minecraft.getInstance();
        double strength = VISION.fraction(ClientPlayerData.current().orElse(null));
        if (strength<=0 || mc.player==null || mc.level==null || mc.player.hasEffect(MobEffects.NIGHT_VISION)) return;
        var light = mc.gameRenderer.lightTexture();
        boolean dirty = ObfuscationReflectionHelper.getPrivateValue(LightTexture.class,light,"f_109873_");
        if (!dirty) return;
        light.updateLightTexture(e.renderTickTime);
        DynamicTexture texture = ObfuscationReflectionHelper.getPrivateValue(LightTexture.class,light,"f_109870_");
        var pixels = texture.getPixels();
        if (pixels==null) return;
        for (int i=0;i<256;i++) {
            int rgb = pixels.getPixelRGBA(i&15,i>>4);
            int peak = Math.max(rgb&255,Math.max((rgb>>8)&255,(rgb>>16)&255));
            int lift = (int)((255-peak)*strength);
            pixels.setPixelRGBA(i&15,i>>4,rgb+lift*0x010101);
        }
        texture.upload();
    }

    private static void drawHits(PoseStack pose,float partial) {
        var mc=Minecraft.getInstance();
        var buffers=mc.renderBuffers().bufferSource();
        for (var hit : hits) {
            float age=(world.getGameTime()-hit.tick()+partial)/DATA.damageTicks();
            pose.pushPose();
            pose.translate(hit.pos().x,hit.pos().y+.95*age,hit.pos().z);
            pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
            float size=(hit.crit()?.061f:.041f)*(1+.3f*(1-age)*(1-age));
            pose.scale(-size,-size,-size);
            int alpha=Math.max(5,Math.min(255,(int)((1-age)*760)));
            int tint=color(hit.crit()?"damageCritical":"damageNormal")&0xffffff;
            mc.font.drawInBatch(hit.amount(),-mc.font.width(hit.amount())/2f,-4,tint|(alpha<<24),true,
                    pose.last().pose(),buffers,Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
        buffers.endBatch();
    }

    // Two expanding wavefronts joined by short rays, anchored at the cast position.
    private static void wave(PoseStack pose,VertexConsumer b,float age) {
        pose.pushPose();
        pose.translate(origin.x,origin.y+.17,origin.z);
        float alpha=Math.min(1,(1-age)*3);
        double r=radius*age*(2-age);
        for (int i=0;i<128;i++) {
            double a=i*Math.PI/64, next=(i+1)*Math.PI/64;
            double x=Math.cos(a),z=Math.sin(a),u=Math.cos(next),v=Math.sin(next);
            double h=.12*Math.sin(8*a+age*6),k=.12*Math.sin(8*next+age*6);
            segment(pose,b,x*r,h,z*r,u*r,k,v*r,alpha,false);
            segment(pose,b,x*r*.92,.13-h,z*r*.92,u*r*.92,.13-k,v*r*.92,alpha*.65f,true);
            if (i%4==0) {
                segment(pose,b,x*r*.77,.05,z*r*.77,x*r,h,z*r,alpha*.7f,false);
                segment(pose,b,x*r,h,z*r,x*r,h+(i%16==0?.96:.38),z*r,alpha,true);
            }
        }
        pose.popPose();
    }

    private static void segment(PoseStack pose,VertexConsumer b,double x,double y,double z,
                                double u,double v,double w,float opacity,boolean gold) {
        var p=pose.last();
        var normal=new Vec3(u-x,v-y,w-z).normalize();
        int tint=(color(gold?"gold":"mana")&0xffffff)|((int)(opacity*255)<<24);
        b.vertex(p.pose(),(float)x,(float)y,(float)z).color(tint)
                .normal(p.normal(),(float)normal.x,(float)normal.y,(float)normal.z).endVertex();
        b.vertex(p.pose(),(float)u,(float)v,(float)w).color(tint)
                .normal(p.normal(),(float)normal.x,(float)normal.y,(float)normal.z).endVertex();
    }
}
