package dev.solarion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import java.io.*;
import java.util.*;

import static dev.solarion.AtlasRules.DATA;

/** A chart pixel covers two blocks. Tiles are local to one server-issued player/world UUID and dimension. */
final class Terrain {
    static final int SIZE=128, SPAN=SIZE*2;
    private static final int LIMIT=96;
    private static final Map<Long,Tile> tiles=new LinkedHashMap<>(32,.75f,true);
    private static File directory;
    private static int cursor,previewCursor;
    private static final int STRIDE=stride((DATA.radius()+1)*(DATA.radius()+1));

    // Spread refinement across the whole viewport without repeating a cell.
    static int stride(int count) {
        int step=(int)(count*.61803398875);
        for (; step>1; step--) {
            int a=count,b=step;
            while (b!=0) { int remainder=a%b; a=b; b=remainder; }
            if (a==1) break;
        }
        return step;
    }
    private static final BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();

    static final class Tile {
        final File file;
        final CompoundTag labels=new CompoundTag();
        private int[] pixels;
        private DynamicTexture texture;
        private ResourceLocation id;
        private boolean dirty,changed;

        Tile(int x,int z) {
            file=new File(directory,x+"_"+z+".dat");
            if (!file.isFile()) return;
            try {
                var tag=NbtIo.readCompressed(file);
                var data=tag.getIntArray("pixels");
                if (data.length==SIZE*SIZE) {
                    pixels=data;
                    if (!tag.getBoolean("surfacePreview")) {
                        repairStripes(pixels);
                        dirty=true;
                    }
                }
                labels.merge(tag.getCompound("labels"));
            } catch (IOException ex) { Solarion.LOGGER.warn("Unreadable chart tile {}",file,ex); }
        }

        private void paint(int index,int color) {
            if (pixels[index]==color) return;
            pixels[index]=color;
            if (texture!=null) texture.getPixels().setPixelRGBA(index%SIZE,index/SIZE,color);
            changed=dirty=true;
        }

        void put(int x,int z,int color,String biome) {
            if (pixels==null) pixels=new int[SIZE*SIZE];
            int at=pixel(x,z);
            paint(at,color);
            if (!labels.contains(biome)) {
                labels.putLong(biome,BlockPos.asLong(x,0,z));
                dirty=true;
            }
        }

        // An eight-block patch is always contained in a single loaded chunk and tile.
        boolean missing(int start,int end) {
            if (pixels==null) return true;
            for (int row=start;row<=end;row+=SIZE)
                for (int i=row;i<=row+(end-start)%SIZE;i++) if (pixels[i]==0) return true;
            return false;
        }

        void preview(int start,int end,int color) {
            if (pixels==null) return;
            for (int row=start;row<=end;row+=SIZE)
                for (int i=row;i<=row+(end-start)%SIZE;i++) if (pixels[i]==0) paint(i,color);
        }

        ResourceLocation texture() {
            if (pixels==null) return null;
            if (texture==null) {
                texture=new DynamicTexture(SIZE,SIZE,false);
                id=Minecraft.getInstance().getTextureManager().register("solarion_atlas",texture);
                for (int i=0;i<pixels.length;i++) texture.getPixels().setPixelRGBA(i%SIZE,i/SIZE,pixels[i]);
                changed=true;
            }
            if (changed) {
                texture.upload();
                changed=false;
            }
            return id;
        }
        void save() {
            if (!dirty) return;
            var tag=new CompoundTag();
            tag.putIntArray("pixels",pixels);
            tag.putBoolean("surfacePreview",true);
            tag.put("labels",labels);
            try {
                file.getParentFile().mkdirs();
                NbtIo.writeCompressed(tag,file);
                dirty=false;
            } catch (IOException ex) { Solarion.LOGGER.warn("Cannot save chart tile {}",file,ex); }
        }
        void close() {
            save();
            if (id!=null) Minecraft.getInstance().getTextureManager().release(id);
        }
    }

    // Older maps can have blank columns even in a previously visited strip.
    // Interpolate only short gaps between known pixels, never across a chunk edge.
    static void repairStripes(int[] colors) {
        for (int start=0;start<colors.length;start+=8) {
            int last=-1;
            for (int i=start;i<start+8;i++) {
                if (colors[i]==0) continue;
                if (last>=0 && i-last<=4)
                    for (int j=last+1;j<i;j++) colors[j]=colors[j-last<=i-j?last:i];
                last=i;
            }
        }
    }

