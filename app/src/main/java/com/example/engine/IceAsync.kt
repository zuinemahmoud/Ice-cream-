package com.example.engine

import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Lightweight main-thread observable state holder (zero AndroidX/Coroutines dependencies, API 14+).
 */
class IceState<T>(initial: T) {
    @Volatile
    private var current: T = initial
    private val listeners = CopyOnWriteArrayList<(T) -> Unit>()
    private val mainHandler = Handler(Looper.getMainLooper())

    val value: T
        get() = current

    @Synchronized
    fun set(newValue: T) {
        current = newValue
        dispatch(newValue)
    }

    @Synchronized
    fun update(transform: (T) -> T) {
        val next = transform(current)
        current = next
        dispatch(next)
    }

    fun subscribe(emitInitial: Boolean = true, listener: (T) -> Unit): () -> Unit {
        listeners.add(listener)
        if (emitInitial) {
            listener(current)
        }
        return { listeners.remove(listener) }
    }

    private fun dispatch(snapshot: T) {
        if (listeners.isEmpty()) return
        val notifyBlock = Runnable {
            for (listener in listeners) {
                listener(snapshot)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            notifyBlock.run()
        } else {
            mainHandler.post(notifyBlock)
        }
    }
}

/**
 * Cancellable network/IO token capable of immediately disconnecting active HttpURLConnections.
 */
class IceCancelToken {
    @Volatile
    var isCancelled: Boolean = false
        private set

    @Volatile
    private var activeConnection: HttpURLConnection? = null

    fun attachConnection(conn: HttpURLConnection?) {
        activeConnection = conn
        if (isCancelled && conn != null) {
            runCatching { conn.disconnect() }
        }
    }

    fun cancel() {
        isCancelled = true
        val conn = activeConnection
        activeConnection = null
        if (conn != null) {
            IceExecutor.runIo { runCatching { conn.disconnect() } }
        }
    }
}

/**
 * Bounded executor pool tuned for 500 MB RAM dual-core Tegra 2 tablets.
 */
object IceExecutor {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioPool: ExecutorService = Executors.newFixedThreadPool(3)

    fun runIo(task: () -> Unit): Future<*> = ioPool.submit(task)

    fun runMain(task: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            task()
        } else {
            mainHandler.post(task)
        }
    }

    fun postDelayed(delayMs: Long, runnable: Runnable) {
        mainHandler.postDelayed(runnable, delayMs)
    }

    fun removeCallbacks(runnable: Runnable) {
        mainHandler.removeCallbacks(runnable)
    }
}
