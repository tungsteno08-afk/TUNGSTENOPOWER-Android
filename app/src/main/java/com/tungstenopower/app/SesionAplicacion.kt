package com.tungstenopower.app

import android.content.Context

internal object SesionAplicacion {
    fun estaAutenticada(context: Context): Boolean =
        ConfiguracionAplicacion.sesionAutenticada(context)

    fun guardarAutenticada(context: Context, valor: Boolean) {
        ConfiguracionAplicacion.guardarSesionAutenticada(context, valor)
    }
}
