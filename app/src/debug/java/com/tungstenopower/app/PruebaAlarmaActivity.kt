package com.tungstenopower.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** Entrada exclusiva de la compilación de desarrollo para comprobar la alarma real. */
class PruebaAlarmaActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sendBroadcast(
            Intent(this, AlarmaTareaReceiver::class.java)
                .setAction("com.tungstenopower.app.ALARMA_PRUEBA")
                .putExtra(AlarmaTareaProgramador.EXTRA_DESCRIPCION, "Prueba de alarma")
                .putExtra(AlarmaTareaProgramador.EXTRA_FECHA_HORA, "Ahora")
        )
        finish()
    }
}
