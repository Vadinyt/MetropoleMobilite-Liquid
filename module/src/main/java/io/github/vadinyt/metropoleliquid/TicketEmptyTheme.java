// SPDX-License-Identifier: GPL-3.0-only
package io.github.vadinyt.metropoleliquid;
import android.content.Context;
import android.content.res.Resources;
import android.util.Log;
import java.lang.reflect.Method;
import de.robv.android.xposed.*;

/** Only presentation of the exact signed-out information message.
 * No changes to authentication, ticket state, validation or actions. */
final class TicketEmptyTheme {
    private static final String TAG="MetropoleLiquid";
    private static final ThreadLocal<Boolean> styling=new ThreadLocal<>();
    private static boolean logged;
    private static long color(int c){return ((long)c&0xffffffffL)<<32;}
    @android.annotation.SuppressLint("DiscouragedApi")
    static void install(Context ctx,ClassLoader loader){
        try{
            Resources r=ctx.getResources();
            int title=r.getIdentifier("mticket.no_ticket_user_not_logged_header","string",Entry.PACKAGE);
            int message=r.getIdentifier("mticket.no_ticket_user_not_logged_content","string",Entry.PACKAGE);
            if(title==0||message==0){Log.i(TAG,"TICKET_EMPTY_RESOURCES_UNAVAILABLE");return;}
            final String titleText=r.getString(title),messageText=r.getString(message);
            Class<?> type=Class.forName("com.instantsystem.android.eticketing.ui.common.EticketMessage",false,loader);
            Class<?> owner=Class.forName("com.instantsystem.android.eticketing.components.MTicketErrorKt",false,loader);
            Class<?> modifier=Class.forName("androidx.compose.ui.Modifier",false,loader);
            Class<?> composer=Class.forName("androidx.compose.runtime.Composer",false,loader);
            Class<?> shape=Class.forName("androidx.compose.ui.graphics.Shape",false,loader);
            Class<?> size=Class.forName("androidx.compose.foundation.layout.SizeKt",false,loader);
            Class<?> bg=Class.forName("androidx.compose.foundation.BackgroundKt",false,loader);
            Method fill=size.getDeclaredMethod("fillMaxSize$default",modifier,float.class,int.class,Object.class);
            Method background=bg.getDeclaredMethod("background-bw27NRU$default",modifier,long.class,shape,int.class,Object.class);
            Object companion=modifier.getField("Companion").get(null);
            Class<?> text=Class.forName("androidx.compose.material.TextKt",false,loader);
            Method textMethod=null;
            for(Method m:text.getDeclaredMethods()){
                Class<?>[] p=m.getParameterTypes();
                if(m.getName().equals("Text-fLXpl1I")&&p.length==20&&p[0]==String.class&&p[2]==long.class&&p[19]==int.class){textMethod=m;break;}
            }
            if(textMethod==null){Log.i(TAG,"TICKET_EMPTY_TEXT_API_UNAVAILABLE");return;}
            XposedBridge.hookMethod(textMethod,new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam p){
                    if(!Boolean.TRUE.equals(styling.get()))return;
                    Object value=p.args[0];
                    if(!titleText.equals(value)&&!messageText.equals(value))return;
                    p.args[2]=color(titleText.equals(value)?0xfff5f5f7:0xffc7cdd7);
                    p.args[19]=((Integer)p.args[19])&~4;
                    p.args[17]=((Integer)p.args[17])&~(7<<7);
                }
            });
            XposedBridge.hookMethod(owner.getDeclaredMethod("MTicketError",type,modifier,composer,int.class,int.class),new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam p){
                    p.setObjectExtra("previous",styling.get());
                    styling.remove();
                    try{
                        Object model=p.args[0];
                        if(model==null||!Integer.valueOf(title).equals(XposedHelpers.callMethod(model,"getTitle"))
                            ||!Integer.valueOf(message).equals(XposedHelpers.callMethod(model,"getMessage")))return;
                        Object original=p.args[1];
                        int defaults=(Integer)p.args[4];
                        if(original==null||(defaults&2)!=0)original=companion;
                        Object full=fill.invoke(null,original,1f,0,null);
                        Object dark=background.invoke(null,full,color(0xff101218),null,2,null);
                        if(dark==null)return;
                        p.args[1]=dark;p.args[4]=defaults&~2;
                        p.args[3]=((Integer)p.args[3])&~(7<<4);
                        styling.set(Boolean.TRUE);
                        if(!logged){logged=true;Log.i(TAG,"TICKET_EMPTY_APPEARANCE_APPLIED");}
                    }catch(ReflectiveOperationException|RuntimeException e){Log.w(TAG,"TICKET_EMPTY_APPEARANCE_FALLBACK",e);}
                }
                @Override protected void afterHookedMethod(MethodHookParam p){
                    Object previous=p.getObjectExtra("previous");
                    if(previous instanceof Boolean)styling.set((Boolean)previous);else styling.remove();
                }
            });
            Log.i(TAG,"TICKET_EMPTY_APPEARANCE_HOOK_READY");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){Log.w(TAG,"TICKET_EMPTY_APPEARANCE_UNAVAILABLE",e);}
    }
}
