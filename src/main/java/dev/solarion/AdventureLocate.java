package dev.solarion;

import net.minecraft.commands.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=Solarion.ID)
public final class AdventureLocate {
    @SubscribeEvent public static void register(RegisterCommandsEvent e){
        var root=Commands.literal("solarion").requires(s->s.hasPermission(2));
        for(String id:new String[]{"trade_town","law_temple","abandoned_shrine","volcano_forge","cave_entrance",
                "magic_stone_cave","astral_cavern","light_meadow","heretic_forest","petal_vault",
                "heretic_cemetery","heretic_ruin","elisabeth_castle"})
            root.then(Commands.literal(id).executes(c->locate(c.getSource(),id)));
        root.then(Commands.literal("elisabeth_castle").then(Commands.literal("enter").executes(c->{
            var player=c.getSource().getPlayerOrException();
            return player.level().dimension()==Level.OVERWORLD && Castle.begin(player,true)?1:0;
        })));
        e.getDispatcher().register(Commands.literal("locate").requires(s->s.hasPermission(2)).then(root));
    }
    static int locate(CommandSourceStack source,String id){
        var w=source.getLevel();
        if(w.dimension()!=Level.OVERWORLD){
            source.sendFailure(Component.translatable("map.solarion.overworld"));
            return 0;
        }
        var from=BlockPos.containing(source.getPosition());
        String vanilla=switch(id){
            case "light_meadow","heretic_forest"->"biome";
            case "petal_vault","heretic_cemetery","heretic_ruin"->"structure";
            default->null;
        };
        if(vanilla!=null)return source.getServer().getCommands().performPrefixedCommand(source,"locate "+vanilla+" solarion:"+id);
        BlockPos at=switch(id){
            case "law_temple"->LawTemple.get(w).entry;
            case "abandoned_shrine"->AbandonedShrine.location(w).map(ShrineSite::center).orElse(null);
            case "trade_town"->{
                var plaza=TradeTown.get(w).center();
                yield plaza==null?null:plaza.south(TradeCatalog.DATA.depth()/4);
            }
            case "volcano_forge"->VolcanoRules.DATA.gateway(from.getX(),from.getZ()).west();
            case "cave_entrance"->{var cave=CaveSite.get(w);cave.request(true);yield cave.entrance();}
            case "magic_stone_cave"->AstralCavern.nearestMagicStoneCave(w,from);
            case "astral_cavern"->AstralCavern.findNearestAstralCavern(w,from);
            case "elisabeth_castle"->Castle.CFG.entrance();
            default->null;
        };
        if(at==null || !w.getWorldBorder().isWithinBounds(at)){
            source.sendFailure(Component.translatable("map.solarion.locate_pending","solarion:"+id));
            return 0;
        }
        if(id.equals("elisabeth_castle")){
            // Travel via the normal passage so the castle is built and the return point is recorded.
            var link=Component.literal(at.toShortString()).withStyle(s->s.withColor(net.minecraft.ChatFormatting.GREEN)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,"/locate solarion elisabeth_castle enter")));
            source.sendSuccess(()->Component.translatable("map.solarion.locate_castle",link),false);
        }else AstralCavern.sendLocateSuccess(source,"solarion:"+id,from,at);
        return 1;
    }
}
