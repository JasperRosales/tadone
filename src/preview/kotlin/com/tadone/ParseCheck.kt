package com.tadone

import com.tadone.data.QuickParse
import java.time.*

/** ./gradlew parseCheck — prints how quick add reads a few sentences, against a fixed "now". */
fun main() {
    val now = LocalDateTime.of(2026, 11, 29, 14, 0) // a Sunday afternoon
    val cases = listOf(
        "physics lab report due fri 5pm #Physics !",
        "read chapter 5 tomorrow",
        "essay draft by dec 12 #English_101",
        "call mom tonight",
        "quiz next week !low",
        "submit form in 3 days",
        "group meeting at 14:30",
        "math worksheet",
        "review notes next friday 9am",
        "pay fees on 2026-12-03",
    )
    var bad = 0
    cases.forEach { c ->
        val r = QuickParse.parse(c, now)
        val due = r.dueAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDateTime() }
        println("%-46s -> title=%-28s course=%-12s prio=%d due=%s".format(c, "\"${r.title}\"", r.course, r.priority, due))
        if (r.title.isBlank()) bad++
    }
    val fri = QuickParse.parse("x fri 5pm", now).dueAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDateTime() }
    check(fri == LocalDateTime.of(2026, 12, 4, 17, 0)) { "fri 5pm parsed as $fri" }
    val tmr = QuickParse.parse("x tomorrow", now).dueAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDateTime() }
    check(tmr == LocalDateTime.of(2026, 11, 30, 23, 59)) { "tomorrow parsed as $tmr" }
    check(QuickParse.parse("lab report due fri", now).title == "Lab report") { "connector word not stripped" }
    check(QuickParse.parse("math worksheet", now).dueAt == null)
    println(if (bad == 0) "OK" else "$bad blank titles")
}
