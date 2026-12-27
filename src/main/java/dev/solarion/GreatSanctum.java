package dev.solarion;

import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import static dev.solarion.TempleRules.DATA;

/** A flat arena under a glazed rib vault. All coordinates are relative to the floor centre. */
final class GreatSanctum {
    private final BlockPos origin;
    private final List<BlockPos> doors;
    private final BiConsumer<BlockPos,String> place;
    private final int r=DATA.hallRadius(), h=DATA.vaultHeight();

    GreatSanctum(BlockPos origin,List<BlockPos> doors,BiConsumer<BlockPos,String> place){
        this.origin=origin;
        this.doors=doors;
        this.place=place;
    }
    static int maxHeight(){return DATA.vaultHeight()+DATA.hallRadius()+6;}
    private void at(int x,int y,int z,String mat){place.accept(origin.offset(x,y,z),mat);}
    private BlockPos wall(int side,int u,int y,int v){
        return switch(side){
            case 0 -> origin.offset(u,y,v);
            case 1 -> origin.offset(v,y,-u);
            case 2 -> origin.offset(-u,y,-v);
            default -> origin.offset(-v,y,u);
        };
    }
    private void face(int side,int u,int y,int v,String mat){place.accept(wall(side,u,y,v),mat);}

    void build(){
        pavement();
        for(int side=0;side<4;side++){
            arcade(side);
            rose(side);
            for(int sign:new int[]{-1,1})buttress(side,sign*(r-4));
        }
        for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})spire(x*r,z*r);
        dome();
    }

    private void pavement(){
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            int a=Math.max(Math.abs(x),Math.abs(z)), b=Math.min(Math.abs(x),Math.abs(z));
            double d=Math.hypot(x,z);
            String mat="ivory";
            // A compass rose, with narrow points and a quiet band for attack warnings.
            if(d<r*.65 && (b==0 || (a==b && d<r*.47)))mat="gold_trim";
            if(a+b<=r/2 && b==1 && a>2)mat="inlay";
            if(d<r*.23)mat="inlay";
            if(Math.abs(d-r*.23)<.5 || Math.abs(d-r*.67)<.48)mat="gold_trim";
            if(Math.abs(d-r*.8)<.6)mat="chalk_ashlar";
            if(a>=r-2)mat=a==r-2?"gold_trim":"chalk_ashlar";
            if(a>r*.62 && b==0)mat="gold_trim";
            if(a==r-4 && (b==0 || b==r-4))mat="lumen";
            if(b==0 && (a==r/2 || a==r/3))mat="lumen";
            if(a==b && (a==r/3 || a==r/2))mat="lumen";
            if(a+b==r/3 && b>0)mat="gold_trim";
            if(a==b && a<=2)mat="gold_trim";
            if(a==0)mat="lumen";
            at(x,0,z,mat);
            // Erase bollards left by the causeway in the sanctuary footprint.
            if(a<r)for(int y=1;y<=3;y++)place.accept(origin.offset(x,y,z),null);
        }
    }

    private void arcade(int side){
        for(int u=-r;u<=r;u++){
            int a=Math.abs(u);
            int bay=(r+5)/2;
            int offset=Math.abs(a-bay);
            boolean column=a==5 || a==r-4 || a==r;
            for(int y=1;y<=h;y++){
                int high=h-3-offset;
                boolean window=a>5 && a<r-4 && y>=4 && y<=high;
                String mat="ivory";
                if(y<3 || y==h-1)mat="chalk_ashlar";
                if(y==3 || y==h-2)mat="gold_trim";
                if(window){
                    mat=offset==0 || y==high || y==4?"gold_trim":
                            offset==1 || y==high-1?"skyglass":"glass";
                    if(y==7 || y==h-8)mat=offset==0?"lumen":"azure";
                }
                boolean door=side==0 && a<=3 && y<=9-Math.max(0,a-1);
                if(door){
                    doors.add(wall(side,u,y,r));
                    mat="gate";
                }
                face(side,u,y,r,mat);
                if(column){
                    String shaft=y==1 || y==h || y==5?"carved_relief":
                            y==2 || y==h-1 || y==h-4?"gold_trim":"chalk_pillar";
                    for(int v=r-1;v<=r+1;v++)face(side,u,y,v,shaft);
                }
            }
            for(int v=r-1;v<=r+1;v++){
                face(side,u,h,v,a%4==0?"carved_relief":"gold_trim");
                face(side,u,h+1,v,"ivory");
            }
            if(a<=5){
                int top=10-Math.max(0,a-1);
                for(int v=r-1;v<=r+1;v++){
                    face(side,u,top,v,a==0?"lumen":"gold_trim");
                    face(side,u,top+1,v,"chalk_ashlar");
                    if(a==4)for(int y=1;y<top;y++)face(side,u,y,v,y==2?"gold_trim":"chalk_pillar");
                }
                if(side!=0 && a<=3)for(int y=2;y<top;y++)
                    face(side,u,y,r,a==0 || y==top-1?"gold_trim":a==3?"inlay":"glass");
            }
            if(a>=6 && a<r-4){
                int y=h-2-offset;
                for(int v:new int[]{r-1,r+1})face(side,u,y,v,"gold_trim");
            }
        }
        for(int sign:new int[]{-1,1}){
            for(int y=1;y<=h+1;y++){
                int width=y<4 || y>=h-2?2:1;
                for(int v=1;v<=width;v++)
                    face(side,sign*5,y,r+1+v,y%6==0?"gold_trim":"chalk_pillar");
            }
            for(int y=2;y<=h-3;y+=5){
                face(side,sign*5,y,r-2,"lumen");
                face(side,sign*5,y,r+3,"sanctum_lantern");
            }
        }
    }

    private void rose(int side){
        for(int x=-5;x<=5;x++)for(int y=-5;y<=5;y++){
            double d=Math.hypot(x,y);
            if(d>5.3)continue;
            boolean ray=x==0 || y==0 || Math.abs(x)==Math.abs(y);
            String mat=d<1.5?"lumen":d>4.45 || ray?"gold_trim":d<3?"glass":"skyglass";
            face(side,x,h-5+y,r,mat);
            if(d>4.45)for(int off:new int[]{-1,1})face(side,x,h-5+y,r+off,"gold_trim");
        }
        for(int u=-8;u<=8;u++){
            int peak=h+7-Math.abs(u)*2/3;
            for(int y=h+1;y<=peak;y++)
                face(side,u,y,r+1,y==peak?"gold_trim":y==peak-1?"ivory":"slate");
            if(Math.abs(u)<=5)face(side,u,h+2+(5-Math.abs(u))/2,r+2,
                    u==0?"lumen":"gold_trim");
        }
    }

    private void buttress(int side,int u){
        int reach=Math.min(5,DATA.centerRadius()-r-1);
        for(int outward=1;outward<=reach;outward++){
            int arch=h-3-outward*2;
            for(int j=0;j<3;j++)face(side,u,arch+j,r+outward,j==2?"gold_trim":"ivory");
            if(outward==reach){
                for(int y=1;y<=arch+4;y++)face(side,u,y,r+outward,y%5==0?"gold_trim":"chalk_pillar");
                face(side,u,arch+5,r+outward,"sanctum_lantern");
            }
        }
    }

    private void spire(int x,int z){
        int top=h+6;
        for(int y=1;y<=top+10;y++){
            int size=y<=top?2:Math.max(0,2-(y-top)/3);
            for(int i=-size;i<=size;i++)for(int j=-size;j<=size;j++){
                if(Math.max(Math.abs(i),Math.abs(j))<size)continue;
                boolean edge=Math.abs(i)==Math.abs(j);
                String mat=edge?"chalk_pillar":"ivory";
                if(y>top)mat=edge?"gold_trim":"slate";
                else if(y==top || y==h || y==3 || y==h-3)mat="gold_trim";
                else if(!edge && (i==0 || j==0) && y>4)mat=y%5==0?"lumen":"azure";
                at(x+i,y,z+j,mat);
            }
        }
        at(x,top+11,z,"sanctum_lantern");
    }

    private void dome(){
        int span=r-3;
        int rise=span*2/3;
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            double d=Math.hypot(x,z);
            int y=h+1+(int)Math.round(rise*Math.sqrt(Math.max(0,1-d*d/(span*span))));
            boolean rib=x==0 || z==0 || Math.abs(x)==Math.abs(z);
            boolean band=Math.abs(d-span*.72)<.6 || Math.abs(d-span)<.65 || Math.abs(d-3)<.5;
            String mat=band || rib?"gold_trim":d>span?"slate":d<3?"lumen":
                    Math.abs(Math.sin(8*Math.atan2(z,x)))<.25?"skyglass":"glass";
            // Vertical returns close gaps between adjacent steps in the curved shell.
            int next=h+1+(int)Math.round(rise*Math.sqrt(Math.max(0,1-(d+1)*(d+1)/(span*span))));
            for(int i=next;i<=y;i++)at(x,i,z,mat);
            if(rib && d<span)at(x,next-1,z,d>span-2?"carved_relief":"ivory");
        }
        int crown=h+rise+2;
        for(int y=0;y<=5;y++)for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=2)continue;
            at(x,crown+y,z,y==0 || y==5?"gold_trim":x*z==0?"lumen":"chalk_pillar");
        }
        // Floating chandelier. Even its lowest pendant clears the combat space by twelve blocks.
        int suspension=h-3;
        for(int y=suspension;y<h+rise;y++)at(0,y,0,y%3==0?"lumen":"gold_trim");
        for(int ring:new int[]{3,6})for(int x=-ring;x<=ring;x++)for(int z=-ring;z<=ring;z++){
            if(Math.abs(Math.hypot(x,z)-ring)>.52)continue;
            int y=suspension+ring-5;
            boolean clasp=x*z==0 || Math.abs(x)==Math.abs(z);
            at(x,y,z,clasp?"lumen":"gold_trim");
            if(clasp){
                at(x,y-1,z,"sanctum_lantern");
                if(x*z==0)for(int i=1;i<=ring;i++)
                    at(x*(ring-i)/ring,y+i,z*(ring-i)/ring,i%2==1?"gold_trim":"lumen");
            }
        }
        // Detached double halo over the lantern.
        for(int ring:new int[]{5,8})for(int x=-ring;x<=ring;x++)for(int z=-ring;z<=ring;z++){
            if(Math.abs(Math.hypot(x,z)-ring)>.55)continue;
            at(x,crown+(ring==8?6:8),z,x*z==0?"lumen":"gold_trim");
        }
    }
}
