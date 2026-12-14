package dungeon.swing.render;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Item identity is stable across rarity, item level, translation and display name. */
final class ItemArtCatalog {
    private static final Map<String, AsciiArt.Sprite> ART = load();
    static final AsciiArt.Sprite NOCKED_BOW = loadSprite("held_nocked_bow");

    private ItemArtCatalog() {}
    static Set<String> ids() { return ART.keySet(); }
    static AsciiArt.Sprite get(String id) {
        // Missing art is a content error: never silently show a sword for an axe again.
        AsciiArt.Sprite sprite=ART.get(id);
        if(sprite==null) throw new IllegalArgumentException("No item art registered for " + id);
        return sprite;
    }
    static String variant(String id) { return "item:"+id; }
    private static Map<String, AsciiArt.Sprite> load() {
        Map<String, AsciiArt.Sprite> result=new LinkedHashMap<>();
        for(String id:List.of("equip_iron_sword","equip_dagger","equip_spear","equip_axe","equip_staff",
                "equip_cloth","equip_leather_armor","equip_plate","potion_healing","potion_mana",
                "antidote","bomb","key_copper","key_silver","key_iron","equip_revolver","equip_sniper_rifle","round","dart",
                "equip_short_bow","equip_crossbow","arrow","bolt","equip_scout_leathers","equip_bulwark_mail")) {
            result.put(id, loadSprite(id));
        }
        for (var kind : dungeon.item.Accessory.Kind.values()) result.put(kind.id(), loadSprite(kind.id()));
        return Collections.unmodifiableMap(result);
    }

    private static AsciiArt.Sprite loadSprite(String id) {
        try(InputStream stream=ItemArtCatalog.class.getResourceAsStream("/art/items/"+id+".txt")) {
            if(stream==null) throw new IOException("Missing resource " + id);
            String[] rows=new String(stream.readAllBytes(),StandardCharsets.US_ASCII).stripTrailing().split("\\R");
            String[] masks=new String[rows.length];
            boolean archery = id.equals("equip_short_bow") || id.equals("equip_crossbow") || id.equals("held_nocked_bow");
            for(int y=0;y<rows.length;y++) {
                String row=rows[y]; char[] mask=new char[row.length()]; Arrays.fill(mask,' ');
                int first=0,last=row.length()-1;
                while(first<row.length() && row.charAt(first)==' ') first++;
                while(last>=0 && row.charAt(last)==' ') last--;
                for(int x=first;x<=last;x++) mask[x]=switch(row.charAt(x)) {
                    case '~' -> archery ? ' ' : 'O'; // Open space between a limb and the bowstring.
                    case ' ' -> 'K'; case '#' -> 'M'; case '=' ,'+' -> 'G';
                    case '%' -> (id.equals("equip_leather_armor") || id.equals("equip_scout_leathers")) ? 'L' : 'W';
                    case ':' -> id.startsWith("potion") || id.equals("antidote") ? 'R' : 'L';
                    case '.' -> 'S'; case '*','@' -> 'H'; default -> 'O';
                };
                masks[y]=new String(mask);
                if (archery) rows[y]=row.replace('~', ' ');
            }
            return new AsciiArt.Sprite(rows,masks);
        } catch(IOException e) { throw new ExceptionInInitializerError(e); }
    }
}
