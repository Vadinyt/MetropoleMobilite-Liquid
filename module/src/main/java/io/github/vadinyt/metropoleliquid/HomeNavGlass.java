// SPDX-License-Identifier: GPL-3.0-only
package io.github.vadinyt.metropoleliquid;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.util.Log;
import de.robv.android.xposed.XposedHelpers;

/** A second optical surface using the current home sheet's map buffer.
 * No additional capture and no access to the navigation destination's content. */
final class HomeNavGlass extends Drawable {
    private final View nav;
    private final Optics optics=new Optics();
    private final Paint paint=new Paint(3);
    private final Rect crop=new Rect();
    private final int[] navOrigin=new int[2], sheetOrigin=new int[2];
    private Bitmap sample;
    private boolean wasGlass,logged;
    HomeNavGlass(View nav){this.nav=nav;}
    @Override public void draw(Canvas c){
        Rect bounds=getBounds();
        float d=nav.getResources().getDisplayMetrics().density;
        float radius=Math.min(24*d,bounds.height()/2f);
        paint.setColor(0xff1b2028);paint.setStyle(Paint.Style.FILL);
        c.drawRoundRect(new RectF(bounds),radius,radius,paint);
        boolean success=false;
        try{
            // nav_home is verified in the target APK's resource table.
            if(nav.hasWindowFocus()&&Integer.valueOf(0x7f0a0530).equals(XposedHelpers.callMethod(nav,"getSelectedItemId"))){
                View home=Entry.hostView(nav.getRootView(),0x7f0a06b4);
                View panel=home==null?null:Entry.hostView(home,0x7f0a0112);
                // The home sheet can be a sibling of the map fragment.
                if(panel==null)panel=Entry.hostView(nav.getRootView(),0x7f0a0112);
                if(panel!=null&&panel.isShown()&&panel.getBackground() instanceof MapGlass){
                    MapGlass glass=(MapGlass)panel.getBackground();
                    Bitmap source=glass.frontForNavigation(nav);
                    Rect region=glass.frontRegion();
                    if(source!=null&&!source.isRecycled()&&!region.isEmpty()){
                        nav.getLocationOnScreen(navOrigin);panel.getLocationOnScreen(sheetOrigin);
                        Rect inPanel=new Rect(bounds);
                        inPanel.offset(navOrigin[0]-sheetOrigin[0],navOrigin[1]-sheetOrigin[1]);
                        if(region.contains(inPanel)){
                            float sx=(float)source.getWidth()/region.width(),sy=(float)source.getHeight()/region.height();
                            crop.set(Math.round((inPanel.left-region.left)*sx),Math.round((inPanel.top-region.top)*sy),
                                Math.round((inPanel.right-region.left)*sx),Math.round((inPanel.bottom-region.top)*sy));
                            if(crop.intersect(0,0,source.getWidth(),source.getHeight())){
                                int w=crop.width(),h=crop.height();
                                if(sample==null||sample.getWidth()!=w||sample.getHeight()!=h)sample=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                                new Canvas(sample).drawBitmap(source,crop,new Rect(0,0,w,h),paint);
                                success=optics.draw(c,bounds,sample,radius,2.4f*d);
                            }
                        }
                    }
                }
            }
        }catch(RuntimeException|LinkageError e){if(!logged){logged=true;Log.w("MetropoleLiquid","NAV_GLASS_FALLBACK",e);}}
        if(success&&!wasGlass)Log.i("MetropoleLiquid","NAV_GLASS_RENDERED");
        if(!success&&wasGlass){optics.close();sample=null;}
        wasGlass=success;
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1f,0.65f*d));paint.setColor(0x665d7089);
        RectF border=new RectF(bounds);border.inset(paint.getStrokeWidth()/2,paint.getStrokeWidth()/2);
        c.drawRoundRect(border,radius,radius,paint);paint.setStyle(Paint.Style.FILL);
    }
    @Override public void setAlpha(int a){}
    @Override public void setColorFilter(ColorFilter f){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
