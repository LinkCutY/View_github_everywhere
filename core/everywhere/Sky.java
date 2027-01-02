package everywhere;

import java.util.Random;

final class Sky {
    // Sky, horizon, distant peaks, ridge, near peaks, planet highlight, planet shadow, rings.
    static final int[][] PALETTES = {
        {0xff383384,0xffbd8bff,0xff8861cb,0xff573c9a,0xff241e59,0xffffe0af,0xfff47790,0xffffdaaa},
        {0xff202c68,0xff749bf8,0xff5a68c0,0xff3c4496,0xff151c4c,0xffffeac4,0xffed8987,0xffffdeb0},
        {0xff10365b,0xff65cfc9,0xff408fa3,0xff24577a,0xff102646,0xfffcffdb,0xff72d2c8,0xffc6f8e6},
        {0xff4e3378,0xffff9f99,0xffc96f98,0xff874782,0xff391f54,0xfffff2c4,0xffffa466,0xffffdfba},
        {0xff231951,0xff9a82ff,0xff6b5ac6,0xff423287,0xff1a1645,0xffa2faff,0xff5981e5,0xffc4f2ff}
    };

    static void draw(Ink d,float x,float y,float w,float h,int seed,int index) {
        d.save();
        d.translate(x,y);
        d.clip(0,0,w,h,0);
        int[] c = PALETTES[(index*2)%PALETTES.length];
        Random r = new Random(seed);
        d.gradient(0,0,w,h*.9f,c[0],c[1]);
        d.box(0,h*.89f,w,h*.11f+1,0,c[1]);
        float px=w*(.75f+r.nextFloat()*.061f), py=h*.392f, radius=Math.min(h*.259f,w*.118f);
        for (int i=0;i<88;i++) {
            float sx=r.nextFloat()*w, sy=r.nextFloat()*h*.77f;
            if (i%11==0) d.spark(sx,sy,1.8f+r.nextFloat()*2.7f,0xddffffff);
            else d.dot(sx,sy,.45f+r.nextFloat()*.7f,0x9affffff);
        }
        float ux=w*.5f, uy=h*.26f;
        for(int i=0;i<3;i++){
            float t=(i==0?1f:.48f)*radius;
            d.path(0,0x8affffff,ux,uy,ux+t*1.4f,uy-t*.62f,ux+1,uy+2);
            d.dot(ux,uy,1.5f,0xffffffff);
            ux+=i==0?-w*.2f:w*.57f;
            uy+=i==0?h*.2f:-h*.25f;
        }

        for(int i=10;i>0;i--) d.dot(px,py,radius*(1+i*.08f),0x06ffffff);
        boolean rings=index%3!=1;
        if(rings)orbit(d,px,py,radius,c[7],false);
        d.save();
        d.clip(px-radius,py-radius,2*radius,2*radius,radius);
        d.gradient(px-radius,py-radius,2*radius,2*radius,c[5],c[6]);
        for(int i=0;i<9;i++){
            float v=py+radius*(r.nextFloat() * 1.95f-1);
            float t=radius*(.03f+r.nextFloat()*.15f);
            d.path(0,i%2==0?0x26ffffff:0x110e1642,px-radius,v,px+radius,v-radius*.58f,
                    px+radius,v-radius*.58f+t,px-radius,v+t);
        }
        d.oval(px+radius*.49f,py+radius*.41f,radius*.96f,radius,0x14512582);
        d.restore();
        if(rings)orbit(d,px,py,radius,c[7],true);
        d.dot(px-radius*2.15f,py-radius*.53f,radius*.15f,c[5]);
        d.dot(px-radius*2.11f,py-radius*.49f,radius*.13f,0x44a2307a);
        d.spark(px+radius*1.5f,py+radius*.24f,4.5f,0xfffff3dd);
        for(int layer=0;layer<3;layer++){
            int n=(int)(w/15)+1;
            float[] pts=new float[(n+3)*2];
            double phase=r.nextFloat()*4;
            for(int i=0;i<=n;i++){
                float t=(float)i/n;
                pts[2*i]=w*t;
                pts[2*i+1]=h*(.69f+.105f*layer+.055f*(float)Math.sin(t*14+phase) -
                        .23f*Math.abs(t-.57f)+r.nextFloat()*.07f);
            }
            pts[2*n+2]=w;pts[2*n+3]=h+1;pts[2*n+4]=0;pts[2*n+5]=h+1;
            d.path(0,c[layer+2],pts);
            if(layer==2) for(int i=0;i<65;i++){
                float t=r.nextFloat();
                float f=t*n;
                int j=(int)f*2;
                float ground=pts[j+1]+(pts[j+3]-pts[j+1])*(f-j/2);
                float height=h*(.03f+r.nextFloat()*.22f*(float)Math.pow(Math.abs(t-.5f)*2,2));
                tree(d,w*t,ground+2,height,c[4]);
            }
        }
        d.gradient(0,h*.28f,w,h*.72f,0x00110d33,0x93110d33);
        d.restore();
    }

    static void orbit(Ink d,float x,float y,float r,int color,boolean front){
        for(int j=0;j<3;j++){
            float[] pts=new float[82];
            for(int i=0;i<=40;i++){
                double a=(front?1:-1)*Math.PI*i/40;
                float u=(float)Math.cos(a)*(1.61f+j*.13f)*r;
                float v=(float)Math.sin(a)*(.265f+j*.037f)*r;
                pts[2*i]=x+u;
                pts[2*i+1]=y+v-u*.29f;
            }
            d.path(j==1?Math.max(2,r*.113f):1.2f,j==1?color:0x99fff3eb,pts);
        }
    }

    static void tree(Ink d,float x,float y,float h,int c){
        float b=h*.17f;
        d.path(0,c,x-b,y,x-b*.4f,y-h*.29f,x-b*.85f,y-h*.25f,x-b*.28f,y-h*.56f,x-b*.57f,y-h*.53f,
                x,y-h,x+b*.57f,y-h*.53f,x+b*.28f,y-h*.56f,x+b*.85f,y-h*.25f,x+b*.4f,y-h*.29f,x+b,y);
    }
}
