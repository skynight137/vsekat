package com.vsekat.space.net

import android.content.Context
import android.util.Log
import top.niunaijun.blackbox.BlackBoxCore
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Port forwarding host -> guest, like `adb forward`.
 *
 * Guests run in stub processes of the host app: same network namespace,
 * same uid, no bind interception. A guest server socket is therefore
 * already on the phone's network, but it collides with the same app
 * running outside the space (e.g. Sky Browser MCP on 8931 both inside
 * and outside). A forward lets the guest keep its port while the host
 * exposes a different, explicitly chosen port that relays to
 * 127.0.0.1:<guestPort>.
 *
 * Safety: binds loopback by default. LAN exposure is an explicit
 * per-forward opt-in, never the default. A forward stops itself when
 * the guest is no longer running.
 */
data class PortForwardConfig(
    val packageName: String,
    val userId: Int,
    val hostPort: Int,
    val guestPort: Int,
    val lan: Boolean,
    val enabled: Boolean
) {
    val key: String get() = "$packageName|$userId|$hostPort"

    fun serialize(): String =
        listOf(packageName, userId, hostPort, guestPort, lan, enabled)
            .joinToString("|")

    companion object {
        fun parse(line: String): PortForwardConfig? {
            val p = line.split("|")
            if (p.size != 6) return null
            val userId = p[1].toIntOrNull() ?: return null
            val hostPort = p[2].toIntOrNull() ?: return null
            val guestPort = p[3].toIntOrNull() ?: return null
            if (!isValidPort(hostPort) || !isValidPort(guestPort)) return null
            return PortForwardConfig(
                p[0], userId, hostPort, guestPort,
                lan = p[4] == "true", enabled = p[5] == "true"
            )
        }

        fun isValidPort(port: Int): Boolean = port in 1024..65535
    }
}

object PortForwardStore {
    private const val PREFS = "port_forwards"
    private const val KEY = "configs"

    fun load(context: Context): List<PortForwardConfig> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY, emptySet()) ?: emptySet()
        return raw.mapNotNull { PortForwardConfig.parse(it) }
    }

    fun save(context: Context, configs: List<PortForwardConfig>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY, configs.map { it.serialize() }.toSet())
            .apply()
    }

    fun upsert(context: Context, config: PortForwardConfig) {
        val all = load(context).filter { it.key != config.key } + config
        save(context, all)
    }

    fun forGuest(context: Context, packageName: String, userId: Int):
        List<PortForwardConfig> =
        load(context).filter { it.packageName == packageName && it.userId == userId }
}

object PortForwardManager {
    private const val TAG = "PortForward"
    private val running = ConcurrentHashMap<String, Forward>()
    private val pool = Executors.newCachedThreadPool { r ->
        Thread(r, "vsekat-port-forward").apply { isDaemon = true }
    }

    fun isRunning(config: PortForwardConfig): Boolean =
        running[config.key]?.alive == true

    /** Returns null on success, an error message otherwise. */
    fun start(context: Context, config: PortForwardConfig): String? {
        stop(config)
        val bindAddress = if (config.lan) null
            else InetAddress.getByName("127.0.0.1")
        val server = try {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(bindAddress, config.hostPort))
            }
        } catch (e: Exception) {
            return e.message ?: "bind failed"
        }
        val forward = Forward(config, server)
        running[config.key] = forward
        pool.execute { acceptLoop(forward) }
        pool.execute { watchdog(context.applicationContext, forward) }
        Log.i(TAG, "forward ${config.hostPort} -> 127.0.0.1:${config.guestPort} " +
            "guest=${config.packageName} user=${config.userId} lan=${config.lan}")
        return null
    }

    fun stop(config: PortForwardConfig) {
        running.remove(config.key)?.close()
    }

    fun restoreEnabled(context: Context) {
        for (config in PortForwardStore.load(context)) {
            if (config.enabled) {
                val error = start(context, config)
                if (error != null) Log.w(TAG, "restore ${config.key} failed: $error")
            }
        }
    }

    private fun watchdog(context: Context, forward: Forward) {
        var seenRunning = false
        while (forward.alive) {
            Thread.sleep(5_000)
            if (!forward.alive) return
            val guestRunning = try {
                BlackBoxCore.isRunningApplication(
                    forward.config.packageName, forward.config.userId)
            } catch (_: Exception) {
                true // never kill a forward on a probe error
            }
            if (guestRunning) seenRunning = true
            // Only auto-stop after the guest was seen running: a forward
            // restored at app start must survive until the guest launches.
            if (seenRunning && !guestRunning) {
                Log.i(TAG, "guest stopped, closing forward ${forward.config.key}")
                stop(forward.config)
                // Persist disabled so it does not resurrect next launch.
                PortForwardStore.upsert(
                    context, forward.config.copy(enabled = false))
                return
            }
        }
    }

    private fun acceptLoop(forward: Forward) {
        while (forward.alive) {
            val client = try {
                forward.server.accept()
            } catch (_: Exception) {
                return
            }
            pool.execute { relay(client, forward.config.guestPort) }
        }
    }

    private fun relay(client: Socket, guestPort: Int) {
        val upstream = try {
            Socket().apply {
                connect(InetSocketAddress("127.0.0.1", guestPort), 5_000)
            }
        } catch (_: Exception) {
            runCatching { client.close() }
            return
        }
        pool.execute { pump(client.getInputStream(), upstream.getOutputStream(), upstream) }
        pump(upstream.getInputStream(), client.getOutputStream(), client)
    }

    private fun pump(input: InputStream, output: OutputStream, closeTarget: Socket) {
        try {
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                output.write(buffer, 0, read)
                output.flush()
            }
        } catch (_: Exception) {
            // peer went away; normal close path below
        } finally {
            runCatching { closeTarget.close() }
        }
    }

    private class Forward(val config: PortForwardConfig, val server: ServerSocket) {
        @Volatile var alive: Boolean = true
        fun close() {
            alive = false
            runCatching { server.close() }
        }
    }
}
