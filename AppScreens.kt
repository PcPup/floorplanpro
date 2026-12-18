package com.floorplanpro.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs

private val white=Color(0xFFF5F5F5)
private val muted=Color(0xFFBBBBBB)
private val panel=Color(0xFF1A1A1E)

@Composable private fun Input(label:String,value:String,onChange:(String)->Unit){
 OutlinedTextField(value,onChange,label={Text(label)},singleLine=true,
  modifier=Modifier.fillMaxWidth().padding(bottom=8.dp),
  colors=OutlinedTextFieldDefaults.colors(focusedTextColor=white,unfocusedTextColor=white,
   focusedLabelColor=white,unfocusedLabelColor=muted,focusedBorderColor=white,unfocusedBorderColor=muted))
}
@Composable private fun Action(label:String,onClick:()->Unit){Button(onClick=onClick,modifier=Modifier.fillMaxWidth()){Text(label)}}
@Composable private fun Title(text:String){Text(text,color=white,style=MaterialTheme.typography.titleLarge);Spacer(Modifier.height(12.dp))}

@Composable fun FloorPlanApp(){
 val context=LocalContext.current
 var storageError by remember { mutableStateOf("") }
 val initialJobs=remember { try { JobStore.load(context) } catch(e:Exception){storageError=e.message?:"Could not load jobs";emptyList()} }
 var jobs by remember { mutableStateOf(initialJobs) }
 var activeId by remember { mutableStateOf(initialJobs.firstOrNull()?.id) }
 val initial=initialJobs.firstOrNull()
 var tab by remember { mutableIntStateOf(0) }
 var name by remember { mutableStateOf(initial?.name?:"New job") }
 var address by remember { mutableStateOf(initial?.address?:"") }
 var notes by remember { mutableStateOf(initial?.notes?:"") }
 var length by remember { mutableStateOf(initial?.length?:"20") }
 var width by remember { mutableStateOf(initial?.width?:"15") }
 var boardWidth by remember { mutableStateOf(initial?.boardWidth?:"5") }
 var minimum by remember { mutableStateOf(initial?.minPiece?:"12") }
 var stagger by remember { mutableStateOf(initial?.stagger?:"6") }
 var seamRows by remember { mutableStateOf(initial?.seamRows?:"2") }
 var repeatRows by remember { mutableStateOf(initial?.repeatRows?:"4") }
 var trim by remember { mutableStateOf(initial?.trim?:"1") }
 var gap by remember { mutableStateOf(initial?.gap?:"0.25") }
 var mode by remember { mutableStateOf(initial?.mode?:"RANDOM") }
 var stock by remember { mutableStateOf(initial?.stock?:listOf(Stock(12.0,4),Stock(24.0,6),Stock(36.0,5),Stock(48.0,3))) }
 var areas by remember { mutableStateOf(initial?.areas?:emptyList()) }
 var completed by remember { mutableStateOf(initial?.completedRows?:emptySet()) }
 var plan by remember { mutableStateOf<Plan?>(null) }
 var error by remember { mutableStateOf("") }
 var confirmDelete by remember { mutableStateOf<String?>(null) }
 val rows=remember(areas,boardWidth){RoomGeometry.rows(areas,boardWidth.toDoubleOrNull()?:0.0)}
 fun invalidate(){plan=null;completed=emptySet();error=""}
 fun snapshot(id:String):SavedJob=SavedJob(id=id,updated=0L,name=name.ifBlank{"Untitled job"},address=address,notes=notes,
  mode=mode,length=length,width=width,boardWidth=boardWidth,minPiece=minimum,stagger=stagger,
  seamRows=seamRows,repeatRows=repeatRows,trim=trim,gap=gap,stock=stock,areas=areas,completedRows=completed)
 fun persist(list:List<SavedJob>){
  try { JobStore.saveAll(context,list);jobs=list;storageError="" }
  catch(e:Exception){storageError="Save failed: ${e.message}"}
 }
 fun saveCurrent(){
  val id=activeId?:return
  val updated=snapshot(id).copy(updated=System.currentTimeMillis())
  persist((jobs.filterNot{it.id==id}+updated).sortedByDescending{it.updated})
 }
 fun loadJob(job:SavedJob){
  activeId=job.id;name=job.name;address=job.address;notes=job.notes
  length=job.length;width=job.width;boardWidth=job.boardWidth;minimum=job.minPiece
  stagger=job.stagger;seamRows=job.seamRows;repeatRows=job.repeatRows;trim=job.trim;gap=job.gap
  mode=job.mode;stock=job.stock;areas=job.areas;completed=job.completedRows;plan=null;error="";tab=1
 }
 // Debounced automatic saving whenever job details, map, or row progress changes.
 val current=activeId?.let{snapshot(it)}
 LaunchedEffect(current){
  if(current!=null){
   delay(500)
   val list=(jobs.filterNot{it.id==current.id}+current.copy(updated=System.currentTimeMillis())).sortedByDescending{it.updated}
   persist(list)
  }
 }
 Column(Modifier.fillMaxSize().background(Color(0xFF0B0B0D))){
  Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)){
   Text("FLOORPLAN PRO / V0.9",color=white,style=MaterialTheme.typography.headlineSmall)
   if(activeId!=null)Text("Job: $name",color=muted)
   Spacer(Modifier.height(14.dp))
   when(tab){
    0->{
     Title("MY JOBS")
     Text("Jobs are saved locally on this phone. Tap a job to continue.",color=muted)
     Spacer(Modifier.height(12.dp))
     Action("+ CREATE NEW JOB"){
      saveCurrent()
      val job=SavedJob(name="New job ${jobs.size+1}")
      persist(jobs+job)
      loadJob(job)
     }
     Spacer(Modifier.height(12.dp))
     jobs.forEach{job->
      Column(Modifier.fillMaxWidth().padding(vertical=5.dp).background(panel,RoundedCornerShape(14.dp)).padding(14.dp)){
       Text(job.name,color=white,style=MaterialTheme.typography.titleMedium)
       if(job.address.isNotBlank())Text(job.address,color=muted)
       val total=RoomGeometry.rows(job.areas,job.boardWidth.toDoubleOrNull()?:0.0).size
       val done=job.completedRows.count{it in 0 until total}
       Text("${"%.1f".format(RoomGeometry.area(job.areas))} sq ft  |  $done / $total rows",color=muted)
       Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
        Button(onClick={saveCurrent();loadJob(job)}){Text("OPEN")}
        OutlinedButton(onClick={confirmDelete=job.id}){Text("DELETE")}
       }
      }
     }
     if(jobs.isEmpty())Text("No saved jobs yet. Create one to begin.",color=white)
    }
    1->{
     Title("PROJECT")
     if(activeId==null){Text("Create a job in MY JOBS first.",color=white)}
     else{
      Input("Job name",name){name=it}
      Input("Address / location",address){address=it}
      OutlinedTextField(notes,{notes=it},label={Text("Job notes")},modifier=Modifier.fillMaxWidth().height(110.dp),
       colors=OutlinedTextFieldDefaults.colors(focusedTextColor=white,unfocusedTextColor=white))
      Text("Mapped area: ${"%.2f".format(RoomGeometry.area(areas))} sq ft",color=white)
      Text("${areas.size} areas | ${rows.size} rows",color=white)
      listOf("RANDOM","PRE-SIZED").forEach{label->
       Row(Modifier.fillMaxWidth().padding(vertical=4.dp).background(if(mode==label)Color(0xFF333338) else panel,RoundedCornerShape(12.dp)).clickable{mode=label;invalidate()}.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
        RadioButton(mode==label,{mode=label;invalidate()});Text(if(label=="RANDOM")"Random length: progress only" else "Pre-sized: board tiling",color=white)
       }
      }
      Title("MANUAL ROOM (OPTIONAL)")
      Input("Length (ft)",length){length=it}
      Input("Width (ft)",width){width=it}
      Action("USE RECTANGLE AS ENTIRE FLOOR"){
       val l=length.toDoubleOrNull();val w=width.toDoubleOrNull()
       if(l!=null&&w!=null&&l.isFinite()&&w.isFinite()&&l>0&&w>0&&l<=500&&w<=500){areas=listOf(Area("Main room",RoomGeometry.rect(0.0,0.0,l,w)));invalidate()}
       else error="Invalid dimensions"
      }
      Input("Board width (in)",boardWidth){boardWidth=it;invalidate()}
      OutlinedButton(onClick={tab=6},modifier=Modifier.fillMaxWidth()){Text("SCAN ENTIRE FLOOR WITH AR")}
      OutlinedButton(onClick={saveCurrent()},modifier=Modifier.fillMaxWidth()){Text("SAVE NOW")}
     }
    }
    2->{
     Title("ROOM MAP")
     if(activeId==null)Text("Create a job first.",color=white)
     else{
      if(areas.isEmpty())Text("No areas yet. Scan or add a manual room.",color=muted)
      else FloorMapScreen(areas,rows,completed)
      areas.forEachIndexed{i,a->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(a.name,color=white);TextButton(onClick={areas=areas.filterIndexed{j,_->j!=i};invalidate()}){Text("REMOVE")}}}
      var areaName by remember{mutableStateOf("Closet")}
      var x by remember{mutableStateOf("5")};var y by remember{mutableStateOf("15")}
      var w by remember{mutableStateOf("6")};var h by remember{mutableStateOf("3")}
      Title("ADD CLOSET OR HALLWAY")
      Input("Area name",areaName){areaName=it};Input("X (ft)",x){x=it};Input("Y (ft)",y){y=it}
      Input("Width (ft)",w){w=it};Input("Depth (ft)",h){h=it}
      Action("ADD RECTANGLE"){
       val v=listOf(x,y,w,h).map{it.toDoubleOrNull()}
       if(v.all{it!=null&&it.isFinite()&&abs(it)<=500}&&v[2]!!>0&&v[3]!!>0){areas=areas+Area(areaName,RoomGeometry.rect(v[0]!!,v[1]!!,v[2]!!,v[3]!!));invalidate()}else error="Invalid rectangle"
      }
      var polygonName by remember{mutableStateOf("Irregular room")}
      var coords by remember{mutableStateOf("0,0\n12,0\n12,5\n8,5\n8,10\n0,10")}
      Title("ADD IRREGULAR POLYGON")
      Input("Area name",polygonName){polygonName=it}
      OutlinedTextField(coords,{coords=it},label={Text("X,Y corners, one per line")},modifier=Modifier.fillMaxWidth().height(170.dp),
       colors=OutlinedTextFieldDefaults.colors(focusedTextColor=white,unfocusedTextColor=white))
      Action("ADD POLYGON"){
       val lines=coords.lines().filter{it.isNotBlank()}
       val pts=lines.mapNotNull{line->val p=line.split(',');if(p.size!=2)null else{val a=p[0].trim().toDoubleOrNull();val b=p[1].trim().toDoubleOrNull();if(a==null||b==null)null else Pt(a,b)}}
       if(pts.size==lines.size&&RoomGeometry.validPolygon(pts)){areas=areas+Area(polygonName,pts);invalidate()}else error="Invalid polygon"
      }
     }
    }
    3->{
     Title("FLOORING SETTINGS")
     Input("Minimum edge piece (in)",minimum){minimum=it;plan=null}
     Input("Seam separation (in)",stagger){stagger=it;plan=null}
     Input("Previous rows checked",seamRows){seamRows=it;plan=null}
     Input("Rows before starter repeat",repeatRows){repeatRows=it;plan=null}
     Input("Minimum right end trim (in)",trim){trim=it;plan=null}
     Input("Expansion gap (in)",gap){gap=it;plan=null}
     Title("BOARDS PER BOX")
     stock.forEachIndexed{i,type->
      var l by remember(i){mutableStateOf(type.length.toString())}
      var q by remember(i){mutableStateOf(type.perBox.toString())}
      Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
       Box(Modifier.weight(1f)){Input("Length",l){v->l=v;stock=stock.toMutableList().also{it[i]=type.copy(length=v.toDoubleOrNull()?:0.0)};plan=null}}
       Box(Modifier.weight(1f)){Input("Per box",q){v->q=v;stock=stock.toMutableList().also{it[i]=type.copy(perBox=v.toIntOrNull()?:0)};plan=null}}
      }
      if(stock.size>1)TextButton(onClick={stock=stock.filterIndexed{j,_->j!=i};plan=null}){Text("REMOVE")}
     }
     OutlinedButton(onClick={stock=stock+Stock(60.0,1);plan=null}){Text("ADD LENGTH")}
     Action("GENERATE PRE-SIZED LAYOUT"){
      val l=length.toDoubleOrNull();val w=width.toDoubleOrNull();val bw=boardWidth.toDoubleOrNull();val g=gap.toDoubleOrNull()
      if(mode!="PRE-SIZED")error="Choose PRE-SIZED in Project"
      else if(l==null||w==null||bw==null||g==null||!l.isFinite()||!w.isFinite()||!bw.isFinite()||!g.isFinite()||l<=0||w<=0||bw<=0||g<0||l*12<=2*g||w*12<=2*g)error="Invalid dimensions"
      else if(areas.size!=1||areas[0].points!=RoomGeometry.rect(0.0,0.0,l,w))error="Board tiling currently requires one manual rectangle; AR shapes support area and row tracking"
      else{plan=FlooringEngine.generate(l*12-2*g,w*12-2*g,bw,stock,minimum.toDoubleOrNull()?:0.0,stagger.toDoubleOrNull()?:-1.0,seamRows.toIntOrNull()?:0,repeatRows.toIntOrNull()?:0,trim.toDoubleOrNull()?:0.0);error=plan?.error?:"";if(error.isEmpty())tab=4}
     }
    }
    4->{Title("BOARD LAYOUT");FloorPlanScreen(plan,stock)}
    5->{
     Title("INSTALLATION PROGRESS")
     if(areas.isNotEmpty())FloorMapScreen(areas,rows,completed)
     ProgressScreen(rows,completed,{i->completed=if(i in completed)completed-i else completed+i},{completed=emptySet()})
     Text("Row completion is automatically saved to the active job.",color=muted)
    }
    6->{
     Title("AR ROOM SCANNER")
     CameraReferenceScreen{areaName,polygon,replace->
      if(activeId==null){error="Create a job first";tab=0}
      else{areas=if(replace)listOf(Area(areaName,polygon)) else areas+Area(areaName,polygon);invalidate();tab=2}
     }
    }
   }
   if(error.isNotEmpty())Text(error,color=Color(0xFFFF8A80))
   if(storageError.isNotEmpty())Text(storageError,color=Color(0xFFFF8A80))
   Spacer(Modifier.height(16.dp))
  }
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).background(panel)){
   listOf("JOBS","PROJECT","MAP","SETTINGS","LAYOUT","PROGRESS","CAMERA").forEachIndexed{i,label->
    TextButton(onClick={tab=i}){Text(label,color=if(tab==i)white else muted)}
   }
  }
 }
 if(confirmDelete!=null){
  AlertDialog(onDismissRequest={confirmDelete=null},title={Text("Delete this job?")},text={Text("This removes the saved map and progress from your phone.")},
   confirmButton={TextButton(onClick={
    val id=confirmDelete!!;confirmDelete=null
    val remaining=jobs.filterNot{it.id==id}
    persist(remaining)
    if(activeId==id){activeId=null;areas=emptyList();completed=emptySet();plan=null;tab=0}
   }){Text("DELETE")}},dismissButton={TextButton(onClick={confirmDelete=null}){Text("CANCEL")}})
 }
}
