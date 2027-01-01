package com.ruremont.planner;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import java.nio.*;

/** The overlay is composited into the same GL framebuffer as ARCore's camera. */
final class SameFrameOverlay {
    private int program,texture,position,uv,sampler;
    private Bitmap bitmap;private Canvas canvas;
    private int bw,bh;private boolean allocated;
    private volatile boolean valid;
    private final FloatBuffer vertices=buffer(-1,-1,1,-1,-1,1,1,1),coords=buffer(0,1,1,1,0,0,1,0);
    private static FloatBuffer buffer(float... v){
        FloatBuffer b=ByteBuffer.allocateDirect(v.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();b.put(v).position(0);return b;
    }
    private static int shader(int type,String source){
        int id=GLES20.glCreateShader(type);GLES20.glShaderSource(id,source);GLES20.glCompileShader(id);
        int[] ok=new int[1];GLES20.glGetShaderiv(id,GLES20.GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0)throw new IllegalStateException(GLES20.glGetShaderInfoLog(id));return id;
    }
    void init(){
        int v=shader(GLES20.GL_VERTEX_SHADER,"attribute vec2 p;attribute vec2 uv;varying vec2 t;void main(){gl_Position=vec4(p,0.,1.);t=uv;}");
        int f=shader(GLES20.GL_FRAGMENT_SHADER,"precision mediump float;uniform sampler2D tex;varying vec2 t;void main(){gl_FragColor=texture2D(tex,t);}");
        program=GLES20.glCreateProgram();GLES20.glAttachShader(program,v);GLES20.glAttachShader(program,f);GLES20.glLinkProgram(program);
        GLES20.glDeleteShader(v);GLES20.glDeleteShader(f);
        int[] ok=new int[1];GLES20.glGetProgramiv(program,GLES20.GL_LINK_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(GLES20.glGetProgramInfoLog(program));
        position=GLES20.glGetAttribLocation(program,"p");uv=GLES20.glGetAttribLocation(program,"uv");sampler=GLES20.glGetUniformLocation(program,"tex");
        int[] id=new int[1];GLES20.glGenTextures(1,id,0);texture=id[0];GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
        allocated=false;valid=false;
    }
    Canvas begin(int w,int h){
        double scale=Math.min(1.0,720.0/Math.min(w,h));
        // Limit upload bandwidth even on tall high-resolution phones.
        int x=Math.max(1,(int)Math.round(w*scale)),y=Math.max(1,(int)Math.round(h*scale));
        if(bitmap==null||x!=bw||y!=bh){
            if(bitmap!=null)bitmap.recycle();bw=x;bh=y;bitmap=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);canvas=new Canvas(bitmap);allocated=false;
        }
        bitmap.eraseColor(Color.TRANSPARENT);canvas.save();canvas.scale((float)bw/w,(float)bh/h);return canvas;
    }
    void finish(){
        canvas.restore();
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);
        if(!allocated){GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bitmap,0);allocated=true;}
        else GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D,0,0,0,bitmap);
        valid=true;draw();
    }
    void draw(){
        if(!valid||program==0)return;
        GLES20.glUseProgram(program);GLES20.glActiveTexture(GLES20.GL_TEXTURE0);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);GLES20.glUniform1i(sampler,0);
        GLES20.glEnable(GLES20.GL_BLEND);GLES20.glBlendFunc(GLES20.GL_ONE,GLES20.GL_ONE_MINUS_SRC_ALPHA);
        vertices.position(0);coords.position(0);GLES20.glEnableVertexAttribArray(position);GLES20.glVertexAttribPointer(position,2,GLES20.GL_FLOAT,false,0,vertices);
        GLES20.glEnableVertexAttribArray(uv);GLES20.glVertexAttribPointer(uv,2,GLES20.GL_FLOAT,false,0,coords);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);GLES20.glDisableVertexAttribArray(position);GLES20.glDisableVertexAttribArray(uv);GLES20.glDisable(GLES20.GL_BLEND);
    }
    void abort(){canvas.restore();valid=false;}
    void invalidate(){valid=false;}
    void releaseBitmap(){if(bitmap!=null){bitmap.recycle();bitmap=null;canvas=null;}valid=false;}
}
