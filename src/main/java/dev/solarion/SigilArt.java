package dev.solarion;

import com.google.gson.Gson;
import java.io.Reader;
import java.util.*;

/** Stroke coordinates in units of one outer radius. Compiled only at resource reload. */
record SigilArt(int maxCircles,int maxSymbols,double distance,double simplifyAt,
                int segments,int farSegments,double minPixels,List<String> glyphs,Map<String,Style> styles) {
    static final double TAU=2*Math.PI;
    record Style(double scale,double viewOffset,double depth,double assemble,double fade,double pulse,
                 double recoil,double outline,String shadow,List<String> palette,List<Plane> planes) {}
    record Plane(double z,List<Part> parts) {}
    record Part(String type,double at,double span,double radius,int count,int skip,double phase,
                double width,double size,double tilt,double spin,double idleSpin,double[] axis,double alpha,
                double x,double y,double z) {}
    record Point(double x,double y,double z) {
        Point(double x,double y){this(x,y,0);}
        Point rotate(double a){
            return new Point(x*Math.cos(a)-y*Math.sin(a),x*Math.sin(a)+y*Math.cos(a),z);
        }
    }
    record Stroke(Point a,Point b,double begin,double end,boolean highlight,int symbol) {}
    record Piece(double depth,Part part,List<Stroke> strokes) {}
    record Pattern(Style style,List<Piece> near,List<Piece> far,int[] palette,int shadow) {}
    private interface Component {void build(Pen pen,Part part);}
    private static final Map<String,Component> COMPONENTS=Map.ofEntries(
        Map.entry("point",(p,s)->p.point()),
        Map.entry("ring",(p,s)->p.path(p.resolution,1)),
        Map.entry("polygon",(p,s)->p.path(s.count,1)),
        Map.entry("star",(p,s)->p.path(s.count,s.skip)),
        Map.entry("rays",(p,s)->p.spokes(false)),
        Map.entry("ticks",(p,s)->p.spokes(true)),
        Map.entry("diamonds",(p,s)->p.jewels()),
        Map.entry("runes",(p,s)->p.letters(false)),
        Map.entry("symbols",(p,s)->p.letters(true)),
        Map.entry("bloom",(p,s)->p.bloom())
    );

    static SigilArt read(Reader reader){
        var art=new Gson().fromJson(reader,SigilArt.class);
        if(art.maxCircles<1 || art.maxSymbols<0 || art.distance<=0 || art.simplifyAt<=0
                || art.farSegments<8 || art.segments<art.farSegments || art.minPixels<=0 || art.glyphs.isEmpty())
            throw new IllegalArgumentException("Invalid magic circle limits");
        return art;
    }
    Pattern compile(String key){
        var s=Objects.requireNonNull(styles.get(key),key);
        if(s.scale<=0 || s.assemble<=0 || s.fade<=0 || s.pulse<=0 || s.palette.isEmpty())
            throw new IllegalArgumentException("Invalid magic circle "+key);
        return new Pattern(s,build(s,false),build(s,true),
                s.palette.stream().mapToInt(c->Integer.parseInt(c,16)).toArray(),
                s.shadow==null || s.shadow.isEmpty()?0:Integer.parseInt(s.shadow,16));
    }
    private List<Piece> build(Style style,boolean far){
        List<Piece> pieces=new ArrayList<>();
        for(var layer:style.planes) for(var part:layer.parts){
            if(part.radius<=0 || part.span<=0 || part.width<=0 || part.at<0 || part.at+part.span>1.00001
                    || part.alpha<=0 || part.alpha>1 || part.axis!=null && (part.axis.length!=3
                    || Arrays.stream(part.axis).map(a->a*a).sum()==0))
                throw new IllegalArgumentException("Invalid magic circle part "+part.type);
            var pen=new Pen(part,far);
            Objects.requireNonNull(COMPONENTS.get(part.type),part.type).build(pen,part);
            if(pen.lines.isEmpty()) throw new IllegalArgumentException("Empty circle part "+part.type);
            pieces.add(new Piece(layer.z+part.z,part,List.copyOf(pen.lines)));
        }
        return List.copyOf(pieces);
    }

    private final class Pen {
        final List<Stroke> lines=new ArrayList<>();
        final Part s;
        final boolean far;
        final int resolution;
        Pen(Part s,boolean far){this.s=s;this.far=far;resolution=far?farSegments:segments;}
        Point polar(double r,double angle){return new Point(r*Math.sin(angle),r*Math.cos(angle));}
        void line(Point a,Point b,double start,double finish,boolean bright){
            lines.add(new Stroke(a,b,start,finish,bright,-1));
        }
        void path(int count,int skip){
            if(count<3 || skip<1 || skip>=count) throw new IllegalArgumentException(s.type);
            for(int i=0;i<count;i++){
                double a=TAU*i*skip/count,b=TAU*(i+1)*skip/count;
                line(polar(s.radius,a),polar(s.radius,b),i/(double)count,(i+1d)/count,false);
            }
        }
        void point(){
            for(int i=0;i<4;i++){
                double a=i*TAU/4;
                line(polar(0,a),polar(s.radius,a),0,1,true);
                line(polar(s.radius*.76,a),polar(s.radius*.76,a+TAU/4),0,1,true);
            }
        }
        void spokes(boolean ticks){
            int n=far && ticks?s.count/2:s.count;
            for(int i=0;i<n;i++){
                double angle=TAU*i/n;
                double length=ticks?(i%3==0?.082:.037):s.radius*(i%2==0?1:.7);
                double start=ticks?i*.7/n:0;
                line(polar(ticks?s.radius:.04,angle),polar(ticks?s.radius+length:length,angle),start,ticks?start+.3:1,i%4==0);
            }
        }
        void jewels(){
            for(int i=0;i<s.count;i++){
                double a=TAU*i/s.count;
                for(int sign=-1;sign<=1;sign+=2) {
                    var corner=new Point(sign*.045,s.radius).rotate(a);
                    line(new Point(0,s.radius-.075).rotate(a),corner,0,.5,false);
                    line(corner,new Point(0,s.radius+.11).rotate(a),.5,1,true);
                }
            }
        }
        // Individual tangent-facing plaques. Glyphs are miniature vector illustrations on a 4x6 grid.
        void letters(boolean floating){
            int n=far?s.count/2:s.count;
            for(int i=0;i<n;i++){
                double a=TAU*i/n;
                double z=floating?.09*Math.sin(3*a):0;
                String glyph=glyphs.get(i%glyphs.size());
                for(String path:glyph.split(" ")){
                    Point previous=null;
                    for(int j=0;j<path.length();j+=2){
                        double x=(path.charAt(j)-'0'-2)*s.size/6;
                        double y=(3-(path.charAt(j+1)-'0'))*s.size/6;
                        var pos=new Point(x,s.radius+y,z).rotate(-a);
                        if(previous!=null) lines.add(new Stroke(previous,pos,.78*i/n,.78*i/n+.22,i%3==0,i));
                        previous=pos;
                    }
                }
            }
        }
        void bloom(){
            for(int i=0;i<s.count;i++){
                double a=i*TAU/s.count;
                for(int sign=-1;sign<=1;sign+=2){
                    var mid=new Point(sign*s.radius*.125,s.radius*.265).rotate(a);
                    line(new Point(0,0),mid,0,.38,true);
                    line(mid,new Point(0,s.radius).rotate(a),.38,1,true);
                }
            }
        }
    }
}
