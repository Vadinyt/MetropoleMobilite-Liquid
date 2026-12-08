// SPDX-License-Identifier: GPL-3.0-only
package io.github.vadinyt.metropoleliquid;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.util.Log;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.ArrayList;
import de.robv.android.xposed.*;

/** One app-owned map texture per search header, never a screen/window capture.
 * Retains the last good frame during window transitions; captures only with focus. */
final class MapHeaderGlass implements View.OnAttachStateChangeListener {
    private static final int TEXT=0xfff5f5f7, MUTED=0xffc7cdd7;
    private static final ColorStateList TRANSPARENT=ColorStateList.valueOf(Color.TRANSPARENT), WHITE=ColorStateList.valueOf(TEXT);
    private static final WeakHashMap<View,WeakReference<Part>> PARTS=new WeakHashMap<>();
    private final View root;
    private final ArrayList<Part> parts=new ArrayList<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=this::capture;
    private final ViewTreeObserver.OnWindowFocusChangeListener focus=this::focus;
    private ViewTreeObserver observer;
    private TextureView texture;
    private Bitmap frame;
    private boolean attached, reported;
    private int misses;
    private final Rect visible=new Rect();
    private final int[] origin=new int[2];
    private MapHeaderGlass(View root){this.root=root;}

    static void install(){
        XposedHelpers.findAndHookMethod(View.class,"draw",Canvas.class,new XC_MethodHook(){
            @Override protected void beforeHookedMethod(MethodHookParam p){
                WeakReference<Part> ref=PARTS.get((View)p.thisObject);
                Part part=ref==null?null:ref.get();
                if(part!=null)try{part.draw((Canvas)p.args[0]);}catch(RuntimeException e){part.logFailure(e);}
            }
        });
    }
    static void attach(View root,boolean home){
        if(XposedHelpers.getAdditionalInstanceField(root,"mapHeaderGlass")!=null)return;
        MapHeaderGlass controller=new MapHeaderGlass(root);
        // IDs verified directly in home_search_bar.xml and proximity_v2_search_bar.xml.
        int[] ids=home?new int[]{0x7f0a034a,0x7f0a00c5,0x7f0a048d,0x7f0a042f,0x7f0a00b5}
                :new int[]{0x7f0a06d6,0x7f0a03ee,0x7f0a0045,0x7f0a004a,0x7f0a0043,0x7f0a0049};
        for(int i=0;i<ids.length;i++){
            View view=Entry.hostView(root,ids[i]);
            if(view==null)continue;
            String type=view.getClass().getName();
            if(i==0&&!type.endsWith("MaterialCardView"))continue;
            if(i!=0&&!(view instanceof ImageButton))continue;
            controller.parts.add(new Part(view,i==0));
        }
        if(controller.parts.isEmpty())return;
        XposedHelpers.setAdditionalInstanceField(root,"mapHeaderGlass",controller);
        if(home){
            View backing=Entry.hostView(root,0x7f0a06df);
            if(backing!=null&&backing.getClass()==View.class)backing.setBackgroundColor(Color.TRANSPARENT);
        }
        for(Part part:controller.parts)part.prepare();
        Entry.observe(root,()->{for(Part part:controller.parts)part.reconcile();});
        root.addOnAttachStateChangeListener(controller);
        if(root.isAttachedToWindow())controller.onViewAttachedToWindow(root);
        Log.i("MetropoleLiquid","MAP_HEADER_ATTACHED layout="+(home?"home":"proximity")+" parts="+controller.parts.size());
    }

    // The primary detail action is a native MaterialButton above the home map.
    static void attachDetailAction(View root){
        if(XposedHelpers.getAdditionalInstanceField(root,"mapDetailGlass")!=null)return;
        View button=Entry.hostView(root,0x7f0a024e);
        if(!(button instanceof Button)||!button.getClass().getName().endsWith("MaterialButton"))return;
        MapHeaderGlass controller=new MapHeaderGlass(root);
        Part part=new Part(button,false);
        controller.parts.add(part);
        XposedHelpers.setAdditionalInstanceField(root,"mapDetailGlass",controller);
        part.prepare();
        Entry.observe(root,()->{if(button.isShown())part.reconcile();});
        root.addOnAttachStateChangeListener(controller);
        if(root.isAttachedToWindow())controller.onViewAttachedToWindow(root);
        Log.i("MetropoleLiquid","STOP_DETAIL_MAP_ACTION_ATTACHED");
    }

