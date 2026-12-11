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
    private var padPrice=pref.getFloat("padPrice",15f).toDouble()
    private var coinPrice=pref.getFloat("coinPrice",8f).toDouble()
    private var auto=pref.getInt("auto",0)
    private var upgrades=IntArray(5){pref.getInt("u$it",0)}
    private var overlay=""
    private var sx=1f
    private var heightU=800f
    private var lastSave=0L
    private val gold=Color.rgb(255,199,67)
    private val blue=Color.rgb(60,211,230)
    init {
        val n=pref.getInt("n",3).coerceIn(0,40)
        if(pref.contains("n")) repeat(n){i->coins.add(Coin(pref.getFloat("x$i",190f),pref.getFloat("y$i",300f),pref.getFloat("vx$i",1f),pref.getFloat("vy$i",0f),pref.getInt("t$i",1)))}
        else repeat(3){spawn()}
        buildPads()
    }
    fun offline() {
        val now=System.currentTimeMillis(); val then=pref.getLong("time",now)
        val sec=((now-then)/1000).coerceIn(0,28800)
        if(sec>10 && auto>0) cash+=sec*auto*(1+upgrades[1]*.5)*.18
        invalidate()
    }
    fun save() {
        val e=pref.edit().putFloat("cash",cash.toFloat()).putInt("gems",gems).putInt("level",level).putFloat("progress",progress.toFloat()).putInt("pads",padCount).putFloat("padPrice",padPrice.toFloat()).putFloat("coinPrice",coinPrice.toFloat()).putInt("auto",auto).putLong("time",System.currentTimeMillis()).putInt("n",coins.size.coerceAtMost(40))
        upgrades.forEachIndexed{i,v->e.putInt("u$i",v)}
        coins.take(40).forEachIndexed{i,c->e.putFloat("x$i",c.x).putFloat("y$i",c.y).putFloat("vx$i",c.vx).putFloat("vy$i",c.vy).putInt("t$i",c.tier)}
        e.apply()
    }
    private fun buildPads(){ pads.clear(); pads.add(Pad(58f,400f,150f,520f)); pads.add(Pad(342f,400f,250f,520f)); pads.add(Pad(150f,520f,250f,520f)); repeat(padCount){i->val x=if(i%2==0)95f else 305f;val y=470f-(i/2%4)*48f;pads.add(Pad(x,y,if(i%2==0)x+65 else x-65,y+20))} }
    private fun spawn(t:Int=1){if(coins.size<40)coins.add(Coin(185f+Math.random().toFloat()*30,245f,(Math.random().toFloat()-.5f)*2,0f,t))}
    private fun goal()=90.0+level*65
    private fun earn(c:Coin){val v=c.tier*c.tier*(1+upgrades[0]*.35+upgrades[2]*.5)*(1+upgrades[3]*.25);cash+=v;progress+=v;if(progress>=goal()){level++;progress=0.0;gems+=3+level/3;repeat(upgrades[4]){spawn()}}}
    private fun physics(){
        coins.forEach{c->c.wait=(c.wait-1).coerceAtLeast(0);c.vy+=.19f;c.x+=c.vx;c.y+=c.vy
            if(c.x<55){c.x=55f;c.vx=abs(c.vx)*.8f;hit(c)};if(c.x>345){c.x=345f;c.vx=-abs(c.vx)*.8f;hit(c)}
            if(c.y>550){c.y=550f;c.vy=-abs(c.vy)*.78f;hit(c)}
            pads.forEach{d->if(c.x in (min(d.x1,d.x2)-8)..(max(d.x1,d.x2)+8) && c.y in (min(d.y1,d.y2)-8)..(max(d.y1,d.y2)+8) && c.vy>0){c.y=min(d.y1,d.y2)-8;c.vy=-abs(c.vy)*.82f-.4f;hit(c)}}
            if(c.y<190){c.y=190f;c.vy=abs(c.vy)*.7f};c.vx=c.vx.coerceIn(-4f,4f)
        }
        for(i in coins.indices)for(j in i+1 until coins.size){val a=coins[i];val b=coins[j];val dx=b.x-a.x;val dy=b.y-a.y;val d2=dx*dx+dy*dy;if(d2 in 1f..420f){val d=sqrt(d2);val push=(20-d)*.07f;a.vx-=dx/d*push;b.vx+=dx/d*push;a.vy-=dy/d*push;b.vy+=dy/d*push}}
    }
    private fun hit(c:Coin){if(c.wait==0){earn(c);c.wait=13}}
    override fun onDraw(c:Canvas){
        sx=width/400f;heightU=height/sx;c.save();c.scale(sx,sx);c.drawColor(Color.rgb(9,14,32))
        label(c,"COIN FACTORY",18f,34f,20f,blue,true);label(c,"LEVEL $level",18f,67f,15f,gold,true)
        box(c,18f,78f,364f,9f,Color.DKGRAY);box(c,18f,78f,364f*(progress/goal()).toFloat().coerceIn(0f,1f),9f,blue)
        label(c,"$"+fmt(cash),18f,117f,23f,gold,true);label(c,"◆ $gems",292f,117f,18f,blue,true);label(c,"Цель: $"+fmt(goal()),18f,140f,11f,Color.LTGRAY)
        box(c,28f,164f,344f,414f,Color.rgb(18,30,58))
        paint.color=Color.rgb(54,111,150);paint.style=Paint.Style.STROKE;paint.strokeWidth=5f
        val path=Path().apply{moveTo(58f,190f);lineTo(58f,410f);lineTo(150f,530f);lineTo(250f,530f);lineTo(342f,410f);lineTo(342f,190f)};c.drawPath(path,paint);paint.style=Paint.Style.FILL
        pads.forEach{paint.color=blue;paint.strokeWidth=7f;paint.strokeCap=Paint.Cap.ROUND;c.drawLine(it.x1,it.y1,it.x2,it.y2,paint)}
        label(c,"ПОДАЧА",176f,220f,9f,gold)
        coins.forEach{q->paint.color=arrayOf(gold,Color.LTGRAY,Color.rgb(255,125,75),Color.MAGENTA,Color.GREEN)[(q.tier-1).coerceIn(0,4)];c.drawCircle(q.x,q.y,10f+q.tier,paint);label(c,q.tier.toString(),q.x-3,q.y+4,9f,Color.BLACK,true)}
        label(c,"Платформы: $padCount",40f,566f,10f,Color.LTGRAY)
        val by=heightU-154
        button(c,18f,by,"ADD PAD","$"+fmt(padPrice),Color.rgb(31,112,137));button(c,144f,by,"ADD COIN","$"+fmt(coinPrice),Color.rgb(145,91,30));button(c,270f,by,"MERGE","Объединить",Color.rgb(105,65,151))
        button(c,18f,heightU-82,"UPGRADES","Дерево улучшений",Color.rgb(29,61,93));button(c,208f,heightU-82,"SHOP","◆ Кристаллы",Color.rgb(77,53,105))
        if(overlay=="upgrades")drawUpgrade(c);if(overlay=="shop")drawShop(c)
        c.restore();physics();if(System.currentTimeMillis()-lastSave>5000){save();lastSave=System.currentTimeMillis()};postInvalidateDelayed(16)
    }
    private fun label(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int,bold:Boolean=false){paint.color=color;paint.textSize=size;paint.typeface=if(bold)Typeface.DEFAULT_BOLD else Typeface.DEFAULT;c.drawText(s,x,y,paint)}
    private fun box(c:Canvas,x:Float,y:Float,w:Float,h:Float,color:Int){paint.color=color;c.drawRoundRect(RectF(x,y,x+w,y+h),10f,10f,paint)}
    private fun button(c:Canvas,x:Float,y:Float,title:String,sub:String,color:Int){box(c,x,y,112f,58f,color);label(c,title,x+8,y+23,12f,Color.WHITE,true);label(c,sub,x+8,y+44,10f,Color.WHITE)}
    private fun drawOverlay(c:Canvas,title:String){paint.color=Color.argb(225,2,5,16);c.drawRect(0f,0f,400f,heightU,paint);box(c,22f,120f,356f,heightU-240,Color.rgb(20,32,59));label(c,title,42f,158f,20f,blue,true);label(c,"✕",344f,158f,22f,Color.WHITE,true)}
    private fun drawUpgrade(c:Canvas){
        drawOverlay(c,"УЛУЧШЕНИЯ")
        val n=arrayOf("Монетная удача","Автоподача","Сильный отскок","Доход с удара","Kickstart")
        val d=arrayOf("+35% доход/ур.","+1 монета в минуту","+50% базовый доход","+25% награда","+1 монета на старте этапа")
        n.indices.forEach{i->val y=190f+i*70;box(c,40f,y,320f,58f,if(upgrades[i]>0)Color.rgb(36,92,83) else Color.rgb(37,51,82));label(c,n[i]+" Lv."+upgrades[i],52f,y+23,13f,Color.WHITE,true);label(c,d[i],52f,y+42,10f,Color.LTGRAY);label(c,"◆ "+(5+upgrades[i]*5),290f,y+33,11f,gold,true)}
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
            else if(overlay=="upgrades"){val i=((y-190)/70).toInt();if(i in 0..4&&gems>=5+upgrades[i]*5){gems-=5+upgrades[i]*5;upgrades[i]++;if(i==1)auto++;if(i==4)spawn()}}
            invalidate();return true
        }
        if(y>heightU-165&&y<heightU-90){when{ x<135&&cash>=padPrice->{cash-=padPrice;padCount++;padPrice*=1.32;buildPads()};x<260&&cash>=coinPrice->{cash-=coinPrice;spawn();coinPrice*=1.24};else->merge()}}
        else if(y>heightU-90){overlay=if(x<200)"upgrades" else "shop"}
        else if(x in 145f..255f&&y in 185f..240f)spawn()
        invalidate();return true
    }
    private fun merge(){if(coins.size<2)return;val a=coins[0];val i=coins.indexOfFirst{it!==a&&it.tier==a.tier};if(i>=0){val b=coins.removeAt(i);a.x=(a.x+b.x)/2;a.y=(a.y+b.y)/2};a.tier=(a.tier+1).coerceAtMost(5);a.vy=-4f}
    private fun fmt(v:Double)=if(v>=1000)String.format("%.1fk",v/1000) else String.format("%.0f",v)
}
