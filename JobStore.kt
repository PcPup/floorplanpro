package com.floorplanpro.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Local JSON storage. No permissions, network, or Gradle libraries needed. */
data class SavedJob(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val address: String = "",
    val notes: String = "",
    val updated: Long = System.currentTimeMillis(),
    val mode: String = "RANDOM",
    val length: String = "20",
    val width: String = "15",
    val boardWidth: String = "5",
    val minPiece: String = "12",
    val stagger: String = "6",
    val seamRows: String = "2",
    val repeatRows: String = "4",
    val trim: String = "1",
    val gap: String = "0.25",
    val stock: List<Stock> = listOf(Stock(12.0,4),Stock(24.0,6),Stock(36.0,5),Stock(48.0,3)),
    val areas: List<Area> = emptyList(),
    val completedRows: Set<Int> = emptySet()
)

object JobStore {
    private const val FILE_NAME = "floorplan_jobs_v09.json"
    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    private fun encode(job: SavedJob): JSONObject = JSONObject().apply {
        put("id", job.id);put("name",job.name);put("address",job.address);put("notes",job.notes)
        put("updated",job.updated);put("mode",job.mode)
        put("length",job.length);put("width",job.width);put("boardWidth",job.boardWidth)
        put("minPiece",job.minPiece);put("stagger",job.stagger);put("seamRows",job.seamRows)
        put("repeatRows",job.repeatRows);put("trim",job.trim);put("gap",job.gap)
        put("stock",JSONArray().apply { job.stock.forEach { s -> put(JSONObject().put("length",s.length).put("perBox",s.perBox)) } })
        put("areas",JSONArray().apply { job.areas.forEach { a ->
            put(JSONObject().put("name",a.name).put("points",JSONArray().apply {
                a.points.forEach { p -> put(JSONObject().put("x",p.x).put("y",p.y)) }
            }))
        } })
        put("done",JSONArray().apply { job.completedRows.sorted().forEach { put(it) } })
    }

    private fun decode(o: JSONObject): SavedJob {
        val stocks = o.optJSONArray("stock")?.let { arr -> (0 until arr.length()).map { i ->
            val s=arr.getJSONObject(i);Stock(s.getDouble("length"),s.getInt("perBox"))
        } } ?: emptyList()
        val areas = o.optJSONArray("areas")?.let { arr -> (0 until arr.length()).map { i ->
            val a=arr.getJSONObject(i);val pts=a.getJSONArray("points")
            Area(a.optString("name","Area"),(0 until pts.length()).map { j ->
                val p=pts.getJSONObject(j);Pt(p.getDouble("x"),p.getDouble("y"))
            })
        } } ?: emptyList()
        val done=o.optJSONArray("done")?.let { arr -> (0 until arr.length()).map { arr.getInt(it) }.toSet() } ?: emptySet()
        return SavedJob(
            id=o.getString("id"),name=o.optString("name","Untitled job"),
            address=o.optString("address"),notes=o.optString("notes"),updated=o.optLong("updated"),
            mode=o.optString("mode","RANDOM"),length=o.optString("length","20"),
            width=o.optString("width","15"),boardWidth=o.optString("boardWidth","5"),
            minPiece=o.optString("minPiece","12"),stagger=o.optString("stagger","6"),
            seamRows=o.optString("seamRows","2"),repeatRows=o.optString("repeatRows","4"),
            trim=o.optString("trim","1"),gap=o.optString("gap","0.25"),
            stock=stocks,areas=areas,completedRows=done
        )
    }
    fun load(context: Context): List<SavedJob> = try {
        val f=file(context);if(!f.exists()) emptyList() else {
            val array=JSONArray(f.readText())
            (0 until array.length()).map { decode(array.getJSONObject(it)) }.sortedByDescending { it.updated }
        }
    } catch(e:Exception) { throw IllegalStateException("Could not read saved jobs: ${e.message}",e) }

    fun saveAll(context: Context,jobs:List<SavedJob>) {
        val target=file(context)
        val temp=File(context.filesDir,"$FILE_NAME.tmp")
        temp.writeText(JSONArray().apply { jobs.forEach { put(encode(it)) } }.toString())
        if(!temp.renameTo(target)) {
            // Some file systems won't replace an existing file using renameTo.
            temp.copyTo(target,overwrite=true);temp.delete()
        }
    }
}
