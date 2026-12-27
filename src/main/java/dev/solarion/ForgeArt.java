package dev.solarion;

import net.minecraft.client.gui.GuiGraphics;

/** Native GUI pixels. Palette entries run from the shaded edge to the specular highlight. */
final class ForgeArt {
    static final int GOLD=0xffffc568, IVORY=0xffffebc7, PALE=0xffcdb5ad, MINT=0xff7bf1c4, RED=0xffff8879;
    private static final int[] BRASS={0xff873824,0xffec772d,0xffffc54a,0xfffff3b4};
    private static final int[] STEEL={0xff494773,0xff888db7,0xffc0d8e7,0xfffafffa};
    private static final int[] WATER={0xff204695,0xff238bdb,0xff50dfff,0xffd4ffff};
    private static final int[] JADE={0xff185753,0xff20b9a0,0xff74f5ba,0xffecffcb};
    private static final int[] LILAC={0xff63378f,0xffa660ed,0xffe495ff,0xffffedff};
    private static final String[][] GLYPHS={
        { // Faceted blade
            "............44","...........434","..........4323",".........43231",
            "........43231.","...3...43231..","...23.43231...","....234231....",
            ".....2431.....","....32123.....","...321..23....","..321....1....",
            ".432..........",".31..........."},
        { // Kite shield
            "......44......","...44433444...",".443332233344.",".432224422231.",
            ".432124421231.",".432224422231.",".432444444231.","..3222442221..",
            "..4321441231..","...43244231...","....432231....",".....4331.....",
            "......31......",".............."},
        { // Split mana crystal
            "......4.......",".....434......",".....432......","....44332.....",
            "...4433322....","...4333322....","..433333221...",".43333322211..",
            ".43433222211..",".43432222211..","..433222211...","..343222211...",
            "...3332211....",".....211......"},
        { // Sand clock
            ".444444444443.","..3222222221..","..3........1..","..3433333331..",
            "...34333321...","....432221....",".....4321.....",".....3221.....",
            "....32..21....","...32.33.21...","..32.3333.21..","..3433333221..",
            "..3222222221..",".433333333332."},
        { // Expanding arc with directional spark
            "............3.","...3333....34.","..34......3444",".34......341..",
            ".3..333.341...","3..34..341..3.","3..3..341...3.","3..3.3443...3.",
            "3..34.31.3..3.",".3..33333...3.",".33........31.","..33......31..",
            "...33333331...",".............."},
        { // Anvil
            ".........4....",".....44444444.",".....33333332.","4333332222221.",
            ".32222222221..","..211122221...","......3221....","......3211....",
            ".....332211...","....43332221..","...4333332221.","...2111111111."},
        { // Cuirass
            "..33......33..",".4332....2332.","433332..233322","33233333333221",
            "12.23333332.11","...33233222...","...22333321...","...12333221...",
            "...43244231...","...22333321...","...32222221...","..3322222221..",
            "..2111111111.."}
    };
    private static final int[][] PALETTES={STEEL,BRASS,WATER,JADE,LILAC,BRASS,STEEL};

    static void glyph(GuiGraphics g,int id,int x,int y){
        var rows=GLYPHS[id];
        for(int j=0;j<rows.length;j++){
            String row=rows[j];
            for(int i=0;i<row.length();){
                char c=row.charAt(i);
                int end=i+1;
                while(end<row.length() && row.charAt(end)==c)end++;
                if(c!='.')g.fill(x+i,y+j,x+end,y+j+1,PALETTES[id][c-'1']);
                i=end;
            }
        }
    }
    static void plate(GuiGraphics g,int x,int y,int w,int h,int rim,int top,int base){
        g.fill(x+2,y,x+w-2,y+h,rim);
        g.fill(x,y+2,x+w,y+h-2,rim);
        g.fillGradient(x+1,y+2,x+w-1,y+h-2,top,base);
        g.fill(x+2,y+1,x+w-2,y+2,top);
        g.fill(x+2,y+h-2,x+w-2,y+h-1,base);
    }
    static void box(GuiGraphics g,int x,int y,int w,int h,boolean selected,boolean hover){
        plate(g,x,y,w,h,selected?GOLD:hover?0xfff59958:0xff744636,
                selected?0xff9a4120:hover?0xff66372a:0xff35252a,selected?0xff511e19:0xff19141d);
        if(selected){
            g.fill(x+3,y+1,x+w-3,y+2,0xffffe99f);
            g.fill(x+4,y+h-2,x+w-4,y+h-1,0xffff7625);
        }
    }
    // Backlight dark metal without changing the actual item models or their inventory icons.
    static void backlight(GuiGraphics g,int x,int y,int radius){
        for(int i=radius;i>0;i--){
            int side=Math.max(1,i/4);
            int color=(radius>12?0x12:0x21)<<24 | 0xffb15f;
            g.fill(x-i+side,y-i,x+i-side,y-i+side,color);
            g.fill(x-i,y-i+side,x+i,y+i-side,color);
            g.fill(x-i+side,y+i-side,x+i-side,y+i,color);
        }
    }
    static void surround(GuiGraphics g,int w,int h){
        plate(g,0,0,w,h,0xff130e18,0xff211921,0xff100e17);
        plate(g,2,2,w-4,h-4,0xffa76333,0xff412223,0xff24191f);
        plate(g,4,4,w-8,h-8,0xff522f26,0xff301e21,0xff17131d);
        for(int x:new int[]{5,w-6})for(int y:new int[]{5,h-6}){
            g.fill(x-1,y-2,x+2,y+3,0xffa9461f);
            g.fill(x-2,y-1,x+3,y+2,GOLD);
            g.fill(x,y-1,x+1,y+1,IVORY);
        }
        for(int i=0;i<36;i++){
            int x=ForgeMenu.BAG_X+(i%9)*18;
            int y=i<27?ForgeMenu.BAG_Y+i/9*18:ForgeMenu.HOTBAR_Y;
            plate(g,x-1,y-1,18,18,i<27?0xff57404a:0xff906039,0xff17121b,0xff2f242c);
        }
    }
}
