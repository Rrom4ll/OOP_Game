package dungeon.swing.render;

import java.awt.Color;

/**
 * Cohesive dungeon rendering palette:
 * warm-gray stonework fading into dim slate/indigo depth,
 * warm amber environmental sconce highlights, and distinct
 * semantic accents for combat, healing, EXP, keys, and stairs.
 */
final class ScenePalette {
    private ScenePalette() {
    }

    static final int BG_RGB = 0x07080C;
    static final Color BG_COLOR = new Color(BG_RGB);

    // Semantic UI/effect colors
    static final Color HP_RED = new Color(0xE2, 0x42, 0x46);
    static final Color HP_TRACK = new Color(0x28, 0x13, 0x18);
    static final Color HP_BORDER = new Color(0x7C, 0x67, 0x6B);
    static final Color WINDUP_BORDER = new Color(0xFF, 0x7A, 0x36);
    static final Color WINDUP_BADGE_BG = new Color(0x46, 0x16, 0x10, 232);
    static final Color WINDUP_TEXT = new Color(0xFF, 0xD0, 0x68);
    static final Color GUARD_TEXT = new Color(0xB8, 0xCE, 0xE8);
    static final Color ELITE_BORDER = new Color(0xF8, 0xC6, 0x4A);
    static final Color ELITE_TEXT = new Color(0xFF, 0xD8, 0x6E);
    static final Color LABEL_BG = new Color(10, 11, 17, 212);
    static final Color LABEL_TEXT = new Color(0xF2, 0xEC, 0xE1);
    static final Color LABEL_SUBTEXT = new Color(0xCC, 0xC4, 0xB8);
    static final Color HURT_VIGNETTE = new Color(0xC8, 0x22, 0x28);

    // Distance-quantized wall palettes (16 depth steps from near=0 to far=15)
    static final int DEPTH_LEVELS = 16;

    // Warm stone facing N/S (lit primary face)
    static final int[] WALL_NS_EDGE = new int[DEPTH_LEVELS];
    static final int[] WALL_NS_FACE = new int[DEPTH_LEVELS];
    static final int[] WALL_NS_DIM = new int[DEPTH_LEVELS];

    // Cooler stone facing E/W (architectural side contrast)
    static final int[] WALL_EW_EDGE = new int[DEPTH_LEVELS];
    static final int[] WALL_EW_FACE = new int[DEPTH_LEVELS];
    static final int[] WALL_EW_DIM = new int[DEPTH_LEVELS];

    // Crisp corner edge highlight at depth discontinuities
    static final int[] WALL_CORNER = new int[DEPTH_LEVELS];

    // Warm amber torchlit tint for stonework near wall sconces
    static final int[] WALL_TORCH_EDGE = new int[DEPTH_LEVELS];
    static final int[] WALL_TORCH_FACE = new int[DEPTH_LEVELS];
    static final int[] WALL_TORCH_DIM = new int[DEPTH_LEVELS];

    static final int[] GROVE_BARK = new int[DEPTH_LEVELS];
    static final int[] GROVE_BARK_LIGHT = new int[DEPTH_LEVELS];
    static final int[] GROVE_LEAF = new int[DEPTH_LEVELS];
    static final int[] GROVE_LEAF_LIGHT = new int[DEPTH_LEVELS];
    static final int[] GROVE_GROUND = new int[DEPTH_LEVELS];

    // Stone planes carry the perspective even between glyphs.
    static final int[] WALL_NS_PLANE = new int[DEPTH_LEVELS];
    static final int[] WALL_EW_PLANE = new int[DEPTH_LEVELS];
    static final int[] WALL_TORCH_PLANE = new int[DEPTH_LEVELS];
    static final int[] FLOOR_PLANE = new int[DEPTH_LEVELS];
    static final int[] FLOOR_JOINT = new int[DEPTH_LEVELS];
    static final int[] CEIL_PLANE = new int[DEPTH_LEVELS];
    static final int[] GROVE_CANOPY = new int[DEPTH_LEVELS];
    static final int[] GROVE_WALL = new int[DEPTH_LEVELS];
    static final int[] GROVE_WOOD = new int[DEPTH_LEVELS];

