package dungeon.swing.render;

/**
 * Original printable-ASCII sprites with paired semantic color masks.
 * Includes standard (24-row) and high-detail close-up (34-row) goblin art
 * to avoid nearest-neighbor character doubling in adjacent combat,
 * plus crisp native-scale foreground sword slash and unarmed strike frames.
 *
 * Mask legend:
 *   ' ' = transparent
 *   'K' = opaque dark interior (occludes background walls behind silhouette)
 *   'O' = bright outline / silhouette edge
 *   'B' = primary body fill
 *   'S' = shaded / secondary fill
 *   'L' = leather / ragged wrap
 *   'E' = glowing eyes
 *   'T' = bone / teeth / claws
 *   'M' = metal / blade
 *   'H' = bright specular highlight / spark
 *   'W' = wood / haft / cork
 *   'G' = gold / warm accent
 *   'R' = crimson potion liquid
 *   'C' = cool cyan accent / slash trail
 */
final class AsciiArt {
    private AsciiArt() {
    }

    static final class Sprite {
        final String[] glyphs;
        final String[] masks;
        final int width;
        final int height;

        Sprite(String[] glyphs, String[] masks) {
            if (glyphs.length != masks.length) {
                throw new IllegalArgumentException("Glyph/mask height mismatch");
            }
            int maxW = 0;
            for (int i = 0; i < glyphs.length; i++) {
                maxW = Math.max(maxW, Math.max(glyphs[i].length(), masks[i].length()));
            }
            this.width = maxW;
            this.height = glyphs.length;
            this.glyphs = new String[height];
            this.masks = new String[height];
            for (int i = 0; i < height; i++) {
                this.glyphs[i] = padRight(glyphs[i], maxW);
                this.masks[i] = padRight(masks[i], maxW);
            }
        }

        private static String padRight(String s, int w) {
            if (s.length() >= w) {
                return s;
            }
            StringBuilder sb = new StringBuilder(w);
            sb.append(s);
            while (sb.length() < w) {
                sb.append(' ');
            }
            return sb.toString();
        }
    }

    // -------------------------------------------------------------------------
    // GOBLIN - MID / FAR LOD (36 x 24)
    // Sculptural sage-olive body shading, pointed ears, fiery eyes, notched cleaver
    // -------------------------------------------------------------------------
    static final Sprite FUSION_TABLE = new Sprite(
            new String[] {
                    "           +          ",
                    "          /O/         ",
                    "      .--/===/--.     ",
                    "     / ^   +   ^ /   ",
                    "    /___.__.______/  ",
                    "    |=============|  ",
                    "    | ||       || |  ",
                    "      ||       ||    ",
                    "     /__>     <__/   "
            },
            new String[] {
                    "           E          ",
                    "          GEG         ",
                    "      GGGGGGGGGGG     ",
                    "     G G   E   G G   ",
                    "    MMMMMMMMMMMMMMM  ",
                    "    MGGGGGGGGGGGGGM  ",
                    "    M MM       MM M  ",
                    "      MM       MM    ",
                    "     MMMM     MMMM   "
            });

    static final Sprite MERCHANT_STALL = new Sprite(
            new String[] {
                    "     ___/=======/___     ",
                    "    / $ $ $ $ $ $ $ /    ",
                    "    +---------------+    ",
                    "    |    .----.     |    ",
                    "    |    |o  o|     |    ",
                    "    |  __'----'__   |    ",
                    "    | (o)      [#]  |    ",
                    "    +===============+    ",
                    "    |  TRADE GOODS  |    ",
                    "    +---------------+    ",
                    "    ||             ||    "
            },
            new String[] {
                    "     GGGGGGGGGGGGGGG     ",
                    "    GGGGGGGGGGGGGGGGG    ",
                    "    MMMMMMMMMMMMMMMMM    ",
                    "    M    MMMMMM     M    ",
                    "    M    ME  EM     M    ",
                    "    M  MMMGGGGGMM   M    ",
                    "    M GGG      GGG  M    ",
                    "    GGGGGGGGGGGGGGGGG    ",
                    "    M  GGGGGGGGGGG  M    ",
                    "    MMMMMMMMMMMMMMMMM    ",
                    "    MM             MM    "
            });

    static final Sprite GOBLIN_IDLE_A = new Sprite(
        new String[] {
            "                                /\\  ",
            "                               /||  ",
            "   |\\         ._____.         /|:|  ",
            "   |:\\__    .'::___::'.    __/||:|  ",
            "    \\__:\\__/::.'   '.::\\__/::/||:|  ",
            "       \\___::/ _   _ \\::___/ |/:||  ",
            "           \\| (@) (@) |/     |/:||  ",
            "            |:::/_\\:::|      |/:||  ",
            "            \\::/vvv\\::/      |/:||  ",
            "             \\:\\^^^/:/       |===|  ",
            "          ___/'.___.'\\___   _|_W_|_ ",
            "       .-'::/::\\:::/::\\::'-'  |#|   ",
            "      /::.-'\\===\\_/===/'-.    |#|   ",
            "     /::/::::|::/#/::|::::\\___/o\\   ",
            "    /::/:::::|:/###\\:|:::::\\___/    ",
            "   /::/      |:\\###/:|              ",
            "  <==/       |===[=]=|              ",
            "  /|\\        /::/:\\::\\              ",
            "  ' '       /::/   \\::\\             ",
            "           /::/     \\::\\            ",
            "          /__/       \\__\\           ",
            "          |::|       |::|           ",
            "         _|__|       |__|_          ",
            "        /____|       |____\\         "
        },
        new String[] {
            "                                OH  ",
            "                               OMH  ",
            "   OO         OOOOOOO         OMSH  ",
            "   OBOOO    OOBBOOOBBOO    OOMMMSH  ",
            "    OOOBOOOBOOBBKKKBBBOOBOOBOOMMSH  ",
            "       OOOOBOBKOBKOBKOBBOOOO OMSSH  ",
            "           OOKHEHKHEHKO      OMSSH  ",
            "            OBBBOTOBBBO      OMSSH  ",
            "            OBBOTTTTOBO      OMSSH  ",
            "             OBOTTTTOBO      OGGGO  ",
            "          OOOBOBOOOBOBOOO   OOWWWOO ",
            "       OOOBOBBBOBBBOBBBOOOOBO OWO   ",
            "      OBBOOOBLLLLLLLLLOBOOB   OWO   ",
            "     OBOBSSSSOLLMLMLLOSKKKBOOOOOO   ",
            "    OBOBSSSSSOLMMMMMLOSKKKKBOOOO    ",
            "   OBOB      OLMMMMMLO              ",
            "  OTTO       LLLLGLLLL              ",
            "  TTT        OBOBKOBOB              ",
            "  T T       OBOBKKKOBOB             ",
            "           OBOBKKKKKOBOB            ",
            "          OSSOKKKKKKKOSSO           ",
            "          OSSO       OSSO           ",
            "         OSSSO       OSSSO          ",
            "        OOTSSO       OSSTOO         "
        }
    );

