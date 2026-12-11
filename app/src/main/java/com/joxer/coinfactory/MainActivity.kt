package com.joxer.coinfactory

import android.app.Activity
import android.os.Bundle
import android.graphics.*
import android.view.*
import android.view.WindowManager
import kotlin.math.*

class MainActivity : Activity() {
    private lateinit var game: FactoryView
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); window.setFlags(1024,1024); game=FactoryView(this); setContentView(game) }
    override fun onPause() { game.save(); super.onPause() }
    override fun onResume() { super.onResume(); if (::game.isInitialized) game.offline() }
}
private data class Coin(var x:Float,var y:Float,var vx:Float,var vy:Float,var tier:Int,var wait:Int=0)
private data class Pad(val x1:Float,val y1:Float,val x2:Float,val y2:Float)

private class FactoryView(a:Activity):View(a) {
    private val pref=a.getSharedPreferences("factory",0)
    private val paint=Paint(3)
    private val coins=mutableListOf<Coin>()
    private val pads=mutableListOf<Pad>()
    private var cash=pref.getFloat("cash",0f).toDouble()
    private var gems=pref.getInt("gems",20)
    private var level=pref.getInt("level",1)
    private var progress=pref.getFloat("progress",0f).toDouble()
    private var padCount=pref.getInt("pads",0)
    private var padPrice=pref.getFloat("padPrice",1880f).toDouble()
    private var coinPrice=pref.getFloat("coinPrice",295f).toDouble()
    private var mergePrice=pref.getFloat("mergePrice",495f).toDouble()
    private var auto=pref.getInt("auto",0)
    private var upgrades=IntArray(5){pref.getInt("u$it",0)}
    private var overlay=""
    private var sx=1f
    private var heightU=800f
    private var lastSave=0L
    private val gold=Color.rgb(255,199,67)
    private val blue=Color.rgb(60,211,230)
    init {
        // Перевод старых сохранений на новый баланс экономики.
        if(pref.getInt("balanceVersion",0)<2){
            padPrice=1880.0
            coinPrice=295.0
            mergePrice=495.0
            pref.edit().putInt("balanceVersion",2).apply()
        }
        val n=pref.getInt("n",3).coerceIn(0,40)
        if(pref.contains("n")) repeat(n){i->coins.add(Coin(pref.getFloat("x$i",190f),pref.getFloat("y$i",300f),pref.getFloat("vx$i",1f),pref.getFloat("vy$i",0f),pref.getInt("t$i",1)))}
        else repeat(3){spawn()}
        buildPads()
    }
    fun offline() {
        val now=System.currentTimeMillis(); val then=pref.getLong("time",now)
        val sec=((now-then)/1000).coerceIn(0,28800)
        if(sec>10 && auto>0) cash+=sec*auto*(1+upgrades[1]*.5)*.04
        invalidate()
    }
    fun save() {
        val e=pref.edit().putFloat("cash",cash.toFloat()).putInt("gems",gems).putInt("level",level).putFloat("progress",progress.toFloat()).putInt("pads",padCount).putFloat("padPrice",padPrice.toFloat()).putFloat("coinPrice",coinPrice.toFloat()).putFloat("mergePrice",mergePrice.toFloat()).putInt("auto",auto).putLong("time",System.currentTimeMillis()).putInt("n",coins.size.coerceAtMost(40))
        upgrades.forEachIndexed{i,v->e.putInt("u$i",v)}
        coins.take(40).forEachIndexed{i,c->e.putFloat("x$i",c.x).putFloat("y$i",c.y).putFloat("vx$i",c.vx).putFloat("vy$i",c.vy).putInt("t$i",c.tier)}
        e.apply()
    }
    private fun buildPads(){ pads.clear(); pads.add(Pad(58f,400f,150f,520f)); pads.add(Pad(342f,400f,250f,520f)); pads.add(Pad(150f,520f,250f,520f)); repeat(padCount){i->val x=if(i%2==0)95f else 305f;val y=470f-(i/2%4)*48f;pads.add(Pad(x,y,if(i%2==0)x+65 else x-65,y+20))} }
    private fun spawn(t:Int=1){
        if(coins.size>=40)return
        var x=200f
        var y=225f
        repeat(24){
            val candidateX=78f+Math.random().toFloat()*244f
            val candidateY=205f+Math.random().toFloat()*42f
            if(coins.none{q->val dx=q.x-candidateX;val dy=q.y-candidateY;dx*dx+dy*dy<800f}){
                x=candidateX;y=candidateY;return@repeat
            }
        }
        coins.add(Coin(x,y,(Math.random().toFloat()-.5f)*1.2f,0f,t))
    }
    private fun upgradeCost(i:Int)=((250.0+i*100.0)*1.8.pow(upgrades[i])).coerceAtMost(1.0e12)
    private fun goal()=12000.0+level*8000
    private fun earn(c:Coin){val v=.6*2.5.pow((c.tier-1).coerceAtLeast(0))*(1+upgrades[0]*.12+upgrades[2]*.18)*(1+upgrades[3]*.12);cash+=v;progress+=max(1.0,v*.25);if(progress>=goal()){level++;progress=0.0;gems+=3+level/3;repeat(upgrades[4]){spawn()}}}
    private fun coinRadius(c:Coin)=10f+c.tier*1.1f