    // Floor & ceiling depth ramps
    static final int[] FLOOR_EDGE = new int[DEPTH_LEVELS];
    static final int[] FLOOR_FILL = new int[DEPTH_LEVELS];
    static final int[] LAVA_BG = new int[DEPTH_LEVELS];
    static final int[] LAVA_CRUST = new int[DEPTH_LEVELS];
    static final int[] LAVA_RIFT = new int[DEPTH_LEVELS];
    static final int[] FIRE_WARNING_BG = new int[DEPTH_LEVELS];
    static final int[] FIRE_WARNING_EDGE = new int[DEPTH_LEVELS];
    static final int[] CEIL_EDGE = new int[DEPTH_LEVELS];
    static final int[] CEIL_FILL = new int[DEPTH_LEVELS];

    // Door materials (frame, wood/panel, band, lock)
    static final int[] DOOR_FRAME = new int[DEPTH_LEVELS];
    static final int[] DOOR_COPPER_WOOD = new int[DEPTH_LEVELS];
    static final int[] DOOR_COPPER_TRIM = new int[DEPTH_LEVELS];
    static final int[] DOOR_COPPER_LOCK = new int[DEPTH_LEVELS];

    static final int[] DOOR_SILVER_WOOD = new int[DEPTH_LEVELS];
    static final int[] DOOR_SILVER_TRIM = new int[DEPTH_LEVELS];
    static final int[] DOOR_SILVER_LOCK = new int[DEPTH_LEVELS];

    static final int[] DOOR_IRON_WOOD = new int[DEPTH_LEVELS];
    static final int[] DOOR_IRON_TRIM = new int[DEPTH_LEVELS];
    static final int[] DOOR_IRON_LOCK = new int[DEPTH_LEVELS];

    // Torch flame colors
    static final int TORCH_CORE = 0xFFF4B8;
    static final int TORCH_MID = 0xFAA83E;
    static final int TORCH_OUTER = 0xD46228;
    static final int TORCH_IRON = 0x76727C;

