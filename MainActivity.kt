package com.floorplanpro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
  enableEdgeToEdge()
  setContent {
   var appearance by remember { mutableStateOf(AppearanceStore.read(this)) }
   var showSettings by remember { mutableStateOf(false) }
   val bg=if(appearance.light)Color(0xFFF2F2F5) else Color(0xFF0B0B0D)
   val fg=if(appearance.light)Color(0xFF141418) else Color.White
   val surface=if(appearance.light)Color.White else Color(0xFF19191D)
   val accent=AppearanceStore.accent(appearance)
   MaterialTheme(colorScheme=if(appearance.light) lightColorScheme(primary=if(appearance.accent==0)Color(0xFF444444) else accent,onPrimary=Color.Black,background=bg,onBackground=fg,surface=surface,onSurface=fg) else darkColorScheme(primary=accent,onPrimary=Color.Black,background=bg,onBackground=fg,surface=surface,onSurface=fg)){
    // Background fills behind both system bars; controls remain in safe drawing area.
    Box(Modifier.fillMaxSize().background(bg)){
     Column(Modifier.fillMaxSize().safeDrawingPadding()){
      Row(Modifier.fillMaxWidth().background(surface).padding(horizontal=12.dp,vertical=4.dp),horizontalArrangement=Arrangement.End,verticalAlignment=Alignment.CenterVertically){
       TextButton(onClick={showSettings=!showSettings}){Text(if(showSettings)"CLOSE SETTINGS" else "⚙ APPEARANCE",color=fg)}
      }
      if(showSettings) AppearanceSettings(appearance){appearance=it;AppearanceStore.save(this@MainActivity,it)}
      Box(Modifier.weight(1f)){FloorPlanApp()}
     }
    }
   }
  }
 }
}
