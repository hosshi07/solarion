package dev.solarion;

import net.minecraft.network.chat.*;
import net.minecraft.network.chat.contents.*;
import static dev.solarion.PadConfig.*;

final class PadHints {
    static MutableComponent icon(int code){
        if(code>=EXTRA)return Component.literal("["+PADDLES.get(code-EXTRA)+"]").withStyle(net.minecraft.ChatFormatting.AQUA);
        var glyph=Component.literal(String.valueOf((char)(0xe100+code%BANK)))
                .withStyle(Style.EMPTY.withFont(Meadow.id("gamepad")).withColor(0xffffff));
        return code<BANK?Component.empty().append(glyph):icon(BACK).append("+").append(glyph);
    }
    static Component button(Action action){return icon(KEYS.get(action).get());}
    static Component key(String key){
        if(Gamepad.icons())for(var a:Action.values())
            if(key.equals("key."+a.id()) || key.equals("key.solarion."+a.id()))return button(a);
        return Component.keybind(key);
    }
    private static final java.util.regex.Pattern PROMPTS=java.util.regex.Pattern.compile(
            "(?i)(右クリック|right[- ]click|RMB)|(左クリック|left[- ]click|LMB)|(Rキー|R(?=で)|\\bR\\b)|(Xキー|\\bX\\b)");
    static Component controls(Component line){
        if(!Gamepad.icons() || !PROMPTS.matcher(line.getString()).find())return line;
        var out=Component.empty();
        line.visit((style,text)->{
            var m=PROMPTS.matcher(text);
            int start=0;
            while(m.find()){
                out.append(Component.literal(text.substring(start,m.start())).setStyle(style));
                out.append(button(m.group(1)!=null?Action.USE:m.group(2)!=null?Action.ATTACK:
                        m.group(3)!=null?Action.NEXT:Action.FORM_END));
                start=m.end();
            }
            out.append(Component.literal(text.substring(start)).setStyle(style));
            return java.util.Optional.empty();
        },Style.EMPTY);
        return out;
    }
    static Component message(Component original){
        if(!Gamepad.icons())return original;
        if(original.getContents() instanceof KeybindContents binding)return key(binding.getName());
        if(!(original.getContents() instanceof TranslatableContents tr))return original;
        Object[] args=tr.getArgs().clone();
        for(int i=0;i<args.length;i++)if(args[i] instanceof Component c)args[i]=message(c);
        var result=Component.translatable(tr.getKey(),args).setStyle(original.getStyle());
        original.getSiblings().forEach(s->result.append(message(s)));
        return result;
    }
}