    static {
        int fogR = 20, fogG = 24, fogB = 40;
        int darkR = 11, darkG = 13, darkB = 22;

        for (int i = 0; i < DEPTH_LEVELS; i++) {
            double t = i / (double) (DEPTH_LEVELS - 1);
            double coolT = Math.pow(t, 0.72);
            double fadeT = Math.pow(t, 1.12);

            // N/S warm-gray stone (clearly legible nearby, cooling into slate/indigo)
            WALL_NS_EDGE[i] = blendDepth(204, 194, 178, 86, 94, 124, darkR, darkG, darkB, coolT, fadeT);
            WALL_NS_FACE[i] = blendDepth(152, 144, 134, 62, 68, 94, darkR, darkG, darkB, coolT, fadeT);
            WALL_NS_DIM[i] = blendDepth(104, 99, 96, 42, 47, 68, darkR, darkG, darkB, coolT, fadeT);

            // E/W cooler shadow stone (distinct side-wall separation)
            WALL_EW_EDGE[i] = blendDepth(164, 158, 152, 68, 75, 102, darkR, darkG, darkB, coolT, fadeT);
            WALL_EW_FACE[i] = blendDepth(118, 114, 112, 48, 54, 78, darkR, darkG, darkB, coolT, fadeT);
            WALL_EW_DIM[i] = blendDepth(78, 76, 82, 32, 36, 54, darkR, darkG, darkB, coolT, fadeT);

            // Corner architectural ridge
            WALL_CORNER[i] = blendDepth(224, 214, 198, 98, 108, 140, fogR, fogG, fogB, coolT, fadeT);

            // Torchlit stone (warm amber environmental light pools)
            WALL_TORCH_EDGE[i] = blendDepth(244, 194, 124, 128, 92, 72, darkR, darkG, darkB, coolT, fadeT);
            WALL_TORCH_FACE[i] = blendDepth(194, 142, 88, 90, 66, 58, darkR, darkG, darkB, coolT, fadeT);
            WALL_TORCH_DIM[i] = blendDepth(132, 94, 64, 58, 44, 46, darkR, darkG, darkB, coolT, fadeT);

            WALL_NS_PLANE[i] = lerpRgb(0x302B2C, BG_RGB, fadeT);
            WALL_EW_PLANE[i] = lerpRgb(0x232831, BG_RGB, fadeT);
            WALL_TORCH_PLANE[i] = lerpRgb(0x402C22, BG_RGB, fadeT);
            FLOOR_PLANE[i] = lerpRgb(0x272B34, BG_RGB, fadeT);
            FLOOR_JOINT[i] = lerpRgb(0x161921, BG_RGB, fadeT);
            CEIL_PLANE[i] = lerpRgb(0x11141E, BG_RGB, fadeT);
            GROVE_CANOPY[i] = lerpRgb(0x131D17, BG_RGB, fadeT);
            GROVE_WALL[i] = lerpRgb(0x21291D, BG_RGB, fadeT);
            GROVE_WOOD[i] = lerpRgb(0x392A20, BG_RGB, fadeT);

            GROVE_BARK[i] = lerpRgb(0x79553B, 0x1B2624, fadeT);
            GROVE_BARK_LIGHT[i] = lerpRgb(0xB58757, 0x373F31, fadeT);
            GROVE_LEAF[i] = lerpRgb(0x42693D, 0x102525, fadeT);
            GROVE_LEAF_LIGHT[i] = lerpRgb(0x83A655, 0x20473F, fadeT);
            GROVE_GROUND[i] = lerpRgb(0x24241A, BG_RGB, fadeT);

            // Floor: grounded stone perspective, darker than walls so sprites pop cleanly
            FLOOR_EDGE[i] = blendDepth(116, 110, 104, 48, 53, 76, darkR, darkG, darkB, coolT, fadeT);
            FLOOR_FILL[i] = blendDepth(74, 71, 74, 30, 34, 50, darkR, darkG, darkB, coolT, fadeT);
            LAVA_BG[i] = lerpRgb(0x541217, 0x260C13, fadeT);
            LAVA_CRUST[i] = lerpRgb(0xC43F36, 0x70202C, fadeT);
            LAVA_RIFT[i] = lerpRgb(0xFF875F, 0xB73837, fadeT);
            FIRE_WARNING_BG[i] = lerpRgb(0x3D2812, 0x1F1410, fadeT);
            FIRE_WARNING_EDGE[i] = lerpRgb(0xFFD271, 0xAB7542, fadeT);

            // Ceiling: brooding dark vaulted slate
            CEIL_EDGE[i] = blendDepth(92, 90, 100, 38, 43, 64, darkR, darkG, darkB, coolT, fadeT);
            CEIL_FILL[i] = blendDepth(54, 54, 66, 22, 26, 42, darkR, darkG, darkB, coolT, fadeT);

            // Door stonework arch
            DOOR_FRAME[i] = blendDepth(192, 182, 168, 78, 86, 112, fogR, fogG, fogB, coolT, fadeT);

            // Copper door: warm oak + burnished copper + bright amber-gold lock
            DOOR_COPPER_WOOD[i] = blendDepth(148, 96, 62, 58, 44, 48, darkR, darkG, darkB, coolT, fadeT);
            DOOR_COPPER_TRIM[i] = blendDepth(228, 148, 82, 108, 72, 58, darkR, darkG, darkB, coolT, fadeT);
            DOOR_COPPER_LOCK[i] = blendDepth(255, 210, 114, 142, 112, 76, fogR, fogG, fogB, coolT, fadeT);

            // Silver door: dark slate timber + gleaming silver bands + pale cyan-silver lock
            DOOR_SILVER_WOOD[i] = blendDepth(104, 112, 128, 46, 52, 72, darkR, darkG, darkB, coolT, fadeT);
            DOOR_SILVER_TRIM[i] = blendDepth(210, 224, 240, 92, 106, 132, darkR, darkG, darkB, coolT, fadeT);
            DOOR_SILVER_LOCK[i] = blendDepth(242, 250, 255, 128, 150, 174, fogR, fogG, fogB, coolT, fadeT);

            // Iron door: dark charcoal heavy timber + cold iron bands + gold-rimmed lock
            DOOR_IRON_WOOD[i] = blendDepth(92, 92, 100, 40, 44, 60, darkR, darkG, darkB, coolT, fadeT);
            DOOR_IRON_TRIM[i] = blendDepth(172, 180, 194, 74, 82, 102, darkR, darkG, darkB, coolT, fadeT);
            DOOR_IRON_LOCK[i] = blendDepth(244, 206, 118, 124, 104, 74, fogR, fogG, fogB, coolT, fadeT);
        }
    }

