package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

final class SubmarineRenderer extends EntityRenderer<Submarine> {
    private final java.util.Map<SubModules.Spec,ItemStack> modules=new java.util.HashMap<>();
    private final ItemStack model=new ItemStack(Magic.SUBMARINE.get());
    SubmarineRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override public ResourceLocation getTextureLocation(Submarine ship) { return InventoryMenu.BLOCK_ATLAS; }
    @Override public void render(Submarine ship,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        var mc=Minecraft.getInstance();
        if (ship.lit()) SubSearchlight.render(ship,partial,pose,buffers);
        if (mc.options.getCameraType().isFirstPerson() && mc.player!=null && mc.player.getVehicle()==ship) return;
        pose.pushPose();
        pose.translate(0,1.15,0);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        for (var kind:SubModules.Kind.values()) {
            var part=ship.module(kind);
            if (part==null) continue;
            var item=modules.computeIfAbsent(part,s->new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS
                    .getValue(ResourceLocation.parse(s.id()))));
            boolean active=kind==SubModules.Kind.LIGHT?ship.lit():ship.boosting();
            for (int side:new int[]{-1,1}) {
                pose.pushPose();
                pose.translate(side*part.mountX(),part.mountY(),part.mountZ());
                pose.scale(part.scale(),part.scale(),part.scale());
                mc.getItemRenderer().renderStatic(item,ItemDisplayContext.NONE,active?net.minecraft.client.renderer.LightTexture.FULL_BRIGHT:light,
                        OverlayTexture.NO_OVERLAY,pose,buffers,ship.level(),ship.getId());
                pose.popPose();
            }
        }
        pose.scale(3.2f,3.2f,3.2f);
        mc.getItemRenderer().renderStatic(model,ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,
                pose,buffers,ship.level(),ship.getId());
        pose.popPose();
        super.render(ship,yaw,partial,pose,buffers,light);
    }
}