    static Tile tile(int x,int z) {
        long key=((long)x<<32)|(z&0xffffffffL);
        Tile t=tiles.computeIfAbsent(key,k->new Tile(x,z));
        if (tiles.size()>LIMIT) tiles.remove(tiles.keySet().iterator().next()).close();
        return t;
    }

    static void open(UUID id,ResourceLocation dim) {
        var path=new File(Minecraft.getInstance().gameDirectory,"solarion-atlas/"+id+"/"+dim.toString().replaceAll("[^a-zA-Z0-9_-]","_"));
        if (!path.equals(directory)) { close(); directory=path; }
    }
    static void close() {
        tiles.values().forEach(Tile::close);
        tiles.clear();
        directory=null;
        cursor=previewCursor=0;
    }

    static String biome(ClientLevel w,BlockPos p) {
        return w.getBiome(p).unwrapKey().map(k->k.location().toLanguageKey("biome")).orElse("map.solarion.unknown");
    }

    static void sample(Minecraft mc) {
        if (directory==null) return;
        var player=mc.player;
        if (player.tickCount%100==0) tiles.values().stream().filter(t->t.dirty).findFirst().ifPresent(Tile::save);
        if (player.tickCount%DATA.refreshTicks()!=0) return;
        var world=mc.level;
        int r=DATA.radius(),side=r+1;
        int cx=player.getBlockX()&~1,cz=player.getBlockZ()&~1;
        int left=cx-2*(r/2),top=cz-2*(r/2);
        int right=left+2*r,bottom=top+2*r;
        int budget=Math.min(DATA.samples(),side*side);
        int columns=(right>>3)-(left>>3)+1,rows=(bottom>>3)-(top>>3)+1;
        // Fill newly exposed areas first. Both passes spend the same terrain-read budget.
        for (int n=0;n<columns*rows && budget>0;n++) {
            int index=previewCursor%(columns*rows);
            previewCursor=(index+1)%(columns*rows);
            int x=(left&~7)+8*(index%columns),z=(top&~7)+8*(index/columns);
            if (!world.hasChunk(x>>4,z>>4)) continue;
            int x1=Math.max(left,x),x2=Math.min(right,x+6);
            int z1=Math.max(top,z),z2=Math.min(bottom,z+6);
            var tile=tile(x>>8,z>>8);
            int start=pixel(x1,z1),end=pixel(x2,z2);
            if (!tile.missing(start,end)) continue;
            int sx=((x1+x2)/2)&~1,sz=((z1+z2)/2)&~1;
            budget--;
            int color=read(world,tile,sx,sz);
            if (color!=0) tile.preview(start,end,color);
        }
        for (int n=0;n<budget;n++) {
            int i=cursor;
            cursor=(cursor+STRIDE)%(side*side);
            int x=left+2*(i%side),z=top+2*(i/side);
            if (world.hasChunk(x>>4,z>>4)) read(world,tile(x>>8,z>>8),x,z);
        }
    }

    static int pixel(int x,int z) { return ((z>>1)&127)*SIZE+((x>>1)&127); }

    private static int read(ClientLevel world,Tile tile,int x,int z) {
        int y=world.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)-1;
        if (y<world.getMinBuildHeight()) return 0;
        pos.set(x,y,z);
        var state=world.getBlockState(pos);
        var color=state.getMapColor(world,pos);
        if (color==MapColor.NONE && y>world.getMinBuildHeight()) {
            pos.move(0,-1,0);
            color=world.getBlockState(pos).getMapColor(world,pos);
        }
        var biome=world.getBiome(pos).value();
        int rgb=color==MapColor.WATER?biome.getWaterColor():color==MapColor.GRASS?biome.getGrassColor(x,z)
                :color==MapColor.PLANT?biome.getFoliageColor():color.col;
        int slope=world.getHeight(Heightmap.Types.WORLD_SURFACE,x,Math.max(z&~15,z-1))-1-y;
        int light=245+Math.max(-48,Math.min(10,-slope*15));
        int red=(rgb>>16&255)*light/255,green=(rgb>>8&255)*light/255,blue=(rgb&255)*light/255;
        int packed=0xff000000|blue<<16|green<<8|red;
        tile.put(x,z,packed,biome(world,pos));
        return packed;
    }
}