    static int depthIndex(double dist, double maxDist) {
        if (dist <= 0.45) {
            return 0;
        }
        double norm = (dist - 0.45) / (maxDist - 0.45);
        if (norm >= 1.0) {
            return DEPTH_LEVELS - 1;
        }
        return Math.min(DEPTH_LEVELS - 1, Math.max(0, (int) (norm * (DEPTH_LEVELS - 1) + 0.5)));
    }

    /**
     * Resolves a semantic sprite color mask char into a distance-shaded RGB int.
     */
    static int spriteColor(char mask, String variant, double dist, double hitFlash, double opacity, double shimmer) {
        return shadeSprite(spriteMaterial(mask, variant), mask, dist, hitFlash, opacity, shimmer, false);
    }

    private static int spriteMaterial(char mask, String variant) {
        int base;
        if (variant.startsWith("item:")) {
            String id=variant.substring(5);
            base=swordBaseColor(mask);
            if(mask=='K') base=0x090B10;
            else if(id.startsWith("charm_") && (mask=='H' || mask=='L')) {
                base = switch (id) {
                    case "charm_ember","charm_cinder","charm_ash" -> 0xFF8950;
                    case "charm_briar","charm_root" -> 0x87DA8B;
                    case "charm_echo","charm_prism" -> 0xCEA2FF;
                    case "charm_vow" -> 0xFF6875;
                    case "charm_anchor","charm_slip" -> 0x78E3F1;
                    default -> 0xFFD978;
                };
            }
            else if(mask=='W') base=0xBB8559;
            else if(id.equals("equip_cloth")) base=mask=='G' ? 0xDAB76D : 0xB79DD0;
            else if(id.equals("equip_leather_armor")) base=mask=='G' ? 0xDDB26C : mask=='O' ? 0xDBB38A : 0xA8784E;
            else if(id.equals("equip_staff")) base=mask=='H' ? 0xB6F1FF : mask=='G' ? 0xE8B85C : 0xA27EC8;
            else if(id.startsWith("key_")) base=keyBaseColor(mask,
                    id.endsWith("copper") ? 0xE6984C : id.endsWith("silver") ? 0xD0E2F4 : 0xAEBACE,
                    id.endsWith("iron") ? 0xD9B873 : 0xF7E3B2,0x778599);
            else if(mask=='R') base=id.equals("potion_healing") ? 0xEF5261 : id.equals("antidote") ? 0x77D98C : 0x6CBDF4;
            else if(id.equals("bomb")) base=mask=='H' ? 0xFFD479 : mask=='G' ? 0xB7976B : 0x9CA9BC;
        } else switch (variant) {
            case "goblin":
                base = goblinBaseColor(mask);
                break;
            case "goblin_archer":
                base = mask == 'W' ? 0xE4A568 : goblinBaseColor(mask);
                break;
            case "goblin_elite":
                base = goblinEliteBaseColor(mask);
                break;
            case "mage":
                base = mask == 'K' ? 0x0A0D13 : mask == 'E' ? 0xF6C5FF : mask == 'M' ? 0xBC96DA : mask == 'S' ? 0x56416D : 0xAF86CC;
                break;
            case "venom":
                base = mask == 'K' ? 0x0A0D13 : mask == 'E' ? 0xF6E273 : mask == 'S' ? 0x425C32 : 0xA2BC69;
                break;
            case "bramble_hound":
                base = mask == 'K' ? BG_RGB : mask == 'E' ? 0xFFD090 : mask == 'M' ? 0xA48764 : mask == 'S' ? 0x856F49 : 0xD0AE78;
                break;
            case "bark_sentinel":
                base = mask == 'K' ? BG_RGB : mask == 'E' ? 0xAAF9CC : mask == 'M' ? 0xA27551 : mask == 'S' ? 0x715F3D : 0x8DAE72;
                break;
            case "thornspitter":
                base = mask == 'K' ? BG_RGB : mask == 'E' ? 0xF4BBC3 : mask == 'M' ? 0x83BC75 : mask == 'S' ? 0x566139 : 0xDA8BA7;
                break;
            case "warden":
                base = switch (mask) {
                    case 'E' -> 0xFFBE75;
                    case 'M' -> 0xB7BDCC;
                    case 'S' -> 0x7F8599;
                    default -> 0xE5D8C2;
                };
                break;
            case "dragon":
                base = dragonBaseColor(mask);
                break;
            case "key_copper":
                base = keyBaseColor(mask, 0xE6984C, 0xFFD98A, 0x995B2B);
                break;
            case "key_silver":
                base = keyBaseColor(mask, 0xD0E2F4, 0xF7FBFF, 0x7A8EA8);
                break;
            case "key_iron":
                base = keyBaseColor(mask, 0xAEBACE, 0xF7D174, 0x646E80);
                break;
            case "potion":
                base = potionBaseColor(mask);
                break;
            case "mana_potion":
                base = mask == 'R' ? 0xF3F6FF : mask == 'S' ? 0x8B9CAF
                        : mask == 'G' ? 0xFFFFFF : potionBaseColor(mask);
                break;
            case "armor":
                base = armorBaseColor(mask);
                break;
            case "sword_item":
                base = swordBaseColor(mask);
                break;
            case "fusion":
                base = mask == 'G' ? 0x5AE5DB : mask == 'E' ? 0xD5FEFF : 0x8295AD;
                break;
            case "merchant":
                base = mask == 'G' ? 0xF2BF65 : mask == 'E' ? 0xE8F2FF : 0xA19AB1;
                break;
            case "stairs":
                base = stairsBaseColor(mask);
                break;
            case "chest_closed":
                base = chestClosedBaseColor(mask);
                break;
            case "chest_cursed_closed":
                base = chestCursedClosedBaseColor(mask);
                break;
            case "chest_elite_closed":
                base = chestEliteClosedBaseColor(mask);
                break;
            case "chest_rootbound_closed":
                base = mask == 'K' ? BG_RGB : lerpRgb(chestEliteClosedBaseColor(mask), 0x86D098, 0.40);
                break;
            case "chest_empty":
                base = chestEmptyBaseColor(mask);
                break;
            case "chest_burst_red":
                base = chestBurstBaseColor(mask, 0xFF4848, 0xFFA080);
                break;
            case "chest_burst_green":
                base = chestBurstBaseColor(mask, 0x48E27A, 0xAEFFBE);
                break;
            case "chest_burst_blue":
                base = chestBurstBaseColor(mask, 0x52B4FF, 0xBCE4FF);
                break;
            case "weapon_fg":
                base = swordBaseColor(mask);
                break;
            case "unarmed_fg":
                base = unarmedBaseColor(mask);
                break;
            default:
                base = 0xD4CFC6;
                break;
        }

        return base;
    }

