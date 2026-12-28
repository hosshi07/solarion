// Forge 47.4.10. Keep the original limits for non-emerald and restricted slots.
function initializeCoreMod() {
    var O=Java.type('org.objectweb.asm.Opcodes');
    var Call=Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var Load=Java.type('org.objectweb.asm.tree.VarInsnNode');
    var List=Java.type('org.objectweb.asm.tree.InsnList');
    var stack='Lnet/minecraft/world/item/ItemStack;';
    var tag='Lnet/minecraft/nbt/CompoundTag;';
    var buf='Lnet/minecraft/network/FriendlyByteBuf;';
    function hook(name,desc){return new Call(O.INVOKESTATIC,'dev/solarion/EmeraldCounts',name,desc,false);}
    function named(node,dev,srg){return node.name==dev || node.name==srg;}
    function limit(code,node,index){
        var list=new List();
        list.add(new Load(O.ALOAD,index));
        list.add(hook('limit','(I'+stack+')I'));
        code.insert(node,list);
    }
    function transform(cls){
        for(var j=0;j<cls.methods.size();j++){
            var m=cls.methods.get(j), code=m.instructions, local=-1;
            if(named(m,'setItem','m_6836_') || named(m,'addResource','m_36047_') && m.desc.indexOf('(I')==0)local=2;
            if(named(m,'hasRemainingSpaceForItem','m_36014_') || named(m,'moveItemsBetweenStacks','m_19185_')
                || named(m,'moveItemStackTo','m_38903_') || named(m,'getMaxStackSize','m_5866_') && m.desc=='('+stack+')I')local=1;
            if(named(m,'getRedstoneSignalFromContainer','m_38938_'))local=4;
            var a=code.toArray();
            for(var i=0;i<a.length;i++){
                var n=a[i];
                if(named(m,'getMaxStackSize','m_41741_') && cls.name=='net/minecraft/world/item/ItemStack' && n.getOpcode()==O.IRETURN)
                    limit(code,n.getPrevious(),0);
                if(named(m,'merge','m_32022_') && n.getOpcode()==O.BIPUSH && n.operand==64)limit(code,n,1);
                if(named(m,'handleSetCreativeModeSlot','m_5964_') && n.getOpcode()==O.BIPUSH && n.operand==64)limit(code,n,3);
                if(!(n instanceof Call))continue;
                if(named(m,'getWeight','m_150776_') && named(n,'getMaxStackSize','m_41741_'))
                    code.insert(n,hook('bundleDivisor','(I)I'));
                if(local>=0 && n.desc=='()I' && n.owner!='net/minecraft/world/item/ItemStack'
                    && (named(n,'getMaxStackSize','m_6893_') || n.name=='m_6641_'))limit(code,n,local);
                if(cls.name=='net/minecraft/world/item/ItemStack'){
                    if(m.name=='<init>' && named(n,'getByte','m_128445_'))
                        code.set(n,hook('load','('+tag+'Ljava/lang/String;)I'));
                    if(named(m,'save','m_41739_') && named(n,'putByte','m_128344_')){
                        code.remove(n.getPrevious());
                        code.set(n,hook('save','('+tag+'Ljava/lang/String;I)V'));
                    }
                }
                if(m.name=='writeItemStack' && n.name=='writeByte'){
                    code.insertBefore(n,new Load(O.ALOAD,1));
                    code.set(n,hook('write','('+buf+'I'+stack+')Lio/netty/buffer/ByteBuf;'));
                }
                if(named(m,'readItem','m_130267_') && n.name=='readByte'){
                    code.insertBefore(n,new Load(O.ALOAD,1));
                    code.set(n,hook('read','('+buf+'Lnet/minecraft/world/item/Item;)I'));
                }
            }
        }
        return cls;
    }
    var out={};
    ['world.item.ItemStack','network.FriendlyByteBuf','world.inventory.AbstractContainerMenu','world.inventory.Slot',
     'world.entity.player.Inventory','world.SimpleContainer','world.inventory.MerchantContainer','world.entity.item.ItemEntity',
     'world.level.block.entity.RandomizableContainerBlockEntity','world.level.block.entity.HopperBlockEntity',
     'world.level.block.entity.AbstractFurnaceBlockEntity','server.network.ServerGamePacketListenerImpl','world.item.BundleItem'].forEach(function(name){
        out[name]={target:{type:'CLASS',name:'net.minecraft.'+name},transformer:transform};
    });
    return out;
}
