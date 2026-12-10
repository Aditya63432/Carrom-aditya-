package com.aditya.carromtest;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;

public class MainActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(new CarromView());
    }

    static class Coin {
        float x, y, vx, vy, r;
        int color;
        boolean active = true;
        Coin(float x, float y, float r, int color) {
            this.x=x; this.y=y; this.r=r; this.color=color;
        }
    }

    class CarromView extends View {
        final Paint p = new Paint(3);
        final ArrayList<Coin> coins = new ArrayList<>();
        final float W=800, H=1100, left=75, top=170, right=725, bottom=1025;
        final float pocketR=43;
        Coin striker;
        float downX, downY, dragX, dragY;
        boolean dragging=false, moving=false;
        long last=0;
        int score=0;
        final int wood=Color.rgb(155,91,48);
        final int board=Color.rgb(238,205,150);

        CarromView() { super(MainActivity.this); setLayerType(View.LAYER_TYPE_SOFTWARE,null); reset(); }

        void reset() {
            coins.clear(); score=0; moving=false; dragging=false;
            float cx=400, cy=590, r=22;
            coins.add(new Coin(cx,cy,r,Color.rgb(210,35,45)));
            for(int i=0;i<6;i++) {
                double a=i*Math.PI/3;
                coins.add(new Coin(cx+(float)Math.cos(a)*47,cy+(float)Math.sin(a)*47,r,Color.WHITE));
            }
            for(int i=0;i<6;i++) {
                double a=i*Math.PI/3+Math.PI/6;
                coins.add(new Coin(cx+(float)Math.cos(a)*91,cy+(float)Math.sin(a)*91,r,Color.rgb(35,35,38)));
            }
            striker=new Coin(400,930,30,Color.rgb(40,110,220));
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            // Advance the simulation on every animation frame while a shot is active.
            if(moving) updatePhysics();
            float sx=getWidth()/W, sy=getHeight()/H;
            c.save(); c.scale(sx,sy);
            p.setColor(Color.rgb(45,28,18)); c.drawColor(Color.rgb(35,24,18));
            p.setColor(wood); c.drawRoundRect(new RectF(22,35,778,1065),32,32,p);
            p.setColor(board); c.drawRoundRect(new RectF(55,145,745,1050),18,18,p);
            p.setColor(Color.rgb(80,43,25)); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(7);
            c.drawRect(left,top,right,bottom,p); p.setStyle(Paint.Style.FILL);
            p.setColor(Color.rgb(170,115,65)); p.setTextSize(42); p.setTextAlign(Paint.Align.CENTER);
            c.drawText("CARROM ADITYA TEST",400,105,p);
            // Baselines and center decoration
            p.setColor(Color.rgb(145,75,45)); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4);
            c.drawCircle(400,590,125,p); c.drawCircle(400,590,22,p);
            c.drawLine(145,900,655,900,p); c.drawLine(145,965,655,965,p);
            c.drawLine(145,215,655,215,p); c.drawLine(145,280,655,280,p);
            c.drawCircle(145,900,16,p); c.drawCircle(655,900,16,p);
            c.drawCircle(145,965,16,p); c.drawCircle(655,965,16,p);
            p.setStyle(Paint.Style.FILL);
            for(float[] q:new float[][]{{left,top},{right,top},{left,bottom},{right,bottom}}) {
                p.setColor(Color.rgb(35,24,18)); c.drawCircle(q[0],q[1],pocketR,p);
                p.setColor(Color.rgb(215,175,120)); c.drawCircle(q[0],q[1],pocketR-8,p);
                p.setColor(Color.rgb(25,18,14)); c.drawCircle(q[0],q[1],pocketR-15,p);
            }
            for(Coin coin:coins) if(coin.active) drawCoin(c,coin);
            drawCoin(c,striker);
            if(dragging) {
                p.setColor(Color.argb(150,35,90,210)); p.setStrokeWidth(5);
                c.drawLine(striker.x,striker.y,dragX,dragY,p);
                p.setStyle(Paint.Style.STROKE); c.drawCircle(dragX,dragY,14,p); p.setStyle(Paint.Style.FILL);
            }
            p.setColor(Color.WHITE); p.setTextSize(34); p.setTextAlign(Paint.Align.LEFT);
            c.drawText("Score: "+score,90,90,p);
            p.setTextAlign(Paint.Align.RIGHT); p.setTextSize(26);
            c.drawText("RESET",710,95,p);
            p.setTextAlign(Paint.Align.CENTER); p.setTextSize(23);
            c.drawText("Drag the blue striker, pull back and release",400,1080,p);
            c.restore();
            if(moving) postInvalidateDelayed(16);
        }

        void drawCoin(Canvas c,Coin coin) {
            p.setColor(Color.argb(70,0,0,0)); c.drawCircle(coin.x+4,coin.y+5,coin.r,p);
            p.setColor(coin.color); c.drawCircle(coin.x,coin.y,coin.r,p);
            p.setColor(Color.rgb(185,150,100)); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3);
            c.drawCircle(coin.x,coin.y,coin.r-5,p); p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(90,255,255,255)); c.drawCircle(coin.x-7,coin.y-8,5,p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            // Convert local screen coordinates to the board's 800 x 1100 coordinate space.
            float x=e.getX()*W/Math.max(1,getWidth());
            float y=e.getY()*H/Math.max(1,getHeight());
            int action=e.getActionMasked();

            if(action==MotionEvent.ACTION_DOWN) {
                if(x>610 && y<155) { reset(); return true; }
                if(!moving) {
                    // Accept touches on the striker OR anywhere in the lower shooting lane.
                    // This makes the control forgiving on phones with different screen sizes.
                    boolean onStriker=Math.hypot(x-striker.x,y-striker.y)<115;
                    boolean inShootingLane=y>760 && y<1015 && x>left+25 && x<right-25;
                    if(onStriker || inShootingLane) {
                        if(inShootingLane && !onStriker) {
                            striker.x=Math.max(left+striker.r+8,Math.min(right-striker.r-8,x));
                            striker.y=930;
                        }
                        dragging=true;
                        downX=striker.x; downY=striker.y;
                        dragX=x; dragY=y;
                        invalidate();
                        return true;
                    }
                }
                return true;
            }
            if(action==MotionEvent.ACTION_MOVE && dragging) {
                dragX=x; dragY=y;
                invalidate();
                return true;
            }
            if((action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL) && dragging) {
                if(action==MotionEvent.ACTION_UP) {
                    // Pull opposite to the desired shot direction, then release.
                    float dx=downX-x, dy=downY-y;
                    float len=(float)Math.hypot(dx,dy);
                    if(len>7) {
                        float power=Math.min(25,len*0.11f);
                        striker.vx=dx/len*power;
                        striker.vy=dy/len*power;
                        moving=true;
                    }
                }
                dragging=false;
                invalidate();
                performClick();
                return true;
            }
            return true;
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }

        void updatePhysics() {
            float dt=0.016f;
            ArrayList<Coin> all=new ArrayList<>();
            all.add(striker); all.addAll(coins);
            for(Coin a:all) if(a.active) {
                a.x+=a.vx; a.y+=a.vy;
                a.vx*=0.985f; a.vy*=0.985f;
                if(Math.abs(a.vx)+Math.abs(a.vy)<0.12f) { a.vx=0; a.vy=0; }
                if(a.x-a.r<left+5 || a.x+a.r>right-5) { a.vx*=-0.82f; a.x=Math.max(left+a.r+5,Math.min(right-a.r-5,a.x)); }
                if(a.y-a.r<top+5 || a.y+a.r>bottom-5) { a.vy*=-0.82f; a.y=Math.max(top+a.r+5,Math.min(bottom-a.r-5,a.y)); }
                for(float[] q:new float[][]{{left,top},{right,top},{left,bottom},{right,bottom}}) {
                    if(Math.hypot(a.x-q[0],a.y-q[1])<pocketR-4 && a.r<28) {
                        if(a!=striker) { a.active=false; score++; }
                        else { a.x=400; a.y=930; a.vx=0; a.vy=0; }
                    }
                }
            }
            for(int i=0;i<all.size();i++) for(int j=i+1;j<all.size();j++) {
                Coin a=all.get(i), b=all.get(j); if(!a.active||!b.active) continue;
                float dx=b.x-a.x, dy=b.y-a.y, d=(float)Math.hypot(dx,dy), min=a.r+b.r;
                if(d>0 && d<min) {
                    float nx=dx/d, ny=dy/d, overlap=(min-d)/2;
                    a.x-=nx*overlap; a.y-=ny*overlap; b.x+=nx*overlap; b.y+=ny*overlap;
                    float rel=(b.vx-a.vx)*nx+(b.vy-a.vy)*ny;
                    if(rel<0) { float impulse=-1.75f*rel/2; a.vx-=impulse*nx; a.vy-=impulse*ny; b.vx+=impulse*nx; b.vy+=impulse*ny; }
                }
            }
            boolean any=false;
            for(Coin a:all) if(a.active && Math.abs(a.vx)+Math.abs(a.vy)>0.15f) any=true;
            if(!any) {
                moving=false; striker.x=400; striker.y=930; striker.vx=0; striker.vy=0;
            }
        }
    }
}
