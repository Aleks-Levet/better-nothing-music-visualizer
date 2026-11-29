package com.better.nothing.music.vizualizer.logic

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder
import android.os.Parcel
import android.util.Log

class OneGlyphController(private val context: Context) {
    companion object {
        private const val TAG = "OneGlyphController"
        private const val NOTHING_PACKAGE = "com.nothing.thirdparty"
        private const val NOTHING_SERVICE = "com.nothing.thirdparty.GlyphService"
        private const val BIND_ACTION = "com.nothing.thirdparty.bind_glyphservice"
        private const val DESCRIPTOR = "com.nothing.thirdparty.IGlyphService"
        private const val API_KEY = "4fce0591-cbd9-4b1d-9cd0-646a2d2aecea"
        private const val FALLBACK_MODEL = "A001T"
        private const val MAX_BRIGHTNESS = 4095

        private const val TX_SET_FRAME_COLORS = 1
        private const val TX_OPEN_SESSION = 2
        private const val TX_CLOSE_SESSION = 3
        private const val TX_REGISTER_SDK = 5
    }

    private var binder: IBinder? = null
    private var bound = false
    private var ready = false
    private val targetDevice: String = if (Build.MODEL.isNullOrBlank()) FALLBACK_MODEL else Build.MODEL

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.i(TAG, "OneGlyph service connected")
            binder = service
            if (service != null) {
                try {
                    val registered = transactRegisterSdk(service, targetDevice)
                    if (registered) {
                        transactNoArgs(service, TX_OPEN_SESSION)
                        ready = true
                        Log.i(TAG, "OneGlyph session opened successfully")
                    } else {
                        Log.e(TAG, "OneGlyph SDK registration rejected")
                    }
                } catch (e: Throwable) {
                    Log.e(TAG, "Failed to initialize OneGlyph session", e)
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.i(TAG, "OneGlyph service disconnected")
            cleanup()
        }

        override fun onBindingDied(name: ComponentName?) {
            Log.i(TAG, "OneGlyph binding died")
            cleanup()
        }

        override fun onNullBinding(name: ComponentName?) {
            Log.i(TAG, "OneGlyph null binding")
            cleanup()
        }
    }

    fun connect() {
        if (bound) return
        try {
            val intent = Intent(BIND_ACTION).apply {
                component = ComponentName(NOTHING_PACKAGE, NOTHING_SERVICE)
            }
            bound = context.applicationContext.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
            Log.i(TAG, "Binding to OneGlyph service: $bound")
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to bind OneGlyph service", e)
        }
    }

    fun disconnect() {
        if (!bound) return
        try {
            binder?.let { service ->
                try {
                    transactNoArgs(service, TX_CLOSE_SESSION)
                } catch (ignored: Throwable) {}
            }
        } finally {
            cleanup()
        }
    }

    private fun cleanup() {
        ready = false
        binder = null
        if (bound) {
            try {
                context.applicationContext.unbindService(serviceConnection)
            } catch (ignored: Throwable) {}
            bound = false
        }
        Log.i(TAG, "OneGlyph cleaned up")
    }

    fun sendFrame(brightness: Int): Boolean {
        val service = binder
        if (service == null || !ready) return false

        val frame = intArrayOf(brightness.coerceIn(0, MAX_BRIGHTNESS))
        val request = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            request.writeInterfaceToken(DESCRIPTOR)
            request.writeIntArray(frame)
            if (!service.transact(TX_SET_FRAME_COLORS, request, reply, 0)) {
                return false
            }
            reply.readException()
            return true
        } catch (e: Throwable) {
            Log.e(TAG, "OneGlyph sendFrame failed", e)
            ready = false
            binder = null
            return false
        } finally {
            request.recycle()
            reply.recycle()
        }
    }

    private fun transactRegisterSdk(service: IBinder, target: String): Boolean {
        val request = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            request.writeInterfaceToken(DESCRIPTOR)
            request.writeString(API_KEY)
            request.writeString(target)
            if (!service.transact(TX_REGISTER_SDK, request, reply, 0)) {
                false
            } else {
                reply.readException()
                reply.readInt() != 0
            }
        } finally {
            request.recycle()
            reply.recycle()
        }
    }

    private fun transactNoArgs(service: IBinder, code: Int) {
        val request = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            request.writeInterfaceToken(DESCRIPTOR)
            if (!service.transact(code, request, reply, 0)) {
                throw IllegalStateException("Binder transaction returned false")
            }
            reply.readException()
        } finally {
            request.recycle()
            reply.recycle()
        }
    }
}