    static final Sprite GOBLIN_IDLE_B = new Sprite(
        new String[] {
            "                                    ",
            "                                /\\  ",
            "   |\\         ._____.          /||  ",
            "   |:\\__    .'::___::'.    ___/|:|  ",
            "    \\__:\\__/::.'   '.::\\__/::/||:|  ",
            "       \\___::/ _   _ \\::___/ |/:||  ",
            "           \\| (*) (*) |/     |/:||  ",
            "            |:::/_\\:::|      |/:||  ",
            "            \\::/vvv\\::/      |/:||  ",
            "             \\:\\^^^/:/       |===|  ",
            "         ____/'.___.'\\____  _|_W_|_ ",
            "      .-':::|:::\\:/:::|:::'-' |#|   ",
            "     /::.-'\\====\\_/===='-.    |#|   ",
            "    /::/::::|:::/#\\:::|:::.___/o\\   ",
            "   /::/:::::|::/###\\::|::::\\___/    ",
            "  /::/      |::\\###/::|             ",
            " <==/       |===[=]=|               ",
            " /|\\        /::/:\\::\\               ",
            " ' '       /::/   \\::\\              ",
            "          /::/     \\::\\             ",
            "         /__/       \\__\\            ",
            "         |::|       |::|            ",
            "        _|__|       |__|_           ",
            "       /____|       |____\\          "
        },
        new String[] {
            "                                    ",
            "                                OH  ",
            "   OO         OOOOOOO          OMH  ",
            "   OBOOO    OOBBOOOBBOO    OOOMMSH  ",
            "    OOOBOOOBOOBBKKKBBBOOBOOBOOMMSH  ",
            "       OOOOBOBKOBKOBKOBBOOOO OMSSH  ",
            "           OOKHEHKHEHKO      OMSSH  ",
            "            OBBBOTOBBBO      OMSSH  ",
            "            OBBOTTTTOBO      OMSSH  ",
            "             OBOTTTTOBO      OGGGO  ",
            "         OOOOBOBOOOBOBOOOO  OOWWWOO ",
            "      OOOBBBOBBBOBOBBBOBBBOOO OWO   ",
            "     OBBOOOBLLLLLLLLLLOBOOB   OWO   ",
            "    OBOBSSSSOKLLMLMLLOKSKKBOOOOOO   ",
            "   OBOBSSSSSOKLMMMMMLOKSKKKBOOOO    ",
            "  OBOB      OKLMMMMMLOK             ",
            " OTTO       LLLLGLLLL               ",
            " TTT        OBOBKOBOB               ",
            " T T       OBOBKKKOBOB              ",
            "          OBOBKKKKKOBOB             ",
            "         OSSOKKKKKKKOSSO            ",
            "         OSSO       OSSO            ",
            "        OSSSO       OSSSO           ",
            "       OOTSSO       OSSTOO          "
        }
    );

    static final Sprite GOBLIN_LUNGE = new Sprite(
        new String[] {
            "             /\\                     ",
            "            /||\\                    ",
            "    |\\     /|:||\\  ._____.    /|    ",
            "    |:\\___/||:|||.'::___::'./:|     ",
            "     \\___/ ||:|||/::'   '::\\/__/    ",
            "         \\ |/:|||::\\@   @/::/       ",
            "          \\|/:|||:::\\/_\\/::|        ",
            "           |====|::/VVVVV\\:|        ",
            "          _|_W__|::\\^^^^^/:|        ",
            "        .'::|#|::'-.\\___/.'\\___     ",
            "       /::::|#|:::\\::\\:/::\\::::'-.  ",
            "      /::::/o\\:::::\\==Y===/:::::::\\ ",
            "     /:::::\\_/:::::|:/#\\:|::::\\:::\\ ",
            "    /              |/###\\|     \\:::\\",
            "   *               |\\###/|      \\==>",
            "  / \\              |=[=]=|       /|\\",
            "                   /:/ \\:\\       ' '",
            "                  /:/   \\:\\         ",
            "                 /:/     \\:\\        ",
            "                /_/       \\_\\       ",
            "               /:/         \\:\\      ",
            "              |:|           |:|     ",
            "             /___|         |___\\    ",
            "                                    "
        },
        new String[] {
            "             OH                     ",
            "            OMMH                    ",
            "    OO     OMSMMH  OOOOOOO    OO    ",
            "    OBOOOOMMSMMMHOBBBOOOBBOOOBO     ",
            "     OOOOMKMSMMMHOOBKKKKKBBBOOO     ",
            "         OKOMSSHOBBHEKKKHEBBO       ",
            "          OOMSSHOBBBOTOTOBBO        ",
            "           OGGGGOOOTTTTTTTO         ",
            "          OOWWWOO OBTTTTTOBO        ",
            "        OOBBOWOBOOOBOOOOOBOBOOO     ",
            "       OBBBBOWOBBBOBKOKOKOBBBBBBOO  ",
            "      OBBBBOOOSSSSSOLLGLLOSBBBBBBBO ",
            "     OBBBBBOOOSSSSSOLMMMLOSBBBOBBBO ",
            "    OB             OLMMMMLO    OBBBO",
            "   H               OLMMMMLO     OTTO",
            "  H H              LLLGLLL       TTT",
            "                   OBOKOBO       T T",
            "                  OBOKKKOBO         ",
            "                 OBOKKKKKOBO        ",
            "                OSSOKKKKKOSSO       ",
            "               OSSOKKKKKKKOSSO      ",
            "              OSSOKKKKKKKKKOSSO     ",
            "             OOTSO         OSTOO    ",
            "                                    "
        }
    );

    static final Sprite GOBLIN_RECOIL = new Sprite(
        new String[] {
            "      *                             ",
            "       \\  |\\       ._____.   /|     ",
            "        \\ |:\\_   .':::::::'.:/|  /\\ ",
            "          \\__:\\_/::>     <::\\_/ /|| ",
            "             \\__:::\\  ^  /::__/ ||| ",
            "                |:::|###|:::|   |:| ",
            "                \\:::\\___/:::/   |:| ",
            "             ____'._______.'___ |=| ",
            "          .-':::/::\\:::::/::\\::'|W| ",
            "         /::.-'\\====\\___/===='-_|#| ",
            "        /::/::::|:::/###\\:::|   \\o/ ",
            "       <==/     |:::\\###/:::|       ",
            "       /|\\      |====[=]====|       ",
            "               /:::/     \\:::\\      ",
            "              /:::/       \\:::\\     ",
            "             /___/         \\___\\    ",
            "             |::|           |::|    ",
            "            _|__|           |__|_   ",
            "           /____|           |____\\  ",
            "                                    ",
            "                                    ",
            "                                    ",
            "                                    ",
            "                                    "
        },
        new String[] {
            "      H                             ",
            "       H  OO       OOOOOOO   OO     ",
            "        H OBOO   OOBBBBBBBBOOBO  OH ",
            "          OOOBOOBBBHKKKKKHBBBOO OMH ",
            "             OOOBBBOKOTOKOBBBOO OMH ",
            "                OBBBOTTTTOBBO   OSH ",
            "                OBBBOBOOOBBBO   OSH ",
            "             OOOOOOBOOOOOBBOOOO OGO ",
            "          OOOBOOBBBOBBBBBOBBBOOOOWO ",
            "         OBBOOOBLLLLLLLLLLLLBOOOOWO ",
            "        OBOBSSSSOBBLMMMMMLBBO   OOO ",
            "       OTTO     OBBLMMMMMLBBO       ",
            "       TTT      LLLLLGLLLLLL        ",
            "               OBOBKKKKKKOBOB       ",
            "              OBOBKKKKKKKKOBOB      ",
            "             OSSOOKKKKKKKKKOSSO     ",
            "             OSSOKKKKKKKKKKKOSSO    ",
            "            OSSSO           OSSSO   ",
            "           OOTSSO           OSSTOO  ",
            "                                    ",
            "                                    ",
            "                                    ",
            "                                    ",
            "                                    "
        }
    );

