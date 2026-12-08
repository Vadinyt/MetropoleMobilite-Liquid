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
    static final int GRAPHITE=0xff17191e, CARD=0xff292d35, TEXT=0xfff5f5f7, MUTED=0xffb9c0cb, ACCENT=0xffff9258;
    static final Set<String> ROWS=Set.of("line_item","line_item_v2","line_stop_item","schedules_stops_item","schedules_stops_item_v2","disruptions_states_subnetwork_disruption_item");
    static final Set<String> PAGES=Set.of("schedules_lines_fragment","schedules_stops_fragment","line_stops_fragment","disruptions_boards_fragment","favorite_view_fragment","favorites_lines_fragment","settings_fragment");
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
                    installed=true;install();XposedBridge.log("MetropoleLiquid: layout hooks ready");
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
                    if(!ROWS.contains(name)&&!PAGES.contains(name)&&!Set.of("main_instant_system_activity","home_fragment","home_bottom_sheet_fragment","home_search_bar","line_detail_tab_activity").contains(name))return;
                    View v=(View)p.getResult();
                    ViewGroup parent=(ViewGroup)p.args[1];
                    if(Boolean.TRUE.equals(p.args[2])&&parent!=null){
                        int old=(Integer)p.getObjectExtra("count");
                        if(parent.getChildCount()!=old+1)return;
                        v=parent.getChildAt(old);
                    }
                    if(v==null)return;
                    apply(name,v);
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
        GradientDrawable g=bg(v,CARD,18);g.setStroke(Math.max(1,Math.round(dp(v,0.5f))),0xff414751);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),g,null));
        v.setPadding(l,t,r,b);
    }
    private static void labels(View v,int color){
        if(v instanceof TextView && !(v instanceof Button)){
            TextView t=(TextView)v;int id=t.getId();
            // Only confirmed title / subtitle IDs; leave network badges and alerts untouched.
            if(id==0x7f0a0469||id==0x7f0a0521||id==0x7f0a0791||id==0x7f0a0193||id==0x7f0a084b)
                t.setTextColor(id==0x7f0a0791||id==0x7f0a0193?MUTED:color);
        }
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)labels(g.getChildAt(i),color);}
    }
    // Host resource IDs are not part of this module's generated R class.
    // Validate them using the host's runtime Resources before looking up the view.
    @android.annotation.SuppressLint("ResourceType")
    private static View hostView(View root,int id){
        if(root==null)return null;
        try{
            android.content.res.Resources resources=root.getResources();
            if(!PACKAGE.equals(resources.getResourcePackageName(id))
                    || !"id".equals(resources.getResourceTypeName(id)))return null;
            return root.findViewById(id);
        }catch(android.content.res.Resources.NotFoundException e){return null;}
    }
    private static void chrome(View root,int id){
        View v=hostView(root,id);if(v==null)return;set(v,GRAPHITE,0);
    }
    private static void apply(String name,View root){
        if(ROWS.contains(name)){
            View surface=root;
            if(name.equals("line_stop_item")&&root instanceof ViewGroup&&((ViewGroup)root).getChildCount()>0)surface=((ViewGroup)root).getChildAt(0);
            // Do not change colors of unknown disruption layouts.
            if(!name.equals("disruptions_states_subnetwork_disruption_item")){card(surface);labels(surface,TEXT);}
            return;
        }
        if(PAGES.contains(name)){
            // Light-compatible page surfaces where dynamic text colors are not yet audited.
            if(name.equals("schedules_lines_fragment")||name.equals("schedules_stops_fragment"))
                root.setBackgroundColor(0xfff3f4f6);
            return;
        }
        switch(name){
            case "main_instant_system_activity":
                // Only shared chrome; do not traverse ticket/account content.
                View nav=hostView(root,0x7f0a010b);
                if(nav!=null&&nav.getClass().getName().endsWith("BottomNavigationView")){
                    set(nav,GRAPHITE,20);
                    ColorStateList colors=new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{ACCENT,MUTED});
                    XposedHelpers.callMethod(nav,"setItemIconTintList",colors);
                    XposedHelpers.callMethod(nav,"setItemTextColor",colors);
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
                    if(Build.VERSION.SDK_INT>=33){
                        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                            @Override public void onViewAttachedToWindow(View v){
                                v.post(()->{try{
                                    if(!v.isAttachedToWindow())return;
                                    View home=hostView(v.getRootView(),0x7f0a06b4);
                                    View map=home==null?null:hostView(home,0x7f0a04a3);
                                    if(map==null||!map.getClass().getName().endsWith("GenericMapTouchableWrapperLayout"))return;
                                    if(!(target.getBackground() instanceof MapGlass))target.setBackground(new MapGlass(target,map));
                                }catch(Throwable e){XposedBridge.log("MetropoleLiquid: map fallback "+e);}});
                            }
                            @Override public void onViewDetachedFromWindow(View v){}
                        });
                    }
                }
                break;
            case "line_detail_tab_activity":
                chrome(root,0x7f0a0335);chrome(root,0x7f0a0863);chrome(root,0x7f0a0722);break;
            default: break;
        }
    }
}
