import dungeon.game.Game;
import dungeon.swing.*;
import dungeon.swing.render.Presentation;
import dungeon.swing.render.SceneRenderer;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Measures the entire rendered silhouette against the same scene without its enemy. */
public class MonsterVisualVerifier {
    static Rectangle body(BufferedImage im, BufferedImage background) {
        int x0=im.getWidth(),y0=im.getHeight(),x1=-1,y1=-1;
        int cut=0; boolean found=false;
        for(int y=0;y<im.getHeight();y++) {
            int run=0,max=0;
            for(int x=0;x<im.getWidth();x++) {
                int c=im.getRGB(x,y),r=(c>>16)&255,g=(c>>8)&255,b=c&255;
                run=r>70&&r>g*2&&b>g*.85&&b<g*1.5?run+1:0;max=Math.max(max,run);
            }
            if(max>=16){found=true;cut=y+8;}else if(found)break;
        }
        for(int y=cut;y<im.getHeight();y++) for(int x=0;x<im.getWidth();x++) {
            if(im.getRGB(x,y)!=background.getRGB(x,y)) {
                x0=Math.min(x0,x);x1=Math.max(x1,x);y0=Math.min(y0,y);y1=Math.max(y1,y);
            }
        }
        if(x1<0)throw new AssertionError("No visible goblin silhouette");
        return new Rectangle(x0,y0,x1-x0+1,y1-y0+1);
    }
    static BufferedImage frame(SceneRenderer renderer,Game game,Presentation p,int w,int h) {
        BufferedImage im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=im.createGraphics();renderer.paint(g,new Rectangle(0,0,w,h),game,p);g.dispose();return im;
    }
    public static void main(String[] args) throws Exception {
        Path out=args.length>0?Path.of(args[0]):Path.of("build","monster-visual-previews");Files.createDirectories(out);int failures=0,maxDrop=0;
        for(int width:new int[]{1024,1440}) {
            int height=width==1024?614:794;
            Game game=TestFixtures.surgeFixture();SceneRenderer renderer=new SceneRenderer();
            Presentation p=new Presentation();p.cameraX=7.5;p.cameraAngle=-Math.PI/2;p.timeSeconds=0;
            Rectangle prior=null;
            for(int step=0;step<=100;step++) {
                double depth=3-step*.02;p.cameraY=6.5+depth;
                p.combatEnemy=new Presentation.EnemyVisual(7,6,"Goblin 1",12,12);
                p.combatEnemy.opacity=0;
                BufferedImage background=frame(renderer,game,p,width,height);
                p.combatEnemy=null;
                BufferedImage im=frame(renderer,game,p,width,height);Rectangle current=body(im,background);
                if(prior!=null) {
                    int drop=Math.max(prior.width-current.width,prior.height-current.height);
                    maxDrop=Math.max(maxDrop,drop);
                    if(drop>5) {failures++;System.out.println(width+" depth="+depth+" shrank "+prior.width+"x"+prior.height+" -> "+current.width+"x"+current.height);}
                }
                if(step==0||step==50||step==100) ImageIO.write(im,"png",out.resolve("goblin-"+width+"-depth-"+Math.round(depth)+".png").toFile());
                prior=current;
            }
        }
        System.out.println("202 approach frames; largest width/height drop="+maxDrop+"px; abrupt shrinks="+failures);
        if(failures>0)throw new AssertionError("Approaching goblin shrinks abruptly");
    }
}