    // -------------------------------------------------------------------------
    // GOBLIN - CANONICAL UNIFIED HIGH-DETAIL ART (48 x 31)
    // All four poses share the exact same 48x31 physical bounding box (top=0, feet=30)
    // so idle breathing, recoil, lunge, and continuous approach scaling never jump.
    // -------------------------------------------------------------------------
    static final Sprite GOBLIN_CLOSE_IDLE = new Sprite(
        new String[] {
            "                                           /\\   ",
            "                                          /||   ",
            "    |\\             ._________.           /|:|   ",
            "    |:\\___      .-':::_____:::'-.    ___/||:|   ",
            "    \\::___\\___.'::::.'     '.::::'./::: /||:|   ",
            "     \\____::::\\::::/  _   _  \\::::/___/ |/:||   ",
            "          \\____\\::|  (@) (@)  |::/      |/:||   ",
            "               \\::|   '---'   |::|      |/:||   ",
            "                |::\\   /_\\   /::|       |/:||   ",
            "                \\:::\\ /vvv\\ /:::/       |/:||   ",
            "                 \\:::\\\\^^^//:::/        |===|   ",
            "                  '-.::'---'::.-'      _|_W_|_  ",
            "             ____---'\\:::::::/'---____'  |#|    ",
            "         .-':::::/::::\\:::::/::::\\::::'-.|#|    ",
            "       .':::/:::/::\\===\\___/===/::\\::::::\\#|    ",
            "      /::::/:::/::::|:::/#\\:::|::::\\_____/o\\    ",
            "     /::::/:::/     |::/###\\::|     \\_____/     ",
            "    /::::/:::/      |:/#####\\:|                 ",
            "   /::::/:::/       |:\\#####/:|                 ",
            "  <====/:::/        |::\\###/::|                 ",
            "  /|\\  \\__/         |====[=]===|                ",
            "  ' '               /::::/:\\::::\\               ",
            "                   /::::/   \\::::\\              ",
            "                  /::::/     \\::::\\             ",
            "                 /::::/       \\::::\\            ",
            "                /____/         \\____\\           ",
            "                |::::|         |::::|           ",
            "                |::::|         |::::|           ",
            "                |::::|         |::::|           ",
            "               _|____|         |____|_          ",
            "              /______|         |______\\         "
        },
        new String[] {
            "                                           OH   ",
            "                                          OMH   ",
            "    OO             OOOOOOOOOOO           OMSH   ",
            "    OBOOOO      OOOBBBOOOOOBBBOOO    OOOMMMSH   ",
            "    OBBOOOBOOOBBBBBOKKKKKKKOBBBBBOOBBBBOOMMSH   ",
            "     OOOOOBBBBOBBBOKKOBKKKOBKKOBBBBOOOO OMSSH   ",
            "          OOOOOOBBOKKHEHKKHEHKKOBO      OMSSH   ",
            "               OBBOKKKOOOOOKKKOBBO      OMSSH   ",
            "                OBBOKKKOTOKKKOBBO       OMSSH   ",
            "                OBBBOKOTTTTOKOBBO       OMSSH   ",
            "                 OBBBOOTTTTOOBBO        OGGGO   ",
            "                  OOOBBOOOOBBOOO       OOWWWOO  ",
            "             OOOOOOOOBOBBBBBOBOOOOOOOOO  OWO    ",
            "         OOOBBBBBOBBBBOBBBBBOBBBBBOBBBBOOWO     ",
            "       OOBBBOBBBOBBOLLLLLLLLLLLOBBBBBBBBBOWO    ",
            "      OBBBBOBBBBSSSSOBBLMLMLBBOSSSSBOOOOOOOO    ",
            "     OBBBBOBBB      OBLMMMMMLBO     OOOOOOO     ",
            "    OBBBBOBBB       OLMMMMMMMLO                 ",
            "   OBBBBOBBB        OLMMMMMMMLO                 ",
            "  OTTTTOBBB         OBLMMMMMLBO                 ",
            "  TTT  OOO          LLLLLGLLLLLL                ",
            "  T T               OBBBBOBOBBBBO               ",
            "                   OBBBBOKKKOBBBBO              ",
            "                  OBBBBOKKKKKOBBBBO             ",
            "                 OBBBBOKKKKKKKOBBBBO            ",
            "                OSSSSOKKKKKKKKKOSSSSO           ",
            "                OSSSSO         OSSSSO           ",
            "                OSSSSO         OSSSSO           ",
            "                OSSSSO         OSSSSO           ",
            "               OSSSSSO         OSSSSSO          ",
            "              OOOTSSSO         OSSTOOO          "
        }
    );

    // Subtle breathing frame matching the exact 48x31 bounding box of GOBLIN_CLOSE_IDLE
    static final Sprite GOBLIN_CLOSE_IDLE_B = new Sprite(
        new String[] {
            "                                           /\\   ",
            "                                          /||   ",
            "    |\\             ._________.           /|:|   ",
            "    |:\\___      .-':::_____:::'-.    ___/||:|   ",
            "    \\::___\\___.'::::.'     '.::::'./::: /||:|   ",
            "     \\____::::\\::::/  _   _  \\::::/___/ |/:||   ",
            "          \\____\\::|  (*) (*)  |::/      |/:||   ",
            "               \\::|   '---'   |::|      |/:||   ",
            "                |::\\   /_\\   /::|       |/:||   ",
            "                \\:::\\ /vvv\\ /:::/       |/:||   ",
            "                 \\:::\\\\^^^//:::/        |===|   ",
            "                  '-.::'---'::.-'      _|_W_|_  ",
            "            _____---'\\:::::::/'---_____' |#|    ",
            "        .-'::::::/::::\\:::::/::::\\:::::'-|#|    ",
            "       .':::/:::/::\\====\\_/====/::\\::::::\\#|    ",
            "      /::::/:::/::::|:::/#\\:::|::::\\_____/o\\    ",
            "     /::::/:::/     |::/###\\::|     \\_____/     ",
            "    /::::/:::/      |:/#####\\:|                 ",
            "   /::::/:::/       |:\\#####/:|                 ",
            "  <====/:::/        |::\\###/::|                 ",
            "  /|\\  \\__/         |====[=]===|                ",
            "  ' '               /::::/:\\::::\\               ",
            "                   /::::/   \\::::\\              ",
            "                  /::::/     \\::::\\             ",
            "                 /::::/       \\::::\\            ",
            "                /____/         \\____\\           ",
            "                |::::|         |::::|           ",
            "                |::::|         |::::|           ",
            "                |::::|         |::::|           ",
            "               _|____|         |____|_          ",
            "              /______|         |______\\         "
        },
        new String[] {
            "                                           OH   ",
            "                                          OMH   ",
            "    OO             OOOOOOOOOOO           OMSH   ",
            "    OBOOOO      OOOBBBOOOOOBBBOOO    OOOMMMSH   ",
            "    OBBOOOBOOOBBBBBOKKKKKKKOBBBBBOOBBBBOOMMSH   ",
            "     OOOOOBBBBOBBBOKKOBKKKOBKKOBBBBOOOO OMSSH   ",
            "          OOOOOOBBOKKHEHKKHEHKKOBO      OMSSH   ",
            "               OBBOKKKOOOOOKKKOBBO      OMSSH   ",
            "                OBBOKKKOTOKKKOBBO       OMSSH   ",
            "                OBBBOKOTTTTOKOBBO       OMSSH   ",
            "                 OBBBOOTTTTOOBBO        OGGGO   ",
            "                  OOOBBOOOOBBOOO       OOWWWOO  ",
            "            OOOOOOOOOBOBBBBBOBOOOOOOOOOO OWO    ",
            "        OOOBBBBBBOBBBBOBBBBBOBBBBBOBBBBBOOWO    ",
            "       OOBBBOBBBOBBOLLLLLLLLLLLOBBBBBBBBBOWO    ",
            "      OBBBBOBBBBSSSSOBBLMLMLBBOSSSSBOOOOOOOO    ",
            "     OBBBBOBBB      OBLMMMMMLBO     OOOOOOO     ",
            "    OBBBBOBBB       OLMMMMMMMLO                 ",
            "   OBBBBOBBB        OLMMMMMMMLO                 ",
            "  OTTTTOBBB         OBLMMMMMLBO                 ",
            "  TTT  OOO          LLLLLGLLLLLL                ",
            "  T T               OBBBBOBOBBBBO               ",
            "                   OBBBBOKKKOBBBBO              ",
            "                  OBBBBOKKKKKOBBBBO             ",
            "                 OBBBBOKKKKKKKOBBBBO            ",
            "                OSSSSOKKKKKKKKKOSSSSO           ",
            "                OSSSSO         OSSSSO           ",
            "                OSSSSO         OSSSSO           ",
            "                OSSSSO         OSSSSO           ",
            "               OSSSSSO         OSSSSSO          ",
            "              OOOTSSSO         OSSTOOO          "
        }
    );

