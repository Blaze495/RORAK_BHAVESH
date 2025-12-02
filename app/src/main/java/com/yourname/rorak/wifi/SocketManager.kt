package com.yourname.rorak.wifi

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException

/**
 * Ultra-stable Socket Manager for V2V communication.
 * Works on Android 8–14.
 * Optimized for small JSON packets (<= 512 bytes).
 */
class SocketManager(
    private val scope: CoroutineScope,
    private val port: Int
) {

    interface Listener {
        fun onPacketReceived(json: String)
        fun onSocketStatus(msg: String)
    }

    var listener: Listener? = null

    private var serverSocket: ServerSocket? = null
    private val clientSockets = mutableListOf<Socket>()

    private var ioJob: Job? = null

    // Messages to send (non-blocking)
    private var outgoingChannel = Channel<String>(Channel.UNLIMITED)

    // -------------------------------------------------------------------------
    // SERVER MODE
    // -------------------------------------------------------------------------

    fun startAsServer() {
        stop()  // Reset everything before starting fresh

        outgoingChannel = Channel(Channel.UNLIMITED)

        ioJob = scope.launch(Dispatchers.IO) {

            try {
                serverSocket = ServerSocket(port).apply {
                    soTimeout = 2000  // accept timeout
                }

                listener?.onSocketStatus("Server listening on port $port")

                // Launch accept loop
                launch {
                    while (currentCoroutineContext().isActive) {
                        try {
                            val socket = serverSocket?.accept()

                            if (socket != null) {
                                socket.soTimeout = 3000
                                synchronized(clientSockets) {
                                    clientSockets += socket
                                }
                                listener?.onSocketStatus("Client connected: ${socket.inetAddress.hostAddress}")

                                handleClient(socket)
                            }

                        } catch (_: SocketTimeoutException) {
                            // Timeout → safe loop continuation
                        } catch (e: Exception) {
                            listener?.onSocketStatus("Accept error: ${e.message}")
                        }
                    }
                }

                // Send loop
                launch {
                    for (msg in outgoingChannel) {
                        sendToAll(msg)
                    }
                }

            } catch (e: Exception) {
                listener?.onSocketStatus("Server error: ${e.message}")
            }
        }
    }

    // -------------------------------------------------------------------------
    // CLIENT MODE
    // -------------------------------------------------------------------------

    fun startAsClient(host: String) {
        stop()

        outgoingChannel = Channel(Channel.UNLIMITED)

        ioJob = scope.launch(Dispatchers.IO) {

            try {
                val socket = Socket(host, port)
                socket.soTimeout = 3000

                synchronized(clientSockets) {
                    clientSockets += socket
                }

                listener?.onSocketStatus("Connected to GO: $host:$port")

                // Reader
                launch { handleClient(socket) }

                // Writer
                launch {
                    for (msg in outgoingChannel) {
                        sendToAll(msg)
                    }
                }

            } catch (e: Exception) {
                listener?.onSocketStatus("Client connection error: ${e.message}")
            }
        }
    }

    // -------------------------------------------------------------------------
    // HANDLE CLIENT SOCKET
    // -------------------------------------------------------------------------

    private fun handleClient(socket: Socket) {
        scope.launch(Dispatchers.IO) {

            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))

                while (currentCoroutineContext().isActive && !socket.isClosed) {

                    val line = try {
                        reader.readLine()
                    } catch (_: SocketTimeoutException) {
                        continue
                    } catch (e: Exception) {
                        listener?.onSocketStatus("Read error: ${e.message}")
                        break
                    }

                    if (line == null) break

                    if (line.toByteArray().size <= 512) {
                        listener?.onPacketReceived(line)
                    }
                }

            } catch (e: Exception) {
                listener?.onSocketStatus("Client read error: ${e.message}")
            } finally {

                synchronized(clientSockets) {
                    clientSockets.remove(socket)
                }

                try {
                    socket.close()
                } catch (_: Exception) { }

                listener?.onSocketStatus("Client disconnected")
            }
        }
    }

    // -------------------------------------------------------------------------
    // SEND TO ALL CONNECTED CLIENTS (Server & Clients)
    // -------------------------------------------------------------------------

    private fun sendToAll(json: String) {

        val bytes = json.toByteArray(Charsets.UTF_8)
        if (bytes.size > 512) {
            listener?.onSocketStatus("Packet too large: ${bytes.size} bytes")
            return
        }

        synchronized(clientSockets) {

            val iterator = clientSockets.iterator()

            while (iterator.hasNext()) {
                val socket = iterator.next()

                try {
                    val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                    writer.write(json)
                    writer.newLine()
                    writer.flush()

                } catch (e: Exception) {
                    listener?.onSocketStatus("Write error: ${e.message}")

                    try { socket.close() } catch (_: Exception) { }
                    iterator.remove()
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // PUBLIC SEND API
    // -------------------------------------------------------------------------

    fun send(json: String) {
        if (!outgoingChannel.isClosedForSend) {
            outgoingChannel.trySend(json)
        }
    }

    // -------------------------------------------------------------------------
    // STOP / CLEANUP
    // -------------------------------------------------------------------------

    fun stop() {
        ioJob?.cancel()
        ioJob = null

        try { serverSocket?.close() } catch (_: Exception) { }
        serverSocket = null

        synchronized(clientSockets) {
            clientSockets.forEach {
                try { it.close() } catch (_: Exception) { }
            }
            clientSockets.clear()
        }

        if (!outgoingChannel.isClosedForSend) {
            outgoingChannel.close()
        }
    }
}
