package everywhere;

import java.util.Random;

final class Sky {
    // Artwork is stable for a repository, even when its rank changes.
    static void poster(Ink d,float x,float y,float w,float h,Project p){
        int hash=p.name.hashCode();
        int seed=(hash^(hash>>>16))&0x7fffffff;
        Random random=new Random(hash);
        int style=random.nextInt(6);
        boolean warm=random.nextBoolean();
        d.save();d.translate(x,y);d.clip(0,0,w,h,0);
        float scale=Math.min(w,h),cx=w*.5f,cy=h*.44f;
        if(style==5){
            d.gradient(0,0,w,h,0xff241035,warm?0xff9f3767:0xff4248ac);
            float[] wave=new float[98];
            for(int i=0;i<40;i++){
                for(int j=0;j<=48;j++){
                    float t=j/48f;
                    wave[2*j]=w*t;
                    double a=t*6.28+i*.038+seed%7;
                    wave[2*j+1]=cy+scale*(float)(.18*Math.sin(a)+.074*Math.cos(2*a+i*.03)+(i-20)*.011);
                }
                int ink=warm?(i<20?0xbbffc59a:0xbbfe69ac):(i<20?0xbb9bfcff:0xbbcda1ff);
                d.path(Math.max(.9f,scale*.005f),ink,wave);
            }
        }else if(style==1){
            d.gradient(0,0,w,h,0xff082536,0xff146473);
            // A family of nested, twisted ellipses.
            float[] curve=new float[130];
            double phase=(seed%29)*.13;
            for(int i=0;i<48;i++){
                double turn=phase+i*.059,rx=.46-i*.003,ry=.27-i*.002;
                for(int j=0;j<=64;j++){
                    double t=j*Math.PI/32;
                    double a=rx*Math.cos(t),b=ry*Math.sin(t)+.13*Math.cos(2*t+turn);
                    curve[j*2]=cx+scale*(float)(a*Math.cos(turn)-b*Math.sin(turn));
                    curve[j*2+1]=cy+scale*(float)(a*Math.sin(turn)+b*Math.cos(turn));
                }
                d.path(Math.max(.85f,scale*.003f),i<27?0x961fdae8:0xb0b0ffd5,curve);
            }
        }else if(style==4){
            d.gradient(0,0,w,h,0xff151441,warm?0xffad4468:0xff5550cc);
            float r=scale*.31f;
            for(int i=3;i>=0;i--){
                float v=cy+(i-1.65f)*r*.39f;
                int top=LAYER_COLORS[warm?1:0][i];
                d.path(0,top,cx-r,v,cx,v-r*.49f,cx+r,v,cx,v+r*.49f);
                d.path(0,0x99b0b4ff,cx-r,v,cx,v+r*.49f,cx,v+r*.63f,cx-r,v+r*.14f);
                d.path(0,0x992c36bf,cx+r,v,cx,v+r*.49f,cx,v+r*.63f,cx+r,v+r*.14f);
            }
            d.spark(cx+r*.97f,cy-r*.87f,r*.14f,0xffffffff);
            d.spark(cx-r*1.12f,cy+r*.37f,r*.09f,0xffabceff);
        }else{
            boolean dusk=style==3;
            int[] c=PALETTES[dusk?((seed>>>9)%3==0?3:2):style==0?0:1];
            d.gradient(0,0,w,h*.71f,c[0],c[1]);
            d.box(0,h*.7f,w,h*.31f,0,c[1]);
            for(int i=0;i<47;i++){
                float sx=random.nextFloat()*w,sy=random.nextFloat()*h*.6f;
                if(i%12==0)d.spark(sx,sy,scale*.012f,0xc0ffffff);
                else d.dot(sx,sy,random.nextFloat()+.45f,0x95ffffff);
            }
            float radius=scale*(dusk?.245f:.164f);
            cy=h*.395f;
            for(int i=7;i>0;i--)d.dot(cx,cy,radius*(1+i*.112f),0x0cffece2);
            if(style==0)orbit(d,cx,cy,radius,c[7],false);
            d.save();
            d.clip(cx-radius,cy-radius,radius*2,radius*2,radius);
            d.gradient(cx-radius,cy-radius,2*radius,2*radius,c[5],c[6]);
            if(style==2)d.dot(cx-radius*.34f,cy-radius*.3f,radius,0xff485d9d);
            d.restore();
            if(style==0)orbit(d,cx,cy,radius,c[7],true);
            for(int layer=0;layer<3;layer++){
                float[] ridge=new float[78];
                float phase=random.nextFloat()*5;
                for(int i=0;i<=36;i++){
                    float t=i/36f;
                    ridge[2*i]=w*t;
                    ridge[2*i+1]=h*(.62f+.095f*layer-.24f*Math.abs(t-.5f)+.06f*(float)Math.cos(8*t+phase)+.035f*random.nextFloat());
                }
                ridge[74]=w;ridge[75]=h;ridge[77]=h;
                d.path(0,c[2+layer],ridge);
                if(layer==2)for(int i=1;i<36;i++){
                    tree(d,ridge[i*2],ridge[i*2+1]+4,scale*(.035f+.17f*random.nextFloat()),c[4]);
                }
            }
        }
        d.restore();
    }