    static int enemyColor(char mask, String variant, double distance, double flash, double shimmer) {
        int color = spriteMaterial(mask, variant);
        return shadeSprite(color, mask, distance, flash, 1.0, shimmer, true);
    }

    static int enemySurface(char mask, String variant, double distance) {
        int material = spriteMaterial(mask, variant);
        double light = switch (mask) {
            case 'K', 'E', 'H' -> 0;
            case 'O', 'T' -> 0.20;
            case 'M', 'G' -> 0.33;
            default -> 0.26;
        };
        int surface = lerpRgb(0x10141D, material, light);
        double fog = Math.clamp((distance - 0.4) / 12.0, 0.0, 0.65);
        return quantizeRgb(lerpRgb(surface, BG_RGB, fog));
    }

    private static int shadeSprite(int base, char mask, double dist, double hitFlash,
                                   double opacity, double shimmer, boolean enemy) {
        if (shimmer > 0.0 && (mask == 'H' || mask == 'G')) {
            base = lerpRgb(base, 0xFFF9DC, shimmer * 0.45);
        }

        if (dist > 0.4) {
            double t = Math.min(1.0, (dist - 0.4) / 8.8);
            double fogWeight = mask == 'E' || mask == 'H' ? 0.35 : enemy ? 0.42 : 0.65;
            base = lerpRgb(base, 0x161B2B, t * fogWeight);
        }

        if (hitFlash > 0.01) {
            int flashTarget = (mask == 'O' || mask == 'H' || mask == 'T') ? 0xFFF2EE : 0xF04A4A;
            base = lerpRgb(base, flashTarget, Math.min(0.82, hitFlash));
        }

        if (opacity < 0.999) {
            base = lerpRgb(BG_RGB, base, Math.max(0.0, Math.min(1.0, opacity)));
        }

        return quantizeRgb(base);
    }

