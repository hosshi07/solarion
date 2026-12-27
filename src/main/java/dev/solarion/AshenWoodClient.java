package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BrightnessCombiner;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoubleBlockCombiner;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Client-side 3D gothic reliquary chest renderer and item renderer for Ashen Wood. */
final class AshenWoodClient {
    private static final ResourceLocation SINGLE_TEX = HereticForest.id("textures/entity/chest/ashen_single.png");
    private static final ResourceLocation DOUBLE_TEX = HereticForest.id("textures/entity/chest/ashen_double.png");

    private static ChestRig singleRig;
    private static ChestRig doubleRig;

    private static ChestRig singleRig() {
        if (singleRig == null) singleRig = buildSingleRig();
        return singleRig;
    }

    private static ChestRig doubleRig() {
        if (doubleRig == null) doubleRig = buildDoubleRig();
        return doubleRig;
    }

    private record ChestRig(ModelPart bottom, ModelPart lid) {}

    /**
     * Single gothic chest (128x128 UV):
     * - Elevated corner iron feet (4x)
     * - Carved ash base (14x9x14) with raised wrought-iron vertical bands
     * - Stepped 2-tier gothic crown lid (hinged at back z=1, y=9.5) + 4 finials + iron straps
     * - Ornate diamond/shield clasp with crimson ruby gem
     */
    private static ChestRig buildSingleRig() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        root.addOrReplaceChild("bottom", CubeListBuilder.create()
                        // Corner iron feet
                        .texOffs(0, 56).addBox(1.0f, 0.0f, 1.0f, 2.5f, 1.2f, 2.5f)
                        .texOffs(0, 56).addBox(12.5f, 0.0f, 1.0f, 2.5f, 1.2f, 2.5f)
                        .texOffs(0, 56).addBox(1.0f, 0.0f, 12.5f, 2.5f, 1.2f, 2.5f)
                        .texOffs(0, 56).addBox(12.5f, 0.0f, 12.5f, 2.5f, 1.2f, 2.5f)
                        // Base chest body
                        .texOffs(0, 0).addBox(1.0f, 1.0f, 1.0f, 14.0f, 8.8f, 14.0f)
                        // Upper iron rim collar
                        .texOffs(0, 26).addBox(0.6f, 8.8f, 0.6f, 14.8f, 1.2f, 14.8f)
                        // Corner vertical iron pilasters
                        .texOffs(20, 56).addBox(0.75f, 1.0f, 0.75f, 1.5f, 8.8f, 1.5f)
                        .texOffs(20, 56).addBox(13.75f, 1.0f, 0.75f, 1.5f, 8.8f, 1.5f)
                        .texOffs(20, 56).addBox(0.75f, 1.0f, 13.75f, 1.5f, 8.8f, 1.5f)
                        .texOffs(20, 56).addBox(13.75f, 1.0f, 13.75f, 1.5f, 8.8f, 1.5f)
                        // Front & back gothic escutcheon backing plate
                        .texOffs(32, 56).addBox(6.0f, 6.2f, 14.9f, 4.0f, 3.6f, 0.6f),
                PartPose.ZERO);

        root.addOrReplaceChild("lid", CubeListBuilder.create()
                        // Lower lid body
                        .texOffs(58, 0).addBox(0.0f, -0.2f, 0.0f, 14.0f, 3.4f, 14.0f)
                        // Iron skirt rim around lid base
                        .texOffs(58, 20).addBox(-0.4f, -0.35f, -0.4f, 14.8f, 1.15f, 14.8f)
                        // Upper beveled gothic coffin crown
                        .texOffs(58, 38).addBox(1.5f, 3.1f, 1.4f, 11.0f, 1.8f, 11.2f)
                        // Top spine ridge bar
                        .texOffs(0, 68).addBox(2.2f, 4.7f, 5.2f, 9.6f, 1.0f, 3.6f)
                        // Twin wrought-iron stepped straps hugging every tier of the lid
                        .texOffs(44, 68).addBox(2.8f, -0.25f, -0.3f, 1.4f, 3.65f, 14.6f)
                        .texOffs(44, 68).addBox(9.8f, -0.25f, -0.3f, 1.4f, 3.65f, 14.6f)
                        .texOffs(44, 68).addBox(2.8f, 3.05f, 1.15f, 1.4f, 2.0f, 11.7f)
                        .texOffs(44, 68).addBox(9.8f, 3.05f, 1.15f, 1.4f, 2.0f, 11.7f)
                        .texOffs(44, 68).addBox(2.8f, 4.65f, 4.95f, 1.4f, 1.2f, 4.1f)
                        .texOffs(44, 68).addBox(9.8f, 4.65f, 4.95f, 1.4f, 1.2f, 4.1f)
                        // 4 corner gothic finial studs
                        .texOffs(0, 82).addBox(-0.2f, 3.0f, -0.2f, 1.4f, 1.6f, 1.4f)
                        .texOffs(0, 82).addBox(12.8f, 3.0f, -0.2f, 1.4f, 1.6f, 1.4f)
                        .texOffs(0, 82).addBox(-0.2f, 3.0f, 12.8f, 1.4f, 1.6f, 1.4f)
                        .texOffs(0, 82).addBox(12.8f, 3.0f, 12.8f, 1.4f, 1.6f, 1.4f)
                        // Front gothic iron lock frame & glowing crimson ruby gem
                        .texOffs(14, 82).addBox(5.5f, -2.0f, 14.0f, 3.0f, 3.8f, 0.9f)
                        .texOffs(30, 82).addBox(6.2f, -1.0f, 14.5f, 1.6f, 1.8f, 0.8f),
                PartPose.offset(1.0f, 9.5f, 1.0f));

