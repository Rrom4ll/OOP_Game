package dungeon.swing.render;

import java.awt.*;

/** Crisp monospace item portraits, shared by inventory and revealed equipment cards. */
final class ItemArtPainter {
    private ItemArtPainter() {}
    static void paint(Graphics2D target,String id,Rectangle area) {
        if(area.width<12 || area.height<12) return;
        AsciiArt.Sprite sprite=ItemArtCatalog.get(id);
        Graphics2D g=(Graphics2D)target.create();
        try {
            g.clip(area);
            int size=Math.max(4,Math.min(17,Math.min(area.height/sprite.height,
                    (int)(area.width/(sprite.width*0.62)))));
            g.setFont(new Font(Font.MONOSPACED,Font.PLAIN,size));
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            FontMetrics fm=g.getFontMetrics(); int cw=fm.charWidth('M'),ch=size;
            int ox=area.x+(area.width-cw*sprite.width)/2,oy=area.y+(area.height-ch*sprite.height)/2;
            for(int y=0;y<sprite.height;y++) for(int x=0;x<sprite.width;x++) {
                char c=sprite.glyphs[y].charAt(x),mask=sprite.masks[y].charAt(x);
                if(c==' ') continue;
                g.setColor(new Color(ScenePalette.spriteColor(mask,ItemArtCatalog.variant(id),0,0,1,0)));
                g.drawString(String.valueOf(c),ox+x*cw,oy+y*ch+fm.getAscent());
            }
        } finally { g.dispose(); }
    }
}