    // Столкновение круглой монеты с отрезком: ближайшая точка, нормаль,
    // коррекция проникновения и отражение только при движении в поверхность.
    private fun collideSegment(c:Coin,x1:Float,y1:Float,x2:Float,y2:Float,restitution:Float):Boolean{
        val sx=x2-x1
        val sy=y2-y1
        val len2=sx*sx+sy*sy
        if(len2<.001f)return false
        val t=(((c.x-x1)*sx+(c.y-y1)*sy)/len2).coerceIn(0f,1f)
        val px=x1+sx*t
        val py=y1+sy*t
        var nx=c.x-px
        var ny=c.y-py
        val r=coinRadius(c)
        var d2=nx*nx+ny*ny
        if(d2>=r*r)return false
        var d=sqrt(d2)
        if(d<.001f){
            val inv=1f/sqrt(len2)
            nx=-sy*inv
            ny=sx*inv
            if(c.vx*nx+c.vy*ny>0f){nx=-nx;ny=-ny}
            d=0f
        }else{
            nx/=d
            ny/=d
        }
        val penetration=r-d
        c.x+=nx*(penetration+.15f)
        c.y+=ny*(penetration+.15f)
        val vn=c.vx*nx+c.vy*ny
        if(vn<0f){
            c.vx-=(1f+restitution)*vn*nx
            c.vy-=(1f+restitution)*vn*ny
            // Небольшое трение вдоль поверхности, без прилипания монеты.
            val tx=-ny
            val ty=nx
            val vt=c.vx*tx+c.vy*ty
            c.vx-=vt*tx*.025f
            c.vy-=vt*ty*.025f
            if(abs(vn)>.75f)hit(c)
        }
        return true
    }

    private fun collideCoins(a:Coin,b:Coin){
        var dx=b.x-a.x
        var dy=b.y-a.y
        val minDist=coinRadius(a)+coinRadius(b)
        val d2=dx*dx+dy*dy
        if(d2>=minDist*minDist)return
        var d=sqrt(d2)
        if(d<.001f){
            dx=1f;dy=0f;d=1f
        }
        val nx=dx/d
        val ny=dy/d
        val overlap=minDist-d
        val ma=coinRadius(a)*coinRadius(a)
        val mb=coinRadius(b)*coinRadius(b)
        val total=ma+mb
        // Раздвигаем монеты пропорционально их массе, чтобы они не слипались.
        val correction=max(0f,overlap-.05f)*.82f
        a.x-=nx*correction*(mb/total)
        a.y-=ny*correction*(mb/total)
        b.x+=nx*correction*(ma/total)
        b.y+=ny*correction*(ma/total)
        val rvx=b.vx-a.vx
        val rvy=b.vy-a.vy
        val closing=rvx*nx+rvy*ny
        if(closing<0f){
            val impulse=-(1f+.72f)*closing/(1f/ma+1f/mb)
            a.vx-=impulse*nx/ma
            a.vy-=impulse*ny/ma
            b.vx+=impulse*nx/mb
            b.vy+=impulse*ny/mb
            if(abs(closing)>1.1f){hit(a);hit(b)}
        }
    }

