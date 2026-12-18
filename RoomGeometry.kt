package com.floorplanpro.app

import kotlin.math.*
object RoomGeometry {
 fun rect(x:Double,y:Double,w:Double,h:Double)=listOf(Pt(x,y),Pt(x+w,y),Pt(x+w,y+h),Pt(x,y+h))
 fun intervals(p:List<Pt>,y:Double):List<Span> {
  val xs=mutableListOf<Double>()
  for(i in p.indices){val a=p[i];val b=p[(i+1)%p.size];if((a.y<=y&&b.y>y)||(b.y<=y&&a.y>y))xs.add(a.x+(y-a.y)*(b.x-a.x)/(b.y-a.y))}
  return xs.sorted().chunked(2).filter{it.size==2}.map{Span(it[0],it[1])}
 }
 fun merge(spans:List<Span>):List<Span> {
  val result=mutableListOf<Span>()
  for(s in spans.sortedBy{it.start}){val last=result.lastOrNull();if(last!=null&&s.start<=last.end+1e-6)result[result.lastIndex]=Span(last.start,max(last.end,s.end)) else result.add(s)}
  return result
 }
 fun rows(areas:List<Area>,widthIn:Double):List<TrackRow>{
  if(areas.isEmpty()||widthIn<=0||!widthIn.isFinite())return emptyList()
  val ys=areas.flatMap{it.points}.map{it.y};val minY=ys.min();val maxY=ys.max();val step=widthIn/12
  val n=ceil((maxY-minY)/step).toInt().coerceIn(0,1000)
  return (0 until n).mapNotNull{ i->val y=minY+(i+.5)*step;val spans=merge(areas.flatMap{intervals(it.points,y)});if(spans.isEmpty())null else TrackRow(y,spans)}
 }
 fun area(areas:List<Area>):Double {
  if(areas.isEmpty())return 0.0
  val ys=areas.flatMap{it.points}.map{it.y};val low=ys.min();val high=ys.max();val n=1000;val dy=(high-low)/n
  return (0 until n).sumOf{i->val y=low+(i+.5)*dy;merge(areas.flatMap{intervals(it.points,y)}).sumOf{it.end-it.start}*dy}
 }
 fun validPolygon(p:List<Pt>):Boolean {
  if(p.size<3||p.any{!it.x.isFinite()||!it.y.isFinite()||abs(it.x)>500||abs(it.y)>500})return false
  val shoelace=p.indices.sumOf{i->val a=p[i];val b=p[(i+1)%p.size];a.x*b.y-b.x*a.y}
  if(abs(shoelace)<.01)return false
  fun cross(a:Pt,b:Pt,c:Pt)=(b.x-a.x)*(c.y-a.y)-(b.y-a.y)*(c.x-a.x)
  for(i in p.indices)for(j in i+1 until p.size){if(j==i+1||(i==0&&j==p.lastIndex))continue
   val a=p[i];val b=p[(i+1)%p.size];val c=p[j];val d=p[(j+1)%p.size]
   val v1=cross(a,b,c);val v2=cross(a,b,d);val v3=cross(c,d,a);val v4=cross(c,d,b)
   if(v1*v2<0&&v3*v4<0)return false
  }
  return true
 }
}