    static final Sprite GOBLIN_CLOSE_RECOIL = new Sprite(
        new String[] {
            "        *                                       ",
            "         \\   |\\         ._________.      /|     ",
            "          \\  |:\\__   .-':::::::::::'-.  /:| /\\  ",
            "            \\::___\\_/::::>       <::::\\/_/ /||  ",
            "             \\____:::::::\\   ^   /::::::/  |:|  ",
            "                  \\::|::::\\_____/::::|::|  |:|  ",
            "                   |::\\:::|#####|:::/::|   |:|  ",
            "                   |:::\\::\\_____/::/:::|   |:|  ",
            "                   \\::::'._______.'::::/   |=|  ",
            "                ____'---'\\:::::::/'---'____|W|  ",
            "            .-':::::/:::::\\:::::/:::::\\::::|#|  ",
            "          .':::/:::/::\\====\\___/====/::\\___|#|  ",
            "         /::::/:::/::::|:::/###\\:::|::::\\__/o\\  ",
            "        /::::/:::/     |::/#####\\::|     \\___/  ",
            "       /::::/:::/      |:/#######\\:|            ",
            "      /::::/:::/       |:\\#######/:|            ",
            "     <====/:::/        |::\\#####/::|            ",
            "     /|\\  \\__/         |=====[=]====|           ",
            "     ' '               /::::/:\\:::::\\           ",
            "                      /::::/   \\:::::\\          ",
            "                     /::::/     \\:::::\\         ",
            "                    /::::/       \\:::::\\        ",
            "                   /::::/         \\:::::\\       ",
            "                  /____/           \\_____\\      ",
            "                  |::::|           |:::::|      ",
            "                  |::::|           |:::::|      ",
            "                  |::::|           |:::::|      ",
            "                  |::::|           |:::::|      ",
            "                  |::::|           |:::::|      ",
            "                 _|____|           |_____|_     ",
            "                /______|           |_______\\    "
        },
        new String[] {
            "        H                                       ",
            "         H   OO         OOOOOOOOOOO      OO     ",
            "          H  OBOOO   OOOBBBBBBBBBBBOOO  OBO OH  ",
            "            OBBOOOBOOBBBBHKKKKKKKHBBBBOOBO OMH  ",
            "             OOOOOBBBBBBBOKKKTKKKOBBBBBBO  OSH  ",
            "                  OBBOKBBBOKOOOOKBBBOKBBO  OSH  ",
            "                   OBBOKBBOTTTTTOBBOKBBO   OSH  ",
            "                   OBBBOKBBOOOOOBBOKBBBO   OSH  ",
            "                   OBBBBOOOOOOOOOOOBBBBO   OGO  ",
            "                OOOOOOOOOBOBBBBBOBOOOOOOOOOOWO  ",
            "            OOOBBBBBOBBBBBOBBBBBOBBBBBOBBBBOWO  ",
            "          OOBBBOBBBOBBOLLLLLLLLLLLLOBBBBOOOOWO  ",
            "         OBBBBOBBBBSSSSOBBLMMMMMLBBOSSSSBOOOOO  ",
            "        OBBBBOBBB      OBLMMMMMMMLBO     OOOOO  ",
            "       OBBBBOBBB       OLMMMMMMMMMLO            ",
            "      OBBBBOBBB        OLMMMMMMMMMLO            ",
            "     OTTTTOBBB         OBLMMMMMMMLBO            ",
            "     TTT  OOO          LLLLLLGLLLLLLL           ",
            "     T T               OBBBBOBOBBBBBO           ",
            "                      OBBBBOKKKOBBBBBO          ",
            "                     OBBBBOKKKKKOBBBBBO         ",
            "                    OBBBBOKKKKKKKOBBBBBO        ",
            "                   OBBBBOKKKKKKKKKOBBBBBO       ",
            "                  OSSSSOKKKKKKKKKKKOSSSSSO      ",
            "                  OSSSSO           OSSSSSO      ",
            "                  OSSSSO           OSSSSSO      ",
            "                  OSSSSO           OSSSSSO      ",
            "                  OSSSSO           OSSSSSO      ",
            "                  OSSSSO           OSSSSSO      ",
            "                 OSSSSSO           OSSSSSSO     ",
            "                OOOTSSSO           OSSSSTOOO    "
        }
    );

