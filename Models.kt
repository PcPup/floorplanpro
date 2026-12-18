package com.floorplanpro.app

data class Pt(val x:Double,val y:Double)
data class Area(val name:String,val points:List<Pt>)
data class Stock(val length:Double,val perBox:Int)
enum class Place { START, MIDDLE, END }
data class Plank(val length:Double,val source:Double,val place:Place,val reused:Boolean=false)
data class RowPlan(val planks:List<Plank>)
data class Plan(val rows:List<RowPlan>,val usage:Map<Double,Int>,val offcuts:List<Double>,val error:String?=null)
data class Span(val start:Double,val end:Double)
data class TrackRow(val y:Double,val spans:List<Span>)
