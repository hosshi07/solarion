package dev.solarion;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayDeque;
import java.util.HashSet;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Re-light the visible terrain faces hit by the lamp. No persistent light blocks or chunk edits. */
final class SubSearchlight {
    private record Face(BlockPos pos,Direction side) {}
    private static final WeakHashMap<Submarine,SubSearchlight> BEAMS=new WeakHashMap<>();
    private final Set<Face> hits=new HashSet<>();
    private int sampled=-1;
    private Vec3 lastOrigin,lastAxis;
    private final RandomSource random=RandomSource.create();

    static void render(Submarine ship,float partial,PoseStack pose,MultiBufferSource buffers) {
        var spec=ship.module(SubModules.Kind.LIGHT);
        if (spec!=null) BEAMS.computeIfAbsent(ship,k->new SubSearchlight()).draw(ship,spec,partial,pose,buffers);
    }

    private void sample(Submarine ship,SubModules.Spec spec,Vec3 origin,Vec3 axis) {
        if (sampled==ship.tickCount) return;
        if (sampled>=0 && ship.tickCount-sampled<5 && origin.equals(lastOrigin) && axis.equals(lastAxis)) return;
        sampled=ship.tickCount;
        lastOrigin=origin;
        lastAxis=axis;
        hits.clear();
        var side=Vec3.directionFromRotation(0,ship.getYRot()+90);
        var up=axis.cross(side).normalize();
        double spread=Math.tan(Math.toRadians(spec.halfAngle()));
        // Seed each visible surface, then fill neighbouring faces. A fixed grid of rays
        // alone leaves dark stripes on floors seen at a grazing angle.
        int n=Math.max(1,(int)Math.ceil(spread*spec.range()*.65));
        var todo=new ArrayDeque<Face>();
        var seen=new HashSet<Face>();
        for (int x=-n;x<=n;x++) for (int y=-n;y<=n;y++) {
            if (x*x+y*y>n*n) continue;
            var ray=axis.add(side.scale(spread*x/n)).add(up.scale(spread*y/n)).normalize();
            var result=ship.level().clip(new ClipContext(origin,origin.add(ray.scale(spec.range())),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,ship));
            if (result.getType()==HitResult.Type.BLOCK) todo.add(new Face(result.getBlockPos(),result.getDirection()));
        }
        while (!todo.isEmpty()) {
            var face=todo.removeFirst();
            if (!seen.add(face)) continue;
            var pos=face.pos();
            var normal=Vec3.atLowerCornerOf(face.side().getNormal());
            var center=Vec3.atCenterOf(pos).add(normal.scale(.499));
            var delta=center.subtract(origin);
            if (delta.dot(normal)>=0 || spec.intensity(delta.length(),delta.normalize().dot(axis))<=0) continue;
            if (ship.level().getBlockState(pos).isAir()) continue;
            var hit=ship.level().clip(new ClipContext(origin,center,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,ship));
            if (hit.getType()!=HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos) || hit.getDirection()!=face.side()) continue;
            hits.add(face);
            for (var step:Direction.values()) if (step.getAxis()!=face.side().getAxis())
                todo.add(new Face(pos.relative(step),face.side()));
        }
    }

    private void draw(Submarine ship,SubModules.Spec spec,float partial,PoseStack pose,MultiBufferSource buffers) {
        var mc=Minecraft.getInstance();
        var base=ship.getPosition(partial);
        float yaw=ship.getViewYRot(partial);
        var origin=base.add(0,ship.getBbHeight()/2,0).add(Vec3.directionFromRotation(0,yaw).scale(spec.mountZ()));
        var axis=Vec3.directionFromRotation((float)spec.pitch(),yaw);
        sample(ship,spec,origin,axis);
        if (hits.isEmpty()) return;
        var out=buffers.getBuffer(RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS));
        for (var face:hits) {
            var pos=face.pos();
            var normal=Vec3.atLowerCornerOf(face.side().getNormal());
            var delta=Vec3.atCenterOf(pos).add(normal.scale(.5)).subtract(origin);
            double brightness=spec.intensity(delta.length(),delta.normalize().dot(axis));
            if (brightness<=0) continue;
            var state=ship.level().getBlockState(pos);
            var model=mc.getBlockRenderer().getBlockModel(state);
            random.setSeed(state.getSeed(pos));
            var quads=model.getQuads(state,face.side(),random);
            if (quads.isEmpty()) continue;
            pose.pushPose();
            var offset=Vec3.atLowerCornerOf(pos).subtract(base).add(normal.scale(.003));
            pose.translate(offset.x,offset.y,offset.z);
            for (var quad:quads) {
                // Fade across the four corners so adjacent blocks share the same light level.
                int[] vertices=quad.getVertices();
                for (int i=0;i<vertices.length;i+=DefaultVertexFormat.BLOCK.getIntegerSize()) {
                    float x=Float.intBitsToFloat(vertices[i]),y=Float.intBitsToFloat(vertices[i+1]),
                            z=Float.intBitsToFloat(vertices[i+2]);
                    var ray=Vec3.atLowerCornerOf(pos).add(x,y,z).subtract(origin);
                    float alpha=(float)spec.intensity(ray.length(),ray.normalize().dot(axis));
                    out.vertex(pose.last().pose(),x,y,z).color(1f,.97f,.78f,alpha)
                            .uv(Float.intBitsToFloat(vertices[i+4]),Float.intBitsToFloat(vertices[i+5]))
                            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                            .normal(pose.last().normal(),(float)normal.x,(float)normal.y,(float)normal.z).endVertex();
                }
            }
            pose.popPose();
        }
    }
}