    private static int goblinBaseColor(char mask) {
        switch (mask) {
            case 'O': return 0xDCD8C4; // crisp bone/pale green-gray silhouette edge
            case 'B': return 0x95AD86; // readable muted sage/olive goblin skin
            case 'S': return 0x63765C; // shaded goblin muscle/skin
            case 'L': return 0x9E7856; // worn leather harness & belt
            case 'E': return 0xFFB268; // bright vivid glowing amber-red eyes
            case 'T': return 0xF0E9D6; // bone teeth & claws
            case 'M': return 0xCED8E4; // notched steel cleaver blade
            case 'H': return 0xFFF2C8; // eye pupil / metal specular highlight
            case 'W': return 0xA8784C; // weapon haft
            case 'G': return 0xE8B454; // buckle / brass accent
            default:  return 0x98A88D;
        }
    }

    /** Elite Goblin variant palette (existing Goblin species with gilded war-bronze & crimson trim). */
    private static int goblinEliteBaseColor(char mask) {
        switch (mask) {
            case 'O': return 0xF0DFB8; // warm gilded bone silhouette edge
            case 'B': return 0xA88A6A; // battle-scarred bronzed goblin skin
            case 'S': return 0x6E4C3E; // deep crimson-brown shaded skin
            case 'L': return 0x8E3430; // crimson war harness & belt
            case 'E': return 0xFFD43B; // piercing bright gold eyes
            case 'T': return 0xF7EFE0; // fangs & claws
            case 'M': return 0xE4D8C0; // heavy honed war-cleaver blade
            case 'H': return 0xFFF8D8; // bright specular glint
            case 'W': return 0x7A4834; // dark haft
            case 'G': return 0xFFCC44; // bright gold buckle & trim
            default:  return 0xA88A6A;
        }
    }

    private static int dragonBaseColor(char mask) {
        return switch (mask) {
            case 'E' -> 0xFFEFA1;
            case 'M' -> 0xEB7063;
            case 'S' -> 0xAD505A;
            default -> 0xFFC3A7;
        };
    }

    private static int keyBaseColor(char mask, int mainCol, int glintCol, int shadeCol) {
        switch (mask) {
            case 'H': return glintCol;
            case 'G': return mainCol;
            case 'O': return lerpRgb(mainCol, glintCol, 0.50);
            case 'S': return shadeCol;
            default:  return mainCol;
        }
    }

    private static int potionBaseColor(char mask) {
        switch (mask) {
            case 'W': return 0xBD8754;
            case 'O': return 0xC6D4E4;
            case 'H': return 0xF7FBFF;
            case 'R': return 0xF0444C;
            case 'S': return 0xA42430;
            case 'G': return 0xFF9882;
            default:  return 0xC6D4E4;
        }
    }

    private static int armorBaseColor(char mask) {
        switch (mask) {
            case 'O': return 0xD8AE82;
            case 'B': return 0xA8784E;
            case 'S': return 0x6E4C32;
            case 'M': return 0xC0CCD8;
            case 'H': return 0xF2DFC0;
            case 'G': return 0xE8BA62;
            default:  return 0xA8784E;
        }
    }

    private static int swordBaseColor(char mask) {
        switch (mask) {
            case 'H': return 0xF8FAFE; // keen bright steel edge & sparks
            case 'M': return 0xCCD8E6; // steel blade
            case 'S': return 0x8290A6; // fuller / blade shadow
            case 'G': return 0xE8B85C; // warm bronze-gold crossguard & pommel
            case 'O': return 0xE6ECF4; // crisp edge silhouette
            case 'W': return 0x9A6842; // wrapped leather hilt
            case 'C': return 0xBFE0FF; // crisp slash motion trail
            default:  return 0xCCD8E6;
        }
    }

    private static int unarmedBaseColor(char mask) {
        switch (mask) {
            case 'O': return 0xEAD0B2; // bright knuckle/outline
            case 'B': return 0xC49A74; // fist / leather wrap
            case 'S': return 0x84644B; // wrist/cuff shadow
            case 'H': return 0xFFF0B8; // impact burst
            case 'G': return 0xF8AE5E; // punch shockwave
            default:  return 0xD0A884;
        }
    }

    private static int stairsBaseColor(char mask) {
        switch (mask) {
            case 'O': return 0xC8C2B8; // carved arch edge
            case 'B': return 0x8E8C96; // stone masonry
            case 'S': return 0x565A6E; // deep step shadow
            case 'C': return 0x70D4EA; // cool cyan descent glow
            case 'H': return 0xC4F4FF; // bright stair mist highlight
            case 'G': return 0xF0B25A; // warm accent
            default:  return 0x8E8C96;
        }
    }

