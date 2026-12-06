package dungeon.world;

import java.util.Locale;

/** Reversible eight-character run IDs. First character is a letter; avoids numeric CLI ambiguity. */
public final class SeedCode {
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    public static final long SPACE = 24L * (1L << 35);
    private SeedCode() {}
    /** Legacy integer inputs are reduced into the same finite, reproducible code domain. */
    public static long normalize(long seed) { return Math.floorMod(seed, SPACE); }
    public static String encode(long seed) {
        long value = normalize(seed);
        char[] code = new char[8];
        for (int i=7;i>0;i--) { code[i]=ALPHABET.charAt((int)(value & 31)); value >>>= 5; }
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
        if (code.length()!=8) throw new IllegalArgumentException("Seed needs 8 letters/digits, for example K7MP4X9R");
        long value=0;
        for(int i=0;i<8;i++) {
            int digit=ALPHABET.indexOf(code.charAt(i));
            if(digit<0 || i==0&&digit>=24) throw new IllegalArgumentException("Invalid seed code: use A-Z except I/O and digits 2-9; begin with a letter");
            value=(value<<5)|digit;
        }
        return value;
    }
}
