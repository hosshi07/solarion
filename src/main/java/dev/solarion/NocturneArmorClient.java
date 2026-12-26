package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Evolved Gothic Winged Attire (夜翼礼装) — 512x512 UV non-armor aristocratic Victorian clothing:
 * - Head (Veil): open lace-trimmed headband, sculpted crimson rose, gold hairpins, dangling ruby chain, flowing rear veil
 * - Chest (Coat): tailored frock coat, ivory lace jabot, ruby brooch, high crimson collar, swallowtail cloak, articulated bat wings
 * - Legs (Slacks): crimson waist sash & back bustle bow, gold hip chains, layered side drapes, slim tailored Gothic slacks
 * - Feet (Boots): lace-up Gothic heeled boots with crimson velvet cuffs & gold buckles
 * Plus constant-speed modest winged flight synced via QueensRoseForm's self-contained channel.
 */
@Mod.EventBusSubscriber(modid = Solarion.ID, value = Dist.CLIENT)
final class NocturneArmorClient {
    static final ResourceLocation GLOW_TEX = HereticForest.id("textures/models/armor/nocturne_armor_3d_glow.png");
    private static final DustParticleOptions WING_MIST =
            new DustParticleOptions(new Vector3f(0.76f, 0.08f, 0.22f), 1.15f);

    private static final Map<UUID, Boolean> FLYING_VISUAL = new HashMap<>();
    private static NocturneArmorModel cached;

    // Local player constant-speed coat flight state
    private static boolean coatFlying;
    private static boolean prevJumpDown;
    private static boolean airborneJumpReleased;

    static void receiveCoatFlight(UUID playerId, boolean flying) {
        if (flying) FLYING_VISUAL.put(playerId, true);
        else FLYING_VISUAL.remove(playerId);
        var mc = Minecraft.getInstance();
        if (mc.player != null && playerId.equals(mc.player.getUUID()) && !flying) {
            coatFlying = false;
        }
    }

    static boolean isVisuallyFlying(LivingEntity living) {
        if (living == null) return false;
        if (living == Minecraft.getInstance().player && coatFlying) return true;
        return Boolean.TRUE.equals(FLYING_VISUAL.get(living.getUUID()));
    }

