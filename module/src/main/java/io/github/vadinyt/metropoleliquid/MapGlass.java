// SPDX-License-Identifier: GPL-3.0-only
package io.github.vadinyt.metropoleliquid;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.view.*;
import android.util.Log;

/** Copies only the explicitly identified map SurfaceView, never a window or display.
 * Captures are rate limited, no background worker or persistent image storage. */
final class MapGlass extends Drawable implements View.OnAttachStateChangeListener {
    private final View target;
    private final View map;
    private final Optics optics=new Optics();
    private final Paint solid=new Paint(3);
    private final Handler main=new Handler(Looper.getMainLooper());
    private final int[] a=new int[2], b=new int[2];
    private final Rect crop=new Rect();
    private Bitmap front, pending;
    private boolean attached, inFlight, logged, rendered;
    private String previousReason="";
    private void reason(String value){if(!value.equals(previousReason)){previousReason=value;Log.i("MetropoleLiquid",value);}}
    private int generation;
    private final Runnable tick=this::capture;
    MapGlass(View target, View map){
        this.target=target;this.map=map;target.addOnAttachStateChangeListener(this);
        if(target.isAttachedToWindow())onViewAttachedToWindow(target);
    }
    private SurfaceView find(View v){
        if(v instanceof SurfaceView)return (SurfaceView)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){SurfaceView s=find(g.getChildAt(i));if(s!=null)return s;}}
        return null;
    }
    private void capture(){
        if(!attached)return;
        main.postDelayed(tick,67);
        if(target.getBackground()!=this){reason("MAP_BACKGROUND_REPLACED");onViewDetachedFromWindow(target);target.removeOnAttachStateChangeListener(this);return;}
        if(!target.isShown()||target.getWindowVisibility()!=View.VISIBLE||!target.hasWindowFocus()){
            if(front!=null){front=null;invalidateSelf();}return;
        }
        if(inFlight)return;
        SurfaceView sv=find(map);
        if(sv==null||!sv.isShown()||!sv.getHolder().getSurface().isValid()){reason(sv==null?"MAP_NO_SURFACE_VIEW":"MAP_SURFACE_UNAVAILABLE");if(front!=null){front=null;invalidateSelf();}return;}
        target.getLocationOnScreen(a);sv.getLocationOnScreen(b);
        int w=target.getWidth(),h=target.getHeight();
        if(w<=0||h<=0)return;
        crop.set(a[0]-b[0],a[1]-b[1],a[0]-b[0]+w,a[1]-b[1]+h);
        // Never stretch a partial or unrelated backdrop over the target.
        if(crop.left<0||crop.top<0||crop.right>sv.getWidth()||crop.bottom>sv.getHeight()){reason("MAP_CROP_OUTSIDE_SURFACE target="+w+"x"+h+" surface="+sv.getWidth()+"x"+sv.getHeight());
            if(front!=null){front=null;invalidateSelf();}return;
        }
        Rect surface=sv.getHolder().getSurfaceFrame();
        if(surface.isEmpty())return;
        float sx=(float)surface.width()/sv.getWidth(),sy=(float)surface.height()/sv.getHeight();
        Rect src=new Rect(Math.round(crop.left*sx),Math.round(crop.top*sy),Math.round(crop.right*sx),Math.round(crop.bottom*sy));
        if(src.isEmpty())return;
        int bw=Math.max(1,Math.min(720,w/2)),bh=Math.max(1,Math.min(720,h/2));
        if(pending==null||pending.getWidth()!=bw||pending.getHeight()!=bh)
            pending=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
        Bitmap dest=pending;int epoch=generation;inFlight=true;
        try{
            PixelCopy.request(sv,src,dest,result->{
                inFlight=false;
                if(attached&&epoch==generation&&target.hasWindowFocus()&&result==PixelCopy.SUCCESS){
                    Bitmap old=front;front=dest;pending=old;invalidateSelf();
                    if(!logged){logged=true;Log.i("MetropoleLiquid","MAP_BACKDROP_READY");}
                }else{reason("MAP_PIXEL_COPY_RESULT_"+result);front=null;invalidateSelf();}
            },main);
        }catch(RuntimeException e){reason("MAP_PIXEL_COPY_EXCEPTION_"+e.getClass().getSimpleName());inFlight=false;front=null;invalidateSelf();}
    }
    @Override public void draw(Canvas c){
        float d=target.getResources().getDisplayMetrics().density;
        if(optics.draw(c,getBounds(),front,24*d,6*d)){if(!rendered){rendered=true;Log.i("MetropoleLiquid","GLASS_RENDERED");}return;}
        solid.setColor(0xff242832);c.drawRoundRect(new RectF(getBounds()),24*d,24*d,solid);
    }
    @Override public void onViewAttachedToWindow(View v){attached=true;generation++;main.removeCallbacks(tick);main.post(tick);}
    @Override public void onViewDetachedFromWindow(View v){attached=false;generation++;main.removeCallbacks(tick);front=null;pending=null;optics.close();}
    @Override public void setAlpha(int a){}
    @Override public void setColorFilter(ColorFilter f){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