    private TextureView choose(View view){
        if(view instanceof TextureView){
            TextureView t=(TextureView)view;
            return t.isAvailable()&&t.isShown()&&t.getGlobalVisibleRect(visible)&&visible.width()>0&&visible.height()>0?t:null;
        }
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){TextureView t=choose(group.getChildAt(i));if(t!=null)return t;}
        }
        return null;
    }
    private TextureView mapTexture(View v){
        // Restrict selection to the application's actual map wrapper.
        if(v.getClass().getName().endsWith("GenericMapTouchableWrapperLayout")&&v.isShown()){
            TextureView t=choose(v);
            if(t!=null){
                t.getLocationOnScreen(origin);
                Rect extent=new Rect(origin[0],origin[1],origin[0]+t.getWidth(),origin[1]+t.getHeight());
                for(Part part:parts){
                    if(!part.view.isShown())continue;
                    part.view.getLocationOnScreen(part.position);
                    if(extent.contains(part.position[0],part.position[1]))return t;
                }
            }
        }
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){TextureView t=mapTexture(g.getChildAt(i));if(t!=null)return t;}}
        return null;
    }
    private void focus(boolean focused){
        handler.removeCallbacks(tick);
        if(!attached)return;
        if(focused)handler.post(tick);
        else Log.i("MetropoleLiquid","HEADER_CAPTURE_PAUSED");
    }
    private void capture(){
        if(!attached||!root.hasWindowFocus())return;
        handler.postDelayed(tick,100);
        if(!root.isShown()||root.getWindowVisibility()!=View.VISIBLE)return;
        boolean visiblePart=false;
        for(Part part:parts)if(part.view.isShown()){visiblePart=true;break;}
        if(!visiblePart){if(texture!=null||frame!=null){texture=null;frame=null;for(Part part:parts)part.reset();}return;}
        try{
            TextureView t=mapTexture(root.getRootView());
            if(t==null){if(++misses==10)Log.i("MetropoleLiquid","MAP_HEADER_TEXTURE_UNAVAILABLE");return;}
            if(t!=texture){texture=t;frame=null;for(Part part:parts)part.reset();}
            int w=Math.max(1,Math.min(720,t.getWidth()/2)),h=Math.max(1,Math.min(1280,t.getHeight()/2));
            if(frame==null||frame.getWidth()!=w||frame.getHeight()!=h)frame=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            Bitmap raw=t.getBitmap(frame);if(raw==null)return;
            t.getLocationOnScreen(origin);
            for(Part part:parts)part.update(t,raw,origin);
            if(!reported){reported=true;Log.i("MetropoleLiquid","MAP_HEADER_TEXTURE_READY");}
        }catch(RuntimeException e){if(misses++==0)Log.w("MetropoleLiquid","MAP_HEADER_CAPTURE_FALLBACK",e);}
    }

    @Override public void onViewAttachedToWindow(View v){
        attached=true;
        observer=v.getViewTreeObserver();
        observer.addOnWindowFocusChangeListener(focus);
        for(Part part:parts){PARTS.put(part.view,new WeakReference<>(part));part.prepare();}
        focus(v.hasWindowFocus());
    }
    @Override public void onViewDetachedFromWindow(View v){
        attached=false;handler.removeCallbacks(tick);
        if(observer!=null&&observer.isAlive())observer.removeOnWindowFocusChangeListener(focus);
        observer=null;texture=null;frame=null;
        for(Part part:parts){PARTS.remove(part.view);part.reset();}
    }

    private static final class Part {
        final View view;
        final boolean pill;
        final int[] position=new int[2];
        final Optics optics=new Optics();
        final Paint paint=new Paint(3);
        final Rect bounds=new Rect(),crop=new Rect();
        Bitmap sample, spare;
        boolean logged,failed;
        Part(View view,boolean pill){this.view=view;this.pill=pill;}
        void prepare(){
            if(pill)XposedHelpers.callMethod(view,"setStrokeColor",Color.TRANSPARENT);
            reconcile();
        }
        void reconcile(){
            if(pill){
                Object color=XposedHelpers.callMethod(view,"getCardBackgroundColor");
                if(!(color instanceof ColorStateList)||((ColorStateList)color).getDefaultColor()!=Color.TRANSPARENT)
                    XposedHelpers.callMethod(view,"setCardBackgroundColor",Color.TRANSPARENT);
                styleChildren(view);
            }else{
                if(!TRANSPARENT.equals(view.getBackgroundTintList()))view.setBackgroundTintList(TRANSPARENT);
                if(view instanceof Button){
                    Button b=(Button)view;
                    if(!WHITE.equals(b.getTextColors()))b.setTextColor(WHITE);
                    if(!TRANSPARENT.equals(XposedHelpers.callMethod(b,"getStrokeColor")))
                        XposedHelpers.callMethod(b,"setStrokeColor",TRANSPARENT);
                }
                if(view instanceof ImageView&&!WHITE.equals(((ImageView)view).getImageTintList()))
                    ((ImageView)view).setImageTintList(WHITE);
            }
        }
        private void styleChildren(View v){
            if(v instanceof TextView){
                TextView text=(TextView)v;
                if(text.getCurrentTextColor()!=TEXT)text.setTextColor(TEXT);
                if(text.getCurrentHintTextColor()!=MUTED)text.setHintTextColor(MUTED);
                if(v instanceof Button){
                    if(!TRANSPARENT.equals(v.getBackgroundTintList()))v.setBackgroundTintList(TRANSPARENT);
                    if(v.getClass().getName().endsWith("MaterialButton")&&!WHITE.equals(XposedHelpers.callMethod(v,"getIconTint")))
                        XposedHelpers.callMethod(v,"setIconTint",WHITE);
                }
            }else if(v instanceof ImageView&&!WHITE.equals(((ImageView)v).getImageTintList()))((ImageView)v).setImageTintList(WHITE);
            if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)styleChildren(g.getChildAt(i));}
        }
        void update(TextureView source,Bitmap raw,int[] sourceOrigin){
            if(!view.isShown()||view.getWidth()<=0||view.getHeight()<=0)return;
            view.getLocationOnScreen(position);
            int l=position[0]-sourceOrigin[0],t=position[1]-sourceOrigin[1],w=view.getWidth(),h=view.getHeight();
            if(l<0||t<0||l+w>source.getWidth()||t+h>source.getHeight()){
                if(sample!=null){sample=null;view.invalidate();}return;
            }
            float sx=(float)raw.getWidth()/source.getWidth(),sy=(float)raw.getHeight()/source.getHeight();
            crop.set(Math.round(l*sx),Math.round(t*sy),Math.round((l+w)*sx),Math.round((t+h)*sy));
            if(crop.isEmpty())return;
            int bw=Math.max(1,crop.width()),bh=Math.max(1,crop.height());
            if(spare==null||spare.getWidth()!=bw||spare.getHeight()!=bh)spare=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
            new Canvas(spare).drawBitmap(raw,crop,new Rect(0,0,bw,bh),paint);
            Bitmap old=sample;sample=spare;spare=old;
            view.invalidate();
        }
        void draw(Canvas canvas){
            if(view.getWidth()<=0||view.getHeight()<=0)return;
            bounds.set(0,0,view.getWidth(),view.getHeight());
            float d=view.getResources().getDisplayMetrics().density;
            float radius=Math.min(bounds.width(),bounds.height())/2f;
            if(view.isEnabled()&&optics.draw(canvas,bounds,sample,radius,2.4f*d)){
                if(!logged){logged=true;Log.i("MetropoleLiquid",pill?"MAP_SEARCH_GLASS_RENDERED":"MAP_CONTROL_GLASS_RENDERED");}
            }else{
                paint.setColor(view.isEnabled()?0xff20242c:0xff343842);
                canvas.drawRoundRect(new RectF(bounds),radius,radius,paint);
                paint.setColor(Color.WHITE);
            }
        }
        void logFailure(RuntimeException e){if(!failed){failed=true;Log.w("MetropoleLiquid","MAP_HEADER_DRAW_FALLBACK",e);}}
        void reset(){sample=null;spare=null;optics.close();view.invalidate();}
    }
}
