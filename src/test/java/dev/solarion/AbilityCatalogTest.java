package dev.solarion;

import com.google.gson.JsonObject;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static dev.solarion.AbilityCatalog.*;

public class AbilityCatalogTest {
    private final JsonObject ja=FormDefinitions.read("/assets/solarion/lang/ja_jp.json",JsonObject.class);

    private void check(String name) {
        List<String> absent=missing(name,DATA.abilities().get(name),ja::has);
        assertTrue(name+" missing "+absent,absent.isEmpty());
    }

    @Test public void registeredProfilesHaveLocalizedInformation() {
        for(var entry:DATA.items().entrySet()){
            var item=entry.getValue();
            assertTrue(entry.getKey(),ja.has(item.role()));
            assertTrue(entry.getKey(),ja.has(item.hint()));
            if(item.skills()!=null)for(var skill:item.skills()){
                assertEquals(skill.name(),List.of(),missingBasic(skill,ja::has));
                check(skill.name());
            }
        }
        for(var ability:Ability.values())check("ability.solarion."+ability.id());
        for(var book:SpellBook.BOOKS.values()){
            if(book.normal()!=null)check(spellKey(book.normal()));
            for(var spell:book.skills())check(spellKey(spell));
        }
        for(var key:DATA.abilities().keySet())check(key);
    }

    @Test public void normalAndSelectableSkillsAreCovered(){
        for(String file:List.of("star","noble-blood","shrine-fox","queens-rose")){
            var spec=FormDefinitions.read("/solarion-"+file+"-form.json",FormDefinitions.Spec.class);
            assertTrue(spec.label(),ja.has(spec.label()));
            if(spec.normal()!=null)check(spec.normal().label());
            for(var skill:spec.skills())check(skill.label());
        }
    }

    @Test public void missingFieldsAreReported(){
        var incomplete=new Detail("desc",null,"extra","bad");
        assertEquals(List.of("name","target","effect","metric"),missing("missing",incomplete,"desc"::equals));
    }
}