    static final Sprite GOBLIN_CLOSE_LUNGE = new Sprite(
        new String[] {
            "                 /\\                             ",
            "                /||\\                            ",
            "      |\\       /|:||\\   ._________.      /|     ",
            "      |:\\_____/||:|||.-':::_____:::'-.  /:|     ",
            "       \\_____/ ||:|||::::.'     '.::::\\/__/     ",
            "            \\  |/:|||:::\\@       @/:::/         ",
            "             \\ |/:|||::::\\  /_\\  /:::|          ",
            "              \\|/:|||::::/VVVVVVV\\:::|          ",
            "               |====|::::\\^^^^^^^/:::|          ",
            "              _|_W__|::'-.\\_____/.-'\\___        ",
            "           .-':::|#|::::::\\:::\\:/:::\\::::'-.    ",
            "         .'::::::|#|:::::::\\===Y===/::::::::\\   ",
            "        /:::::::/o\\::::::::|::/#\\::|::::\\::::\\  ",
            "       /::::::::\\_/::::::::|:/###\\:|     \\::::\\ ",
            "      /::/                 |/#####\\|      \\::::\\",
            "     /::/                  |\\#####/|       \\===>",
            "    *                      |::\\#/::|        /|\\ ",
            "   / \\                     |===[=]=|        ' ' ",
            "                          /::/:\\:::\\            ",
            "                         /::/   \\:::\\           ",
            "                        /::/     \\:::\\          ",
            "                       /::/       \\:::\\         ",
            "                      /::/         \\:::\\        ",
            "                     /__/           \\___\\       ",
            "                     |::|           |:::|       ",
            "                     |::|           |:::|       ",
            "                     |::|           |:::|       ",
            "                     |::|           |:::|       ",
            "                     |::|           |:::|       ",
            "                    _|__|           |___|_      ",
            "                   /____|           |_____\\     "
        },
        new String[] {
            "                 OH                             ",
            "                OMMH                            ",
            "      OO       OMSMMH   OOOOOOOOOOO      OO     ",
            "      OBOOOOOOMMSMMMHOOOBBBOOOOOBBBOOO  OBO     ",
            "       OOOOOOMKMSMMMHBBBBOKKKKKKKOBBBBOOOO      ",
            "            OKKMMSSHOBBBBHEKKKKKKHEBBBO         ",
            "             OKOMSSHOBBBBOKKOTOKKOBBBO          ",
            "              OOMSSHOBBBOTTTTTTTTTOBBO          ",
            "               OGGGGOOBBOTTTTTTTTTOBBO          ",
            "              OOWWWOOOBBOOOOOOOOOOBOOOOO        ",
            "           OOOBBBOWOBBBBBBOBBBOBOBBBOBBBBBBO    ",
            "         OOBBBBBBOWOBBBBBBBLLLLGLLLLBBBBBBBBBO  ",
            "        OBBBBBBBOOOSSSSSSSSOLMMLMMLOBBBBOBBBBBO ",
            "       OBBBBBBBBOOOSSSSSSSSOLMMMMMLO     OBBBBBO",
            "      OBBO                 OLMMMMMMLO     OBBBBO",
            "     OBBO                  OLMMMMMMLO      OTTTO",
            "    H                      OBBLMLBBBO       TTT ",
            "   H H                     LLLLGLLLL        T T ",
            "                          OBBOBOBBBBO           ",
            "                         OBBOKKKOBBBBO          ",
            "                        OBBOKKKKKOBBBBO         ",
            "                       OBBOKKKKKKKOBBBBO        ",
            "                      OBBOKKKKKKKKKOBBBBO       ",
            "                     OSSOKKKKKKKKKKKOSSSO       ",
            "                     OSSO           OSSSO       ",
            "                     OSSO           OSSSO       ",
            "                     OSSO           OSSSO       ",
            "                     OSSO           OSSSO       ",
            "                     OSSO           OSSSO       ",
            "                    OSSSO           OSSSSO      ",
            "                   OOTSSO           OSSSTOO     "
        }
    );

    // Clear telegraph windup pose (exact 48x31 bounding box): cleaver raised overhead with warning sparks.
    static final Sprite GOBLIN_CLOSE_WINDUP = new Sprite(
        new String[] {
            "            *        /\\  !  *                   ",
            "             \\      /||\\   /                    ",
            "    |\\        \\    /|:||\\       /|              ",
            "    |:\\___     \\  /||:|||   ___/:|              ",
            "    \\::___\\___  \\ |/:|||| ./::::/               ",
            "     \\____::::\\  \\|===||//:::::/                ",
            "          \\____\\.-|__W_|-.::::/                 ",
            "             .-':::_____:::'-.                  ",
            "           .'::::.'     '.::::'.                ",
            "          /:::::/  \\   /  \\:::::\\               ",
            "         |:::::|  (@) (@)  |:::::|              ",
            "         |:::::|   '---'   |:::::|              ",
            "          \\:::::\\   /_\\   /:::::/               ",
            "           \\:::::\\ /VVV\\ /:::::/                ",
            "            '-.:::\\\\^^^//:::.-'                 ",
            "          ____---'\\:::::::/'---____             ",
            "      .-':::::/::::\\:::::/::::\\::::'-.          ",
            "    .':::/:::/::\\===\\___/===/::\\::::::'.        ",
            "   /::::/:::/::::|:::/#\\:::|::::\\:::\\:::\\       ",
            "  <====/:::/     |::/###\\::|     \\:::\\===>      ",
            "  /|\\  \\__/      |:/#####\\:|      \\__/ /|\\      ",
            "  ' '            |:\\#####/:|           ' '      ",
            "                 |::\\###/::|                    ",
            "                 |====[=]===|                   ",
            "                 /::::/:\\::::\\                  ",
            "                /::::/   \\::::\\                 ",
            "               /____/     \\____\\                ",
            "               |::::|     |::::|                ",
            "               |::::|     |::::|                ",
            "              _|____|     |____|_               ",
            "             /______|     |______\\              "
        },
        new String[] {
            "            H        OH  H  H                   ",
            "             H      OMMH   H                    ",
            "    OO        H    OMSMMH       OO              ",
            "    OBOOOO     H  OMMSMMH   OOOOBO              ",
            "    OBBOOOBOOO  H OMSSHMM OBBBBBO               ",
            "     OOOOOBBBBO  HOGGGGOOOBBBBO                 ",
            "          OOOOOOOWOOWWWOOBBBBO                  ",
            "             OOOBBBOOOOOBBBOOO                  ",
            "           OOBBBBOKKKKKKKOBBBBOO                ",
            "          OBBBBOKKKOKKKOKKKOBBBBO               ",
            "         OBBBBOKKHEHKKHEHKKOBBBBO               ",
            "         OBBBBOKKKOOOOOKKKOBBBBBO               ",
            "          OBBBBOKKKOTOKKKOBBBBBO                ",
            "           OBBBBOKOTTTTOKOBBBBO                 ",
            "            OOOBBBOOTTTTOOBBOO                  ",
            "          OOOOOOOOBOBBBBBOBOOOOOOOO             ",
            "      OOOBBBBBOBBBBOBBBBBOBBBBBOBBBBOO          ",
            "    OOBBBOBBBOBBOLLLLLLLLLLLOBBBBBBBBBOO        ",
            "   OBBBBOBBBBSSSSOBBLMLMLBBOSSSSBOBBBOBBO       ",
            "  OTTTTOBBB      OBLMMMMMLBO     OBBBOTTTTO     ",
            "  TTT  OOO       OLMMMMMMMLO      OOO  TTT      ",
            "  T T            OLMMMMMMMLO           T T      ",
            "                 OBLMMMMMLBO                    ",
            "                 LLLLLGLLLLLL                   ",
            "                 OBBBBOBOBBBBO                  ",
            "                OBBBBOKKKOBBBBO                 ",
            "               OSSSSOKKKKKOSSSSO                ",
            "               OSSSSO     OSSSSO                ",
            "               OSSSSO     OSSSSO                ",
            "              OSSSSSO     OSSSSSO               ",
            "             OOOTSSSO     OSSTOOO               "
        }
    );

    // -------------------------------------------------------------------------
    // FLOOR ITEMS
    // -------------------------------------------------------------------------

