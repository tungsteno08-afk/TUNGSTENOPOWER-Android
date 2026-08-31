package com.tungstenopower.app

fun main() {
    val dictados = listOf(
        "cargué $30.000 de nafta",
        "repare un aire acondicionado de Sergio Fox le cambie el capacitor de arranque y le cobre 120.000",
        "le mande una instalacion de aire acondicionado con 3 m de kit de instalacion y mensulas 330.000",
        "revisar camara frigorifica manana a las 9"
    )

    println("AUDITORÍA DE SMART VOICE DISPATCHER\n")
    dictados.forEachIndexed { i, texto ->
        val res = SmartVoiceDispatcher.procesar(texto)
        println("Dictado ${i + 1}: \"$texto\"")
        println("  Tipo: ${res.tipo}")
        println("  Monto: ${res.monto}")
        println("  Categoría: ${res.categoria}")
        println("  Cliente: ${res.cliente}")
        println("  Concepto: ${res.concepto}")
        println("--------------------------------------------------")
    }
}
