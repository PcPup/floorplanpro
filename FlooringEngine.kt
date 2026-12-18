package com.floorplanpro.app

import kotlin.math.*
import kotlin.random.Random
object FlooringEngine {
 // Stock ratios are preferences, not inventory caps. A bounded search may fail even if a solution exists.
 fun generate(length:Double,width:Double,boardWidth:Double,stock:List<Stock>,minimum:Double,stagger:Double,previous:Int,repeat:Int,trim:Double):Plan {
  fun fail(s:String)=Plan(emptyList(),emptyMap(),emptyList(),s)
  if(!length.isFinite()||!width.isFinite()||!boardWidth.isFinite()||length<=0||width<=0||boardWidth<=0||!minimum.isFinite()||!stagger.isFinite()||!trim.isFinite()||minimum<=0||stagger<0||trim<1||previous !in 1..10||repeat !in 1..20||stock.isEmpty()||stock.any{it.length<=0||it.perBox<=0}||stock.map{it.length}.distinct().size!=stock.size)return fail("Invalid settings")
  val count=ceil(width/boardWidth).toInt();if(count>500||length>5000)return fail("Preview size limit exceeded")
  val options=stock.sortedBy{it.length};val total=options.sumOf{it.perBox}.toDouble();val ratio=options.associate{it.length to it.perBox/total}
  val history=mutableListOf<List<Double>>();val starts=mutableListOf<Double>();val offcuts=mutableListOf<Pair<Double,Double>>();val usage=mutableMapOf<Double,Int>();val rows=mutableListOf<RowPlan>();val rng=Random(42)
  fun jointsOK(x:Double)=history.takeLast(previous).all{row->row.all{abs(it-x)+.0001>=stagger}}
  for(row in 0 until count){
   data class Candidate(val boards:List<Plank>,val saved:List<Pair<Double,Double>>,val used:Map<Double,Int>,val score:Double)
   var best:Candidate?=null
   val starterChoices=(options.map{Triple(it.length,it.length,false)}+offcuts.map{Triple(it.first,it.second,true)}).filter{it.first>=minimum&&it.first<length-minimum}.shuffled(rng)
   for((start,origin,isReuse) in starterChoices){
    if(starts.takeLast(repeat-1).any{abs(it-start)<.5})continue
    for(attempt in 0 until 35){
     val saved=offcuts.toMutableList();val used=mutableMapOf<Double,Int>();val boards=mutableListOf<Plank>();var x=start
     if(isReuse){val idx=saved.indexOfFirst{abs(it.first-start)<.0001&&it.second==origin};if(idx<0)continue;saved.removeAt(idx)}else used[origin]=1
     boards.add(Plank(start,origin,Place.START,isReuse))
     var success=false
     for(step in 0 until 100){
      val remaining=length-x
      val finish=options.filter{it.length>=remaining+trim-.0001&&remaining>=minimum}.minByOrNull{it.length-remaining+abs(((usage[it.length]?:0)+(used[it.length]?:0)+1).toDouble()/((usage.values.sum()+used.values.sum()+1).coerceAtLeast(1))-(ratio[it.length]?:0.0))*10}
      val middles=options.filter{it.length<=remaining-minimum+.0001&&jointsOK(x+it.length)}
      if(finish!=null&&(middles.isEmpty()||rng.nextDouble()<.38)){
       used[finish.length]=(used[finish.length]?:0)+1
       boards.add(Plank(remaining,finish.length,Place.END))
       val leftover=finish.length-remaining
       if(leftover>=minimum)saved.add(leftover to finish.length)
       success=true;break
      }
      if(middles.isEmpty())break
      val choice=middles.minByOrNull{t->
       val prior=boards.last().source
       val same=if(abs(prior-t.length)<.01)15.0 else 0.0
       val projected=((usage[t.length]?:0)+(used[t.length]?:0)+1).toDouble()/(usage.values.sum()+used.values.sum()+1)
       same+abs(projected-(ratio[t.length]?:0.0))*20+rng.nextDouble(0.0,10.0)
      }!!
      used[choice.length]=(used[choice.length]?:0)+1
      boards.add(Plank(choice.length,choice.length,Place.MIDDLE));x+=choice.length
     }
     if(!success)continue
     var pos=0.0;val joints=boards.dropLast(1).map{pos+=it.length;pos}
     if(joints.any{!jointsOK(it)}||boards.drop(1).dropLast(1).any{it.length!=it.source||it.reused}||boards.last().source-boards.last().length<trim-.0001)continue
     val sumUsed=usage.values.sum()+used.values.sum();val ratioPenalty=options.sumOf{t->abs(((usage[t.length]?:0)+(used[t.length]?:0)).toDouble()/sumUsed.coerceAtLeast(1)-(ratio[t.length]?:0.0))}
     val score=ratioPenalty*70+boards.zipWithNext().count{abs(it.first.source-it.second.source)<.01}*8+used.entries.sumOf{it.key*it.value}*.03-(if(isReuse)15 else 0)
     if(best==null||score<best.score)best=Candidate(boards.toList(),saved.toList(),used.toMap(),score)
    }
   }
   val chosen=best?:return fail("No valid layout found at row ${row+1}; try more stock lengths or relax staggering")
   rows.add(RowPlan(chosen.boards));offcuts.clear();offcuts.addAll(chosen.saved);chosen.used.forEach{(k,v)->usage[k]=(usage[k]?:0)+v}
   starts.add(chosen.boards.first().length);var x=0.0;history.add(chosen.boards.dropLast(1).map{x+=it.length;x});if(history.size>previous)history.removeAt(0)
  }
  return Plan(rows,usage,offcuts.map{it.first})
 }
}
