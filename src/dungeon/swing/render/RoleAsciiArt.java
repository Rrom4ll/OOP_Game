package dungeon.swing.render;

/** Original role silhouettes. Recoil/lunge/depth use the same continuous sprite pipeline. */
final class RoleAsciiArt {
    private RoleAsciiArt() {}
    private static AsciiArt.Sprite sprite(String... rows) {
        String[] masks = new String[rows.length];
        for (int y=0;y<rows.length;y++) {
            StringBuilder mask=new StringBuilder();
            int first=0,last=rows[y].length()-1;
            while(first<=last&&rows[y].charAt(first)==' ')first++;
            while(last>=first&&rows[y].charAt(last)==' ')last--;
            for(int x=0;x<rows[y].length();x++) {
                char c=rows[y].charAt(x);
                mask.append(c==' '?(x>first&&x<last?'K':' '):c=='@'?'E':c=='#'||c=='='?'M':c=='.'?'S':'O');
            }
            masks[y]=mask.toString();
        }
        return new AsciiArt.Sprite(rows,masks);
    }
    static final AsciiArt.Sprite ARCHER=sprite(
            "         ____             ",
            "      __/....\\__          ",
            "     /...@..@...\\      /) ",
            "    <|....__....|>    //| ",
            "     \\..vvvv../     // | ",
            "      \\______/     //  | ",
            "     __|....|___  //   | ",
            "    /..|====|...\\//    | ",
            "   /...|....|.../)===>  | ",
            "  /....|....|..//      | ",
            " /..../|####|_//       | ",
            " \\___/ |####|//        | ",
            "        |====|\\        | ",
            "        /....\\ \\       | ",
            "       /../\\..\\ \\      | ",
            "      /../  \\..\\ \\     | ",
            "      |..|  |..|  \\    | ",
            "      |__|  |__|   \\   | ",
            "    __|__|  |__|__  \\  | ",
            "   |_____|  |_____|  \\ | ");
    static final AsciiArt.Sprite MAGE=sprite(
            "           /\\           ",
            "          /..\\       *  ",
            "         /....\\    .(@).",
            "        /______\\     |  ",
            "       /| @  @ |\\    |  ",
            "       ||  __  ||    |  ",
            "       |\\____//|    |  ",
            "     __|../\\..|__   |  ",
            "    /...//..\\....\\  |  ",
            "   /...//....\\....\\_|  ",
            "  /...//..()..\\....(=) ",
            " (___//........\\___/|  ",
            "    //..........\\   |  ",
            "   //....../\\....\\  |  ",
            "  //......//\\.....\\ |  ",
            " //......//..\\.....\\|  ",
            "//______//____\\_____\\ ");
    static final AsciiArt.Sprite BRUTE=sprite(
            "          _________          ",
            "       __/.........\\__       ",
            "     _/..| @   @ |....\\_     ",
            "    /....|..___..|......\\    ",
            "   /.....\\/vvv\\/.......\\   ",
            "  /____...|_____|...._____\\  ",
            " /.....\\__|...|___/.......\\ ",
            "|........\\|###|/.........| ",
            "|....|....|#####|....|....| ",
            "|....|....|#####|....|....| ",
            "|____|____|#####|____|____| ",
            "  (__)    |=====|    (__)   ",
            "   |      /.....\\     |    ",
            " __|__   /../ \\..\\  __|__  ",
            "|#####| /../   \\..\\|#####| ",
            "|#####| |..|   |..| |#####| ",
            "|_____| |..|   |..| |_____| ",
            "      __|__|   |__|__       ",
            "     |_____|   |_____|      ");
    static final AsciiArt.Sprite VENOM=sprite(
            "          __     __          ",
            "     ____/..\\___/..\\____     ",
            "   _/......@.....@......\\_   ",
            " _/....___....v....___....\\_ ",
            "<_____/   \\_______/   \\_____>",
            " /  /\\   /.......\\   /\\  \\ ",
            "/__/  /\\_/.........\\_/  \\__\\",
            "     /  /\\_________/\\  \\    ",
            " ___/  /             \\  \\___ ",
            "<_____/               \\_____>");
    static final AsciiArt.Sprite WARDEN=sprite(
            "          _________          ",
            "        _/.........\\_        ",
            "       /...|=====|...\\       ",
            "       |...| @@@ |...|       ",
            "  _____\\___|=====|___/_____  ",
            " /.......\\_|.....|_/.......\\ ",
            "/..####....\\|#####|/....####..\\",
            "|..####.../.|#####|.\\...####..|",
            "\\___________/|#####|\\___________/",
            "  |.....|  /.........\\  |.....|  ",
            "  |.....| /...|###|...\\ |.....|  ",
            "  |.....| |...|###|...| |.....|  ",
            "  |_____| |...|###|...| |_____|  ",
            "     |=====|....|###|....|=====|   ",
            "     |.....|....|===|....|.....|   ",
            "      \\___/  /..../ \\....\\ \\___/    ",
            "        __/..../   \\....\\__        ",
            "       |#######|   |#######|       ",
            "       |_______|   |_______|       ");
    static AsciiArt.Sprite select(String name, AsciiArt.Sprite fallback) {
        if(name==null)return fallback;
        if(name.contains("Archer"))return ARCHER;
        if(name.contains("Mage"))return MAGE;
        if(name.contains("Brute"))return BRUTE;
        if(name.contains("Warden"))return WARDEN;
        if(name.contains("Crawler"))return VENOM;
        return fallback;
    }
    static String variant(String name, boolean elite) {
        return name!=null&&name.contains("Mage")?"mage":name!=null&&name.contains("Crawler")?"venom":elite?"goblin_elite":"goblin";
    }
}
