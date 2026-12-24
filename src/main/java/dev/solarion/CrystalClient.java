package dev.solarion;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static dev.solarion.Atlas.text;
import static dev.solarion.GuideButton.*;
import static dev.solarion.MagicClient.color;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class CrystalClient implements BlockEntityRenderer<TravelCrystal.Gem> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(TravelCrystal.TYPE.get(),context->new CrystalClient());
    }
    static void open(TravelCrystal.Prompt prompt) {
        Minecraft.getInstance().setScreen(new Naming(prompt));
    }

    private static final int[] BLUE={0xff213ba8,0xff246ff5,0xff27cbff,0xff9efaff,0xffeeffff};
    private static final int[] GOLD={0xffb95208,0xffff940a,0xffffd512,0xffffef75,0xffffffda};
    private static final int[] CUT={1,3,2,0,2,1,3,2};
    private static final float[] X={1,.707f,0,-.707f,-1,-.707f,0,.707f,1};
    private static final float[] Z={0,.707f,1,.707f,0,-.707f,-1,-.707f,0};
    private static void v(VertexConsumer b,PoseStack pose,int i,float radius,float height,int tint) {
        b.vertex(pose.last().pose(),X[i]*radius,height,Z[i]*radius).color(tint).uv(.5f,.5f)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0,1,0).endVertex();
    }
    private static void gem(VertexConsumer b,PoseStack pose,int[] colors) {
        for(int i=0;i<8;i++) {
            int c=CUT[i];
            v(b,pose,i,0,.31f,colors[4]);v(b,pose,i,.15f,.12f,colors[c+1]);
            v(b,pose,i+1,.15f,.12f,colors[c]);v(b,pose,i,0,.31f,colors[4]);
            v(b,pose,i,.15f,.12f,colors[c]);v(b,pose,i,.13f,-.09f,colors[c+1]);
            v(b,pose,i+1,.13f,-.09f,colors[c]);v(b,pose,i+1,.15f,.12f,colors[c+1]);
            v(b,pose,i,.13f,-.09f,colors[c]);v(b,pose,i,0,-.31f,colors[4]);
            v(b,pose,i,0,-.31f,colors[4]);v(b,pose,i+1,.13f,-.09f,colors[Math.max(0,c-1)]);
        }
    }
    @Override public void render(TravelCrystal.Gem block,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        if(block.getLevel()==null)return;
        var colors=block.getBlockState().getValue(BlockStateProperties.LIT)?GOLD:BLUE;
        var b=buffers.getBuffer(RenderType.entityTranslucentEmissive(AnnaRenderer.SOLID));
        float t=block.getLevel().getGameTime()%2400+partial;
        pose.pushPose();
        pose.translate(.5,.61+.065*Math.sin(t*Math.PI/40),.5);
        pose.mulPose(Axis.YP.rotationDegrees(t*1.5f));
        gem(b,pose,colors);
        pose.mulPose(Axis.XP.rotationDegrees(18));
        for(int i=0;i<8;i++) {
            v(b,pose,i,.255f,0,0xb0ffdb80);v(b,pose,i,.268f,0,0xb0ffdb80);
            v(b,pose,i+1,.268f,0,0xb0ffdb80);v(b,pose,i+1,.255f,0,0xb0ffdb80);
            if(i%2==0) {
                pose.pushPose();
                pose.translate(.263*X[i],0,.263*Z[i]);
                pose.scale(.15f,.21f,.15f);
                gem(b,pose,colors);
                pose.popPose();
            }
        }
        pose.popPose();
    }

    private static final class Naming extends Screen {
        final TravelCrystal.Prompt prompt;
        EditBox name;
        GuideButton save;
        Naming(TravelCrystal.Prompt prompt){super(text("crystal_title"));this.prompt=prompt;}
        @Override public boolean isPauseScreen(){return false;}
        @Override protected void init(){
            int x=width/2-112,y=height/2-61;
            var value=name==null?"":name.getValue();
            name=addRenderableWidget(new EditBox(font,x+12,y+34,200,20,title));
            name.setMaxLength(AtlasRules.DATA.pinNameLength());
            name.setValue(value);
            setInitialFocus(name);
            addRenderableWidget(new GuideButton(CommonComponents.GUI_CANCEL,-1,x+12,y+89,93,22,b->onClose()));
            save=addRenderableWidget(new GuideButton(text("save"),CRYSTAL,x+119,y+89,93,22,b->submit()));
            save.active=!value.isBlank();
            name.setResponder(s->save.active=!s.isBlank());
        }
        void submit(){
            if(name.getValue().isBlank())return;
            PlayerSync.name(new TravelCrystal.Name(prompt.pos(),prompt.session(),name.getValue()));
            onClose();
        }
        @Override public boolean keyPressed(int key,int scan,int mods){
            if(key==257||key==335){submit();return true;}
            return super.keyPressed(key,scan,mods);
        }
        @Override public void tick(){name.tick();}
        @Override public void render(GuiGraphics g,int mx,int my,float partial){
            renderBackground(g);
            int x=width/2-112,y=height/2-61;
            frame(g,x,y,224,122,color("gold"),color("panel"),color("ink"));
            icon(g,CRYSTAL,x+11,y+9,18);
            g.drawString(font,title,x+35,y+14,color("mana"));
            g.drawWordWrap(font,text("locked_name"),x+12,y+62,200,color("gold"));
            super.render(g,mx,my,partial);
        }
    }
}
