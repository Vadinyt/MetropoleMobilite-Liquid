// SPDX-License-Identifier: GPL-3.0-only
package io.github.vadinyt.metropoleliquid;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.view.View;
import android.view.WindowInsetsController;
import java.lang.reflect.Method;
import java.util.Map;
import de.robv.android.xposed.*;

/** Palette overrides limited to verified menu composables. No global theme mutation. */
final class MenuPalette {
    private static final String PREFIX="com.instantsystem.menu.menu.ui.";
    private static final Map<String,Integer> COLORS=Map.ofEntries(
        Map.entry("getBackground",0xff101218),Map.entry("getSurface",0xff20242c),
        Map.entry("getGreySurface",0xff303641),Map.entry("getLightGreySurface",0xff292f38),
        Map.entry("getOnSurface",0xfff5f5f7),Map.entry("getOnBackground",0xfff5f5f7),
        Map.entry("getDarkGreyText",0xffc7cdd7),Map.entry("getLightGreyText",0xffb9c0cb),
        Map.entry("getPrimary",0xffff9258),Map.entry("getPrimaryVariant",0xffca754b),
        Map.entry("getOnPrimary",0xff17191e),Map.entry("getNetworkGradientStart",0xff20242c),
        Map.entry("getNetworkGradientEnd",0xff101218));
    private static boolean logged;
    private static boolean menuCall(){
        boolean match=false;
        for(StackTraceElement frame:Thread.currentThread().getStackTrace()){
            String name=frame.getClassName();
            if(name.startsWith(PREFIX+"MenuHeader")||name.startsWith(PREFIX+"MenuUserHeader")
                    ||name.startsWith(PREFIX+"UserMenuCard"))return false;
            if(name.startsWith(PREFIX)||name.startsWith("com.instantsystem.menu.menu.MenuFragment$SetContent"))
                match=true;
        }
        return match;
    }
    private static long packed(int argb){return ((long)argb&0xffffffffL)<<32;}
    static void install(Context context,ClassLoader loader){
        int count=0;
        for(String owner:new String[]{"com.instantsystem.design.compose.util.InstantColors","androidx.compose.material.Colors"}){
            try{
                Class<?> c=Class.forName(owner,false,loader);
                for(Method m:c.getDeclaredMethods()){
                    if(m.getReturnType()!=long.class||m.getParameterCount()!=0)continue;
                    String key=m.getName().split("-",2)[0];
                    Integer color=COLORS.get(key);if(color==null)continue;
                    final long value=packed(color);
                    XposedBridge.hookMethod(m,new XC_MethodHook(){
                        @Override protected void afterHookedMethod(MethodHookParam p){
                            if(!p.hasThrowable()&&menuCall()){
                                p.setResult(value);
                                if(!logged){logged=true;Log.i("MetropoleLiquid","MENU_COMPOSE_PALETTE_ACTIVE");}
                            }
                        }
                    });count++;
                }
            }catch(Throwable e){Log.w("MetropoleLiquid","MENU_PALETTE_UNAVAILABLE "+owner,e);}
        }
        // The original menu gradient is a dedicated drawable; replace only this resource,
        // only while composing the menu. Preserve the white logo mask and official logo.
        int gradient=context.getResources().getIdentifier("img_background_menu","drawable",Entry.PACKAGE);
        if(gradient!=0){
            try{
                XposedHelpers.findAndHookMethod(Resources.class,"getDrawable",int.class,Resources.Theme.class,new XC_MethodHook(){
                    @Override protected void afterHookedMethod(MethodHookParam p){
                        if(!p.hasThrowable()&&(Integer)p.args[0]==gradient&&menuCall()){
                            p.setResult(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                                new int[]{0xff242832,0xff101218}));
                        }
                    }
                });
            }catch(Throwable e){Log.w("MetropoleLiquid","MENU_GRADIENT_UNAVAILABLE",e);}
        }
        Log.i("MetropoleLiquid","MENU_PALETTE_HOOKS="+count);
        try{
            Class<?> fragment=Class.forName("com.instantsystem.menu.menu.MenuFragment",false,loader);
            XposedHelpers.findAndHookMethod(fragment,"onViewCreated",View.class,android.os.Bundle.class,new XC_MethodHook(){
                @Override protected void afterHookedMethod(MethodHookParam p){
                    if(p.hasThrowable())return;
                    View view=(View)p.args[0];
                    Entry.observe(view,()->{
                        WindowInsetsController c=view.getWindowInsetsController();
                        // The official logo header remains light.
                        if(c!=null&&(c.getSystemBarsAppearance()&WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS)==0)
                            c.setSystemBarsAppearance(WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                    });
                }
            });
        }catch(Throwable e){Log.w("MetropoleLiquid","MENU_STATUS_BAR_UNAVAILABLE",e);}
    }
}