    @SubscribeEvent public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        FLYING_VISUAL.clear();
        coatFlying = false;
        prevJumpDown = false;
        airborneJumpReleased = false;
    }

    @SubscribeEvent public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        var mc = Minecraft.getInstance();
        var p = mc.player;
        if (mc.level == null || p == null) return;

        boolean wearingCoat = p.getItemBySlot(EquipmentSlot.CHEST).is(CastleMobs.NOCTURNE_COAT.get());
        if (!wearingCoat || FormClient.active() || p.isSpectator()) {
            if (coatFlying) stopCoatFlight();
            prevJumpDown = false;
            airborneJumpReleased = false;
            return;
        }

        boolean jumpDown = p.input != null && p.input.jumping;
        boolean jumpPressed = jumpDown && !prevJumpDown;
        prevJumpDown = jumpDown;
        boolean canFlyHere = !p.isInWater() && !p.isInLava() && !p.isPassenger();

        if (p.onGround()) {
            airborneJumpReleased = false;
            if (coatFlying) stopCoatFlight();
            return;
        }
        if (!jumpDown) {
            airborneJumpReleased = true;
        }

        if (!coatFlying) {
            if (jumpPressed && airborneJumpReleased && canFlyHere) {
                coatFlying = true;
                p.getAbilities().flying = false;
                QueensRoseForm.sendCoatFlightState(true);
            }
            return;
        }

        if (!canFlyHere || (p.input != null && p.input.shiftKeyDown) || jumpPressed) {
            stopCoatFlight();
            return;
        }

        // Modest CONSTANT speed 3D winged flight (NO acceleration — Queen's Rose stays the supreme speedster!)
        p.getAbilities().flying = false;
        double constSpeed = QueensRoseForm.computeCoatFlightSpeed(CastleMobs.CFG.nocturne().coatFlightSpeed());
        Vec3 look = p.getLookAngle();
        if (look.lengthSqr() < 1e-6) look = new Vec3(0, 0, 1);
        look = look.normalize();
        Vec3 moveDir = look;
        if (p.input != null && Math.abs(p.input.leftImpulse) > 0.05f) {
            Vec3 right = look.cross(new Vec3(0, 1, 0));
            if (right.lengthSqr() > 1e-4) {
                moveDir = look.add(right.normalize().scale(-p.input.leftImpulse * 0.35)).normalize();
            }
        }
        p.setDeltaMovement(moveDir.scale(constSpeed));
        p.fallDistance = 0f;

        if (p.tickCount % 3 == 0 && p.getRandom().nextFloat() < 0.65f) {
            p.level().addParticle(WING_MIST,
                    p.getX() + (p.getRandom().nextDouble() - 0.5) * 1.4,
                    p.getY() + 1.0 + (p.getRandom().nextDouble() - 0.5) * 0.5,
                    p.getZ() + (p.getRandom().nextDouble() - 0.5) * 1.4,
                    0, -0.02, 0);
        }
    }

    private static void stopCoatFlight() {
        coatFlying = false;
        QueensRoseForm.sendCoatFlightState(false);
    }

    static NocturneArmorModel model(LivingEntity living, EquipmentSlot slot, HumanoidModel<?> original) {
        if (cached == null) cached = new NocturneArmorModel();
        cached.syncFrom(living, slot, original);
        return cached;
    }

    static void addGlowLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : new String[]{"default", "slim"}) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new GlowLayer(renderer));
            }
        }
    }

    private static final class GlowLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        private static final EquipmentSlot[] ARMOR_SLOTS = {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
        };

        GlowLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (player.isInvisible()) return;
            var vc = buffer.getBuffer(RenderType.eyes(GLOW_TEX));
            for (var slot : ARMOR_SLOTS) {
                if (!(player.getItemBySlot(slot).getItem() instanceof CastleRewards.NocturneArmorItem)) continue;
                var m = model(player, slot, getParentModel());
                m.renderToBuffer(poseStack, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            }
        }
    }

    static final class NocturneArmorModel extends HumanoidModel<LivingEntity> {
        private final ModelPart rearVeil, templeChain;
        private final ModelPart chestCoat, cloakCenter, cloakLeft, cloakRight;
        private final ModelPart wingRoot, wingUpperR, wingUpperL, wingForearmR, wingForearmL;
        private final ModelPart wingFingerOutR, wingFingerMidR, wingFingerInR;
        private final ModelPart wingFingerOutL, wingFingerMidL, wingFingerInL;
        private final ModelPart waistSash, rightSlack, leftSlack, rightBoot, leftBoot;

        NocturneArmorModel() {
            super(bake());
            rearVeil = head.getChild("rear_veil");
            templeChain = head.getChild("temple_chain");
            chestCoat = body.getChild("chest_coat");
            cloakCenter = body.getChild("cloak_center");
            cloakLeft = cloakCenter.getChild("cloak_left");
            cloakRight = cloakCenter.getChild("cloak_right");
            wingRoot = body.getChild("wing_root");
            wingUpperR = wingRoot.getChild("wing_upper_r");
            wingUpperL = wingRoot.getChild("wing_upper_l");
            wingForearmR = wingUpperR.getChild("wing_forearm_r");
            wingForearmL = wingUpperL.getChild("wing_forearm_l");
            wingFingerOutR = wingForearmR.getChild("wing_finger_out_r");
            wingFingerMidR = wingForearmR.getChild("wing_finger_mid_r");
            wingFingerInR = wingForearmR.getChild("wing_finger_in_r");
            wingFingerOutL = wingForearmL.getChild("wing_finger_out_l");
            wingFingerMidL = wingForearmL.getChild("wing_finger_mid_l");
            wingFingerInL = wingForearmL.getChild("wing_finger_in_l");
            waistSash = body.getChild("waist_sash");
            rightSlack = rightLeg.getChild("right_slack");
            leftSlack = leftLeg.getChild("left_slack");
            rightBoot = rightLeg.getChild("right_boot");
            leftBoot = leftLeg.getChild("left_boot");
        }

        private static ModelPart bake() {
            var mesh = new MeshDefinition();
            var root = mesh.getRoot();

            // --- HEAD: Open Gothic lace headband, sculpted crimson rose, hairpins, dangling ruby chain, flowing veil ---
            var head = root.addOrReplaceChild("head",
                    CubeListBuilder.create()
                            .texOffs(0, 0).addBox(-4.5f, -8.8f, -4.5f, 9, 2, 9)         // velvet-gold headband
                            .texOffs(44, 0).addBox(-2.5f, -10.2f, -4.7f, 5, 2, 3)       // mini fascinator bow
                            .texOffs(84, 0).addBox(-5.3f, -11.0f, -3.4f, 5, 4, 2)       // outer rose petals (R)
                            .texOffs(68, 0).addBox(-4.5f, -10.6f, -3.8f, 3, 3, 2)       // glowing rose heart (R)
                            .texOffs(104, 0).addBox(-4.8f, -12.6f, -0.5f, 1, 6, 1)      // gold hairpin R
                            .texOffs(104, 0).addBox(3.8f, -12.6f, -0.5f, 1, 6, 1)       // gold hairpin L
                            .texOffs(172, 0).addBox(-4.5f, -9.2f, 0.8f, 9, 4, 4),       // upper veil drape
                    PartPose.ZERO);
            head.addOrReplaceChild("temple_chain",
                    CubeListBuilder.create()
                            .texOffs(116, 0).addBox(-0.5f, 0f, -0.5f, 1, 5, 1)
                            .texOffs(126, 0).addBox(-1.0f, 4.6f, -0.6f, 2, 2, 1),
                    PartPose.offsetAndRotation(4.6f, -6.8f, -3.0f, 0f, 0f, -0.06f));
            head.addOrReplaceChild("rear_veil",
                    CubeListBuilder.create().texOffs(144, 0).addBox(-4.5f, 0f, 0f, 9, 13, 1),
                    PartPose.offsetAndRotation(0f, -7.8f, 4.2f, 0.14f, 0f, 0f));

            root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);

            // --- BODY: Tailored Gothic frock coat + ivory lace jabot + ruby brooch + high collar + cloak + bat wings ---
            var body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
            body.addOrReplaceChild("chest_coat",
                    CubeListBuilder.create()
                            .texOffs(0, 48).addBox(-4.5f, -0.2f, -2.5f, 9, 12, 5)       // tailored velvet coat
                            .texOffs(34, 48).addBox(-2.0f, 0.2f, -3.2f, 4, 6, 1)        // ivory lace jabot
                            .texOffs(58, 48).addBox(-1.5f, 0.8f, -3.6f, 3, 3, 1)        // gold brooch frame
                            .texOffs(48, 48).addBox(-1.0f, 1.3f, -4.0f, 2, 2, 1)        // glowing ruby brooch
                            .texOffs(116, 48).addBox(-5.0f, -0.6f, -3.0f, 10, 3, 6)     // soft mantle capelet
                            .texOffs(72, 48).addBox(-5.0f, -5.6f, 2.2f, 10, 6, 1)       // high crimson collar back
                            .texOffs(98, 48).addBox(-5.2f, -4.6f, -2.0f, 1, 5, 5)       // collar R
                            .texOffs(98, 48).addBox(4.2f, -4.6f, -2.0f, 1, 5, 5),       // collar L
                    PartPose.ZERO);

            var cloakCenter = body.addOrReplaceChild("cloak_center",
                    CubeListBuilder.create().texOffs(156, 48).addBox(-4.0f, 0f, 0f, 8, 16, 1),
                    PartPose.offsetAndRotation(0f, 0.6f, 2.6f, 0.14f, 0f, 0f));
            cloakCenter.addOrReplaceChild("cloak_left",
                    CubeListBuilder.create().texOffs(180, 48).addBox(0f, 0f, 0f, 4, 15, 1),
                    PartPose.offsetAndRotation(3.8f, 0.4f, 0f, 0f, -0.24f, -0.10f));
            cloakCenter.addOrReplaceChild("cloak_right",
                    CubeListBuilder.create().texOffs(180, 48).mirror().addBox(-4f, 0f, 0f, 4, 15, 1).mirror(false),
                    PartPose.offsetAndRotation(-3.8f, 0.4f, 0f, 0f, 0.24f, 0.10f));

            // Multi-jointed dual-sided obsidian-crimson bat wings mounted cleanly on the upper back
            var wings = body.addOrReplaceChild("wing_root", CubeListBuilder.create(), PartPose.offset(0f, 2.0f, 3.2f));
            for (int s : new int[]{-1, 1}) {
                String tag = s < 0 ? "r" : "l";
                var upper = wings.addOrReplaceChild("wing_upper_" + tag,
                        CubeListBuilder.create()
                                .texOffs(0, 288).addBox(-1.0f, -1.0f, 0f, 2, 2, 10)
                                .texOffs(0, 320).addBox(-0.5f, 0.4f, 0f, 1, 14, 10),
                        PartPose.offsetAndRotation(s * 2.2f, 0f, 0f, 0.18f, s * 0.55f, s * 0.22f));
                var forearm = upper.addOrReplaceChild("wing_forearm_" + tag,
                        CubeListBuilder.create()
                                .texOffs(28, 288).addBox(-1.0f, -1.0f, 0f, 2, 2, 13)
                                .texOffs(88, 288).addBox(-1.0f, -3.2f, -0.5f, 2, 3, 2)
                                .texOffs(32, 320).addBox(-0.5f, 0.4f, 0f, 1, 16, 12),
                        PartPose.offsetAndRotation(0f, 0f, 9.6f, 0.08f, s * 0.22f, 0f));
                forearm.addOrReplaceChild("wing_finger_out_" + tag,
                        CubeListBuilder.create()
                                .texOffs(60, 288).addBox(-0.5f, -0.5f, 0f, 1, 1, 11)
                                .texOffs(64, 320).addBox(-0.5f, 0.2f, 0f, 1, 18, 13),
                        PartPose.offsetAndRotation(0f, 0f, 12.2f, -0.06f, 0f, s * 0.10f));
                forearm.addOrReplaceChild("wing_finger_mid_" + tag,
                        CubeListBuilder.create()
                                .texOffs(60, 288).addBox(-0.5f, -0.5f, 0f, 1, 1, 11),
                        PartPose.offsetAndRotation(0f, 0.6f, 9.4f, -0.45f, 0f, s * 0.08f));
                forearm.addOrReplaceChild("wing_finger_in_" + tag,
                        CubeListBuilder.create()
                                .texOffs(60, 288).addBox(-0.5f, -0.5f, 0f, 1, 1, 11),
                        PartPose.offsetAndRotation(0f, 1.0f, 5.8f, -0.78f, 0f, s * 0.05f));
            }

            // --- LEGS WAIST: Crimson velvet sash, gold rose clasp, back bustle bow, side drapes ---
            var sash = body.addOrReplaceChild("waist_sash",
                    CubeListBuilder.create()
                            .texOffs(0, 176).addBox(-4.5f, 9.8f, -3.0f, 9, 3, 6)
                            .texOffs(34, 176).addBox(-1.5f, 9.6f, -3.5f, 3, 3, 1)
                            .texOffs(68, 176).addBox(-3.5f, 10.2f, 2.7f, 7, 4, 2),       // bustle bow
                    PartPose.ZERO);
            sash.addOrReplaceChild("side_drape_left",
                    CubeListBuilder.create().texOffs(48, 176).addBox(-0.5f, 0f, -3.0f, 1, 10, 6),
                    PartPose.offsetAndRotation(4.6f, 11.4f, 0f, 0f, 0f, -0.18f));
            sash.addOrReplaceChild("side_drape_right",
                    CubeListBuilder.create().texOffs(48, 176).mirror().addBox(-0.5f, 0f, -3.0f, 1, 10, 6).mirror(false),
                    PartPose.offsetAndRotation(-4.6f, 11.4f, 0f, 0f, 0f, 0.18f));
            sash.addOrReplaceChild("ribbon_left",
                    CubeListBuilder.create().texOffs(92, 176).addBox(-1.0f, 0f, 0f, 2, 11, 1),
                    PartPose.offsetAndRotation(1.8f, 12.2f, 3.2f, 0.18f, 0f, -0.10f));
            sash.addOrReplaceChild("ribbon_right",
                    CubeListBuilder.create().texOffs(92, 176).addBox(-1.0f, 0f, 0f, 2, 11, 1),
                    PartPose.offsetAndRotation(-1.8f, 12.2f, 3.2f, 0.18f, 0f, 0.10f));

            // --- ARMS: Sleek tailored Gothic sleeves + crimson velvet bell cuffs + ivory lace frills (NO pauldrons!) ---
            root.addOrReplaceChild("right_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 112).addBox(-3.5f, -2.2f, -2.5f, 5, 12, 5)
                            .texOffs(76, 112).addBox(-3.8f, -2.6f, -2.0f, 3, 2, 4)
                            .texOffs(24, 112).addBox(-4.0f, 5.4f, -3.0f, 6, 4, 6)
                            .texOffs(52, 112).addBox(-3.5f, 9.2f, -2.5f, 5, 2, 5),
                    PartPose.offset(-5f, 2f, 0f));
            root.addOrReplaceChild("left_arm",
                    CubeListBuilder.create()
                            .texOffs(0, 112).mirror().addBox(-1.5f, -2.2f, -2.5f, 5, 12, 5).mirror(false)
                            .texOffs(76, 112).mirror().addBox(0.8f, -2.6f, -2.0f, 3, 2, 4).mirror(false)
                            .texOffs(24, 112).mirror().addBox(-2.0f, 5.4f, -3.0f, 6, 4, 6).mirror(false)
                            .texOffs(52, 112).mirror().addBox(-1.5f, 9.2f, -2.5f, 5, 2, 5).mirror(false),
                    PartPose.offset(5f, 2f, 0f));

            // --- LEGS: Tailored dark slacks (LEGS) + lace-up Gothic heeled boots (FEET) ---
            var rightLeg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12f, 0f));
            rightLeg.addOrReplaceChild("right_slack",
                    CubeListBuilder.create()
                            .texOffs(104, 176).addBox(-2.5f, -0.2f, -2.5f, 5, 9, 5)
                            .texOffs(128, 176).addBox(-3.1f, 0.8f, -1.0f, 1, 8, 2),
                    PartPose.ZERO);
            rightLeg.addOrReplaceChild("right_boot",
                    CubeListBuilder.create()
                            .texOffs(0, 240).addBox(-2.5f, 6.8f, -2.5f, 5, 5, 5)
                            .texOffs(24, 240).addBox(-3.0f, 6.2f, -3.0f, 6, 2, 6)
                            .texOffs(52, 240).addBox(-2.5f, 9.4f, -3.8f, 5, 3, 7)
                            .texOffs(80, 240).addBox(-3.0f, 9.6f, -1.0f, 1, 2, 2),
                    PartPose.ZERO);

            var leftLeg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12f, 0f));
            leftLeg.addOrReplaceChild("left_slack",
                    CubeListBuilder.create()
                            .texOffs(104, 176).mirror().addBox(-2.5f, -0.2f, -2.5f, 5, 9, 5).mirror(false)
                            .texOffs(128, 176).mirror().addBox(2.1f, 0.8f, -1.0f, 1, 8, 2).mirror(false),
                    PartPose.ZERO);
            leftLeg.addOrReplaceChild("left_boot",
                    CubeListBuilder.create()
                            .texOffs(0, 240).mirror().addBox(-2.5f, 6.8f, -2.5f, 5, 5, 5).mirror(false)
                            .texOffs(24, 240).mirror().addBox(-3.0f, 6.2f, -3.0f, 6, 2, 6).mirror(false)
                            .texOffs(52, 240).mirror().addBox(-2.5f, 9.4f, -3.8f, 5, 3, 7).mirror(false)
                            .texOffs(80, 240).mirror().addBox(2.0f, 9.6f, -1.0f, 1, 2, 2).mirror(false),
                    PartPose.ZERO);

            return LayerDefinition.create(mesh, 512, 512).bakeRoot();
        }

        private void applyWings(boolean flying, float age, float walk) {
            float spread = flying ? 0.96f : Mth.clamp(walk * 0.14f, 0.0f, 0.22f);
            float flapFreq = flying ? 0.22f : 0.07f;
            float flap = Mth.sin(age * flapFreq);
            float lag = Mth.sin(age * flapFreq - 0.72f);

            float upperY = Mth.lerp(spread, 0.56f, 1.38f) + flap * (flying ? 0.26f : 0.04f);
            float upperX = Mth.lerp(spread, 0.16f, 0.34f);
            float upperZ = Mth.lerp(spread, 0.24f, -0.06f) + flap * (flying ? 0.18f : 0.02f);

            wingUpperL.xRot = upperX;
            wingUpperR.xRot = upperX;
            wingUpperL.yRot = upperY;
            wingUpperR.yRot = -upperY;
            wingUpperL.zRot = upperZ;
            wingUpperR.zRot = -upperZ;

            float foreY = Mth.lerp(spread, 0.28f, -0.08f) + lag * (flying ? 0.20f : 0.03f);
            wingForearmL.yRot = foreY;
            wingForearmR.yRot = -foreY;
            wingFingerOutL.zRot = 0.08f + lag * (flying ? 0.10f : 0.02f);
            wingFingerOutR.zRot = -0.08f - lag * (flying ? 0.10f : 0.02f);
            wingFingerMidL.zRot = 0.06f + lag * (flying ? 0.08f : 0.015f);
            wingFingerMidR.zRot = -0.06f - lag * (flying ? 0.08f : 0.015f);
            wingFingerInL.zRot = 0.04f;
            wingFingerInR.zRot = -0.04f;
        }

        void syncFrom(LivingEntity living, EquipmentSlot slot, HumanoidModel<?> src) {
            young = src.young;
            riding = src.riding;
            crouching = src.crouching;
            head.copyFrom(src.head);
            hat.copyFrom(src.hat);
            body.copyFrom(src.body);
            rightArm.copyFrom(src.rightArm);
            leftArm.copyFrom(src.leftArm);
            rightLeg.copyFrom(src.rightLeg);
            leftLeg.copyFrom(src.leftLeg);

            float age = living != null ? living.tickCount : 0f;
            float walk = living != null ? Math.min(1f, living.walkAnimation.speed()) : 0f;
            boolean sprint = living != null && living.isSprinting();
            boolean crouch = living != null && living.isCrouching();
            boolean flying = isVisuallyFlying(living);

            rearVeil.xRot = 0.14f + walk * 0.42f + (flying ? 0.45f : 0f) + Mth.sin(age * 0.09f) * 0.04f;
            templeChain.zRot = -0.06f + Mth.sin(age * 0.12f) * 0.05f;
            cloakCenter.xRot = 0.14f + walk * 0.48f + (sprint ? 0.36f : 0f) + (flying ? 0.42f : 0f)
                    + (crouch ? 0.18f : 0f) + Mth.sin(age * 0.11f) * 0.05f;
            cloakLeft.yRot = -0.24f - walk * 0.22f - (flying ? 0.24f : 0f);
            cloakRight.yRot = 0.24f + walk * 0.22f + (flying ? 0.24f : 0f);
            applyWings(flying, age, walk);

            setAllVisible(false);
            chestCoat.visible = false;
            cloakCenter.visible = false;
            wingRoot.visible = false;
            waistSash.visible = false;
            rightSlack.visible = false;
            leftSlack.visible = false;
            rightBoot.visible = false;
            leftBoot.visible = false;

            switch (slot) {
                case HEAD -> head.visible = true;
                case CHEST -> {
                    body.visible = true;
                    chestCoat.visible = true;
                    cloakCenter.visible = true;
                    wingRoot.visible = true;
                    rightArm.visible = true;
                    leftArm.visible = true;
                }
                case LEGS -> {
                    body.visible = true;
                    waistSash.visible = true;
                    rightLeg.visible = true;
                    leftLeg.visible = true;
                    rightSlack.visible = true;
                    leftSlack.visible = true;
                }
                case FEET -> {
                    rightLeg.visible = true;
                    leftLeg.visible = true;
                    rightBoot.visible = true;
                    leftBoot.visible = true;
                }
                default -> {}
            }
        }
    }
}