    static final Sprite KEY = new Sprite(
        new String[] {
            "       .------.       ",
            "     .'  .--.  '.     ",
            "    /   /    \\   \\    ",
            "   |   |  <>  |   |   ",
            "    \\   \\    /   /    ",
            "     '.  '--'  .'     ",
            "       '-.||.-'       ",
            "         |::|         ",
            "         |::|         ",
            "         |::|____     ",
            "         |::|___ \\    ",
            "         |::|  /__|   ",
            "         |::|____     ",
            "         |______|     "
        },
        new String[] {
            "       OOHHHHOO       ",
            "     OOGGOOOOGGOO     ",
            "    OGGOKKKKKKOGGO    ",
            "   OGGOKKKHHKKKOGGO   ",
            "    OGSOKKKKKKOGGO    ",
            "     OOGSOOOOGGOO     ",
            "       OOGGGOOO       ",
            "         OGHO         ",
            "         OGHO         ",
            "         OGHOOOOO     ",
            "         OGHGGGHHO    ",
            "         OGHO  OSSO   ",
            "         OGHOOOOO     ",
            "         OOGGGHHO     "
        }
    );

    static final Sprite POTION = new Sprite(
        new String[] {
            "       .____.       ",
            "       |####|       ",
            "       |____|       ",
            "        |  |        ",
            "       _|  |_       ",
            "     .' /  \\ '.     ",
            "    /  /    \\  \\    ",
            "   |  '~~~~~~'  |   ",
            "   |  /::::::\\  |   ",
            "   | |:::+::::| |   ",
            "   | |::::::::| |   ",
            "    \\ \\::::::/ /    ",
            "     '.\\____/.'     ",
            "       '----'       ",
            "                    "
        },
        new String[] {
            "       WWWWWW       ",
            "       WWWWWW       ",
            "       WWWWWW       ",
            "        OKKO        ",
            "       OOKKOO       ",
            "     OOKHKKOKOO     ",
            "    OKKHKKKKKOSO    ",
            "   OKKHGGGGGGKKSO   ",
            "   OKKGRRRRRRKKSO   ",
            "   OKKRRRRHRRRKSO   ",
            "   OKKRRRRRRSSKSO   ",
            "    OKKRRRRSSKSO    ",
            "     OOKSSSSKOO     ",
            "       OOOOOO       ",
            "                    "
        }
    );

    static final Sprite ARMOR = new Sprite(
        new String[] {
            "    .____.      .____.    ",
            "  .' /##\\ '.  .' /##\\ '.  ",
            " /  /####\\  \\/  /####\\  \\ ",
            "|  |######\\____/######|  |",
            " \\  \\___  / :: \\  ___/  / ",
            "  '----' |  ::  | '----'  ",
            "         | /::\\ |         ",
            "         | |::| |         ",
            "         | |::| |         ",
            "         |=[==]=|         ",
            "         |/    \\|         ",
            "        /|  ||  |\\        ",
            "       / |  ||  | \\       ",
            "      |__|__||__|__|      ",
            "       \\____/\\____/       ",
            "                          "
        },
        new String[] {
            "    OOOOOO      OOOOOO    ",
            "  OOBBBBBBOO  OOBBBBBBOO  ",
            " OBOBBBBBBOOOOOOBBBBBBOOO ",
            "OBOBBBBBBBHOOOHBBBBBBBOSSO",
            " OSOBBBBOOOBMMBOOBBBBOSSO ",
            "  OOOOOO OBKMMKBO OOOOOO  ",
            "         OBOMMOBO         ",
            "         OBOMMOBO         ",
            "         OBBMMBBO         ",
            "         OMGGGGMO         ",
            "         OBKKKKBO         ",
            "        OBBKOOKBBO        ",
            "       OBBKKOOKKBBO       ",
            "      OSSOOHOOHOSOO       ",
            "       OOOOO  OOOOO       ",
            "                          "
        }
    );

    static final Sprite SWORD_PICKUP = new Sprite(
        new String[] {
            "          /\\          ",
            "         /||\\         ",
            "         |/:|         ",
            "         |/:|         ",
            "         |/:|         ",
            "         |/:|         ",
            "         |/:|         ",
            "         |/:|         ",
            "         |/:|         ",
            "         |/:|         ",
            "     ____|/:|____     ",
            "    <=====[+]====>    ",
            "         |##|         ",
            "         |##|         ",
            "         |##|         ",
            "        /====\\        ",
            "        \\____/        ",
            "      ..------..      "
        },
        new String[] {
            "          OH          ",
            "         OMMH         ",
            "         OHSO         ",
            "         OHSO         ",
            "         OHSO         ",
            "         OHSO         ",
            "         OHSO         ",
            "         OHSO         ",
            "         OHSO         ",
            "         OHSO         ",
            "     GGGGGHSHGGGGG    ",
            "    GGGGGGHHGGGGGG    ",
            "         OWWO         ",
            "         OWWO         ",
            "         OWWO         ",
            "        OGGGGO        ",
            "        OGGGGO        ",
            "      SSOOOOOOSS      "
        }
    );

    static final Sprite STAIRS = new Sprite(
        new String[] {
            "         .----------------.         ",
            "       .'  ______________  '.       ",
            "     .'  .'  __________  '.  '.     ",
            "    /  .'  .'  ______  '.  '.  \\    ",
            "   |  /   /  .'      '.  \\   \\  |   ",
            "   | |   |  /   ~~~~   \\  |   | |   ",
            "   | |   | |   .----.   | |   | |   ",
            "   | |   | |  /______\\  | |   | |   ",
            "   | |   | | /________\\ | |   | |   ",
            "   | |   | |/__________\\| |   | |   ",
            "   | |   | /____________\\ |   | |   ",
            "   | |   |/______________\\|   | |   ",
            "   | |   /________________\\   | |   ",
            "   | |  /__________________\\  | |   ",
            "   | | /____________________\\ | |   ",
            "   | |/______________________\\| |   ",
            "   | /________________________\\ |   ",
            "   |/__________________________\\|   ",
            "  ./____________________________\\.  ",
            "  |==============================|  ",
            " /________________________________\\ ",
            "                                    "
        },
        new String[] {
            "         OOOOOOOOOOOOOOOOOO         ",
            "       OOBBOOOOOOOOOOOOOOBBOO       ",
            "     OOBBOOBBOOOOOOOOOOBBOOBBOO     ",
            "    OBBOOBBOOBBOOOOOOBBOOBBOOBBO    ",
            "   OBBOKKOBBOKKCCCCCCKKOBBOKKOBBO   ",
            "   OBOKKKOBOKKKCHHHHCKKKOBOKKKOBO   ",
            "   OBOKKKOBOKKKCCCCCCKKKOBOKKKOBO   ",
            "   OBOKKKOBOKKCHHHHHHCKKOBOKKKOBO   ",
            "   OBOKKKOBOKCCCCCCCCCCKOBOKKKOBO   ",
            "   OBOKKKOBOCHHHHHHHHHHCOBOKKKOBO   ",
            "   OBOKKKOBKCCCCCCCCCCCCKBOKKKOBO   ",
            "   OBOKKKOBCHHHHHHHHHHHHCOOKKKOBO   ",
            "   OBOKKKOBBBBBBBBBBBBBBBOKKKKOBO   ",
            "   OBOKKKOSSSSSSSSSSSSSSSSOKKKOBO   ",
            "   OBOKKKOBBBBBBBBBBBBBBBBOKKKOBO   ",
            "   OBOKKOOSSSSSSSSSSSSSSSSOOKKOBO   ",
            "   OBOKKOBBBBBBBBBBBBBBBBBBOKKOBO   ",
            "   OBOKOOSSSSSSSSSSSSSSSSSSOOKOBO   ",
            "  OOBKOOBBBBBBBBBBBBBBBBBBBBOOBBOO  ",
            "  OOOOOOOOOOOOOOOOOOOOOOOOOOOOOOOO  ",
            " OOBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBOO ",
            "                                    "
        }
    );

