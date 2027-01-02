package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Quaternionf;

/** Disposable models for visible cells only. Never added to the level or ticked. */
final class BestiaryFace {
    final String id;
    private final EntityType<?> type;
    private LivingEntity entity;
    private boolean initialized;

    BestiaryFace(String id) {
        this.id = id;
        type = ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.tryParse(id));
    }

    Component name() { return type == null ? Component.literal(id) : type.getDescription(); }

    LivingEntity model() {
        if (!initialized && type != null) {
            initialized = true;
            try {
                if (type.create(Minecraft.getInstance().level) instanceof LivingEntity living) {
                    living.yBodyRot = living.yBodyRotO = living.yHeadRot = living.yHeadRotO = 180;
                    living.setYRot(180);
                    living.yRotO = 180;
                    entity = living;
                }
            } catch (RuntimeException ex) {
                Solarion.LOGGER.warn("Cannot preview {}", id, ex);
            }
        }
        return entity;
    }

    void draw(GuiGraphics g, int x, int y, int size) {
        int cx = x+size/2, cy = y+size/2;
        // The dragon's head is displaced from its body, and an idle shulker hides inside its shell.
        if (type == EntityType.ENDER_DRAGON) {
            g.pose().pushPose();
            g.pose().translate(cx,cy,0);
            g.pose().scale(1.85f,1.85f,1);
            g.renderItem(Items.DRAGON_HEAD.getDefaultInstance(),-8,-8);
            g.pose().popPose();
            return;
        }
        if (type == EntityType.SHULKER) {
            var texture = ResourceLocation.tryParse("minecraft:textures/entity/shulker/shulker.png");
            g.blit(texture,cx-12,cy-12,24,24,6f,58f,6,6,64,64);
            return;
        }
        var mob = model();
        if (mob == null) {
            GuideButton.icon(g,3,cx-9,cy-9,18);
            return;
        }
        // Width of the portrait in model units and height of the face above the feet.
        float width = Math.max(.78f,mob.getBbWidth()*1.15f);
        float center = mob.getEyeHeight();
        switch (id) {
            case "solarion:sprout" -> { width = 1; center = .82f; }
            case "solarion:vesper" -> { width = 1.1f; center = 1.25f; }
            case "solarion:briar" -> { width = 1.05f; center = 1.52f; }
            case "solarion:flower_guardian" -> { width = 3.2f; center = 2.88f; }
            case "solarion:forge_upper" -> { width = 1.15f; center = 1.58f; }
            case "solarion:forge_middle" -> { width = 1.50f; center = 2.02f; }
            case "solarion:forge_deep" -> { width = 2.15f; center = 2.72f; }
            case "solarion:forge_guardian_one" -> { width = 2.10f; center = 1.48f; }
            case "solarion:forge_guardian_two" -> { width = 2.10f; center = 2.82f; }
            case "solarion:furnace_heart" -> { width = 3.20f; center = 2.85f; }
            case "solarion:tzitzimitl" -> { width = 1.85f; center = 3.25f; }
            case "solarion:shrine_oni" -> { width = 1.60f; center = 2.15f; }
            case "solarion:shrine_tengu" -> { width = 2.25f; center = 1.88f; }
            case "solarion:shrine_kappa" -> { width = 1.32f; center = 1.48f; }
            case "solarion:shrine_lantern" -> { width = 1.15f; center = 0.85f; }
            case "solarion:shrine_umbrella" -> { width = 1.18f; center = 1.38f; }
            case "solarion:shrine_one_eye" -> { width = 1.12f; center = 1.12f; }
            case "solarion:shrine_nine_tails" -> { width = 3.85f; center = 2.65f; }
            case "solarion:deep_sea_squid" -> { width = 2.35f; center = 1.72f; }
            case "solarion:deep_sea_shark" -> { width = 4.30f; center = 1.08f; }
            case "solarion:deep_sea_angler" -> { width = 2.30f; center = 0.88f; }
            case "solarion:deep_sea_jellyfish" -> { width = 1.85f; center = 1.18f; }
            case "solarion:deep_sea_isopod" -> { width = 2.45f; center = 0.36f; }
            case "solarion:deep_sea_whale" -> { width = 22.0f; center = 4.80f; }
            case "solarion:library_deus_ex_machina" -> { width = 2.15f; center = 2.25f; }
            case "minecraft:spider" -> { width = .88f; center = .72f; }
            case "minecraft:cave_spider" -> { width = .62f; center = .49f; }
            case "minecraft:phantom" -> { width = .63f; center = .18f; }
            case "minecraft:ravager" -> { width = 1.7f; center = 1.46f; }
            case "minecraft:ghast" -> { width = 5.6f; center = 2.36f; }
            case "minecraft:witch" -> { width = 1.05f; center = 1.81f; }
            case "minecraft:vex" -> { width = .56f; center = .63f; }
            case "minecraft:endermite" -> { width = .43f; center = .13f; }
            case "minecraft:hoglin", "minecraft:zoglin" -> { width = 1.35f; center = 1.16f; }
            case "minecraft:piglin", "minecraft:piglin_brute", "minecraft:zombified_piglin" -> { width = .96f; center = 1.64f; }
            case "minecraft:slime" -> { width = .71f; center = .26f; }
            case "minecraft:silverfish" -> { width = .6f; center = .24f; }
            case "minecraft:creeper" -> center = 1.32f;
            case "minecraft:enderman" -> center = 2.57f;
            case "minecraft:warden" -> { width = 1.9f; center = 2.46f; }
            case "minecraft:wither" -> { width = 1.5f; center = 2.89f; }
            case "minecraft:blaze" -> { width = .84f; center = 1.58f; }
        }
        int scale = Math.max(1,Math.round((size-4)/width));
        g.enableScissor(x+2,y+2,x+size-2,y+size-2);
        try {
            InventoryScreen.renderEntityInInventory(g,cx,cy+Math.round(scale*center),scale,
                    new Quaternionf().rotateZ((float)Math.PI),null,mob);
        } finally {
            g.disableScissor();
        }
    }

    static float[] portraitFit(String id, LivingEntity mob) {
        return portraitFit(id, mob.getBbWidth(), mob.getBbHeight());
    }

    static float[] portraitFit(String id, float bbWidth, float bbHeight) {
        return switch (id) {
            case "solarion:deep_sea_squid" -> new float[]{2.10f, 3.40f, 0.65f};
            case "solarion:deep_sea_shark" -> new float[]{5.60f, 2.45f, 0.05f};
            case "solarion:deep_sea_angler" -> new float[]{2.75f, 1.85f, 0.0f};
            case "solarion:deep_sea_jellyfish" -> new float[]{1.65f, 2.15f, 0.0f};
            case "solarion:deep_sea_isopod" -> new float[]{3.50f, 1.25f, 0.0f};
            case "solarion:deep_sea_whale" -> new float[]{30.0f, 11.5f, 0.35f};
            case "solarion:library_deus_ex_machina" -> new float[]{2.85f, 3.15f, 0.0f};
            default -> new float[]{bbWidth * 1.45f, bbHeight, 0.0f};
        };
    }

    static float overheadHeight(LivingEntity mob) {
        var key = EntityType.getKey(mob.getType());
        return key == null ? mob.getBbHeight() : overheadHeight(key.toString(), mob.getBbHeight());
    }

    static float overheadHeight(String id, float bbHeight) {
        return switch (id) {
            case "solarion:deep_sea_squid" -> 2.65f;
            case "solarion:deep_sea_shark" -> 2.25f;
            case "solarion:deep_sea_angler" -> 1.70f;
            case "solarion:deep_sea_jellyfish" -> 2.00f;
            case "solarion:deep_sea_isopod" -> 0.95f;
            case "solarion:deep_sea_whale" -> 9.50f;
            case "solarion:library_deus_ex_machina" -> 3.05f;
            default -> bbHeight;
        };
    }
}
