package com.tungstenopower.app

internal object PlantillasHerramientas {
    private val aireAcondicionado = listOf(
        "Manifold y mangueras",
        "Bomba de vacío",
        "Balanza de refrigerante",
        "Cortatubos",
        "Abocardador",
        "Llave dinamométrica",
        "Multímetro y pinza amperométrica",
        "Taladro y mechas",
        "Escalera",
        "Elementos de seguridad"
    )

    private val heladeraComercial = listOf(
        "Manifold y mangueras",
        "Bomba de vacío",
        "Detector de fugas",
        "Multímetro y pinza amperométrica",
        "Termómetro",
        "Equipo de soldadura",
        "Nitrógeno y regulador",
        "Cortatubos",
        "Herramientas de mano",
        "Elementos de seguridad"
    )

    fun paraDescripcion(descripcion: String): List<String> {
        val texto = JarvisCommandParser.normalizar(descripcion)
        return when {
            ("aire acondicionado" in texto || "split" in texto) &&
                ("instalar" in texto || "instalacion" in texto || "colocar" in texto) -> aireAcondicionado
            "heladera comercial" in texto || "refrigerador comercial" in texto -> heladeraComercial
            else -> emptyList()
        }
    }
}