    // -------------------------------------------------------------------------
    // WORLD CHESTS (Neutral identical closed chest; clearly empty open chest)
    // -------------------------------------------------------------------------

    static final Sprite CHEST_CLOSED = new Sprite(
        new String[] {
            "     .------------------.   ",
            "   .'==|==============|=='. ",
            "  /::::|::::::::::::::|::::\\",
            " |=====|==============|=====|",
            " |:::::|::::.[==].::::|:::::|",
            " |=====|====| () |====|=====|",
            " |:::::|::::|____|::::|:::::|",
            " |:::::|::::::::::::::|:::::|",
            " |=====|==============|=====|",
            " |:::::|::::::::::::::|:::::|",
            " |:::::|::::::::::::::|:::::|",
            " |_____|______________|_____|",
            "  \\========================/",
            "   '----------------------' "
        },
        new String[] {
            "     OOOOOOOOOOOOOOOOOOOO   ",
            "   OOMMOMMMMMMMMMMMMMMOMMOO ",
            "  OWWWWMSSSSSSSSSSSSSSMWWWWO",
            " OMMMMMOMMMMMMMMMMMMMMOMMMMMO",
            " OWWWWWMSSSSOGGGGOSSSSMWWWWWO",
            " OMMMMMOMMMOGKHHKGOMMMOMMMMMO",
            " OWWWWWMSSSSOGGGGOSSSSMWWWWWO",
            " OWWWWWMSSSSSSSSSSSSSSMWWWWWO",
            " OMMMMMOMMMMMMMMMMMMMMOMMMMMO",
            " OSSSSSMSSSSSSSSSSSSSSMSSSSO",
            " OSSSSSMSSSSSSSSSSSSSSMSSSSO",
            " OOOOOOMOOOOOOOOOOOOOOMOOOOO",
            "  OMMMMMMMMMMMMMMMMMMMMMMMO ",
            "   OOOOOOOOOOOOOOOOOOOOOOOO "
        }
    );

    static final Sprite CHEST_OPEN = new Sprite(
        new String[] {
            "   .----------------------. ",
            "  /  ____________________  \\",
            " |  |::::::::::::::::::::|  |",
            " |  |____________________|  |",
            " |==========================|",
            " |  \\____________________/  |",
            " |   |                  |   |",
            " |===|==================|===|",
            " |:::|::::::.____.::::::|:::|",
            " |:::|::::::|    |::::::|:::|",
            " |===|==================|===|",
            " |:::|::::::::::::::::::|:::|",
            " |:::|::::::::::::::::::|:::|",
            " |___|__________________|___|",
            "  \\========================/",
            "   '----------------------' "
        },
        new String[] {
            "   OOOOOOOOOOOOOOOOOOOOOOOO ",
            "  OWWOOOOOOOOOOOOOOOOOOOOWWO",
            " OWWOKKKKKKKKKKKKKKKKKKKKOWWO",
            " OWWOKKKKKKKKKKKKKKKKKKKKOWWO",
            " OMMMMMMMMMMMMMMMMMMMMMMMMMMO",
            " OWWOKKKKKKKKKKKKKKKKKKKKOWWO",
            " OWWOKKKKKKKKKKKKKKKKKKKKOWWO",
            " OMMMOMMMMMMMMMMMMMMMMMMOMMMO",
            " OWWWMSSSSSSOOOOOOSSSSSSMWWWO",
            " OWWWMSSSSSSOKKKKOSSSSSSMWWWO",
            " OMMMOMMMMMMMMMMMMMMMMMMOMMMO",
            " OSSSSMSSSSSSSSSSSSSSSSSMSSSO",
            " OSSSSMSSSSSSSSSSSSSSSSSMSSSO",
            " OOOOOMOOOOOOOOOOOOOOOOOMOOOO",
            "  OMMMMMMMMMMMMMMMMMMMMMMMO ",
            "   OOOOOOOOOOOOOOOOOOOOOOOO "
        }
    );

    // -------------------------------------------------------------------------
    // FOREGROUND EQUIPPED SWORD (Native-scale crisp ASCII, 24-28 rows tall)
    // Rendered 1:1 on normal/large viewports so crossguard & edges never double!
    // -------------------------------------------------------------------------

    static final Sprite SWORD_IDLE = new Sprite(
        new String[] {
            "               /\\             ",
            "              /||\\            ",
            "             //||\\\\           ",
            "            ///||\\\\\\          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "            ||/::\\||          ",
            "     _______||/::\\||_______   ",
            "    <=========[++]=========>  ",
            "     '-------\\####/-------'   ",
            "             |####|           ",
            "            /|####|\\          ",
            "           / |####| \\         ",
            "          |  |####|  |        ",
            "          |  /====\\  |        "
        },
        new String[] {
            "               OH             ",
            "              OHMO            ",
            "             OHHMSO           ",
            "            OHHHMSSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "            OHHSSMSO          ",
            "     GGGGGGGHHSSMSGGGGGGGGG   ",
            "    GGGGGGGGGGGHHGGGGGGGGGGG  ",
            "     GGGGGGGGOWWWOGGGGGGGGG   ",
            "             OWWWWO           ",
            "            OOWWWWOO          ",
            "           OBOWWWWOBO         ",
            "          OBKOWWWWOKBO        ",
            "          OBKOGGGGOKBO        "
        }
    );

    static final Sprite SWORD_WINDUP = new Sprite(
        new String[] {
            "                          /\\  ",
            "                        //||  ",
            "                       ///||  ",
            "                     ///::||  ",
            "                    ///::/||  ",
            "                  ///::://    ",
            "                 ///::://     ",
            "               ///::://       ",
            "              ///::://        ",
            "            ///::://          ",
            "           ///::://           ",
            "         ///::://             ",
            "        ///::://              ",
            "      ///::://                ",
            "     ///::://                 ",
            "    \\\\\\::://  __              ",
            "      \\\\\\====/ /              ",
            "     __\\ [++] /               ",
            "    / / /####\\                ",
            "    --'/####/                 ",
            "      /####/                  ",
            "     /####/                   ",
            "    /====/                    "
        },
        new String[] {
            "                          OH  ",
            "                        OHMO  ",
            "                       OHHMO  ",
            "                     OHHSSMO  ",
            "                    OHHSSMSO  ",
            "                  OHHSSMSO    ",
            "                 OHHSSMSO     ",
            "               OHHSSMSO       ",
            "              OHHSSMSO        ",
            "            OHHSSMSO          ",
            "           OHHSSMSO           ",
            "         OHHSSMSO             ",
            "        OHHSSMSO              ",
            "      OHHSSMSO                ",
            "     OHHSSMSO                 ",
            "    GGGGSSMSO GG              ",
            "      GGGGGGGGG               ",
            "     GGGGHHHHG                ",
            "    GGGOWWWWG                 ",
            "    GGGOWWWG                  ",
            "      OWWWG                   ",
            "     OWWWG                    ",
            "    OGGGG                     "
        }
    );

