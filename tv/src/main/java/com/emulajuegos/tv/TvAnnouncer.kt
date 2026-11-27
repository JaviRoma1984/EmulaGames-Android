package com.emulajuegos.tv

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import com.emulajuegos.tvlink.TvProtocol

/**
 * Anuncia la app en la red local (NSD / mDNS) para que el móvil la encuentre sin escribir ninguna
 * dirección. Si la red no deja pasar estos anuncios, el móvil aún puede conectar escribiendo la IP,
 * que la pantalla de espera enseña.
 */
class TvAnnouncer(context: Context, private val port: Int) {

    private val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var listener: NsdManager.RegistrationListener? = null

    fun start() {
        if (listener != null) return
        val info = NsdServiceInfo().apply {
            serviceName = "EmulaNintendo TV (${Build.MODEL})"
            serviceType = TvProtocol.SERVICE_TYPE
            port = this@TvAnnouncer.port
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
        }
        try {
            nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, l)
            listener = l
        } catch (e: Exception) {
            listener = null
        }
    }

    fun stop() {
        val l = listener ?: return
        listener = null
        try {
            nsd.unregisterService(l)
        } catch (e: Exception) {
            // ya estaba dado de baja
        }
    }
}
