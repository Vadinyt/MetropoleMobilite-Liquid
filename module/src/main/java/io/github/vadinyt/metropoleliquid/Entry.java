// SPDX-License-Identifier: GPL-3.0-only
package io.github.vadinyt.metropoleliquid;
import android.app.Application;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.util.Set;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class Entry implements IXposedHookLoadPackage {
    static final String PACKAGE="fr.cityway.maas.leticket";
    static final long VERSION=29212333L;
    static final int GRAPHITE=0xff101218, CARD=0xff20242c, TEXT=0xfff5f5f7, MUTED=0xffb9c0cb, ACCENT=0xffff9258;
    static final Set<String> ROWS=Set.of("line_item","line_item_v2","line_stop_item","schedules_stops_item","schedules_stops_item_v2","disruptions_states_subnetwork_disruption_item");
    static final Set<String> PAGES=Set.of("schedules_lines_fragment","schedules_stops_fragment","line_stops_fragment","disruptions_boards_fragment","favorite_view_fragment","favorites_lines_fragment","favorites_nextdepartures_v2_fragment","favorite_next_departures_no_favorites_layout","favorite_no_favorite_layout");
    private boolean installed;
    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) throws Throwable{
        if(!PACKAGE.equals(lp.packageName)||!PACKAGE.equals(lp.processName))return;
        XposedHelpers.findAndHookMethod(Application.class,"attach",Context.class,new XC_MethodHook(){
            @Override protected void afterHookedMethod(MethodHookParam p){
                if(installed)return;
                Context ctx=(Context)p.args[0];
                try{
                    if(ctx.getPackageManager().getPackageInfo(PACKAGE,0).getLongVersionCode()!=VERSION){
                        XposedBridge.log("MetropoleLiquid: unsupported app version; no hooks installed");return;
                    }
                    installed=true;android.util.Log.i("MetropoleLiquid","MODULE_VERSION=0.10.0-alpha");MapSource.install(lp.classLoader);MenuPalette.install(ctx,lp.classLoader);DialogAndLoginTheme.install();install();XposedBridge.log("MetropoleLiquid: layout hooks ready");
                }catch(Throwable e){XposedBridge.log(e);}
            }
        });
    }
    private void install(){
        XposedHelpers.findAndHookMethod(LayoutInflater.class,"inflate",int.class,ViewGroup.class,boolean.class,new XC_MethodHook(){
            @Override protected void beforeHookedMethod(MethodHookParam p){
                ViewGroup parent=(ViewGroup)p.args[1];
                p.setObjectExtra("count",parent==null?0:parent.getChildCount());
            }
            @Override protected void afterHookedMethod(MethodHookParam p){
                if(p.hasThrowable())return;
                try{
                    LayoutInflater i=(LayoutInflater)p.thisObject;
                    String name=i.getContext().getResources().getResourceEntryName((Integer)p.args[0]);
                    if(!DialogAndLoginTheme.supports(name)&&!ThemeViews.supports(name)&&!ROWS.contains(name)&&!PAGES.contains(name)&&!Set.of("main_instant_system_activity","home_fragment","home_bottom_sheet_fragment","home_search_bar","line_detail_tab_activity","disruptions_v2_activity","nextdeparturesmap_activity","toolbar_background_layout","home_bottom_sheet_item_header").contains(name))return;
                    View v=(View)p.getResult();
                    ViewGroup parent=(ViewGroup)p.args[1];
                    if(Boolean.TRUE.equals(p.args[2])&&parent!=null){
                        int old=(Integer)p.getObjectExtra("count");
                        if(parent.getChildCount()!=old+1)return;
                        v=parent.getChildAt(old);
                    }
                    if(v==null)return;
                    apply(name,v);
                    ThemeViews.apply(name,v);
                    DialogAndLoginTheme.apply(name,v);
                }catch(Throwable e){XposedBridge.log("MetropoleLiquid: layout fallback "+e);}
            }
        });
    }
    private static float dp(View v,float n){return v.getResources().getDisplayMetrics().density*n;}
    private static GradientDrawable bg(View v,int color,float rad){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(v,rad));return d;
    }
    private static void set(View v,int color,float radius){
        if(v==null)return;
        int l=v.getPaddingLeft(),t=v.getPaddingTop(),r=v.getPaddingRight(),b=v.getPaddingBottom();
        v.setBackground(bg(v,color,radius));v.setPadding(l,t,r,b);
    }
    private static void card(View v){
        if(v==null)return;
        int l=v.getPaddingLeft(),t=v.getPaddingTop(),r=v.getPaddingRight(),b=v.getPaddingBottom();
        GradientDrawable g=bg(v,CARD,12);g.setStroke(Math.max(1,Math.round(dp(v,0.5f))),0xff414751);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),g,null));
        v.setPadding(l,t,r,b);
    }
    private static void labels(View v,int color){
        if(v instanceof TextView && !(v instanceof Button)){
            TextView t=(TextView)v;int id=t.getId();
            // Only confirmed title / subtitle IDs; leave network badges and alerts untouched.
            if(id==0x7f0a0469||id==0x7f0a0521||id==0x7f0a0791||id==0x7f0a0193||id==0x7f0a084b||id==0x7f0a026f)
                t.setTextColor(id==0x7f0a0791||id==0x7f0a0193?MUTED:color);
        }
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)labels(g.getChildAt(i),color);}
    }
    // Host resource IDs are not part of this module's generated R class.
    // Validate them using the host's runtime Resources before looking up the view.
    @android.annotation.SuppressLint("ResourceType")
    static View hostView(View root,int id){
        if(root==null)return null;
        try{
            android.content.res.Resources resources=root.getResources();
            if(!PACKAGE.equals(resources.getResourcePackageName(id))
                    || !"id".equals(resources.getResourceTypeName(id)))return null;
            return root.findViewById(id);
        }catch(android.content.res.Resources.NotFoundException e){return null;}
    }
    private static void chrome(View root,int id){
        View v=hostView(root,id);if(v==null)return;
        if(XposedHelpers.getAdditionalInstanceField(v,"liquidChrome")!=null)return;
        XposedHelpers.setAdditionalInstanceField(v,"liquidChrome",Boolean.TRUE);
        final Drawable surface=bg(v,GRAPHITE,0);
        v.setBackgroundTintList(null);
        v.setBackground(surface);
        observe(v,()->{
            if(v.getBackground()!=surface){v.setBackgroundTintList(null);v.setBackground(surface);}
            if(v instanceof android.widget.TextView){
                TextView t=(TextView)v;if(t.getCurrentTextColor()!=TEXT)t.setTextColor(TEXT);
            }
            if(v.getClass().getName().endsWith("TabLayout")){
                ColorStateList colors=new ColorStateList(new int[][]{new int[]{android.R.attr.state_selected},new int[]{}},new int[]{TEXT,MUTED});
                Object existing=XposedHelpers.callMethod(v,"getTabTextColors");
                if(!colors.equals(existing))XposedHelpers.callMethod(v,"setTabTextColors",colors);
            }
            View bg=hostView(v,0x7f0a0867);if(bg!=null&&bg.getAlpha()!=0f)bg.setAlpha(0f);
            WindowInsetsController c=v.getWindowInsetsController();
            if(c!=null&&(c.getSystemBarsAppearance()&WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS)!=0)
                c.setSystemBarsAppearance(0,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        });
    }
    static void observe(View v,Runnable action){
        ViewTreeObserver.OnPreDrawListener listener=()->{
            if(v.isShown())try{action.run();}catch(RuntimeException ignored){}
            return true;
        };
        View.OnAttachStateChangeListener attach=new View.OnAttachStateChangeListener(){
            @Override public void onViewAttachedToWindow(View view){view.getViewTreeObserver().addOnPreDrawListener(listener);}
            @Override public void onViewDetachedFromWindow(View view){
                if(view.getViewTreeObserver().isAlive())view.getViewTreeObserver().removeOnPreDrawListener(listener);
            }
        };
        v.addOnAttachStateChangeListener(attach);
        if(v.isAttachedToWindow())attach.onViewAttachedToWindow(v);
    }
    private static void navColors(View v,boolean selected){
        int color=selected?ACCENT:TEXT;
        if(v instanceof TextView){
            TextView t=(TextView)v;if(t.getCurrentTextColor()!=color)t.setTextColor(color);
        }else if(v instanceof ImageView){
            ImageView image=(ImageView)v;ColorStateList tint=ColorStateList.valueOf(color);
            if(!tint.equals(image.getImageTintList()))image.setImageTintList(tint);
        }
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++)navColors(group.getChildAt(i),selected);
        }
    }
    private static void navItems(View view,int selected){
        if(view.getClass().getName().endsWith("NavigationItemView")||view.getClass().getName().endsWith("NavigationBarItemView")){
            navColors(view,view.getId()==selected||view.isSelected());return;
        }
        if(view instanceof ViewGroup){
            ViewGroup g=(ViewGroup)view;
            for(int i=0;i<g.getChildCount();i++)navItems(g.getChildAt(i),selected);
        }
    }
    private static View selectedNavItem(View v,int selected){
        if(v.getId()==selected && (v.getClass().getName().endsWith("NavigationItemView")||v.getClass().getName().endsWith("NavigationBarItemView")))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View hit=selectedNavItem(g.getChildAt(i),selected);if(hit!=null)return hit;}}
        return null;
    }
    private static void animateNav(View nav,int selected){
        Object previous=XposedHelpers.getAdditionalInstanceField(nav,"liquidSelected");
        if(Integer.valueOf(selected).equals(previous))return;
        XposedHelpers.setAdditionalInstanceField(nav,"liquidSelected",selected);
        if(previous==null||!android.animation.ValueAnimator.areAnimatorsEnabled())return;
        if(previous instanceof Integer){
            View old=selectedNavItem(nav,(Integer)previous);
            if(old!=null){old.animate().cancel();old.setScaleX(1f);old.setScaleY(1f);}
        }
        View item=selectedNavItem(nav,selected);
        if(item==null)return;
        item.animate().cancel();item.setScaleX(.94f);item.setScaleY(.94f);
        item.animate().scaleX(1f).scaleY(1f).setDuration(180)
            .setInterpolator(new android.view.animation.DecelerateInterpolator(1.7f)).start();
    }
    private static void styleNav(View nav){
        if(XposedHelpers.getAdditionalInstanceField(nav,"liquidNav")!=null)return;
        XposedHelpers.setAdditionalInstanceField(nav,"liquidNav",Boolean.TRUE);
        final Drawable surface=new InsetDrawable(new HomeNavGlass(nav),Math.round(dp(nav,10)),0,Math.round(dp(nav,10)),Math.round(dp(nav,4)));
        nav.setBackgroundTintList(null);nav.setBackground(surface);
        ColorStateList colors=new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{ACCENT,TEXT});
        observe(nav,()->{
            if(nav.getBackgroundTintList()!=null)nav.setBackgroundTintList(null);
            if(nav.getBackground()!=surface)nav.setBackground(surface);
            if(!colors.equals(XposedHelpers.callMethod(nav,"getItemIconTintList")))XposedHelpers.callMethod(nav,"setItemIconTintList",colors);
            if(!colors.equals(XposedHelpers.callMethod(nav,"getItemTextColor")))XposedHelpers.callMethod(nav,"setItemTextColor",colors);
            Object selected=XposedHelpers.callMethod(nav,"getSelectedItemId");
            if(selected instanceof Integer){navItems(nav,(Integer)selected);animateNav(nav,(Integer)selected);}
        });
    }
    // Only neutral text on audited empty-state layouts. Preserve semantic route / warning colors.
    private static void emptyLabels(View v){
        if(v instanceof TextView && !(v instanceof Button)){
            TextView t=(TextView)v;t.setTextColor(TEXT);
        }
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)emptyLabels(g.getChildAt(i));}
    }
    private static void attachMap(View root,View target,int attempt){
        if(!root.isAttachedToWindow())return;
        View home=hostView(root.getRootView(),0x7f0a06b4);
        View map=home==null?null:hostView(home,0x7f0a04a3);
        if(map!=null&&map.getClass().getName().endsWith("GenericMapTouchableWrapperLayout")){
            if(!(target.getBackground() instanceof MapGlass)){
                target.setBackground(new MapGlass(target,map));
                android.util.Log.i("MetropoleLiquid","MAP_GLASS_ATTACHED");
            }
        }else if(attempt<12)root.postDelayed(()->attachMap(root,target,attempt+1),250);
        else android.util.Log.i("MetropoleLiquid","MAP_WRAPPER_NOT_FOUND");
    }
    private static void apply(String name,View root){
        if(ROWS.contains(name)){
            View surface=root;
            if(name.equals("line_stop_item")&&root instanceof ViewGroup&&((ViewGroup)root).getChildCount()>0)surface=((ViewGroup)root).getChildAt(0);
            // Do not change colors of unknown disruption layouts.
            card(surface);labels(surface,TEXT);
            return;
        }
        if(PAGES.contains(name)){
            switch(name){
                case "schedules_lines_fragment":
                case "schedules_stops_fragment":
                case "line_stops_fragment":
                    root.setBackgroundColor(GRAPHITE);
                    for(int id:new int[]{0x7f0a0674,0x7f0a0673,0x7f0a0787}){
                        View list=hostView(root,id);if(list!=null)list.setBackgroundColor(GRAPHITE);
                    }
                    break;
                case "favorite_next_departures_no_favorites_layout":
                case "favorite_no_favorite_layout":
                    root.setBackgroundColor(GRAPHITE);emptyLabels(root);break;
                case "favorites_lines_fragment":
                case "favorite_view_fragment":
                case "favorites_nextdepartures_v2_fragment":
                    root.setBackgroundColor(GRAPHITE);
                    View empty=hostView(root,0x7f0a02b4);
                    if(empty!=null){empty.setBackgroundColor(GRAPHITE);emptyLabels(empty);}
                    break;
                // The traffic header is Compose, and can contain its own light palette.
                // Keep its page light until all semantic colors are audited.
                default:break;
            }
            return;
        }
        switch(name){
            case "main_instant_system_activity":
                // Root and fragment-host underlay, not the fragment contents.
                root.setBackgroundColor(GRAPHITE);
                View host=hostView(root,0x7f0a04a2);
                if(host!=null)host.setBackgroundColor(GRAPHITE);
                View nav=hostView(root,0x7f0a010b);
                if(nav!=null&&nav.getClass().getName().endsWith("BottomNavigationView")){
                    styleNav(nav);
                }
                chrome(root,0x7f0a049b);chrome(root,0x7f0a049d);chrome(root,0x7f0a07ae);
                break;
            case "home_search_bar":
                View search=hostView(root,0x7f0a034a);
                if(search!=null&&search.getClass().getName().endsWith("MaterialCardView")){
                    XposedHelpers.callMethod(search,"setRadius",dp(search,22));
                }
                break;
            case "home_bottom_sheet_fragment":
                View target=hostView(root,0x7f0a0112);
                if(target!=null){
                    set(target,GRAPHITE,24);
                    View oldSurface=hostView(root,0x7f0a0110);
                    if(oldSurface!=null&&oldSurface.getClass()==View.class)oldSurface.setBackgroundColor(Color.TRANSPARENT);
                    if(Build.VERSION.SDK_INT>=33){
                        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                            @Override public void onViewAttachedToWindow(View v){
                                v.post(()->{try{attachMap(v,target,0);}catch(Throwable e){XposedBridge.log("MetropoleLiquid: map fallback "+e);}});
                            }
                            @Override public void onViewDetachedFromWindow(View v){}
                        });
                    }
                }
                break;
            case "toolbar_background_layout":
                if(root instanceof ImageView)root.setAlpha(0f);break;
            case "home_bottom_sheet_item_header":
                labels(root,TEXT);break;
            case "disruptions_v2_activity":
            case "nextdeparturesmap_activity":
                chrome(root,0x7f0a0863);break;
            case "line_detail_tab_activity":
                chrome(root,0x7f0a0335);chrome(root,0x7f0a0863);chrome(root,0x7f0a0722);break;
            default: break;
        }
    }
}
