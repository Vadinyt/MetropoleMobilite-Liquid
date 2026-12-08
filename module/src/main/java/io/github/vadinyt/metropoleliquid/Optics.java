// SPDX-License-Identifier: GPL-3.0-only
// Shader from Mahmud0808/GlassLayer, commit bd2e7ceeace2ecf05703bf847901eecbf8b96ff5.
// Adapted for local, app-owned map surfaces; no system screen capture.
package io.github.vadinyt.metropoleliquid;
import android.graphics.*;

final class Optics {
    private static final String AGSL = """

        uniform shader image;
        uniform float2 origin;
        uniform float2 size;
        uniform float4 radii;
        uniform float refraction;
        uniform float edge;
        uniform float dispersion;
        uniform float rim;
        uniform float rimWidth;
        uniform float overlay;
        uniform float reflection;
        uniform float shadow;
        uniform float saturation;
        uniform float4 dim;
        uniform float join;
        uniform float2 joinOrigin;
        uniform float2 joinSize;
        uniform float4 joinRadii;
        uniform float2 lightDir;

        float corner(float2 a, float r) {
            float2 q = r - a;
            float k = max(min(edge * 0.5, r), 1.0);
            float h = clamp(0.5 + 0.5 * (q.y - q.x) / k, 0.0, 1.0);
            float inside = mix(q.x, q.y, h) + k * h * (1.0 - h);
            return length(max(q, 0.0)) + min(inside, 0.0) - r;
        }

        float roundedBox(float2 p, float2 boxSize, float4 corners) {
            float2 far = boxSize - p;
            float d = corner(p, corners.x);
            d = max(d, corner(float2(far.x, p.y), corners.y));
            d = max(d, corner(far, corners.z));
            return max(d, corner(float2(p.x, far.y), corners.w));
        }

        float shape(float2 coord) {
            float d = roundedBox(coord - origin, size, radii);
            if (join > 0.5) d = min(d, roundedBox(coord - joinOrigin, joinSize, joinRadii));
            return d;
        }

        half4 main(float2 coord) {
            float2 e = float2(1.0, 0.0);
            float d = shape(coord);
            float2 normal = float2(
                shape(coord + e.xy) - shape(coord - e.xy),
                shape(coord + e.yx) - shape(coord - e.yx)
            );
            normal = normal / max(length(normal), 0.0001);

            float band = clamp(1.0 + d / max(edge, 1.0), 0.0, 1.0);
            float bend = band * band * band;
            float2 offset = -normal * refraction * bend;
            float rimBand = smoothstep(-rimWidth, 0.0, d);
            float light = clamp(dot(normal, lightDir), 0.0, 1.0);
            float shade = clamp(dot(normal, normalize(float2(0.5, 0.85))), 0.0, 1.0);

            if (overlay > 0.5) {
                half highlight = half(clamp(rim * rimBand * (0.18 + 0.5 * light) + reflection * bend * 0.12 * light, 0.0, 1.0));
                half darken = half(clamp(shadow * bend * 0.06 * shade, 0.0, 1.0));
                return half4(highlight, highlight, highlight, clamp(highlight + darken, 0.0, 1.0));
            }

            half4 color;
            color.r = image.eval(coord + offset * (1.0 + dispersion)).r;
            color.g = image.eval(coord + offset).g;
            color.b = image.eval(coord + offset * (1.0 - dispersion)).b;
            color.a = image.eval(coord + offset).a;
            half luma = dot(color.rgb, half3(0.2126, 0.7152, 0.0722));
            color.rgb = clamp(mix(half3(luma), color.rgb, half(saturation)), 0.0, 1.0);
            color.rgb = mix(color.rgb, half3(dim.rgb), half(dim.a));

            half lit = half(clamp(rim * rimBand * (0.18 + 0.5 * light) + reflection * bend * 0.12 * light, 0.0, 1.0));
            half dark = half(clamp(shadow * bend * 0.06 * shade, 0.0, 1.0));
            color.rgb += half3(lit);
            color.rgb -= half3(dark * color.a);
            color.a = clamp(max(color.a, lit + dark), 0.0, 1.0);
            color.rgb = clamp(color.rgb, 0.0, color.a);
            if (color.a < 0.02) return half4(0.0);
            return color;
        }
    
        """;
    private final Paint p=new Paint(3);
    private final Matrix m=new Matrix();
    private final Path clip=new Path();
    private final RectF rect=new RectF();
    private RuntimeShader shader;
    private RenderNode node;
    private Bitmap previous;
    private BitmapShader bitmapShader;
    private boolean failed;

