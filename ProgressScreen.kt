package com.floorplanpro.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable fun ProgressScreen(rows:List<TrackRow>,done:Set<Int>,toggle:(Int)->Unit,reset:()->Unit){
 val finished=rows.indices.count{it in done}
 Text("$finished / ${rows.size} rows complete")
 LinearProgressIndicator(progress={if(rows.isEmpty())0f else finished.toFloat()/rows.size},Modifier.fillMaxWidth())
 Spacer(Modifier.height(12.dp))
 rows.forEachIndexed{i,r->
  Row(Modifier.fillMaxWidth().padding(vertical=3.dp).background(if(i in done)Color(0xFF235235) else Color(0xFF222227),RoundedCornerShape(10.dp)).clickable{toggle(i)}.padding(12.dp),horizontalArrangement=Arrangement.SpaceBetween){
   Text("Row ${i+1}  (${String.format("%.1f",r.spans.sumOf{it.end-it.start})} ft)")
   Text(if(i in done)"DONE" else "PENDING")
  }
 }
 OutlinedButton(onClick=reset){Text("RESET PROGRESS")}
}
