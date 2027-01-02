package dev.solarion;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.io.*;
import java.util.*;
import static dev.solarion.SigilArt.*;

@Mod.EventBusSubscriber(modid=Solarion.ID,value=Dist.CLIENT)
final class SigilRenderer {
    private static final class Show {
        final SigilStart packet;
        final SpellBook.Spell spell;
        final Pattern pattern;
        final ClientLevel level;
        final Vec3[] fixedAnchors;
        final Vec3[] smoothedDirs;
        double lastNow;

        Show(SigilStart packet, SpellBook.Spell spell, Pattern pattern, ClientLevel level) {
            this.packet = packet;
            this.spell = spell;
            this.pattern = pattern;
            this.level = level;
            this.lastNow = packet.start();
            int n = (spell == null || spell.kind() == SpellBook.Kind.LASER) ? 0 : spell.circles();
            this.fixedAnchors = new Vec3[n];
            this.smoothedDirs = new Vec3[n];
            if (n == 0) return;
            var initDir = Vec3.directionFromRotation(packet.pitch(), packet.yaw()).normalize();
            var owner = level.getEntity(packet.anchor());
            for (int i = 0; i < n; i++) {
                var candidate = SpellCasting.circleAnchor(packet.position(), packet.yaw(), packet.pitch(),
                        spell.orbit(), i, n, SpellCasting.CIRCLE_FORWARD);
                if (owner != null) {
                    var hit = level.clip(new ClipContext(packet.position(), candidate,
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
                    if (hit.getType() != HitResult.Type.MISS) {
                        var backed = packet.position().lerp(hit.getLocation(), 0.85);
                        fixedAnchors[i] = backed.distanceToSqr(packet.position()) >= 0.35 * 0.35 ? backed : null;
                    } else fixedAnchors[i] = candidate;
                } else fixedAnchors[i] = candidate;
                smoothedDirs[i] = initDir;
            }
        }
    }

    private static final List<Show> shows = new ArrayList<>();
    private static Map<String, Pattern> patterns = Map.of();
    private static final org.joml.Matrix4f VIEW = new org.joml.Matrix4f();
    private static SigilArt art;

    static void reload(net.minecraft.server.packs.resources.ResourceManager manager) throws IOException {
        try (var reader = manager.openAsReader(Meadow.id("vfx/sigils.json"))) {
            var next = SigilArt.read(reader);
            var compiled = new HashMap<String, Pattern>();
            for (String key : next.styles().keySet()) compiled.put(key, next.compile(key));
            art = next;
            patterns = Map.copyOf(compiled);
            shows.clear();
        }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { shows.clear(); }

    static void ensureLoaded() {
        if (art != null) return;
        try { reload(Minecraft.getInstance().getResourceManager()); }
        catch (IOException ex) { throw new UncheckedIOException(ex); }
    }

    static void start(SigilStart packet) {
        var level = Minecraft.getInstance().level;
        if(PocketFx.matches(packet)) PocketFx.begin(packet);
        ensureLoaded();
        var pattern = patterns.get(packet.definition());
        if(level!=null && packet.definition().startsWith("branch_")){
            var owner=level.getEntity(packet.anchor());
            if(owner!=null) PixelFx.play(owner,packet.definition(),packet.position(),
                    packet.definition().equals("branch_judgment")?packet.position().add(0,6,0)
                            :packet.position().add(Vec3.directionFromRotation(packet.pitch(),packet.yaw())));
        }
        if (level == null || pattern == null) return;
        for (var book : SpellBook.BOOKS.values()) for (var spell : book.skills()) {
            if (packet.definition().equals(spell.circle())) {
                shows.add(new Show(packet, spell, pattern, level));
                return;
            }
        }
        // Standalone world-fixed ritual circles (e.g. Red Crystal 12-block domain)
        shows.add(new Show(packet, null, pattern, level));
    }

    private static double limit(double x) { return Mth.clamp(x, 0, 1); }
    private static double ease(double x) { return x * x * (3 - 2 * x); }

    private static Vec3 basisRight(Vec3 axis) {
        var ref = Math.abs(axis.y) > 0.92 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        var r = ref.cross(axis);
        return r.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : r.normalize();
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        boolean ambient = level != null && WorldLibraryClient.hasAmbientSigils(level, event.getCamera().getPosition());
        if (shows.isEmpty() && !ambient) return;
        // Preserve the world view before Forge switches stacks for the end-of-level event.
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            VIEW.set(event.getPoseStack().last().pose());
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        if (level == null) { shows.clear(); return; }
        double now = (double) level.getGameTime() + event.getPartialTick();
        shows.removeIf(s -> s.level != level || now - s.packet.start() >= lifetime(s) || now < s.packet.start() - 20);
        if (shows.isEmpty() && !ambient) return;
        if (ambient) ensureLoaded();
        var camera = event.getCamera();
        var eye = camera.getPosition();
        shows.sort(Comparator.comparingDouble(s -> s.packet.position().distanceToSqr(eye)));
        var tess = Tesselator.getInstance();
        var buffer = tess.getBuilder();
        // Pure additive luminous blending — zero black outlines, lines themselves glow!
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.disableCull();
        WorldEffectDepth.beginTranslucent();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // Camera-relative doubles preserve line spacing even far from the world origin.
        var mesh = new SpellVisuals.Mesh(buffer, VIEW, Vec3.ZERO, 0);
        int count = 0, symbols = 0;
        double pixel = 2 * Math.tan(Math.toRadians(mc.options.fov().get() * 0.5)) / mc.getWindow().getHeight();
        float partial = event.getPartialTick();

        for (var show : shows) {
            var p = show.packet;
            var s = show.spell;
            var style = show.pattern.style();
            double age = Math.max(0, now - p.start());
            double dt = Math.max(0, Math.min(4.0, now - show.lastNow));
            show.lastNow = now;
            double turnRate = 1.0 - Math.exp(-dt * 0.38);

            var entity = level.getEntity(p.anchor());
            LivingEntity owner = entity instanceof LivingEntity le && le.isAlive() && !le.isSpectator() ? le : null;
            Vec3 aimPoint = null;
            if (owner != null && s != null && s.kind() == SpellBook.Kind.CIRCLES) {
                var ownerEye = owner.getEyePosition(partial);
                var look = owner.getViewVector(partial);
                aimPoint = level.clip(new ClipContext(ownerEye, ownerEye.add(look.scale(s.range())),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner)).getLocation();
            }

            if (s == null) {
                if (count >= art.maxCircles()) continue;
                double minDepth = 0.0;
                for (var piece : show.pattern.near()) minDepth = Math.min(minDepth, piece.depth());
                boolean pocket=PocketFx.matches(p);
                boolean arriving=p.definition().equals(PocketSpace.UNFOLD);
                double lock = pocket ? lifetime(show)*style.assemble()/(style.assemble()+style.fade())
                                     : Math.max(1.0, style.assemble());
                boolean fineLine = p.definition().startsWith("deus_")
                        || p.definition().startsWith("library_")
                        || p.definition().startsWith("sword_grimoire_")
                        || p.definition().startsWith("star_")
                        || p.definition().startsWith("chain_")
                        || p.definition().startsWith("codex_")
                        || p.definition().startsWith("quill_")
                        || p.definition().startsWith("astrolabe_")
                        || p.definition().startsWith("bookmark_")
                        || "zapinator_muzzle_sigil".equals(p.definition());
                double t = limit(age / lock);
                double fade = limit((lifetime(show) - age) / (pocket ? lifetime(show)-lock : style.fade()));
                double pulse = (!fineLine && age >= lock) ? limit(1 - (age - lock) / style.pulse()) : 0.0;
                double scale = style.scale() * (1 - style.recoil() * pulse);
                if ("red_crystal_domain".equals(p.definition()) && owner == mc.player) {
                    scale *= AffinityScaling.range(ClientPlayerData.current().orElse(null), PlayerData.Affinity.CHAOS);
                }
                boolean isUprightGate = "red_devil_gate".equals(p.definition())
                        || "vampire_sword_gate".equals(p.definition())
                        || "nova_sirius_sigil".equals(p.definition())
                        || "deus_arcane_sigil".equals(p.definition())
                        || "deus_beam_sigil".equals(p.definition())
                        || "zapinator_muzzle_sigil".equals(p.definition())
                        || "sword_grimoire_cast_sigil".equals(p.definition())
                        || "sword_grimoire_iron_sigil".equals(p.definition())
                        || "sword_grimoire_gold_sigil".equals(p.definition())
                        || "star_chart_cast_sigil".equals(p.definition())
                        || "chain_cast_sigil".equals(p.definition())
                        || "codex_cast_sigil".equals(p.definition())
                        || "quill_ink_burst_sigil".equals(p.definition())
                        || "astrolabe_charge_sigil".equals(p.definition());
                boolean isOverhead = "demon_grimoire_sigil".equals(p.definition())
                        || "apocalypse_sky_sigil".equals(p.definition())
                        || "vega_grand_sigil".equals(p.definition())
                        || "nova_vega_grand_sigil".equals(p.definition())
                        || "tzitzimitl_summon_sigil".equals(p.definition());
                double lift = (isOverhead || isUprightGate) ? 0.0 : Math.max(0.0, -minDepth) * style.depth() * 0.72 * scale + 0.08;
                Vec3 anchor = p.position().add(0, lift, 0);
                if(pocket){
                    double phase=limit(age/lifetime(show));
                    double rise=arriving ? 1-ease(phase) : ease(phase);
                    if(owner!=null) anchor=owner.getPosition(partial).add(0,lift,0);
                    anchor=anchor.add(0,rise*1.28,0);
                    scale*=arriving ? 1-.3*phase : 1-.42*phase*phase;
                }
                double cullDist = Math.max(160.0, style.scale() * 6.0);
                if (anchor.distanceToSqr(eye) > cullDist * cullDist) continue;
                Vec3 axis;
                Vec3 right;
                Vec3 up;
                if (isUprightGate) {
                    axis = Vec3.directionFromRotation(p.pitch(), p.yaw()).normalize();
                    right = basisRight(axis);
                    up = axis.cross(right).normalize();
                } else {
                    axis = new Vec3(0, 1, 0);
                    right = new Vec3(1, 0, 0);
                    up = new Vec3(0, 0, 1);
                }
                var center = anchor.subtract(eye);
                double distance = center.length();
                var parts = distance > art.simplifyAt() ? show.pattern.far() : show.pattern.near();
                var palette = show.pattern.palette();
                boolean multiTone = pocket || fineLine || "satarat_summon_circle".equals(p.definition())
                        || "abyssal_demon_summon_circle".equals(p.definition())
                        || "guapal_summon_circle".equals(p.definition())
                        || "agra_summon_circle".equals(p.definition())
                        || "queens_coffin_summon_circle".equals(p.definition())
                        || "apocalypse_sky_sigil".equals(p.definition())
                        || "vega_grand_sigil".equals(p.definition())
                        || "nova_vega_grand_sigil".equals(p.definition())
                        || "tzitzimitl_summon_sigil".equals(p.definition())
                        || "demon_grimoire_sigil".equals(p.definition())
                        || "red_devil_gate".equals(p.definition());
                double seed = (p.seed() & 15) * TAU / 16;
                double activeAge = Math.max(0.0, age - lock);
                double minWidth = (fineLine ? 0.62 : art.minPixels()) * pixel * distance;
                int pieceIdx = 0;
                for (var piece : parts) {
                    var part = piece.part();
                    double progress = limit((t - part.at()) / part.span());
                    pieceIdx++;
                    if (progress <= 0) continue;
                    int color = multiTone ? palette[(pieceIdx - 1) % palette.length] : palette[0];
                    var brush = new Brush(mesh, center, right, up, axis, scale, minWidth, color);
                    double timeLeft = (1 - t) * lock;
                    double spin = -Math.toRadians(part.spin()) * timeLeft * (1 - t) * 0.5
                            + Math.toRadians(part.idleSpin()) * activeAge;
                    int available = art.maxSymbols() - symbols;
                    symbols += brush.draw(piece, progress, spin, seed, style, fade, pulse, available);
                }
                count++;
                continue;
            }
            if (s.kind() == SpellBook.Kind.LASER) {
                if (count >= art.maxCircles()) continue;
                double minDepth = 0.0;
                for (var piece : show.pattern.near()) minDepth = Math.min(minDepth, piece.depth());
                double lock = Math.max(1.0, style.assemble());
                double t = limit(age / lock);
                double fade = limit((lifetime(show) - age) / style.fade());
                double pulse = limit(1 - (age % Math.max(1, s.interval())) / style.pulse());
                double scale = 1.38 * style.scale() * (1 - style.recoil() * pulse);
                double lift = Math.max(0.0, -minDepth) * style.depth() * 0.72 * scale + 0.06;
                Vec3 anchor = owner != null ? owner.getPosition(partial).add(0, lift, 0) : p.position().add(0, -1.62 + lift, 0);
                if (anchor.distanceToSqr(eye) > art.distance() * art.distance()) continue;
                var axis = new Vec3(0, 1, 0);
                var right = new Vec3(1, 0, 0);
                var up = new Vec3(0, 0, 1);
                var center = anchor.subtract(eye);
                double distance = center.length();
                var parts = distance > art.simplifyAt() ? show.pattern.far() : show.pattern.near();
                var color = show.pattern.palette()[0];
                double seed = (p.seed() & 15) * TAU / 16;

                var brush = new Brush(mesh, center, right, up, axis, scale,
                        art.minPixels() * pixel * distance, color);
                double activeAge = Math.max(0.0, age - lock);
                for (var piece : parts) {
                    var part = piece.part();
                    double progress = limit((t - part.at()) / part.span());
                    if (progress <= 0) continue;
                    double timeLeft = (1 - t) * lock;
                    double spin = -Math.toRadians(part.spin()) * timeLeft * (1 - t) * 0.5
                            + Math.toRadians(part.idleSpin()) * activeAge;
                    int available = art.maxSymbols() - symbols;
                    symbols += brush.draw(piece, progress, spin, seed, style, fade, pulse, available);
                }
                count++;
                continue;
            }

            for (int i = 0; i < s.circles() && count < art.maxCircles(); i++) {
                var anchor = show.fixedAnchors[i];
                if (anchor == null) continue;
                if (anchor.distanceToSqr(eye) > art.distance() * art.distance()) continue;

                // World-fixed center; lock orientation completely for wave_star_sigil
                boolean fixedWaveStar = "wave_star_sigil".equals(p.definition());
                var axis = show.smoothedDirs[i];
                if (!fixedWaveStar && aimPoint != null) {
                    var desired = aimPoint.subtract(anchor);
                    if (desired.lengthSqr() > 1e-6) {
                        desired = desired.normalize();
                        var mixed = axis.lerp(desired, turnRate);
                        axis = mixed.lengthSqr() > 1e-6 ? mixed.normalize() : desired;
                        show.smoothedDirs[i] = axis;
                    }
                }
                var right = basisRight(axis);
                var up = axis.cross(right).normalize();

                var center = anchor.subtract(eye);
                double distance = center.length();
                var parts = distance > art.simplifyAt() ? show.pattern.far() : show.pattern.near();
                var palette = show.pattern.palette();
                boolean multiTone = fixedWaveStar;
                var color = palette[i % palette.length];
                double lock = style.assemble() + i * s.interval();
                double t = limit(age / lock);
                double fade = limit((lifetime(show) - age) / style.fade());
                double elapsed = age - i * s.interval();
                double pulse = fixedWaveStar ? 0.0 : (elapsed < 0 ? 0 : limit(1 - (elapsed % (s.circles() * s.interval())) / style.pulse()));
                double scale = s.radius() * style.scale() * (1 - style.recoil() * pulse);
                double seed = ((p.seed() >>> i) & 15) * TAU / 16;

                double minWidth = art.minPixels() * pixel * distance;
                double activeAge = Math.max(0.0, age - lock);
                int pieceIdx = 0;
                for (var piece : parts) {
                    var part = piece.part();
                    double progress = limit((t - part.at()) / part.span());
                    pieceIdx++;
                    if (progress <= 0) continue;
                    int pieceColor = multiTone ? palette[(pieceIdx - 1) % palette.length] : color;
                    var brush = new Brush(mesh, center, right, up, axis, scale, minWidth, pieceColor);
                    double timeLeft = (1 - t) * lock;
                    // Fast alignment spin during assembly, then continuous slow layer rotation while active
                    double spin = -Math.toRadians(part.spin()) * timeLeft * (1 - t) * 0.5
                            + Math.toRadians(part.idleSpin()) * activeAge;
                    int available = art.maxSymbols() - symbols;
                    symbols += brush.draw(piece, progress, spin, seed, style, fade, pulse, available);
                }
                count++;
            }
        }
        if (ambient && art != null) {
            int[] rem = {art.maxSymbols() - symbols};
            WorldLibraryClient.renderAmbientSigils(mesh, level, eye, now, pixel, rem);
        }
        tess.end();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /** Draw a persistent multi-tone 3D sigil at an arbitrary world position and axis. */
    static void drawWorldSigil(SpellVisuals.Mesh mesh, Vec3 worldPos, Vec3 eye, Vec3 axis,
                               String id, double ticks, double pixel, double scaleMul, double alpha, int[] remaining) {
        var pattern = patterns.get(id);
        if (pattern == null || art == null) return;
        var style = pattern.style();
        var center = worldPos.subtract(eye);
        double distance = center.length();
        double cullDist = Math.max(120.0, style.scale() * scaleMul * 8.0);
        if (distance > cullDist) return;
        var normAxis = axis.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : axis.normalize();
        var right = basisRight(normAxis);
        var up = normAxis.cross(right).normalize();
        var parts = distance > art.simplifyAt() ? pattern.far() : pattern.near();
        var palette = pattern.palette();
        double minWidth = (id.startsWith("library_") ? 0.56 : art.minPixels()) * pixel * distance;
        int idx = 0;
        for (var piece : parts) {
            int color = palette[idx++ % palette.length];
            var brush = new Brush(mesh, center, right, up, normAxis, style.scale() * scaleMul, minWidth, color);
            double spin = Math.toRadians((ticks * piece.part().idleSpin()) % 360.0);
            int used = brush.draw(piece, 1.0, spin, 0.0, style, alpha, 0.0, Math.max(0, remaining[0]));
            remaining[0] -= used;
        }
    }

    // A persistent, wall-facing emblem uses the same precompiled strokes as cast sigils.
    static void emblem(SpellVisuals.Mesh mesh, Vec3 center, String id, double ticks) {
        var pattern = patterns.get(id);
        if (pattern == null) return;
        var style = pattern.style();
        int remaining = art.maxSymbols();
        int index = 0;
        for (var piece : pattern.near()) {
            int color = pattern.palette()[index++ % pattern.palette().length];
            var brush = new Brush(mesh, center, new Vec3(1,0,0), new Vec3(0,1,0),
                    new Vec3(0,0,1), style.scale(), 0, color);
            double angle = Math.toRadians((ticks * piece.part().idleSpin()) % 360);
            remaining -= brush.draw(piece, 1, angle, 0, style, 1, 0, remaining);
        }
    }

    private static double lifetime(Show show) {
        var s = show.spell;
        if (s == null) {
            if(PocketFx.matches(show.packet)) return PocketFx.duration(show.packet.definition());
            if ("apocalypse_sky_sigil".equals(show.packet.definition())) {
                return show.pattern.style().assemble()
                        + CastleMobs.CFG.elisabeth().apocalypseDurationTicks()
                        + show.pattern.style().fade();
            }
            return show.pattern.style().assemble() + show.pattern.style().fade();
        }
        if (s.kind() == SpellBook.Kind.LASER) return s.duration() + show.pattern.style().fade();
        return s.windup() + ((long) s.circles() * s.shots() - 1) * s.interval() + show.pattern.style().fade();
    }

    private record Brush(SpellVisuals.Mesh mesh, Vec3 center, Vec3 u, Vec3 v, Vec3 axis,
                         double radius, double minWidth, int color) {
        Vec3 transform(Point pt, Quaternionf q, double depth, double growth, Part part) {
            var w = q.transform(new Vector3f((float) pt.x(), (float) pt.y(), (float) pt.z()));
            return center.add(u.scale(radius * (part.x() + w.x * growth)))
                    .add(v.scale(radius * (part.y() + w.y * growth)))
                    .add(axis.scale(radius * (depth + w.z * growth)));
        }

        int draw(Piece layer, double progress, double spin, double seed, Style style, double fade, double pulse, int available) {
            var part = layer.part();
            double open = ease(progress);
            double remaining = 1 - open;
            float angle = (float) Math.toRadians(part.phase());
            var q = new Quaternionf();
            if (part.axis() != null) {
                var a = part.axis();
                q.rotateAxis((float) spin, (float) a[0], (float) a[1], (float) a[2]);
            }
            q.rotateX((float) Math.toRadians(part.tilt() * remaining));
            q.rotateZ(angle + (float) (seed * remaining * 0.32));
            double growth = 0.56 + 0.44 * open;
            double depth = layer.depth() * style.depth() * (0.72 + remaining);
            double opacity = fade * part.alpha() * limit(progress * 6);
            double half = Math.max(minWidth, radius * part.width()) * 0.5;
            double haloScale = style.outline() > 0 ? Math.max(1.32, style.outline()) : 1.8;
            int used = 0;

            for (var stroke : layer.strokes()) {
                if (stroke.symbol() >= available && stroke.symbol() >= 0 || progress <= stroke.begin()) continue;
                used = Math.max(used, stroke.symbol() + 1);
                var a = transform(stroke.a(), q, depth, growth, part);
                var b = transform(stroke.b(), q, depth, growth, part);
                if (progress < stroke.end()) b = a.lerp(b, (progress - stroke.begin()) / (stroke.end() - stroke.begin()));
                var delta = b.subtract(a);
                if (delta.lengthSqr() < 1e-12) continue;
                var normal = delta.cross(a).normalize().scale(half);
                var margin = delta.normalize().scale(half * 0.35);
                a = a.subtract(margin);
                b = b.add(margin);
                // 1) Same-color soft outer bloom halo (NO dark/black outline!)
                mesh.ribbon(a, b, normal.scale(haloScale), color, (int) (opacity * (96 + 40 * pulse)));
                // 2) Vivid main luminous stroke
                mesh.ribbon(a, b, normal, color, (int) (opacity * 228));
                // 3) Restrained near-white glowing core so hue stays vivid even on bright daytime sky
                double coreW = (stroke.highlight() || pulse > 0.05) ? 0.42 : 0.26;
                int coreA = (int) (opacity * (stroke.highlight() ? 195 : (82 + 115 * pulse)));
                mesh.ribbon(a, b, normal.scale(coreW), 0xFFFDF6, coreA);
            }
            if (part.type().equals("point")) {
                var c = center.add(axis.scale(depth * radius));
                double r = radius * (0.036 + 0.068 * pulse) * open;
                double ro = r * 2.15;
                var x = u.scale(r); var y = v.scale(r);
                var xo = u.scale(ro); var yo = v.scale(ro);
                mesh.quad(c.add(xo), c.add(yo), c.subtract(xo), c.subtract(yo), color, (int) (opacity * 125));
                mesh.quad(c.add(x), c.add(y), c.subtract(x), c.subtract(y), 0xFFFFFF, (int) (opacity * 255));
            }
            return used;
        }
    }
}