    // Crisp wide sweeping slash arc with dark silhouette backing and bright motion crescent
    static final Sprite SWORD_SLASH_MID = new Sprite(
        new String[] {
            "                                                  ..---'''  ",
            "                                            ..---'   ..--'  ",
            "                                      ..---'     ..-'       ",
            "         /\\                     ..---'       ..-'           ",
            "       //||\\              ..---'         ..-'   *           ",
            "      ///::\\\\       ..---'           ..-'                   ",
            "      \\\\\\::::\\\\ .--'             ..-'                       ",
            "        \\\\\\::::\\\\            ..-'                           ",
            "          \\\\\\::::\\\\      ..-'    *                          ",
            "            \\\\\\::::\\\\..-'                                   ",
            "              \\\\\\::::\\\\                                     ",
            "                \\\\\\::::\\\\                                   ",
            "                  \\\\\\::::\\\\                                 ",
            "                    \\\\\\::::\\\\                               ",
            "                      \\\\\\::::\\\\                             ",
            "                        \\\\\\::::\\\\                           ",
            "                          \\\\\\::::\\\\                         ",
            "                            \\\\\\::::\\\\                       ",
            "                           __\\\\\\::::\\\\__                    ",
            "                          /=====[++]=====\\                  ",
            "                               \\####\\                       ",
            "                                \\####\\                      ",
            "                                 \\####\\                     ",
            "                                  \\====\\                    "
        },
        new String[] {
            "                                                  CCCCCCCC  ",
            "                                            CCCCCC   CCCCC  ",
            "                                      CCCCCC     CCCC       ",
            "        KOHK                    CCCCCC       CCCC           ",
            "      KOHHMOK             CCCCCC         CCCC   H           ",
            "     KOHHSSMOK      CCCCCC           CCCC                   ",
            "     KOHHHSSMOKCCCC             CCCC                       ",
            "       KOHHSSMOK           CCCC                           ",
            "         KOHHSSMOK     CCCC    H                          ",
            "           KOHHSSMOHHHH                                   ",
            "             KOHHSSMOK                                    ",
            "               KOHHSSMOK                                  ",
            "                 KOHHSSMOK                                ",
            "                   KOHHSSMOK                              ",
            "                     KOHHSSMOK                            ",
            "                       KOHHSSMOK                          ",
            "                         KOHHSSMOK                        ",
            "                           KOHHSSMOK                      ",
            "                          KGGGOHHSSMOGGGGK                   ",
            "                         KGGGGGGHHHHGGGGGGK                 ",
            "                              KOWWWWOK                      ",
            "                               KOWWWWOK                     ",
            "                                KOWWWWOK                    ",
            "                                 KOGGGGOK                   "
        }
    );

    static final Sprite SWORD_SLASH_END = new Sprite(
        new String[] {
            "           *        .        *                        ",
            "             \\     /       .'                         ",
            "         *    \\   /     .-'                           ",
            "               \\ /    .'                              ",
            "                *   .'                                ",
            "                  .'                                  ",
            "                .'                                    ",
            "      ________.'                                      ",
            "     <////////=========-------.......                 ",
            "      \\\\\\\\\\\\\\\\:::::::::==============-------.....     ",
            "          '''''''''''''::::::::::::::==============---",
            "                                    \\\\\\::::::::=====\\ ",
            "                                     __\\\\\\=====[++]=> ",
            "                                    /====='   \\####\\  ",
            "                                               \\####\\ ",
            "                                                \\====\\"
        },
        new String[] {
            "           H        H        H                        ",
            "             C     C       CC                         ",
            "         H    C   C     CCC                           ",
            "               C C    CC                              ",
            "                H   CC                                ",
            "                  CC                                  ",
            "                CC                                    ",
            "      OOOOOOOOCC                                      ",
            "     OHHHHHHHHMMMMMMMMMCCCCCCC                        ",
            "      OHHHHHHHSSSSSSSSSMMMMMMMMMMMMMMCCCCCCC          ",
            "          SSSSSSSSSSSSSMMMMMMMMMMMMMMHHHHHHHHHHHHHHCCC",
            "                                    OHHSSSSSSSSMMMMMO ",
            "                                     GGOHHGGGGGGHHGGG ",
            "                                    GGGGGGG   OWWWWO  ",
            "                                               OWWWWO ",
            "                                                OGGGGO"
        }
    );

    // -------------------------------------------------------------------------
    // FOREGROUND UNARMED STRIKE (Native-scale crisp fist + impact shockburst)
    // -------------------------------------------------------------------------

    static final Sprite UNARMED_WINDUP = new Sprite(
        new String[] {
            "        .---------.       ",
            "      .' / | | | \\ '.     ",
            "     |  |  | | |  |  |    ",
            "     |  \\__|_|_|__/  |    ",
            "     |    _______    |    ",
            "      \\   \\_____/   /     ",
            "       '.         .'      ",
            "         |       |        ",
            "        /|_______|\\       ",
            "       / |:::::::| \\      ",
            "      /  |:::::::|  \\     ",
            "     /   |:::::::|   \\    "
        },
        new String[] {
            "        OOOOOOOOOOO       ",
            "      OOBOBOBOBOBOBOO     ",
            "     OBOBBBOBOBOBBBOBO    ",
            "     OBOBOOOOOOOOOOOBO    ",
            "     OBBBBBOOOOOOBBBBO    ",
            "      OBBBBOOOOOOBBBO     ",
            "       OOBBBBBBBBBOO      ",
            "         OBBBBBBBO        ",
            "        OSOOOOOOOSO       ",
            "       OSOSSSOSSSOSO      ",
            "      OSOSSSOSSSSSOSO     ",
            "     OSOSSSOSSSSSSSOSO    "
        }
    );

    static final Sprite UNARMED_STRIKE = new Sprite(
        new String[] {
            "         *       |       *            ",
            "          \\      |      /             ",
            "      *    '-.   |   .-'              ",
            "              \\  *  /                 ",
            "    ---===*    .===.                  ",
            "             .'/_|_\\'.                ",
            "        .-' / /_|_|_\\ \\               ",
            "       *    | \\_____/ |               ",
            "             \\   ==  / \\              ",
            "              '.___.'   \\             ",
            "                 \\:::::::\\            ",
            "                  \\:::::::\\           ",
            "                   \\#######\\          ",
            "                    \\#######\\         ",
            "                     \\:::::::\\        "
        },
        new String[] {
            "         H       H       H            ",
            "          G      G      G             ",
            "      H    GGG   G   GGG              ",
            "              G  H  G                 ",
            "    GGGGGGH   KOOOOOK                 ",
            "            KOOBOBOBOOK               ",
            "        GGGKOOBOBOBOBOOK              ",
            "       H   KOOBOOOOOBOOK              ",
            "            KOOBBGGBOOKOK             ",
            "             KOOOOOOK  KOK            ",
            "                KOSSSSSSOK            ",
            "                 KOSSSSSSOK           ",
            "                  KOSSSSSSOK          ",
            "                   KOSSSSSSOK         ",
            "                    KOSSSSSSOK        "
        }
    );
}
