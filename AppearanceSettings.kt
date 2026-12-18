package com.floorplanpro.app

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val accents = listOf(0xFFF5F5F5,0xFF64B5F6,0xFF81C784,0xFFFFB74D,0xFFBA68C8)

data class Appearance(val light:Boolean=false,val accent:Int=0,val compact:Boolean=false)

object AppearanceStore {
 fun read(c:Context):Appearance { val p=c.getSharedPreferences("floorplan_appearance",Context.MODE_PRIVATE);return Appearance(p.getBoolean("light",false),p.getInt("accent",0).coerceIn(0,4),p.getBoolean("compact",false)) }
 fun save(c:Context,a:Appearance){c.getSharedPreferences("floorplan_appearance",Context.MODE_PRIVATE).edit().putBoolean("light",a.light).putInt("accent",a.accent).putBoolean("compact",a.compact).apply()}
 fun accent(a:Appearance)=Color(accents[a.accent.coerceIn(0,4)])
}

@Composable fun AppearanceSettings(value:Appearance,onChange:(Appearance)->Unit){
 Column(Modifier.fillMaxWidth().background(if(value.light)Color(0xFFF2F2F5) else Color(0xFF19191D),RoundedCornerShape(18.dp)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Text("APPEARANCE SETTINGS",style=MaterialTheme.typography.titleLarge)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Light theme");Switch(value.light,{onChange(value.copy(light=it))})}
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Compact layout");Switch(value.compact,{onChange(value.copy(compact=it))})}
  Text("Accent color")
  Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
   accents.forEachIndexed{i,color->Box(Modifier.size(42.dp).background(Color(color),RoundedCornerShape(10.dp)).clickable{onChange(value.copy(accent=i))}){
    if(i==value.accent)Text("✓",Modifier.padding(10.dp),color=Color.Black)
   }}
  }
  Text("Appearance choices save automatically on this phone.",style=MaterialTheme.typography.bodySmall)
 }
}