    boolean draw(Canvas canvas, Rect bounds, Bitmap source, float radius, float blur) {
        if(failed || !canvas.isHardwareAccelerated() || source==null || source.isRecycled()
                || bounds.isEmpty()) return false;
        int w=bounds.width(), h=bounds.height();
        float s=Math.min(0.5f, Math.min(1024f/w,1024f/h));
        float ww=w*s, hh=h*s;
        float edge=Math.min(Math.min(ww,hh)*0.18f,52f*s);
        float b=blur*s;
        float pad=(float)Math.ceil(Math.max(4f,3*b+edge));
        int nw=(int)Math.ceil(ww+2*pad),nh=(int)Math.ceil(hh+2*pad);
        try {
            if(shader==null){shader=new RuntimeShader(AGSL);node=new RenderNode("MetropoleGlass");}
            if(previous!=source){previous=source;bitmapShader=new BitmapShader(source,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);p.setShader(bitmapShader);}
            m.setScale(ww/source.getWidth(),hh/source.getHeight());
            m.postTranslate(pad,pad);bitmapShader.setLocalMatrix(m);
            node.setPosition(0,0,nw,nh);
            Canvas c=node.beginRecording(nw,nh);
            try{c.drawRect(0,0,nw,nh,p);}finally{node.endRecording();}
            float rad=Math.min(radius*s,Math.min(ww,hh)*0.5f);
            shader.setFloatUniform("origin",pad,pad);
            shader.setFloatUniform("size",ww,hh);
            shader.setFloatUniform("radii",rad,rad,rad,rad);
            shader.setFloatUniform("refraction",edge*1.12f);
            shader.setFloatUniform("edge",Math.max(1f,edge));
            shader.setFloatUniform("dispersion",0.085f);
            shader.setFloatUniform("rim",0.65f);
            shader.setFloatUniform("rimWidth",Math.max(1f,3.2f*s));
            shader.setFloatUniform("overlay",0f);
            shader.setFloatUniform("reflection",0.76f);
            shader.setFloatUniform("shadow",0.8f);
            shader.setFloatUniform("saturation",1.15f);
            shader.setFloatUniform("dim",0.07f,0.09f,0.12f,0.34f);
            shader.setFloatUniform("join",0f);
            shader.setFloatUniform("joinOrigin",0f,0f);
            shader.setFloatUniform("joinSize",0f,0f);
            shader.setFloatUniform("joinRadii",0f,0f,0f,0f);
            shader.setFloatUniform("lightDir",-0.6f,-0.8f);
            RenderEffect optics=RenderEffect.createRuntimeShaderEffect(shader,"image");
            node.setRenderEffect(b>0.1f ? RenderEffect.createChainEffect(optics,
                RenderEffect.createBlurEffect(b,b,Shader.TileMode.CLAMP)):optics);
            rect.set(bounds);clip.reset();clip.addRoundRect(rect,radius,radius,Path.Direction.CW);
            int save=canvas.save();
            try{canvas.clipPath(clip);canvas.translate(bounds.left-pad/s,bounds.top-pad/s);canvas.scale(1/s,1/s);canvas.drawRenderNode(node);}
            finally{canvas.restoreToCount(save);}
            return true;
        }catch(RuntimeException e){failed=true;android.util.Log.w("MetropoleLiquid","Shader unavailable",e);return false;}
    }
    void close(){if(node!=null)node.discardDisplayList();p.setShader(null);previous=null;bitmapShader=null;node=null;shader=null;}
}
