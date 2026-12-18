package com.floorplanpro.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.*

/** High-visibility ! pins with an upper bar at every polygon corner. */
@Composable fun FloorMapScreen(areas:List<Area>,rows:List<TrackRow>,done:Set<Int>){
 if(areas.isEmpty())return
 val points=areas.flatMap{it.points}
 val minX=points.minOf{it.x};val minY=points.minOf{it.y}
 val maxX=points.maxOf{it.x};val maxY=points.maxOf{it.y}
 val worldW=(maxX-minX).coerceAtLeast(1.0);val worldH=(maxY-minY).coerceAtLeast(1.0)
 val scale=min(320.0/worldW,450.0/worldH).toFloat()
 val w=(worldW*scale+50).dp;val h=(worldH*scale+50).dp
 Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
  Canvas(Modifier.width(w).height(h).background(Color(0xFF25252A),RoundedCornerShape(12.dp))){
   fun px(x:Double)=(25+(x-minX)*scale).toFloat()
   fun py(y:Double)=(25+(y-minY)*scale).toFloat()
   areas.forEachIndexed{index,area->
    val path=Path()
    area.points.forEachIndexed{i,p->if(i==0)path.moveTo(px(p.x),py(p.y)) else path.lineTo(px(p.x),py(p.y))}
    path.close()
    drawPath(path,listOf(Color(0xFF455A64),Color(0xFF795548),Color(0xFF546E7A))[index%3].copy(alpha=.6f))
    drawPath(path,Color.White,style=Stroke(1.5f))
   }
   rows.forEachIndexed{i,row->row.spans.forEach{s->drawLine(if(i in done)Color(0xFF81C784) else Color.White.copy(alpha=.4f),Offset(px(s.start),py(row.y)),Offset(px(s.end),py(row.y)),2f)}}
   areas.forEach{area->area.points.forEachIndexed{i,p->
    val x=px(p.x);val y=py(p.y)
    // Pin: upper bar, vertical stem, and prominent point at the corner.
    drawLine(Color.Black,Offset(x-9,y-28),Offset(x+9,y-28),7f)
    drawLine(Color(0xFFFFD54F),Offset(x-9,y-28),Offset(x+9,y-28),4f)
    drawLine(Color.Black,Offset(x,y-25),Offset(x,y-7),7f)
    drawLine(Color(0xFFFFD54F),Offset(x,y-25),Offset(x,y-7),4f)
    drawCircle(Color.Black,8f,Offset(x,y))
    drawCircle(Color(0xFFFFD54F),5f,Offset(x,y))
    drawIntoCanvas{canvas->val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{color=android.graphics.Color.WHITE;textSize=15f;isFakeBoldText=true;textAlign=android.graphics.Paint.Align.CENTER};canvas.nativeCanvas.drawText("${i+1}",x+16,y-12,paint)}
   }}
  }
 }
}
