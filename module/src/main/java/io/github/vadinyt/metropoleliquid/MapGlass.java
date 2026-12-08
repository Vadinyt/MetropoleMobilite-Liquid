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
    private final Point targetOrigin=new Point(),sourceOrigin=new Point();
    private final Rect crop=new Rect(),local=new Rect(),frontLocal=new Rect();
    private final Rect targetVisible=new Rect(),sourceVisible=new Rect();
    private Bitmap front,pending,textureBuffer;
    private final Rect textureScreen=new Rect();
    private final int[] textureOrigin=new int[2],panelOrigin=new int[2];
    private boolean textureReady;
    private final java.util.WeakHashMap<View,Boolean> consumers=new java.util.WeakHashMap<>();
    Bitmap frontForNavigation(View nav){
        consumers.put(nav,Boolean.TRUE);
        if(!attached||!target.isShown()||!map.isShown())return null;
        return textureReady?textureBuffer:front;
    }
    Rect frontRegion(){
        if(!textureReady)return new Rect(frontLocal);
        target.getLocationOnScreen(panelOrigin);
        Rect region=new Rect(textureScreen);
        region.offset(-panelOrigin[0],-panelOrigin[1]);
        return region;
    }
    private void invalidateNav(){
        View nav=Entry.hostView(target.getRootView(),0x7f0a010b);
        if(nav!=null&&nav.isShown())nav.invalidate();
        for(View consumer:consumers.keySet())if(consumer!=null&&consumer.isShown()&&consumer!=nav)consumer.invalidate();
    }
    private boolean attached,inFlight,rendered;
    private int generation;
    private long lastSnapshot, requestStarted;
    private String previousReason="";
    private final Runnable tick=this::capture;
    private ViewTreeObserver focusObserver;
    private final ViewTreeObserver.OnWindowFocusChangeListener focusListener=this::onFocus;
    private void onFocus(boolean focused){
        main.removeCallbacks(tick);
        if(!attached)return;
        if(focused){main.post(tick);Log.i("MetropoleLiquid","MAP_CAPTURE_RESUMED");}
        else{generation++;inFlight=false;pending=null;Log.i("MetropoleLiquid","MAP_CAPTURE_PAUSED_FRAME_RETAINED");}
    }
    MapGlass(View target,View map){
        this.target=target;this.map=map;target.addOnAttachStateChangeListener(this);
        if(target.isAttachedToWindow())onViewAttachedToWindow(target);
    }
    private void reason(String value){if(!value.equals(previousReason)){previousReason=value;Log.i("MetropoleLiquid",value);}}
    private void clear(){if(front!=null){front=null;invalidateSelf();invalidateNav();}}
    private View find(View v,Class<?> type){
        if(type.isInstance(v))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View s=find(g.getChildAt(i),type);if(s!=null)return s;}}
        return null;
    }
    private boolean geometry(View source){
        if(!target.getGlobalVisibleRect(targetVisible,targetOrigin)
                || !source.getGlobalVisibleRect(sourceVisible,sourceOrigin)){
            clear();return false;
        }
        Rect intersection=new Rect(targetVisible);
        if(!intersection.intersect(sourceVisible)){
            reason("MAP_NO_VISIBLE_OVERLAP");clear();return false;
        }
        crop.set(intersection);crop.offset(-sourceOrigin.x,-sourceOrigin.y);
        if(!crop.intersect(0,0,source.getWidth(),source.getHeight())){clear();return false;}
        local.set(crop);local.offset(sourceOrigin.x-targetOrigin.x,sourceOrigin.y-targetOrigin.y);
        if(front!=null&&!frontLocal.equals(local))clear();
        return !local.isEmpty();
    }
    private Bitmap buffer(){
        int w=Math.max(1,Math.min(720,local.width()/2)),h=Math.max(1,Math.min(720,local.height()/2));
        if(pending==null||pending.getWidth()!=w||pending.getHeight()!=h)pending=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        return pending;
    }
    private Rect scaleCrop(View source,Bitmap bitmap){
        float sx=(float)bitmap.getWidth()/source.getWidth(),sy=(float)bitmap.getHeight()/source.getHeight();
        return new Rect(Math.max(0,Math.round(crop.left*sx)),Math.max(0,Math.round(crop.top*sy)),
                Math.min(bitmap.getWidth(),Math.round(crop.right*sx)),Math.min(bitmap.getHeight(),Math.round(crop.bottom*sy)));
    }
    private void publish(Bitmap dest,String kind){
        Bitmap old=front;front=dest;pending=old;frontLocal.set(local);invalidateSelf();invalidateNav();reason("MAP_BACKDROP_READY_"+kind);
    }
    private boolean valid(int epoch){return attached&&epoch==generation&&target.hasWindowFocus()&&target.isShown();}
    private void image(View source,Bitmap bitmap,String kind){
        if(bitmap==null||bitmap.isRecycled()||!geometry(source)){clear();return;}
        Rect r=scaleCrop(source,bitmap);if(r.isEmpty()){clear();return;}
        Bitmap dest=buffer();new Canvas(dest).drawBitmap(bitmap,r,new Rect(0,0,dest.getWidth(),dest.getHeight()),copyPaint);
        publish(dest,kind);
    }
    private void capture(){
        if(!attached||!target.hasWindowFocus())return;
        main.postDelayed(tick,67);
        if(target.getBackground()!=this){reason("MAP_BACKGROUND_REPLACED");onViewDetachedFromWindow(target);target.removeOnAttachStateChangeListener(this);return;}
        if(!target.isShown()||target.getWindowVisibility()!=View.VISIBLE)return;
        if(inFlight){
            if(SystemClock.uptimeMillis()-requestStarted>3000){generation++;inFlight=false;pending=null;reason("MAP_CAPTURE_TIMEOUT");clear();}
            else return;
        }
        try{
            TextureView texture=(TextureView)find(map,TextureView.class);
            if(texture!=null&&texture.isAvailable()&&texture.isShown()){
                int tw=Math.max(1,Math.min(720,texture.getWidth()/2)),th=Math.max(1,Math.min(1280,texture.getHeight()/2));
                if(textureBuffer==null||textureBuffer.getWidth()!=tw||textureBuffer.getHeight()!=th)
                    textureBuffer=Bitmap.createBitmap(tw,th,Bitmap.Config.ARGB_8888);
                Bitmap raw=texture.getBitmap(textureBuffer);
                if(raw!=null){
                    texture.getLocationOnScreen(textureOrigin);
                    textureScreen.set(textureOrigin[0],textureOrigin[1],textureOrigin[0]+texture.getWidth(),textureOrigin[1]+texture.getHeight());
                    textureReady=true;
                    image(texture,raw,"TEXTURE");
                    // Secondary surfaces use the full texture even when the sheet has no overlap.
                    invalidateNav();return;
                }
            }
            textureReady=false;
            SurfaceView sv=(SurfaceView)find(map,SurfaceView.class);
            if(sv!=null&&sv.isShown()&&sv.getHolder().getSurface().isValid()&&geometry(sv)){
                Rect surface=sv.getHolder().getSurfaceFrame();
                if(!surface.isEmpty()){
                    float sx=(float)surface.width()/sv.getWidth(),sy=(float)surface.height()/sv.getHeight();
                    Rect src=new Rect(Math.round(crop.left*sx),Math.round(crop.top*sy),Math.round(crop.right*sx),Math.round(crop.bottom*sy));
                    Bitmap dest=buffer();int epoch=++generation;inFlight=true;requestStarted=SystemClock.uptimeMillis();
                    final Rect requested=new Rect(crop), requestedLocal=new Rect(local);
                    PixelCopy.request(sv,src,dest,result->{if(epoch!=generation)return;inFlight=false;
                        if(valid(epoch)&&result==PixelCopy.SUCCESS&&geometry(sv)&&requested.equals(crop)&&requestedLocal.equals(local))publish(dest,"SURFACE");else{reason("MAP_PIXEL_COPY_RESULT_"+result);clear();}
                    },main);return;
                }
            }
            View source=MapSource.find(map);
            if(source==null){reason("MAP_NO_CAPTURE_SOURCE");clear();return;}
            if(!geometry(source))return;
            if(SystemClock.uptimeMillis()-lastSnapshot<350)return;
            lastSnapshot=SystemClock.uptimeMillis();
            int epoch=++generation;inFlight=true;requestStarted=SystemClock.uptimeMillis();
            if(!MapSource.request(source,bitmap->main.post(()->{
                if(epoch!=generation)return;
                inFlight=false;
                if(valid(epoch)){if(bitmap==null){reason("MAP_SNAPSHOT_EMPTY");clear();}else image(source,bitmap,"SNAPSHOT");}
            }))){inFlight=false;reason("MAP_SNAPSHOT_UNAVAILABLE");clear();}
        }catch(RuntimeException e){inFlight=false;reason("MAP_CAPTURE_EXCEPTION_"+e.getClass().getSimpleName());clear();}
    }
    @Override public void draw(Canvas c){
        float d=target.getResources().getDisplayMetrics().density;
        solid.setColor(0xff20242c);
        c.drawRoundRect(new RectF(getBounds()),24*d,24*d,solid);
        if(front!=null&&!frontLocal.isEmpty()){
            Rect area=new Rect(frontLocal);
            area.offset(getBounds().left,getBounds().top);
            if(getBounds().contains(area)){
                // Restore the aligned map beneath the rounded optical edge. The shader
                // itself still receives the identical source region, without stretching.
                c.drawBitmap(front,null,new RectF(area),copyPaint);
                if(optics.draw(c,area,front,24*d,2.8f*d)){
                if(!rendered){rendered=true;Log.i("MetropoleLiquid","GLASS_RENDERED visible="+area.width()+"x"+area.height());}
                }else{c.drawRoundRect(new RectF(getBounds()),24*d,24*d,solid);}
            }
        }
    }
    @Override public void onViewAttachedToWindow(View v){attached=true;generation++;focusObserver=v.getViewTreeObserver();focusObserver.addOnWindowFocusChangeListener(focusListener);onFocus(v.hasWindowFocus());}
    @Override public void onViewDetachedFromWindow(View v){attached=false;generation++;inFlight=false;main.removeCallbacks(tick);if(focusObserver!=null&&focusObserver.isAlive())focusObserver.removeOnWindowFocusChangeListener(focusListener);focusObserver=null;front=null;pending=null;textureBuffer=null;textureReady=false;textureScreen.setEmpty();frontLocal.setEmpty();invalidateNav();consumers.clear();optics.close();}
    @Override public void setAlpha(int a){}
    @Override public void setColorFilter(ColorFilter f){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
