package dungeon.world;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** Disjoint replay namespaces keep old maps and codes stable, even for leading A's. */
public final class SeedCode {
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    public static final long LEGACY_SPACE = 24L << 35;
    public static final long SPACE = LEGACY_SPACE + (24L << 55);
    private SeedCode() {}
    public static long randomSeed() {
        return ThreadLocalRandom.current().nextLong(LEGACY_SPACE, SPACE);
    }

    public static long normalize(long seed) { return Math.floorMod(seed, SPACE); }
    public static String encode(long seed) {
        long value = normalize(seed);
        char[] code = new char[value < LEGACY_SPACE ? 8 : 12];
        if (value >= LEGACY_SPACE) value -= LEGACY_SPACE;
        for (int i=code.length-1;i>0;i--) { code[i]=ALPHABET.charAt((int)(value & 31)); value >>>= 5; }
        code[0]=ALPHABET.charAt((int)value);
        return new String(code);
    }
    public static long parse(String raw) {
        if (raw == null) throw new IllegalArgumentException("Seed code is required");
        String code = raw.trim().toUpperCase(Locale.ROOT);
        if (code.matches("[+-]?[0-9]+")) {
            try { return normalize(Long.parseLong(code)); }
            catch(NumberFormatException e) { throw new IllegalArgumentException("Seed integer is out of range", e); }
        }
        if (code.length()!=8 && code.length()!=12)
            throw new IllegalArgumentException("Enter a 12-character seed or an old 8-character code.");
        long value=0;
        for(int i=0;i<code.length();i++) {
            int digit=ALPHABET.indexOf(code.charAt(i));
            if(digit<0 || i==0&&digit>=24) throw new IllegalArgumentException("Invalid seed code: use A-Z except I/O and digits 2-9; begin with a letter");
            value=(value<<5)|digit;
        }
        return code.length()==8 ? value : LEGACY_SPACE + value;
    }
}
