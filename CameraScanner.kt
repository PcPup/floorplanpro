package com.floorplanpro.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.*

private fun transformed(p: Pt, scale: Double, degrees: Double, x: Double, y: Double): Pt {
    val radians = Math.toRadians(degrees)
    return Pt(scale*(p.x*cos(radians)-p.y*sin(radians))+x,
        scale*(p.x*sin(radians)+p.y*cos(radians))+y)
}

private fun areaFeet(points: List<Pt>): Double {
    if (points.size < 3) return 0.0
    return abs(points.indices.sumOf { i ->
        val a=points[i];val b=points[(i+1)%points.size]
        a.x*b.y-b.x*a.y
    })/2.0
}

/** Review a complete AR polygon before replacing the main map or adding a connected area. */
@Composable
fun CameraReferenceScreen(onCommit: (String, List<Pt>, Boolean) -> Unit) {
    var captured by remember { mutableStateOf<List<Pt>?>(null) }
    var name by remember { mutableStateOf("AR room") }
    var xText by remember { mutableStateOf("0") }
    var yText by remember { mutableStateOf("0") }
    var angleText by remember { mutableStateOf("0") }
    var scaleText by remember { mutableStateOf("1.0") }
    var replaceMap by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    if (captured == null) {
        ArRoomScanner { polygon -> captured = polygon }
        return
    }
    val raw = captured!!
    val x = xText.toDoubleOrNull()
    val y = yText.toDoubleOrNull()
    val angle = angleText.toDoubleOrNull()
    val scale = scaleText.toDoubleOrNull()
    val valid = x != null && y != null && angle != null && scale != null &&
        listOfNotNull(x,y,angle,scale).all { it.isFinite() } && scale > 0 && scale <= 10
    val preview = if (valid) raw.map { transformed(it,scale!!,angle!!,x!!,y!!) } else raw
    Text("REVIEW AR FLOOR MAP", color=Color.White, style=MaterialTheme.typography.titleLarge)
    Text("Estimated area: ${"%.2f".format(areaFeet(preview))} sq ft",color=Color.White,style=MaterialTheme.typography.titleMedium)
    Text("AR values are approximate. Verify dimensions and use the scale control before committing.",color=Color.White)
    OutlinedTextField(name,{name=it},label={Text("Area name")},modifier=Modifier.fillMaxWidth(),singleLine=true)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(xText,{xText=it},label={Text("Map X (ft)")},modifier=Modifier.weight(1f),singleLine=true)
        OutlinedTextField(yText,{yText=it},label={Text("Map Y (ft)")},modifier=Modifier.weight(1f),singleLine=true)
    }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(angleText,{angleText=it},label={Text("Rotate degrees")},modifier=Modifier.weight(1f),singleLine=true)
        OutlinedTextField(scaleText,{scaleText=it},label={Text("Scale factor")},modifier=Modifier.weight(1f),singleLine=true)
    }
    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
        Checkbox(replaceMap,{replaceMap=it})
        Text("Use scan as ENTIRE floor map (remove existing rooms)",color=Color.White)
    }
    Text(if(replaceMap)"Your scanned shape becomes the main floor. No rectangle required."
        else "Add as a connected area. Set X/Y and rotation to align it with the existing map.",color=Color.White)
    val minX=preview.minOf{it.x};val minY=preview.minOf{it.y}
    val maxX=preview.maxOf{it.x};val maxY=preview.maxOf{it.y}
    Canvas(Modifier.fillMaxWidth().height(240.dp)) {
        val sx=(size.width-30f)/(maxX-minX).coerceAtLeast(.01).toFloat()
        val sy=(size.height-30f)/(maxY-minY).coerceAtLeast(.01).toFloat()
        val factor=min(sx,sy)
        fun point(p:Pt)=Offset(15f+(p.x-minX).toFloat()*factor,15f+(p.y-minY).toFloat()*factor)
        val path=Path()
        preview.forEachIndexed { i,p -> val q=point(p);if(i==0)path.moveTo(q.x,q.y) else path.lineTo(q.x,q.y) }
        path.close()
        drawPath(path,Color(0xFF387F91).copy(alpha=.6f))
        drawPath(path,Color.White,style=Stroke(2f))
        preview.forEachIndexed { i,p -> drawCircle(if(i==0)Color.Yellow else Color.White,7f,point(p)) }
    }
    preview.indices.forEach { i ->
        val a=preview[i];val b=preview[(i+1)%preview.size]
        Text("Wall ${i+1}: ${"%.2f".format(hypot(a.x-b.x,a.y-b.y))} ft",color=Color.White)
    }
    if(message.isNotEmpty())Text(message,color=Color(0xFFFF8A80))
    Button(onClick={
        if(!valid){message="Invalid offset, rotation or scale";return@Button}
        if(!RoomGeometry.validPolygon(preview)){message="Invalid or crossing outline";return@Button}
        onCommit(name.ifBlank{"AR room"},preview,replaceMap)
    },modifier=Modifier.fillMaxWidth()){Text("SAVE TO FLOOR MAP")}
    OutlinedButton(onClick={captured=null},modifier=Modifier.fillMaxWidth()){Text("SCAN AGAIN")}
}
