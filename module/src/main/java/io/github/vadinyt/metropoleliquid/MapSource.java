// SPDX-License-Identifier: GPL-3.0-only
package io.github.vadinyt.metropoleliquid;
import android.view.View;
import android.view.ViewGroup;
import android.graphics.Bitmap;
import android.util.Log;
import java.lang.ref.WeakReference;
import java.lang.reflect.*;
import java.util.WeakHashMap;
import de.robv.android.xposed.*;

final class MapSource {
    private static final WeakHashMap<View,WeakReference<Object>> maps=new WeakHashMap<>();
    private static Class<?> ready,snapshot;
    private static Method snapshotMethod;
    interface Receiver { void accept(Bitmap bitmap); }
    static void install(ClassLoader loader){
        try{
            ready=Class.forName("com.google.android.gms.maps.OnMapReadyCallback",false,loader);
            snapshot=Class.forName("com.google.android.gms.maps.GoogleMap$SnapshotReadyCallback",false,loader);
            Class<?> map=Class.forName("com.google.android.gms.maps.GoogleMap",false,loader);
            snapshotMethod=map.getMethod("snapshot",snapshot);
            for(String name:new String[]{"MapView","SupportMapFragment","MapFragment"}){
                try{
                    Class<?> owner=Class.forName("com.google.android.gms.maps."+name,false,loader);
                    Method method=owner.getMethod("getMapAsync",ready);
                    XposedBridge.hookMethod(method,new XC_MethodHook(){
                        @Override protected void beforeHookedMethod(MethodHookParam p){
                            Object original=p.args[0], host=p.thisObject;
                            if(original==null)return;
                            try{
                                p.args[0]=Proxy.newProxyInstance(ready.getClassLoader(),new Class<?>[]{ready},(proxy,m,args)->{
                                    if(m.getName().equals("onMapReady")&&args!=null&&args.length==1){
                                        try{
                                            View view=host instanceof View?(View)host:(View)host.getClass().getMethod("getView").invoke(host);
                                            if(view!=null&&args[0]!=null){maps.put(view,new WeakReference<>(args[0]));Log.i("MetropoleLiquid","GOOGLE_MAP_READY");}
                                        }catch(ReflectiveOperationException|RuntimeException ignored){}
                                    }
                                    try{return m.invoke(original,args);}catch(InvocationTargetException e){throw e.getCause();}
                                });
                            }catch(RuntimeException e){Log.i("MetropoleLiquid","MAP_CALLBACK_UNAVAILABLE");}
                        }
                    });
                }catch(ReflectiveOperationException|RuntimeException ignored){}
            }
        }catch(ReflectiveOperationException|RuntimeException e){Log.i("MetropoleLiquid","MAP_SNAPSHOT_API_UNAVAILABLE");}
    }
    static View find(View root){
        if(root==null)return null;
        WeakReference<Object> ref=maps.get(root);
        if(ref!=null&&ref.get()!=null)return root;
        if(root instanceof ViewGroup){
            ViewGroup group=(ViewGroup)root;
            for(int i=0;i<group.getChildCount();i++){View v=find(group.getChildAt(i));if(v!=null)return v;}
        }
        return null;
    }
    static boolean request(View view,Receiver receiver){
        WeakReference<Object> ref=maps.get(view);
        Object map=ref==null?null:ref.get();
        if(map==null||snapshotMethod==null)return false;
        try{
            Object cb=Proxy.newProxyInstance(snapshot.getClassLoader(),new Class<?>[]{snapshot},(p,m,a)->{
                if(m.getName().equals("onSnapshotReady")){receiver.accept(a==null?null:(Bitmap)a[0]);return null;}
                if(m.getName().equals("hashCode"))return System.identityHashCode(p);
                if(m.getName().equals("equals"))return a!=null&&p==a[0];
                if(m.getName().equals("toString"))return "MetropoleMapSnapshot";
                return null;
            });
            snapshotMethod.invoke(map,cb);return true;
        }catch(ReflectiveOperationException|RuntimeException e){Log.i("MetropoleLiquid","MAP_SNAPSHOT_FAILED");return false;}
    }
}
