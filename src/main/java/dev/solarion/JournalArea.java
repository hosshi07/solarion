package dev.solarion;

import java.text.Normalizer;
import java.util.*;

final class JournalArea {
    private record Areas(Map<String,List<String>> areas){}
    private static final Map<String,List<String>> MATCHES=
            FormDefinitions.read("/solarion-journal-areas.json",Areas.class).areas();
    static final List<String> LOCATIONS=new ArrayList<>(MATCHES.keySet());
    static { LOCATIONS.addAll(List.of("vanilla","other")); }
    static String of(String id){
        if(id.startsWith("minecraft:"))return "vanilla";
        if(!id.startsWith("solarion:"))return "other";
        String path=id.substring("solarion:".length());
        for(var entry:MATCHES.entrySet())for(var pattern:entry.getValue()){
            if(pattern.equals(path) || pattern.endsWith("*") && path.startsWith(pattern.substring(0,pattern.length()-1))
                    || pattern.startsWith("*") && path.endsWith(pattern.substring(1)))return entry.getKey();
        }
        return "other";
    }
    static String normalize(String name){
        return Normalizer.normalize(name,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("\\s+","");
    }
}
