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
            int size = Math.max(4, Math.min(19, (area.height - 2) / sprite.height));
            Font font = new Font(Font.MONOSPACED, Font.PLAIN, size);
            // The last row can contain underscores below the baseline. Leave room
            // for a complete glyph there, even when the portrait exactly fills its box.
            while (size > 4) {
                FontMetrics metrics = g.getFontMetrics(font);
                if (metrics.charWidth('M') * sprite.width <= area.width - 2
                        && (sprite.height-1) * size + metrics.getHeight() <= area.height - 2) break;
                font = font.deriveFont((float)--size);
            }
            g.setFont(font);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            FontMetrics fm=g.getFontMetrics();
            int cw = fm.charWidth('M');
            int ch = Math.min(size, Math.max(1, (area.height - fm.getHeight()) / Math.max(1, sprite.height-1)));
            int ox = area.x + (area.width - cw * sprite.width)/2;
            int oy = area.y + (area.height - ch * (sprite.height-1) - fm.getHeight())/2;
            for(int y=0;y<sprite.height;y++) for(int x=0;x<sprite.width;x++) {
                char c=sprite.glyphs[y].charAt(x),mask=sprite.masks[y].charAt(x);
                if(c==' ') continue;
                g.setColor(new Color(ScenePalette.spriteColor(mask,ItemArtCatalog.variant(id),0,0,1,0)));
                g.drawString(String.valueOf(c),ox+x*cw,oy+y*ch+fm.getAscent());
            }
        } finally { g.dispose(); }
    }
}
