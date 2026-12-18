package com.floorplanpro.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.*

private val colors=listOf(Color(0xFFE57373),Color(0xFFFFB74D),Color(0xFFFFD54F),Color(0xFF81C784),Color(0xFF64B5F6),Color(0xFFBA68C8),Color(0xFF4DD0E1),Color(0xFFF48FB1))
@Composable fun FloorPlanScreen(plan:Plan?,stock:List<Stock>){
 if(plan==null){Text("Generate a pre-sized layout from Settings.");return}
 if(plan.error!=null){Text(plan.error,color=Color(0xFFFF8A80));return}
 Text("${plan.rows.size} rows | ${plan.rows.sumOf{it.planks.count{p->p.reused}}} reused starters")
 stock.sortedBy{it.length}.forEachIndexed{i,t->Text("${t.length} in  |  ${plan.usage[t.length]?:0} new boards  |  ${t.perBox} per box",color=colors[i%colors.size])}
 Text("White dots: reused starters. White edge: right-end cut.")
 val maxLength=plan.rows.maxOfOrNull{r->r.planks.sumOf{it.length}}?:1.0
 Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
  Canvas(Modifier.width((maxLength*2.5).dp).height((plan.rows.size*17+8).dp)){
   plan.rows.forEachIndexed{rowIndex,row->var x=0f;val y=rowIndex*17f
    row.planks.forEach{p->val width=(p.length*2.5).toFloat();val idx=stock.sortedBy{it.length}.indexOfFirst{abs(it.length-p.source)<.001}.coerceAtLeast(0)
     drawRect(colors[idx%colors.size],Offset(x,y),Size(width,15f));drawRect(Color.Black,Offset(x,y),Size(width,15f),style=androidx.compose.ui.graphics.drawscope.Stroke(1f))
     if(p.reused)drawCircle(Color.White,2.5f,Offset(x+width/2,y+7f))
     if(p.place==Place.END)drawLine(Color.White,Offset(x+width-2,y+2),Offset(x+width-2,y+13),2f)
     x+=width
    }
   }
  }
 }
 Text("Reusable offcuts remaining: ${String.format("%.1f",plan.offcuts.sum())} linear inches")
 Text("Prototype: no saw kerf, factory-end validation, or hard stock inventory limits. Do not cut from this without checking.")
}
