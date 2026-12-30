package dev.solarion;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.*;
import net.minecraftforge.client.event.EntityRenderersEvent;

final class VolcanoArmor extends HumanoidModel<LivingEntity> {
    private static final EnumMap<EquipmentSlot,VolcanoArmor> CACHE=new EnumMap<>(EquipmentSlot.class);
    private static final EnumMap<EquipmentSlot,VolcanoArmor> CORE_CACHE=new EnumMap<>(EquipmentSlot.class);
    private VolcanoArmor(EquipmentSlot slot,boolean core){super(bake(slot,core));}

    private static ModelPart bake(EquipmentSlot slot,boolean core){
        var mesh=new MeshDefinition();
        var root=mesh.getRoot();
        root.addOrReplaceChild("hat",CubeListBuilder.create(),PartPose.ZERO);
        try(var in=new InputStreamReader(VolcanoArmor.class.getResourceAsStream(
                "/assets/solarion/models/armor/volcano_armor_3d.geo.json"),StandardCharsets.UTF_8)){
            var geo=JsonParser.parseReader(in).getAsJsonObject();
            for(var element:geo.getAsJsonArray("parts")){
                var part=element.getAsJsonObject();
                var name=part.get("name").getAsString();
                var pivot=part.getAsJsonArray("pivot");
                var parent=root.addOrReplaceChild(name,CubeListBuilder.create(),PartPose.offset(
                        pivot.get(0).getAsFloat(),pivot.get(1).getAsFloat(),pivot.get(2).getAsFloat()));
                int i=0;
                for(var cube:part.getAsJsonArray("boxes")){
                    var box=cube.getAsJsonObject();
                    if(box.has("coreOnly") && !core)continue;
                    // The exported leg combines greaves and sabatons. Keep their meshes disjoint.
                    boolean boot=name.endsWith("_leg") && box.getAsJsonArray("origin").get(1).getAsFloat()>=8;
                    var owner=name.equals("head")?EquipmentSlot.HEAD:!name.endsWith("_leg")?EquipmentSlot.CHEST:
                            boot?EquipmentSlot.FEET:EquipmentSlot.LEGS;
                    if(owner==slot)VolcanoClient.addGeoBox(parent,"plate"+i++,box);
                }
            }
            var size=geo.getAsJsonArray("texture_size");
            return LayerDefinition.create(mesh,size.get(0).getAsInt(),size.get(1).getAsInt()).bakeRoot();
        }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
    }
    static VolcanoArmor model(EquipmentSlot slot,HumanoidModel<?> pose,boolean core){
        var m=(core?CORE_CACHE:CACHE).computeIfAbsent(slot,k->new VolcanoArmor(k,core));
        m.young=pose.young; m.crouching=pose.crouching; m.riding=pose.riding;
        m.head.copyFrom(pose.head); m.body.copyFrom(pose.body);
        m.rightArm.copyFrom(pose.rightArm); m.leftArm.copyFrom(pose.leftArm);
        m.rightLeg.copyFrom(pose.rightLeg); m.leftLeg.copyFrom(pose.leftLeg);
        return m;
    }
    static void addLayers(EntityRenderersEvent.AddLayers event){
        CACHE.clear();
        CORE_CACHE.clear();
        for(String skin:event.getSkins())if(event.getSkin(skin) instanceof PlayerRenderer renderer)
            renderer.addLayer(new Glow(renderer));
    }
    private static final class Glow extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> {
        private static final RenderType LIGHT=RenderType.eyes(Meadow.id("textures/models/armor/volcano_armor_3d_glow.png"));
        Glow(PlayerRenderer renderer){super(renderer);}
        @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer p,
                float swing,float amount,float partial,float age,float yaw,float pitch){
            if(p.isInvisible())return;
            for(var type:net.minecraft.world.item.ArmorItem.Type.values()){
                var slot=type.getSlot();
                var piece=p.getItemBySlot(slot);
                if(!piece.is(ForgeGear.GEAR.get("volcano_"+type.getName()).get()))continue;
                boolean core=ForgeGear.core(piece);
                model(slot,getParentModel(),core).renderToBuffer(pose,buffers.getBuffer(LIGHT),
                        LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,1,core?.28f:1,core?.06f:1,1);
            }
        }
    }
}
