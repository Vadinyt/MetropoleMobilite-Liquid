// SPDX-License-Identifier: GPL-3.0-only
package io.github.vadinyt.metropoleliquid;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.Set;
import de.robv.android.xposed.*;

final class DialogAndLoginTheme {
    private static final String TAG="MetropoleLiquid";
    private static final int BG=0xff101218, SURFACE=0xff20242c, TEXT=0xfff5f5f7,
        MUTED=0xffc7cdd7, ACCENT=0xffffa577;
    // Layouts verified in versionCode 29212333. Never include generic WebViews,
    // terms of use, checkout, ticketing, payment or external browser activities.
    private static final Set<String> LOGIN_LAYOUTS=Set.of(
        "authentication_openid_login_fragment","keycloak_auth_fragment",
        "authentication_webview_fragment","authentication_openid_main_fragment");
    static boolean supports(String name){return LOGIN_LAYOUTS.contains(name);}

    private static View host(View root,int id){return Entry.hostView(root,id);}
    private static void color(View view,int color){
        if(view instanceof TextView)((TextView)view).setTextColor(color);
    }

    static void install(){
        // App process only. The Android permission controller is not hooked.
        // Match the exact local app's foreground location rationale text and layout;
        // never touch the permission request, buttons' listeners or consent result.
        try{
            XposedHelpers.findAndHookMethod(Dialog.class,"show",new XC_MethodHook(){
                @Override protected void afterHookedMethod(MethodHookParam p){
                    if(p.hasThrowable())return;
                    Dialog dialog=(Dialog)p.thisObject;
                    if(!themeLocation(dialog)){
                        Window w=dialog.getWindow();
                        if(w!=null)w.getDecorView().post(()->themeLocation(dialog));
                    }
                }
            });
        }catch(Throwable e){Log.w(TAG,"LOCATION_DIALOG_STYLE_UNAVAILABLE",e);}
    }

    // The string identifiers belong to the host application, not this module's R class.
    @android.annotation.SuppressLint("DiscouragedApi")
    private static boolean matchesHostText(Resources res,TextView view,String name){
        int id=res.getIdentifier(name,"string",Entry.PACKAGE);
        return id!=0&&Entry.PACKAGE.equals(res.getResourcePackageName(id))
            &&"string".equals(res.getResourceTypeName(id))
            &&res.getText(id).toString().contentEquals(view.getText());
    }

    private static boolean themeLocation(Dialog dialog){
        try{
            if(!dialog.isShowing()||!Entry.PACKAGE.equals(dialog.getContext().getPackageName()))return false;
            Window window=dialog.getWindow();if(window==null)return false;
            View decor=window.getDecorView();
            View title=host(decor,0x7f0a084b),message=host(decor,0x7f0a00f4);
            View animation=host(decor,0x7f0a0094);
            if(!(title instanceof TextView)||!(message instanceof TextView)||animation==null)return false;
            Resources res=dialog.getContext().getResources();
            if(!matchesHostText(res,(TextView)title,"main_request_location_permission_title")
                    ||!matchesHostText(res,(TextView)message,"main_request_location_permission_message"))return false;
            if(XposedHelpers.getAdditionalInstanceField(dialog,"liquidLocationStyle")!=null)return true;
            float density=decor.getResources().getDisplayMetrics().density;
            Drawable old=decor.getBackground();
            Rect insets=new Rect();
            if(old!=null)old.getPadding(insets);
            GradientDrawable panel=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff303641,SURFACE,BG});
            panel.setCornerRadius(26*density);
            panel.setStroke(Math.max(1,Math.round(.7f*density)),0xff59616d);
            window.setBackgroundDrawable(new InsetDrawable(panel,
                Math.max(0,insets.left),Math.max(0,insets.top),
                Math.max(0,insets.right),Math.max(0,insets.bottom)));
            color(title,TEXT);color(message,MUTED);
            color(host(decor,0x7f0a035c),MUTED);
            color(host(decor,0x7f0a0188),TEXT);
            // Equal contrast and emphasis for both original decisions.
            for(int id:new int[]{android.R.id.button1,android.R.id.button2,android.R.id.button3}){
                View v=decor.findViewById(id);
                if(v instanceof Button){
                    Button b=(Button)v;
                    b.setTextColor(new ColorStateList(
                        new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},
                        new int[]{0xff89919d,ACCENT}));
                }
            }
            XposedHelpers.setAdditionalInstanceField(dialog,"liquidLocationStyle",Boolean.TRUE);
            Log.i(TAG,"LOCATION_DIALOG_STYLED");
            return true;
        }catch(RuntimeException|LinkageError e){Log.w(TAG,"LOCATION_DIALOG_STYLE_FALLBACK",e);return false;}
    }

    static void apply(String name,View root){
        if(!supports(name))return;
        root.setBackgroundColor(BG);
        // Keep the original page, its browser client, links, forms, identity providers
        // and navigation completely unchanged. Only request the supported appearance API.
        View content=host(root,0x7f0a0928);
        if(content instanceof WebView){
            WebView web=(WebView)content;
            try{
                web.getSettings().setAlgorithmicDarkeningAllowed(true);
                TypedValue light=new TypedValue();
                boolean isLight=web.getContext().getTheme().resolveAttribute(android.R.attr.isLightTheme,light,true)
                    &&light.data!=0;
                Log.i(TAG,"AUTH_WEB_DARK_ALLOWED hostLightTheme="+isLight);
            }catch(RuntimeException|LinkageError e){Log.w(TAG,"AUTH_WEB_DARK_UNAVAILABLE",e);}
        }
        View progress=host(root,0x7f0a0929);
        if(progress instanceof ProgressBar)((ProgressBar)progress).setIndeterminateTintList(ColorStateList.valueOf(ACCENT));
        View spinner=host(root,0x7f0a0480);
        if(spinner instanceof ProgressBar)((ProgressBar)spinner).setIndeterminateTintList(ColorStateList.valueOf(ACCENT));
        color(host(root,0x7f0a0487),TEXT);
        if(name.equals("authentication_openid_main_fragment")){
            color(host(root,0x7f0a073c),TEXT);color(host(root,0x7f0a073d),MUTED);
            // Preserve the official identity-provider button, illustration and branding.
        }
        // Scope status-bar appearance to this native fragment while attached.
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            private int previous;
            private WindowInsetsController controller;
            @Override public void onViewAttachedToWindow(View v){
                controller=v.getWindowInsetsController();
                if(controller!=null){
                    previous=controller.getSystemBarsAppearance();
                    controller.setSystemBarsAppearance(0,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                }
            }
            @Override public void onViewDetachedFromWindow(View v){
                if(controller!=null)controller.setSystemBarsAppearance(previous,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                controller=null;
            }
        });
        Log.i(TAG,"AUTH_NATIVE_THEME "+name);
    }
}