    private static final int[][] LAYER_COLORS={
        {0xffade7ff,0xff51a7ff,0xff9065fc,0xfffc85ae},
        {0xffffe7b7,0xffffa051,0xfffe5372,0xffba86fd}
    };

    // Sky, horizon, distant peaks, ridge, near peaks, planet highlight, planet shadow, rings.
    static final int[][] PALETTES = {
        {0xff302568,0xffffbda8,0xffbc739f,0xff64458c,0xff211a50,0xfffff3c4,0xffff856f,0xffffddae},
        {0xff202c68,0xff98c7ff,0xff6475c5,0xff3c4496,0xff151c4c,0xffffeac4,0xffed8987,0xffffdeb0},
        {0xff0e3b5b,0xff9beadd,0xff4597a5,0xff24577a,0xff102646,0xfffcffdb,0xff72d2c8,0xffc6f8e6},
        {0xff4e3378,0xffffb099,0xffc96f98,0xff874782,0xff391f54,0xfffff2c4,0xffffa466,0xffffdfba},
        {0xff231951,0xffbea4ff,0xff786aca,0xff423287,0xff1a1645,0xffa2faff,0xff5981e5,0xffc4f2ff}
    };

    static void draw(Ink d,float x,float y,float w,float h,int seed,int index) {
        d.save();
        d.translate(x,y);
        d.clip(0,0,w,h,0);
        int[] c = PALETTES[(index*2)%PALETTES.length];
        Random r = new Random(seed);
        float horizon=h*.78f;
        d.gradient(0,0,w,horizon,c[0],c[1]);
        d.gradient(0,horizon-1,w,h-horizon+2,c[1],c[3]);
        boolean narrow=w<650;
        float px=w*(narrow?.689f:.716f)+r.nextFloat()*w*.03f;
        float py=narrow?Math.max(55,h*.49f):h*.405f;
        float radius=Math.min(h*(narrow?.175f:.238f),w*.067f);
        for(int i=0;i<90;i++){
            float sx=r.nextFloat()*w,sy=r.nextFloat()*h*.67f;
            if(i%11==0)d.spark(sx,sy,1.8f+r.nextFloat()*2,0xe0ffffff);
            else d.dot(sx,sy,.4f+r.nextFloat()*.64f,0xbaffffff);
        }
        for(int i=0;i<2;i++){
            float ux=w*(.41f+i*.145f),uy=h*(.38f-i*.15f);
            float length=radius*(i==0?1.8f:1.2f);
            d.path(0,0xbaffffff,ux,uy,ux+length,uy-length*.34f,ux+1,uy+1.4f);
            d.dot(ux,uy,1.4f,0xffffffff);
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
        // Leave a valley below the planet. A strip of reflected light separates
        // the silhouettes of the distant mountains from the shoreline.
        for(int layer=0;layer<3;layer++){
            int n=(int)(w/13)+1;
            float[] pts=new float[(n+3)*2];
            double phase=r.nextFloat()*4;
            for(int i=0;i<=n;i++){
                float t=(float)i/n,side=Math.min(1,Math.abs(t-px/w)*3.7f);
                float ridge=(layer==2?1.04f:.72f+layer*.08f)-side*(layer==2?.22f:.186f);
                pts[2*i]=w*t;
                pts[2*i+1]=h*(ridge+.056f*(float)Math.sin(t*18+phase)+r.nextFloat()*.064f);
            }
            pts[2*n+2]=w;pts[2*n+3]=h+1;pts[2*n+4]=0;pts[2*n+5]=h+1;
            d.path(0,c[layer+2],pts);
            if(layer==1){
                float shore=h*.83f;
                d.gradient(0,shore,w,h-shore+1,c[2],c[3]);
                for(int j=0;j<25;j++){
                    float dx=(r.nextFloat()-.5f)*radius*2;
                    d.box(px+dx-radius*.4f,shore+r.nextFloat()*(h-shore),radius*r.nextFloat(),1,0,0x80fff0c8);
                }
            }
            if(layer==2)for(int i=0;i<65;i++){
                float t=i<40?1-r.nextFloat()*.19f:r.nextFloat();
                float f=t*n;
                int j=(int)f*2;
                float ground=pts[j+1]+(pts[j+3]-pts[j+1])*(f-j/2);
                float height=h*(.02f+r.nextFloat()*.3f*(float)Math.pow(Math.abs(t-.55f)*2.2f,4));
                tree(d,w*t,ground+3,height,c[4]);
            }
        }
        d.horizontalGradient(0,0,w*.73f,h,0xec181637,0x00181637);
        d.gradient(0,h*.64f,w,h*.36f,0x00100e2b,narrow?0xd0100e2b:0x58100e2b);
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