    private fun physics(){
        if(coins.isEmpty())return
        // Два подшага уменьшают вероятность прохождения сквозь тонкие платформы.
        repeat(2){
            coins.forEach{c->
                c.vy=(c.vy+.105f).coerceAtMost(9f)
                c.x+=c.vx*.5f
                c.y+=c.vy*.5f
                c.vx*=.999f
                c.vy*=.999f
                // Внешний контур U-образной арены и верхняя граница.
                collideSegment(c,55f,190f,55f,410f,.78f)
                collideSegment(c,55f,410f,150f,530f,.76f)
                collideSegment(c,150f,530f,250f,530f,.76f)
                collideSegment(c,250f,530f,345f,410f,.76f)
                collideSegment(c,345f,410f,345f,190f,.78f)
                collideSegment(c,55f,190f,345f,190f,.68f)
                pads.forEach{p->
                    val beforeVy=c.vy
                    val touched=collideSegment(c,p.x1,p.y1,p.x2,p.y2,.94f)
                    // Купленные платформы активно отбрасывают монету вверх и в сторону,
                    // чтобы она возвращалась в игровую зону и продолжала приносить доход.
                    if(touched && beforeVy>0f){
                        c.vy=min(c.vy,-4.8f)
                        val slope=(p.x2-p.x1).compareTo(0f).toFloat()
                        c.vx=(c.vx+slope*1.35f).coerceIn(-7f,7f)
                    }
                }
                c.vx=c.vx.coerceIn(-9f,9f)
                c.vy=c.vy.coerceIn(-10f,10f)
            }
            for(i in 0 until coins.size){
                for(j in i+1 until coins.size)collideCoins(coins[i],coins[j])
            }
        }
        coins.forEach{it.wait=(it.wait-1).coerceAtLeast(0)}
    }
    private fun hit(c:Coin){if(c.wait==0){earn(c);c.wait=24}}
    override fun onDraw(c:Canvas){
        sx=width/400f;heightU=height/sx
        c.save();c.scale(sx,sx)
        val bg=Paint(3)
        bg.shader=LinearGradient(0f,0f,400f,heightU,Color.rgb(5,9,25),Color.rgb(22,18,53),Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,400f,heightU,bg);bg.shader=null
        // Мягкие световые пятна и звёздная пыль
        for(i in 0 until 34){val x=((i*73)%397).toFloat();val y=((i*137)%max(1,heightU.toInt())).toFloat();bg.color=Color.argb(if(i%3==0)95 else 42,95,160,235);c.drawCircle(x,y,if(i%5==0)1.8f else 1f,bg)}
        label(c,"COIN",22f,39f,25f,Color.WHITE,true);label(c,"FACTORY",105f,39f,25f,blue,true)
        label(c,"LEVEL $level",22f,70f,14f,gold,true)
        box(c,20f,82f,360f,10f,Color.rgb(35,43,76))
        val prog=Paint(3);prog.shader=LinearGradient(20f,0f,380f,0f,blue,Color.rgb(154,93,255),Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(20f,82f,20f+360f*(progress/goal()).toFloat().coerceIn(0f,1f),92f),8f,8f,prog);prog.shader=null
        box(c,20f,105f,220f,48f,Color.rgb(22,32,63));label(c,"БАЛАНС",32f,122f,9f,Color.LTGRAY,true);label(c,"$"+fmt(cash),32f,143f,20f,gold,true)
        box(c,250f,105f,130f,48f,Color.rgb(22,32,63));label(c,"КРИСТАЛЛЫ",263f,122f,9f,Color.LTGRAY,true);label(c,"◆ $gems",263f,143f,18f,blue,true)
        label(c,"Цель уровня: $"+fmt(goal()),22f,171f,10f,Color.rgb(177,193,224))
        // Игровая арена с глубиной и неоновой рамкой
        val arena=Paint(3);arena.shader=LinearGradient(0f,180f,0f,550f,Color.rgb(17,30,62),Color.rgb(9,15,37),Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(18f,184f,382f,570f),22f,22f,arena);arena.shader=null
        arena.style=Paint.Style.STROKE;arena.strokeWidth=2f;arena.color=Color.argb(150,53,177,220);c.drawRoundRect(RectF(18f,184f,382f,570f),22f,22f,arena);arena.style=Paint.Style.FILL
        // Тонкая сетка арены
        arena.color=Color.argb(24,100,190,255);arena.strokeWidth=1f
        for(gx in 42..358 step 24)c.drawLine(gx.toFloat(),195f,gx.toFloat(),558f,arena)
        for(gy in 210..550 step 24)c.drawLine(28f,gy.toFloat(),372f,gy.toFloat(),arena)
        val wall=Paint(3);wall.style=Paint.Style.STROKE;wall.strokeWidth=7f;wall.strokeCap=Paint.Cap.ROUND
        wall.shader=LinearGradient(55f,190f,345f,530f,Color.rgb(63,225,245),Color.rgb(118,81,255),Shader.TileMode.CLAMP)
        val path=Path().apply{moveTo(58f,198f);lineTo(58f,410f);lineTo(150f,530f);lineTo(250f,530f);lineTo(342f,410f);lineTo(342f,198f)}
        c.drawPath(path,wall);wall.shader=null;wall.style=Paint.Style.FILL
        pads.forEach{d->wall.color=Color.rgb(61,220,239);wall.strokeWidth=8f;c.drawLine(d.x1,d.y1,d.x2,d.y2,wall)}
        label(c,"COIN ZONE",151f,215f,9f,Color.argb(170,170,196,240),true)
        coins.forEach{q->
            val colors=intArrayOf(Color.rgb(255,205,74),Color.rgb(204,222,239),Color.rgb(255,126,83),Color.rgb(193,113,255),Color.rgb(111,245,174))
            val col=colors[(q.tier-1).coerceIn(0,4)]
            val r=10f+q.tier*1.1f
            val glow=Paint(3);glow.color=Color.argb(65,Color.red(col),Color.green(col),Color.blue(col));c.drawCircle(q.x,q.y,r+7f,glow)
            val coinPaint=Paint(3);coinPaint.shader=RadialGradient(q.x-r*.3f,q.y-r*.4f,r*1.8f,intArrayOf(Color.WHITE,col,Color.rgb(105,75,35)),null,Shader.TileMode.CLAMP)
            c.drawCircle(q.x,q.y,r,coinPaint);coinPaint.shader=null
            coinPaint.style=Paint.Style.STROKE;coinPaint.strokeWidth=2f;coinPaint.color=Color.argb(220,255,255,255);c.drawCircle(q.x,q.y,r-2f,coinPaint);coinPaint.style=Paint.Style.FILL
            label(c,q.tier.toString(),q.x-3.5f,q.y+4f,10f,Color.rgb(35,28,20),true)
        }
        label(c,"Платформы: $padCount",28f,557f,10f,Color.LTGRAY)
        val by=heightU-158
        button(c,18f,by,"ПЛАТФОРМА","$"+fmt(padPrice),Color.rgb(24,111,143))
        button(c,144f,by,"МОНЕТА","$"+fmt(coinPrice),Color.rgb(145,91,30))
        button(c,270f,by,"СЛИЯНИЕ","$"+fmt(mergePrice),Color.rgb(105,65,151))
        button(c,18f,heightU-82,"УЛУЧШЕНИЯ","Дерево навыков",Color.rgb(29,61,93))
        button(c,208f,heightU-82,"МАГАЗИН","◆ Кристаллы",Color.rgb(77,53,105))
        if(overlay=="upgrades")drawUpgrade(c);if(overlay=="shop")drawShop(c)
        c.restore();physics()
        if(System.currentTimeMillis()-lastSave>5000){save();lastSave=System.currentTimeMillis()}
        postInvalidateDelayed(16)
    }
    private fun label(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int,bold:Boolean=false){paint.color=color;paint.textSize=size;paint.typeface=if(bold)Typeface.DEFAULT_BOLD else Typeface.DEFAULT;c.drawText(s,x,y,paint)}
    private fun box(c:Canvas,x:Float,y:Float,w:Float,h:Float,color:Int){paint.color=color;c.drawRoundRect(RectF(x,y,x+w,y+h),10f,10f,paint)}
    private fun button(c:Canvas,x:Float,y:Float,title:String,sub:String,color:Int){box(c,x,y,112f,58f,color);label(c,title,x+8,y+23,12f,Color.WHITE,true);label(c,sub,x+8,y+44,10f,Color.WHITE)}
    private fun drawOverlay(c:Canvas,title:String){paint.color=Color.argb(225,2,5,16);c.drawRect(0f,0f,400f,heightU,paint);box(c,22f,120f,356f,heightU-240,Color.rgb(20,32,59));label(c,title,42f,158f,20f,blue,true);label(c,"✕",344f,158f,22f,Color.WHITE,true)}
    private fun drawUpgrade(c:Canvas){
        drawOverlay(c,"УЛУЧШЕНИЯ")
        val n=arrayOf("Монетная удача","Автоподача","Сильный отскок","Доход с удара","Kickstart")
        val d=arrayOf("+35% доход/ур.","+1 монета в минуту","+50% базовый доход","+25% награда","+1 монета на старте этапа")
        n.indices.forEach{i->val y=190f+i*70;box(c,40f,y,320f,58f,if(upgrades[i]>0)Color.rgb(36,92,83) else Color.rgb(37,51,82));label(c,n[i]+" Lv."+upgrades[i],52f,y+23,13f,Color.WHITE,true);label(c,d[i],52f,y+42,10f,Color.LTGRAY);label(c,"$"+fmt(upgradeCost(i)),290f,y+33,11f,gold,true)}
        label(c,"Улучшения сохраняются между этапами",44f,heightU-145,10f,Color.LTGRAY)
    }
    private fun drawShop(c:Canvas){
        drawOverlay(c,"МАГАЗИН");label(c,"Кристаллы: ◆ $gems",44f,202f,17f,gold,true)
        arrayOf("50 кристаллов","250 кристаллов","500 кристаллов","1000 кристаллов","2500 кристаллов","4000 кристаллов").forEachIndexed{i,s->val y=220f+i*48;box(c,40f,y,320f,39f,Color.rgb(54,59,101));label(c,s,54f,y+25,13f,Color.WHITE);label(c,"ТЕСТ",300f,y+25,11f,blue,true)}
        label(c,"Покупки за реальные деньги пока отключены.",43f,heightU-150,10f,Color.LTGRAY);label(c,"Рекламы в прототипе нет.",43f,heightU-130,11f,blue)
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(e.action!=MotionEvent.ACTION_UP)return true
        val x=e.x/sx;val y=e.y/sx
        if(overlay.isNotEmpty()){
            if(x>320&&y<190)overlay=""
            else if(overlay=="upgrades"){val i=((y-190)/70).toInt();if(i in 0..4&&cash>=upgradeCost(i)){cash-=upgradeCost(i);upgrades[i]++;if(i==1)auto++;if(i==4)spawn()}}
            invalidate();return true
        }
        if(y>heightU-165&&y<heightU-90){when{ x<135&&cash>=padPrice->{cash-=padPrice;padCount++;padPrice*=1.35;buildPads()};x<260&&cash>=coinPrice->{cash-=coinPrice;spawn();coinPrice*=1.25};else->merge()}}
        else if(y>heightU-90){overlay=if(x<200)"upgrades" else "shop"}
        else if(x in 145f..255f&&y in 185f..240f)spawn()
        invalidate();return true
    }
    private fun merge(){
        if(cash<mergePrice || coins.size<2)return
        var first=-1
        var second=-1
        for(i in coins.indices){
            for(j in i+1 until coins.size){
                if(coins[i].tier==coins[j].tier && coins[i].tier<5){
                    first=i
                    second=j
                    break
                }
            }
            if(first>=0)break
        }
        if(first<0 || second<0)return
        cash-=mergePrice
        mergePrice*=1.20
        val a=coins[first]
        val b=coins.removeAt(second)
        a.x=(a.x+b.x)/2f
        a.y=(a.y+b.y)/2f
        a.tier=(a.tier+1).coerceAtMost(5)
        a.vy=-4f
    }
    private fun fmt(v:Double)=if(v>=1000)String.format("%.1fk",v/1000) else String.format("%.0f",v)
}