        var baked = LayerDefinition.create(mesh, 128, 128).bakeRoot();
        return new ChestRig(baked.getChild("bottom"), baked.getChild("lid"));
    }

    /**
     * Seamless double gothic reliquary chest (256x128 UV) anchored on ChestType.LEFT.
     * Spans local x = -15..15 (30px wide across LEFT [0..16] and RIGHT [-16..0]).
     */
    private static ChestRig buildDoubleRig() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        root.addOrReplaceChild("bottom", CubeListBuilder.create()
                        // Corner & center iron feet
                        .texOffs(0, 56).addBox(-15.0f, 0.0f, 1.0f, 2.6f, 1.2f, 2.6f)
                        .texOffs(0, 56).addBox(12.4f, 0.0f, 1.0f, 2.6f, 1.2f, 2.6f)
                        .texOffs(0, 56).addBox(-15.0f, 0.0f, 12.4f, 2.6f, 1.2f, 2.6f)
                        .texOffs(0, 56).addBox(12.4f, 0.0f, 12.4f, 2.6f, 1.2f, 2.6f)
                        .texOffs(0, 56).addBox(-1.3f, 0.0f, 12.4f, 2.6f, 1.2f, 2.6f)
                        .texOffs(0, 56).addBox(-1.3f, 0.0f, 1.0f, 2.6f, 1.2f, 2.6f)
                        // Wide seamless body
                        .texOffs(0, 0).addBox(-15.0f, 1.0f, 1.0f, 30.0f, 8.8f, 14.0f)
                        // Upper iron rim collar
                        .texOffs(0, 26).addBox(-15.4f, 8.8f, 0.6f, 30.8f, 1.2f, 14.8f)
                        // Corner pilasters
                        .texOffs(20, 56).addBox(-15.25f, 1.0f, 0.75f, 1.6f, 8.8f, 1.6f)
                        .texOffs(20, 56).addBox(13.65f, 1.0f, 0.75f, 1.6f, 8.8f, 1.6f)
                        .texOffs(20, 56).addBox(-15.25f, 1.0f, 13.65f, 1.6f, 8.8f, 1.6f)
                        .texOffs(20, 56).addBox(13.65f, 1.0f, 13.65f, 1.6f, 8.8f, 1.6f)
                        // Central escutcheon backing plate
                        .texOffs(34, 56).addBox(-2.8f, 5.8f, 14.9f, 5.6f, 4.0f, 0.7f),
                PartPose.ZERO);

        root.addOrReplaceChild("lid", CubeListBuilder.create()
                        // Lower wide lid body
                        .texOffs(94, 0).addBox(-15.0f, -0.2f, 0.0f, 30.0f, 3.4f, 14.0f)
                        // Skirt rim
                        .texOffs(94, 20).addBox(-15.4f, -0.35f, -0.4f, 30.8f, 1.15f, 14.8f)
                        // Wide stepped gothic coffin crown
                        .texOffs(94, 38).addBox(-13.2f, 3.1f, 1.4f, 26.4f, 1.85f, 11.2f)
                        // Top spine ridge bar
                        .texOffs(0, 68).addBox(-12.2f, 4.75f, 5.1f, 24.4f, 1.05f, 3.8f)
                        // 3 wrought-iron stepped straps hugging every tier of the double lid
                        .texOffs(100, 68).addBox(-11.8f, -0.25f, -0.3f, 1.5f, 3.65f, 14.6f)
                        .texOffs(100, 68).addBox(-0.75f, -0.25f, -0.3f, 1.5f, 3.65f, 14.6f)
                        .texOffs(100, 68).addBox(10.3f, -0.25f, -0.3f, 1.5f, 3.65f, 14.6f)
                        .texOffs(100, 68).addBox(-11.8f, 3.05f, 1.15f, 1.5f, 2.05f, 11.7f)
                        .texOffs(100, 68).addBox(-0.75f, 3.05f, 1.15f, 1.5f, 2.05f, 11.7f)
                        .texOffs(100, 68).addBox(10.3f, 3.05f, 1.15f, 1.5f, 2.05f, 11.7f)
                        .texOffs(100, 68).addBox(-11.8f, 4.7f, 4.9f, 1.5f, 1.2f, 4.2f)
                        .texOffs(100, 68).addBox(-0.75f, 4.7f, 4.9f, 1.5f, 1.2f, 4.2f)
                        .texOffs(100, 68).addBox(10.3f, 4.7f, 4.9f, 1.5f, 1.2f, 4.2f)
                        // Corner & central finials
                        .texOffs(0, 84).addBox(-15.2f, 3.0f, -0.2f, 1.5f, 1.7f, 1.5f)
                        .texOffs(0, 84).addBox(13.7f, 3.0f, -0.2f, 1.5f, 1.7f, 1.5f)
                        .texOffs(0, 84).addBox(-15.2f, 3.0f, 12.7f, 1.5f, 1.7f, 1.5f)
                        .texOffs(0, 84).addBox(13.7f, 3.0f, 12.7f, 1.5f, 1.7f, 1.5f)
                        // Grand central gothic lock & crimson ruby
                        .texOffs(16, 84).addBox(-2.2f, -2.2f, 14.0f, 4.4f, 4.2f, 1.0f)
                        .texOffs(34, 84).addBox(-1.1f, -1.1f, 14.6f, 2.2f, 2.1f, 0.9f),
                PartPose.offset(0.0f, 9.5f, 1.0f));

        var baked = LayerDefinition.create(mesh, 256, 128).bakeRoot();
        return new ChestRig(baked.getChild("bottom"), baked.getChild("lid"));
    }

    static void renderSingleItem(PoseStack poseStack, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        var rig = singleRig();
        rig.lid().xRot = 0f;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(SINGLE_TEX));
        poseStack.pushPose();
        rig.bottom().render(poseStack, vc, packedLight, packedOverlay);
        rig.lid().render(poseStack, vc, packedLight, packedOverlay);
        poseStack.popPose();
    }

    static IClientItemExtensions createChestItemExtension() {
        return new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    var mc = Minecraft.getInstance();
                    renderer = new BlockEntityWithoutLevelRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()) {
                        @Override
                        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack poseStack,
                                                 MultiBufferSource buffers, int packedLight, int packedOverlay) {
                            renderSingleItem(poseStack, buffers, packedLight, packedOverlay);
                        }
                    };
                }
                return renderer;
            }
        };
    }

    static final class AshenChestRenderer implements BlockEntityRenderer<AshenWood.AshenChestBlockEntity> {
        AshenChestRenderer(BlockEntityRendererProvider.Context context) {}

        @Override
        public void render(AshenWood.AshenChestBlockEntity entity, float partialTick, PoseStack poseStack,
                           MultiBufferSource buffers, int packedLight, int packedOverlay) {
            Level level = entity.getLevel();
            boolean hasLevel = level != null;
            BlockState state = hasLevel
                    ? entity.getBlockState()
                    : AshenWood.ASHEN_CHEST.get().defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH);
            ChestType chestType = state.hasProperty(ChestBlock.TYPE) ? state.getValue(ChestBlock.TYPE) : ChestType.SINGLE;
            if (chestType == ChestType.RIGHT) return;

            boolean isDouble = chestType == ChestType.LEFT;
            var rig = isDouble ? doubleRig() : singleRig();
            ResourceLocation tex = isDouble ? DOUBLE_TEX : SINGLE_TEX;

            poseStack.pushPose();
            poseStack.translate(0.5f, 0.5f, 0.5f);
            float rotY = state.getValue(ChestBlock.FACING).toYRot();
            poseStack.mulPose(Axis.YP.rotationDegrees(-rotY));
            poseStack.translate(-0.5f, -0.5f, -0.5f);

            DoubleBlockCombiner.NeighborCombineResult<? extends ChestBlockEntity> combiner;
            if (hasLevel && state.getBlock() instanceof ChestBlock chestBlock) {
                combiner = chestBlock.combine(state, level, entity.getBlockPos(), true);
            } else {
                combiner = DoubleBlockCombiner.Combiner::acceptNone;
            }

            float open = combiner.apply(ChestBlock.opennessCombiner(entity)).get(partialTick);
            open = 1.0f - open;
            open = 1.0f - open * open * open;
            rig.lid().xRot = -(open * ((float) Math.PI / 2.0f));

            int light = hasLevel ? combiner.apply(new BrightnessCombiner<>()).applyAsInt(packedLight) : packedLight;
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
            rig.bottom().render(poseStack, vc, light, packedOverlay);
            rig.lid().render(poseStack, vc, light, packedOverlay);
            poseStack.popPose();
        }
    }
}
