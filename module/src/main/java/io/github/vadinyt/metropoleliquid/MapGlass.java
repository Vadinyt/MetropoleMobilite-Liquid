// SPDX-License-Identifier: GPL-3.0-only
package io.github.vadinyt.metropoleliquid;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.view.*;
import android.util.Log;

/** Capture only the app-owned home map, never a window or the display. */
final class MapGlass extends Drawable implements View.OnAttachStateChangeListener {
    private final View target,map;
    private final Optics optics=new Optics();
    private final Paint solid=new Paint(3), copyPaint=new Paint(3);
    private final Handler main=new Handler(Looper.getMainLooper());
    private final int[] a=new int[2], b=new int[2];
    private final Rect crop=new Rect();
    private Bitmap front,pending;
    private boolean attached,inFlight,rendered;
    private int generation;
    private long lastSnapshot;
    private String previousReason="";
    private final Runnable tick=this::capture;
    MapGlass(View target,View map){
        this.target=target;this.map=map;target.addOnAttachStateChangeListener(this);
        if(target.isAttachedToWindow())onViewAttachedToWindow(target);
    }
    private void reason(String value){if(!value.equals(previousReason)){previousReason=value;Log.i("MetropoleLiquid",value);}}
    private void clear(){if(front!=null){front=null;invalidateSelf();}}
    private View find(View v,Class<?> type){
        if(type.isInstance(v))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View s=find(g.getChildAt(i),type);if(s!=null)return s;}}
        return null;
    }
    private boolean geometry(View source){
        target.getLocationOnScreen(a);source.getLocationOnScreen(b);
        int w=target.getWidth(),h=target.getHeight();
        if(w<=0||h<=0||source.getWidth()<=0||source.getHeight()<=0)return false;
        crop.set(a[0]-b[0],a[1]-b[1],a[0]-b[0]+w,a[1]-b[1]+h);
        if(crop.left<0||crop.top<0||crop.right>source.getWidth()||crop.bottom>source.getHeight()){
            reason("MAP_CROP_OUTSIDE_SURFACE target="+w+"x"+h+" source="+source.getWidth()+"x"+source.getHeight());clear();return false;
        }
        return true;
    }
    private Bitmap buffer(){
        int w=Math.max(1,Math.min(720,target.getWidth()/2)),h=Math.max(1,Math.min(720,target.getHeight()/2));
        if(pending==null||pending.getWidth()!=w||pending.getHeight()!=h)pending=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        return pending;
    }
    private Rect scaleCrop(View source,Bitmap bitmap){
        float sx=(float)bitmap.getWidth()/source.getWidth(),sy=(float)bitmap.getHeight()/source.getHeight();
        return new Rect(Math.max(0,Math.round(crop.left*sx)),Math.max(0,Math.round(crop.top*sy)),
                Math.min(bitmap.getWidth(),Math.round(crop.right*sx)),Math.min(bitmap.getHeight(),Math.round(crop.bottom*sy)));
    }
    private void publish(Bitmap dest,String kind){
        Bitmap old=front;front=dest;pending=old;invalidateSelf();reason("MAP_BACKDROP_READY_"+kind);
    }
    private boolean valid(int epoch){return attached&&epoch==generation&&target.hasWindowFocus()&&target.isShown();}
    private void image(View source,Bitmap bitmap,String kind){
        if(bitmap==null||bitmap.isRecycled()||!geometry(source)){clear();return;}
        Rect r=scaleCrop(source,bitmap);if(r.isEmpty()){clear();return;}
        Bitmap dest=buffer();new Canvas(dest).drawBitmap(bitmap,r,new Rect(0,0,dest.getWidth(),dest.getHeight()),copyPaint);
        publish(dest,kind);
    }
    private void capture(){
        if(!attached)return;
        main.postDelayed(tick,67);
        if(target.getBackground()!=this){reason("MAP_BACKGROUND_REPLACED");onViewDetachedFromWindow(target);target.removeOnAttachStateChangeListener(this);return;}
        if(!target.isShown()||target.getWindowVisibility()!=View.VISIBLE||!target.hasWindowFocus()){clear();return;}
        if(inFlight)return;
        try{
            TextureView texture=(TextureView)find(map,TextureView.class);
            if(texture!=null&&texture.isAvailable()&&texture.isShown()&&geometry(texture)){
                Bitmap raw=texture.getBitmap(Math.max(1,Math.min(720,texture.getWidth()/2)),Math.max(1,Math.min(1280,texture.getHeight()/2)));
                if(raw!=null){image(texture,raw,"TEXTURE");raw.recycle();return;}
            }
            SurfaceView sv=(SurfaceView)find(map,SurfaceView.class);
            if(sv!=null&&sv.isShown()&&sv.getHolder().getSurface().isValid()&&geometry(sv)){
                Rect surface=sv.getHolder().getSurfaceFrame();
                if(!surface.isEmpty()){
                    float sx=(float)surface.width()/sv.getWidth(),sy=(float)surface.height()/sv.getHeight();
                    Rect src=new Rect(Math.round(crop.left*sx),Math.round(crop.top*sy),Math.round(crop.right*sx),Math.round(crop.bottom*sy));
                    Bitmap dest=buffer();int epoch=generation;inFlight=true;
                    PixelCopy.request(sv,src,dest,result->{inFlight=false;
                        if(valid(epoch)&&result==PixelCopy.SUCCESS)publish(dest,"SURFACE");else{reason("MAP_PIXEL_COPY_RESULT_"+result);clear();}
                    },main);return;
                }
            }
            View source=MapSource.find(map);
            if(source==null){reason("MAP_NO_CAPTURE_SOURCE");clear();return;}
            if(!geometry(source))return;
            if(SystemClock.uptimeMillis()-lastSnapshot<350)return;
            lastSnapshot=SystemClock.uptimeMillis();
            int epoch=generation;inFlight=true;
            if(!MapSource.request(source,bitmap->main.post(()->{
                inFlight=false;
                if(valid(epoch)){if(bitmap==null){reason("MAP_SNAPSHOT_EMPTY");clear();}else image(source,bitmap,"SNAPSHOT");}
            }))){inFlight=false;reason("MAP_SNAPSHOT_UNAVAILABLE");clear();}
        }catch(RuntimeException e){inFlight=false;reason("MAP_CAPTURE_EXCEPTION_"+e.getClass().getSimpleName());clear();}
    }
    @Override public void draw(Canvas c){
        float d=target.getResources().getDisplayMetrics().density;
        if(optics.draw(c,getBounds(),front,24*d,4*d)){if(!rendered){rendered=true;Log.i("MetropoleLiquid","GLASS_RENDERED");}return;}
        solid.setColor(0xff20242c);c.drawRoundRect(new RectF(getBounds()),24*d,24*d,solid);
    }
    @Override public void onViewAttachedToWindow(View v){attached=true;generation++;main.removeCallbacks(tick);main.post(tick);}
    @Override public void onViewDetachedFromWindow(View v){attached=false;generation++;main.removeCallbacks(tick);front=null;pending=null;optics.close();}
    @Override public void setAlpha(int a){}
    @Override public void setColorFilter(ColorFilter f){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