    /** Neutral oak & iron palette shared identically by ALL unopened chests (zero type leak). */
    private static int chestClosedBaseColor(char mask) {
        switch (mask) {
            case 'O': return 0xD2BC9E; // crisp neutral wood-trim edge
            case 'W': return 0x9C6B42; // warm aged oak plank
            case 'S': return 0x6E492B; // shaded oak plank
            case 'M': return 0x9CA8BA; // forged iron strap
            case 'G': return 0xD8AE58; // neutral brass lock plate
            case 'H': return 0xF4DF9E; // subtle neutral lock glint
            default:  return 0x9C6B42;
        }
    }

    /** Neutral dark-iron & amber-seal palette shared identically by ALL unopened Cursed Chests (zero category leak). */
    private static int chestCursedClosedBaseColor(char mask) {
        switch (mask) {
            case 'O': return 0xD8A25A; // neutral amber warning rim
            case 'W': return 0x5A3C32; // charred dark wood plank
            case 'S': return 0x3A2420; // deep shadowed wood
            case 'M': return 0x7E7884; // dark iron binding
            case 'G': return 0xF2A838; // amber risk seal lock plate
            case 'H': return 0xFFE298; // amber seal glint
            default:  return 0x5A3C32;
        }
    }

    /** Neutral gilded-iron palette shared identically by ALL unopened Elite Vault Chests (zero category leak). */
    private static int chestEliteClosedBaseColor(char mask) {
        switch (mask) {
            case 'O': return 0xE8C87A; // gilded rim
            case 'W': return 0x765038; // reinforced dark oak
            case 'S': return 0x4E3222; // shaded oak
            case 'M': return 0xB8AE9A; // heavy forged strap
            case 'G': return 0xF8CA4A; // bright gold vault lock
            case 'H': return 0xFFF2BE; // vault lock glint
            default:  return 0x765038;
        }
    }

    /** Subdued weathered palette for claimed/empty open chests. */
    private static int chestEmptyBaseColor(char mask) {
        switch (mask) {
            case 'O': return 0x888078; // dull empty rim
            case 'W': return 0x6A5442; // muted weathered wood
            case 'S': return 0x4A3A2E; // dark empty shadow wood
            case 'M': return 0x6A7280; // dull iron band
            default:  return 0x5A4C40;
        }
    }

    /** Chest frame lit from inside by its revealed type burst (red Equipment / green Status / blue Skill). */
    private static int chestBurstBaseColor(char mask, int burstCol, int hotCol) {
        switch (mask) {
            case 'O': return lerpRgb(0xD2BC9E, hotCol, 0.55);
            case 'W': return lerpRgb(0x9C6B42, burstCol, 0.25);
            case 'S': return lerpRgb(0x6E492B, burstCol, 0.18);
            case 'M': return lerpRgb(0xB8C4D6, hotCol, 0.45);
            default:  return burstCol;
        }
    }

    private static int blendDepth(int nearR, int nearG, int nearB,
                                  int midR, int midG, int midB,
                                  int farR, int farG, int farB,
                                  double coolT, double fadeT) {
        double r1 = nearR + (midR - nearR) * coolT;
        double g1 = nearG + (midG - nearG) * coolT;
        double b1 = nearB + (midB - nearB) * coolT;

        int r = clampByte(r1 + (farR - r1) * fadeT);
        int g = clampByte(g1 + (farG - g1) * fadeT);
        int b = clampByte(b1 + (farB - b1) * fadeT);
        return (r << 16) | (g << 8) | b;
    }

    static int lerpRgb(int c1, int c2, double t) {
        double clamped = Math.max(0.0, Math.min(1.0, t));
        int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = clampByte(r1 + (r2 - r1) * clamped);
        int g = clampByte(g1 + (g2 - g1) * clamped);
        int b = clampByte(b1 + (b2 - b1) * clamped);
        return (r << 16) | (g << 8) | b;
    }

    private static int quantizeRgb(int rgb) {
        int r = ((rgb >> 16) & 0xFC);
        int g = ((rgb >> 8) & 0xFC);
        int b = (rgb & 0xFC);
        return (r << 16) | (g << 8) | b;
    }

    private static int clampByte(double v) {
        int iv = (int) Math.round(v);
        return iv < 0 ? 0 : Math.min(255, iv);
    }
}
