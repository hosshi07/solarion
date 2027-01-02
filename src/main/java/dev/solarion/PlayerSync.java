package dev.solarion;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

final class PlayerSync {
    private static final String PROTOCOL = "37";
    private record Allocate(Growth.Stat stat, int rank) {}
    private record Learn(Growth.Node node, int rank) {}
    private record CastTitle(java.util.UUID session,int slot) {}
    static void castTitle(ServerPlayer player,java.util.UUID session,int slot) {
        CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new CastTitle(session,slot));
    }
    private record Cast(java.util.UUID session,int slot) {}
    private record Cycle(boolean previous) {}
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(Solarion.ID, "player"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private record Speech(net.minecraft.network.chat.Component line) {}
    private record Journal(net.minecraft.nbt.CompoundTag recipes) {}
    private record Mark(String id, CraftJournal.Action action, boolean enemy) {}

    static void say(ServerPlayer player, net.minecraft.network.chat.Component line) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Speech(line));
    }

    static void journal(ServerPlayer player, net.minecraft.nbt.CompoundTag recipes) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Journal(recipes.copy()));
    }

    static void mark(String id, CraftJournal.Action action, boolean enemy) {
        CHANNEL.sendToServer(new Mark(id, action, enemy));
    }

    static void blade(ServerPlayer player, Katana.Visual state) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), state);
    }
    static void bladeTo(ServerPlayer viewer, Katana.Visual state) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), state);
    }

    record Helm(int ship,int keys) {}
    static void helm(int ship,int keys) { CHANNEL.sendToServer(new Helm(ship,keys)); }

    static void register() {
        CHANNEL.messageBuilder(Helm.class,36,NetworkDirection.PLAY_TO_SERVER)
                .encoder((s,b)->{ b.writeVarInt(s.ship()); b.writeVarInt(s.keys()); })
                .decoder(b->new Helm(b.readVarInt(),b.readVarInt()))
                .consumerMainThread((s,ctx)->{
                    var p=ctx.get().getSender();
                    if (p!=null && p.getVehicle() instanceof Submarine sub && sub.getId()==s.ship())
                        sub.input(p,s.keys());
                }).add();
        CHANNEL.messageBuilder(Katana.Visual.class,35,NetworkDirection.PLAY_TO_CLIENT)
                .encoder((s,b) -> { b.writeVarInt(s.player()); b.writeBoolean(s.drawn()); b.writeVarInt(s.stage()); })
                .decoder(b -> new Katana.Visual(b.readVarInt(),b.readBoolean(),b.readVarInt()))
                .consumerMainThread((s,ctx) -> KatanaClient.receive(s)).add();
        CHANNEL.messageBuilder(PlayerData.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((data, buf) -> buf.writeNbt(data.save()))
                .decoder(buf -> PlayerData.load(buf.readNbt()))
                .consumerMainThread((data, context) -> ClientPlayerData.receive(data))
                .add();
        CHANNEL.messageBuilder(Cycle.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder((request, buf) -> buf.writeBoolean(request.previous()))
                .decoder(buf -> new Cycle(buf.readBoolean()))
                .consumerMainThread((request, context) -> {
                    var player = context.get().getSender();
                    if (player != null) Magic.cycle(player, request.previous());
                }).add();
        CHANNEL.messageBuilder(MagicState.Display.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((data, buf) -> {
                    buf.writeEnum(data.selected());
                    buf.writeVarInt(data.mana());
                    buf.writeVarInt(data.capacity());
                    buf.writeLong(data.arrowReady());
                    buf.writeLong(data.healReady());
                    buf.writeVarInt(data.credit());
                })
                .decoder(buf -> new MagicState.Display(buf.readEnum(Ability.class), buf.readVarInt(), buf.readVarInt(),
                        buf.readLong(), buf.readLong(), buf.readVarInt()))
                .consumerMainThread((data, context) -> ClientPlayerData.magic = data)
                .add();
        CHANNEL.messageBuilder(Guide.Action.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder((action, buf) -> buf.writeEnum(action))
                .decoder(buf -> buf.readEnum(Guide.Action.class))
                .consumerMainThread((action, context) -> Guide.handle(context.get().getSender(), action))
                .add();
        CHANNEL.messageBuilder(Book.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((book, buf) -> buf.writeNbt(book.data()))
                .decoder(buf -> new Book(buf.readNbt()))
                .consumerMainThread((book, context) -> ClientPlayerData.openGuide(book.data()))
                .add();
        CHANNEL.messageBuilder(Allocate.class, 5, NetworkDirection.PLAY_TO_SERVER)
                .encoder((request, buf) -> {
                    buf.writeEnum(request.stat());
                    buf.writeVarInt(request.rank());
                })
                .decoder(buf -> new Allocate(buf.readEnum(Growth.Stat.class), buf.readVarInt()))
                .consumerMainThread((request, context) -> {
                    var player = context.get().getSender();
                    if (Growth.allowed(player)) Solarion.update(player,
                            data -> GrowthConfig.rules().allocate(data, request.stat(), request.rank()));
                }).add();
        CHANNEL.messageBuilder(Learn.class, 6, NetworkDirection.PLAY_TO_SERVER)
                .encoder((request, buf) -> buf.writeEnum(request.node()).writeVarInt(request.rank()))
                .decoder(buf -> new Learn(buf.readEnum(Growth.Node.class),buf.readVarInt()))
                .consumerMainThread((request, context) -> {
                    var player = context.get().getSender();
                    if (Growth.allowed(player)) Solarion.update(player,
                            data -> GrowthConfig.rules().learn(data, request.node(),request.rank()));
                }).add();
        CHANNEL.messageBuilder(Cast.class, 7, NetworkDirection.PLAY_TO_SERVER)
                .encoder((cast, buf) -> {buf.writeUUID(cast.session());buf.writeVarInt(cast.slot());})
                .decoder(buf -> new Cast(buf.readUUID(),buf.readVarInt()))
                .consumerMainThread((cast, context) -> Form.cast(context.get().getSender(), cast.session(),cast.slot())).add();
        CHANNEL.messageBuilder(Form.View.class, 8, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((state, buf) -> {
                    buf.writeUUID(state.id());
                    buf.writeUUID(state.session());
                    buf.writeUtf(state.definition());
                    buf.writeLong(state.end());
                    buf.writeVarInt(state.duration());
                    buf.writeVarInt(state.slots().size());
                    for(var slot:state.slots()) {
                        buf.writeUtf(slot.label());buf.writeVarInt(slot.icon());buf.writeVarInt(slot.mana());
                        buf.writeVarInt(slot.delay());buf.writeLong(slot.ready());
                    }
                    buf.writeVarInt(state.charge());buf.writeVarInt(state.capacity());
                    buf.writeUtf(state.consumable());buf.writeVarInt(state.supplies());buf.writeVarInt(state.summons());
                    buf.writeBoolean(state.removable());
                })
                .decoder(buf -> {
                    var id=buf.readUUID();var session=buf.readUUID();var definition=buf.readUtf(256);
                    long end=buf.readLong();int duration=buf.readVarInt(),count=buf.readVarInt();
                    if(count<0 || count>64) throw new IllegalArgumentException("Invalid form slot count");
                    var slots=new java.util.ArrayList<Form.Slot>();
                    for(int i=0;i<count;i++) slots.add(new Form.Slot(buf.readUtf(256),buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readLong()));
                    return new Form.View(id,session,definition,end,duration,slots,buf.readVarInt(),buf.readVarInt(),
                            buf.readUtf(256),buf.readVarInt(),buf.readVarInt(),buf.readBoolean());
                })
                .consumerMainThread((state, context) -> FormClient.receive(state)).add();
        CHANNEL.messageBuilder(Evolution.Choice.class, 9, NetworkDirection.PLAY_TO_SERVER)
                .encoder((c, b) -> { b.writeVarInt(c.level()); b.writeEnum(c.affinity()); })
                .decoder(b -> new Evolution.Choice(b.readVarInt(), b.readEnum(PlayerData.Affinity.class)))
                .consumerMainThread((c, ctx) -> Evolution.handle(ctx.get().getSender(), c)).add();
        CHANNEL.messageBuilder(Evolution.Parts.class, 10, NetworkDirection.PLAY_TO_SERVER)
                .encoder((c, b) -> b.writeBoolean(c.visible()))
                .decoder(b -> new Evolution.Parts(b.readBoolean()))
                .consumerMainThread((c, ctx) -> Evolution.toggle(ctx.get().getSender(), c)).add();
        CHANNEL.messageBuilder(Evolution.Look.class, 11, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((c, b) -> { b.writeUUID(c.id()); b.writeCollection(c.layers(), (buf, a) -> buf.writeEnum(a)); b.writeBoolean(c.visible()); })
                .decoder(b -> new Evolution.Look(b.readUUID(), b.readList(buf -> buf.readEnum(PlayerData.Affinity.class)), b.readBoolean()))
                .consumerMainThread((c, ctx) -> EvolutionClient.receive(c)).add();
        CHANNEL.messageBuilder(Speech.class, 12, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((s,b) -> b.writeComponent(s.line()))
                .decoder(b -> new Speech(b.readComponent()))
                .consumerMainThread((s,ctx) -> AnnaSpeech.receive(s.line())).add();
        CHANNEL.messageBuilder(Journal.class, 13, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((j,b) -> b.writeNbt(j.recipes()))
                .decoder(b -> new Journal(b.readNbt()))
                .consumerMainThread((j,ctx) -> ClientPlayerData.journal(j.recipes())).add();
        CHANNEL.messageBuilder(Mark.class, 14, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m,b) -> { b.writeUtf(m.id(),256); b.writeEnum(m.action()); b.writeBoolean(m.enemy()); })
                .decoder(b -> new Mark(b.readUtf(256), b.readEnum(CraftJournal.Action.class), b.readBoolean()))
                .consumerMainThread((m,ctx) -> CraftJournal.handle(ctx.get().getSender(),m.id(),m.action(),m.enemy())).add();
        CHANNEL.messageBuilder(Marking.View.class, 15, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((v,b) -> { b.writeVarInt(v.id()); b.writeUUID(v.uuid()); b.writeBoolean(v.warning());
                    b.writeNullable(v.bossBar(),net.minecraft.network.FriendlyByteBuf::writeUUID); })
                .decoder(b -> new Marking.View(b.readVarInt(), b.readUUID(), b.readBoolean(),
                        b.readNullable(net.minecraft.network.FriendlyByteBuf::readUUID)))
                .consumerMainThread((v,ctx) -> MarkingClient.receive(v)).add();
        CHANNEL.messageBuilder(Jump.class,16,NetworkDirection.PLAY_TO_SERVER)
                .encoder((v,b)->{}).decoder(b->new Jump())
                .consumerMainThread((v,ctx)->Passives.jump(ctx.get().getSender())).add();
        CHANNEL.messageBuilder(Survey.Result.class,17,NetworkDirection.PLAY_TO_CLIENT)
                .encoder((v,b)->b.writeNbt(v.data())).decoder(b->new Survey.Result(b.readNbt()))
                .consumerMainThread((v,ctx)->Exploration.receive(v.data())).add();
        CHANNEL.messageBuilder(Toggle.class,18,NetworkDirection.PLAY_TO_SERVER)
                .encoder((v,b)->b.writeEnum(v.node()).writeBoolean(v.enabled()))
                .decoder(b->new Toggle(b.readEnum(Growth.Node.class),b.readBoolean()))
                .consumerMainThread((v,ctx)->{
                    var player = ctx.get().getSender();
                    if (Growth.allowed(player)) Solarion.update(player,d->v.node().setEnabled(d,v.enabled()));
                }).add();
        CHANNEL.messageBuilder(Survey.Hit.class,19,NetworkDirection.PLAY_TO_CLIENT)
                .encoder((v,b)->{ b.writeUUID(v.id()); b.writeFloat(v.amount()); b.writeBoolean(v.critical()); })
                .decoder(b->new Survey.Hit(b.readUUID(),b.readFloat(),b.readBoolean()))
                .consumerMainThread((v,ctx)->Exploration.damage(v)).add();
        CHANNEL.messageBuilder(Lift.class,20,NetworkDirection.PLAY_TO_CLIENT)
                .encoder((v,b)->b.writeDouble(v.speed())).decoder(b->new Lift(b.readDouble()))
                .consumerMainThread((v,ctx)->Exploration.lift(v.speed())).add();
        CHANNEL.messageBuilder(Chart.class,22,NetworkDirection.PLAY_TO_CLIENT)
                .encoder((v,b)->b.writeNbt(v.data())).decoder(b->new Chart(b.readNbt()))
                .consumerMainThread((v,c)->Atlas.receive(v.data())).add();
        CHANNEL.messageBuilder(TravelCrystal.Prompt.class,27,NetworkDirection.PLAY_TO_CLIENT)
                .encoder((v,b)->b.writeBlockPos(v.pos()).writeUUID(v.session()))
                .decoder(b->new TravelCrystal.Prompt(b.readBlockPos(),b.readUUID()))
                .consumerMainThread((v,c)->CrystalClient.open(v)).add();
        CHANNEL.messageBuilder(TravelCrystal.Name.class,28,NetworkDirection.PLAY_TO_SERVER)
                .encoder((v,b)->b.writeBlockPos(v.pos()).writeUUID(v.session()).writeUtf(v.name(),128))
                .decoder(b->new TravelCrystal.Name(b.readBlockPos(),b.readUUID(),b.readUtf(128)))
                .consumerMainThread((v,c)->TravelCrystal.name(c.get().getSender(),v)).add();
        CHANNEL.messageBuilder(TravelCrystal.Visit.class,29,NetworkDirection.PLAY_TO_SERVER)
                .encoder((v,b)->b.writeBlockPos(v.pos()).writeUUID(v.id()))
                .decoder(b->new TravelCrystal.Visit(b.readBlockPos(),b.readUUID()))
                .consumerMainThread((v,c)->TravelCrystal.visit(c.get().getSender(),v)).add();
        CHANNEL.messageBuilder(MapEdit.class,26,NetworkDirection.PLAY_TO_SERVER)
                .encoder((v,b)->{b.writeEnum(v.action()).writeResourceLocation(v.dimension()).writeLong(v.pos()); b.writeUtf(v.name(),128).writeInt(v.tint());})
                .decoder(b->new MapEdit(b.readEnum(MapAction.class),b.readResourceLocation(),b.readLong(),b.readUtf(128),b.readInt()))
                .consumerMainThread((v,c)->Navigation.edit(c.get().getSender(),v)).add();
        CHANNEL.messageBuilder(Route.class,23,NetworkDirection.PLAY_TO_SERVER)
                .encoder((v,b)->b.writeEnum(v)).decoder(b->b.readEnum(Route.class))
                .consumerMainThread((v,c)->Navigation.select(c.get().getSender(),v)).add();
        CHANNEL.messageBuilder(CastTitle.class,24,NetworkDirection.PLAY_TO_CLIENT)
                .encoder((v,b)->b.writeUUID(v.session()).writeVarInt(v.slot()))
                .decoder(b->new CastTitle(b.readUUID(),b.readVarInt()))
                .consumerMainThread((v,c)->CombatHud.castTitle(v.session(),v.slot())).add();
        CHANNEL.messageBuilder(Castle.Signal.class,25,NetworkDirection.PLAY_TO_CLIENT)
                .encoder((v,b)->{ b.writeEnum(v.phase()); b.writeDouble(v.position().x); b.writeDouble(v.position().y); b.writeDouble(v.position().z); b.writeFloat(v.yaw()); b.writeBoolean(v.back()); })
                .decoder(b->new Castle.Signal(b.readEnum(Castle.Phase.class),new net.minecraft.world.phys.Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readFloat(),b.readBoolean()))
                .consumerMainThread((v,c)->CastleClient.receive(v)).add();
        CHANNEL.messageBuilder(CastleRewards.Summoner.class,34,NetworkDirection.PLAY_TO_SERVER)
                .encoder((v,b)->b.writeEnum(v)).decoder(b->b.readEnum(CastleRewards.Summoner.class))
                .consumerMainThread((v,c)->v.dismiss(c.get().getSender())).add();
        CHANNEL.messageBuilder(SpellAttack.class,30,NetworkDirection.PLAY_TO_SERVER)
                .encoder((v,b)->{}).decoder(b->new SpellAttack())
                .consumerMainThread((v,c)->SpellWand.attack(c.get().getSender())).add();
        CHANNEL.messageBuilder(SpellState.class,31,NetworkDirection.PLAY_TO_CLIENT)
                .encoder((v,b)->b.writeNbt(v.tag())).decoder(b->new SpellState(b.readNbt()))
                .consumerMainThread((v,c)->SpellVisuals.state=v.tag()).add();
        CHANNEL.messageBuilder(SigilStart.class,33,NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SigilStart::write).decoder(SigilStart::read)
                .consumerMainThread((v,c)->SigilRenderer.start(v)).add();
        CHANNEL.messageBuilder(SpellCasting.Frame.class,32,NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SpellCasting.Frame::write).decoder(SpellCasting.Frame::read)
                .consumerMainThread((v,c)->SpellVisuals.receive(v)).add();
        CHANNEL.messageBuilder(Slash.class,21,NetworkDirection.PLAY_TO_SERVER)
                .encoder((v,b)->{}).decoder(b->new Slash())
                .consumerMainThread((v,ctx)->{
                    var sender=ctx.get().getSender();
                    FlowerBlade.slash(sender);
                    CastleRewards.swing(sender);
                    WorldLibraryWeapons.fireZapinator(sender);
                    WorldLibraryArsenal.swingAstrolabeStaff(sender);
                }).add();
    }

    static void rift(ServerPlayer player,Castle.Signal signal) {
        CHANNEL.send(PacketDistributor.PLAYER.with(()->player),signal);
    }

    static void prompt(ServerPlayer p,TravelCrystal.Prompt v){CHANNEL.send(PacketDistributor.PLAYER.with(()->p),v);}
    static void name(TravelCrystal.Name v){CHANNEL.sendToServer(v);}
    static void visit(TravelCrystal.Visit v){CHANNEL.sendToServer(v);}

    private record Chart(net.minecraft.nbt.CompoundTag data) {}
    enum MapAction { PIN, UNPIN, REACHED, GUIDE_PIN, GUIDE_DEATH, STYLE }
    record MapEdit(MapAction action,ResourceLocation dimension,long pos,String name,int tint) {
        MapEdit(MapAction action,ResourceLocation dimension,long pos) {this(action,dimension,pos,"",0);}
    }
    static void editMap(MapEdit change) { CHANNEL.sendToServer(change); }

    enum Route { CAVE, VAULT, WARP, MEADOW, TEMPLE, TEMPLE_WARP, VOLCANO, VOLCANO_WARP, TOWN, CHART_PETAL, CHART_FOREST, CHART_RUIN, CHART_CEMETERY, CHART_SHRINE, CHART_ASTRAL, CHART_LIBRARY, DEEP_SEA }
    static void route(Route route) { CHANNEL.sendToServer(route); }
    static void chart(ServerPlayer player,net.minecraft.nbt.CompoundTag data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new Chart(data));
    }

    private record Lift(double speed) {}
    static void lift(ServerPlayer p,double speed) {
        CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Lift(speed));
    }
    private record SpellAttack() {}
    private record SpellState(net.minecraft.nbt.CompoundTag tag) {}
    static void dismiss(net.minecraft.world.entity.player.Player player) {
        var item = CastleRewards.Summoner.held(player);
        if (item != null) CHANNEL.sendToServer(item);
    }
    static void attackSpell(){CHANNEL.sendToServer(new SpellAttack());}
    static void spells(ServerPlayer p){
        CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new SpellState(SpellWand.state(p).copy()));
    }
    static void startCircle(ServerPlayer p,SigilStart start){
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),start);
    }
    static void effects(ServerPlayer p,SpellCasting.Frame frame){
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),frame);
    }

    private record Slash() {}
    static void slash() { CHANNEL.sendToServer(new Slash()); }

    private record Jump() {}
    private record Toggle(Growth.Node node,boolean enabled) {}
    static void toggle(Growth.Node node,boolean enabled) { CHANNEL.sendToServer(new Toggle(node,enabled)); }
    static void jump() { CHANNEL.sendToServer(new Jump()); }
    static void survey(ServerPlayer owner, Survey.Result result) {
        CHANNEL.send(PacketDistributor.PLAYER.with(()->owner),result);
    }
    static void hit(ServerPlayer owner, Survey.Hit hit) {
        CHANNEL.send(PacketDistributor.PLAYER.with(()->owner),hit);
    }

    static void target(ServerPlayer owner, Marking.View view) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> owner), view);
    }

    static void look(ServerPlayer player, Evolution.Look look, boolean broadcast) {
        CHANNEL.send(broadcast ? PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player)
                : PacketDistributor.PLAYER.with(() -> player), look);
    }

    static void choose(Evolution.Choice choice) { CHANNEL.sendToServer(choice); }
    static void parts(boolean visible) { CHANNEL.sendToServer(new Evolution.Parts(visible)); }

    static void cast(java.util.UUID session,int slot) {
        CHANNEL.sendToServer(new Cast(session,slot));
    }

    static void broadcast(ServerPlayer player, Form.View state) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player),state.observer());
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),state);
    }

    static void show(ServerPlayer viewer, Form.View state) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), state);
    }

    static void allocate(Growth.Stat stat, int rank) {
        CHANNEL.sendToServer(new Allocate(stat, rank));
    }

    static void learn(Growth.Node node, int rank) {
        CHANNEL.sendToServer(new Learn(node,rank));
    }

    private record Book(net.minecraft.nbt.CompoundTag data) {}

    static void openGuide(ServerPlayer player, net.minecraft.nbt.CompoundTag data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Book(data));
    }

    static void request(Guide.Action action) {
        CHANNEL.sendToServer(action);
    }

    static void cycle(boolean previous) {
        CHANNEL.sendToServer(new Cycle(previous));
    }

    static void sendMagic(ServerPlayer player, MagicState.Display data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), data);
    }

    static void send(ServerPlayer player, PlayerData data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), data);
        Solarion.LOGGER.debug("Sent Solarion snapshot to {}: {}", player.getUUID(), data);
    }
}
