package com.example.intra

import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.TlsVersion
import java.io.File
import java.net.InetAddress
import java.net.Socket
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

data class IptvChannel(
    val id: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val group: String = "General"
)

object IptvHelper {
    private const val TAG = "IptvHelper"

    // 🟢 OkHttpClient with SSL Certificate Bypass & TLS 1.2 Support:
    // IPTV links / playlists (jaise github.io ya custom M3U servers) alag-alag SSL certificates use karte hain.
    // Purane Android phones par `CertPathValidatorException: Trust anchor for certification path not found`
    // error se bachne ke liye custom SSL TrustManager aur HostnameVerifier configure kiya hai.
    private val client: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)

        configureSafeTls12(builder)

        builder.build()
    }

    /**
     * Loads the M3U playlist from cache or network, parses it, and returns the channel list.
     */
    suspend fun loadPlaylist(context: Context, playlistUrl: String, forceRefresh: Boolean = false): List<IptvChannel> {
        if (playlistUrl.isBlank()) return emptyList()
        return withContext(Dispatchers.IO) {
            val cacheFile = File(context.cacheDir, "iptv_cache.m3u")

            var m3uContent: String? = null

            // 1. Try cache if not forcing refresh
            if (!forceRefresh && cacheFile.exists() && cacheFile.length() > 0) {
                try {
                    m3uContent = cacheFile.readText()
                    Log.d(TAG, "Loaded playlist from local cache (${cacheFile.length()} bytes)")
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to read cache file: ${e.message}")
                }
            }

            // 2. Fetch from network if cache is absent or refresh requested
            if (m3uContent == null) {
                try {
                    // 🟢 Legacy Android Security Update:
                    // Android 5.0 (API 21/22) par expired SSL root certificates ki vajah se network calls fail hote hain.
                    // Google Play Services ka ProviderInstaller Security Provider ko update karne ki koshish karta hai.
                    if (Build.VERSION.SDK_INT <= 22) {
                        try {
                            com.google.android.gms.security.ProviderInstaller.installIfNeeded(context)
                        } catch (pe: Exception) {
                            Log.w(TAG, "ProviderInstaller failed: ${pe.message}")
                        }
                    }

                    Log.d(TAG, "Fetching playlist from: $playlistUrl")
                    val request = Request.Builder().url(playlistUrl).build()
                    val response = client.newCall(request).execute()

                    if (response.isSuccessful && response.body != null) {
                        val bodyString = response.body!!.string()
                        if (bodyString.contains("#EXTM3U") || bodyString.contains("#EXTINF")) {
                            m3uContent = bodyString
                            cacheFile.writeText(bodyString)
                            Log.d(TAG, "Playlist fetched & cached successfully (${bodyString.length} chars)")
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Network error fetching playlist: ${e.message}")
                }
            }

            // 3. Fallback to cache if network failed
            if (m3uContent == null && cacheFile.exists() && cacheFile.length() > 0) {
                try {
                    m3uContent = cacheFile.readText()
                } catch (_: Exception) {}
            }

            // 4. Parse content or return curated fallback
            if (!m3uContent.isNullOrBlank()) {
                val parsed = parseM3u(m3uContent)
                if (parsed.isNotEmpty()) return@withContext parsed
            }

            Log.w(TAG, "No playlist found or network error, returning empty list")
            getFallbackChannels()
        }
    }

    /**
     * Parses M3U / M3U8 string content into a list of IptvChannel objects.
     */
    fun parseM3u(content: String): List<IptvChannel> {
        val channels = mutableListOf<IptvChannel>()
        val lines = content.lines()

        var currentName = ""
        var currentLogo: String? = null
        var currentGroup = "General"

        val logoRegex = Regex("""tvg-logo="([^"]+)"""")
        val groupRegex = Regex("""group-title="([^"]+)"""")

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            if (line.startsWith("#EXTINF")) {
                // Parse Channel Name (after last comma)
                currentName = line.substringAfterLast(",", "Channel").trim()

                // Parse Logo
                val logoMatch = logoRegex.find(line)
                currentLogo = logoMatch?.groupValues?.get(1)?.trim()

                // Parse Group
                val groupMatch = groupRegex.find(line)
                currentGroup = groupMatch?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() } ?: "General"

            } else if (!line.startsWith("#") && (line.startsWith("http://") || line.startsWith("https://"))) {
                if (currentName.isNotEmpty()) {
                    val id = "ch_${channels.size}_${currentName.hashCode()}"
                    channels.add(
                        IptvChannel(
                            id = id,
                            name = currentName,
                            streamUrl = line,
                            logoUrl = currentLogo,
                            group = currentGroup
                        )
                    )
                }
                // Reset for next channel
                currentName = ""
                currentLogo = null
                currentGroup = "General"
            }
        }

        return channels
    }

    fun getFallbackChannels(): List<IptvChannel> {
        return emptyList()
    }

    /**
     * Play Store-safe TLS 1.2 support for Android 5.0 (API 21/22) using the system TrustManager.
     */
    private fun configureSafeTls12(builder: OkHttpClient.Builder): OkHttpClient.Builder {
        if (Build.VERSION.SDK_INT in 21..22) {
            try {
                val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
                tmf.init(null as KeyStore?)
                val trustManagers = tmf.trustManagers
                val trustManager = trustManagers.firstOrNull { it is X509TrustManager } as? X509TrustManager

                val sslContext = SSLContext.getInstance("TLSv1.2")
                sslContext.init(null, trustManagers, null)

                if (trustManager != null) {
                    builder.sslSocketFactory(Tls12SocketFactory(sslContext.socketFactory), trustManager)
                }

                val cs = ConnectionSpec.Builder(ConnectionSpec.MODERN_TLS)
                    .tlsVersions(TlsVersion.TLS_1_2)
                    .build()
                builder.connectionSpecs(listOf(cs, ConnectionSpec.COMPATIBLE_TLS, ConnectionSpec.CLEARTEXT))
            } catch (e: Exception) {
                Log.e(TAG, "Error configuring TLS 1.2 for legacy Android", e)
            }
        }
        return builder
    }
}

/**
 * Custom SSLSocketFactory jo purane Android (Lollipop) Sockets par TLS 1.2 protocol force karta hai.
 */
private class Tls12SocketFactory(private val delegate: SSLSocketFactory) : SSLSocketFactory() {
    override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites
    override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

    override fun createSocket(s: Socket, host: String, port: Int, autoClose: Boolean): Socket =
        patch(delegate.createSocket(s, host, port, autoClose))

    override fun createSocket(host: String, port: Int): Socket =
        patch(delegate.createSocket(host, port))

    override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket =
        patch(delegate.createSocket(host, port, localHost, localPort))

    override fun createSocket(host: InetAddress, port: Int): Socket =
        patch(delegate.createSocket(host, port))

    override fun createSocket(host: InetAddress, port: Int, localHost: InetAddress, localPort: Int): Socket =
        patch(delegate.createSocket(host, port, localHost, localPort))

    private fun patch(socket: Socket): Socket {
        if (socket is SSLSocket) {
            socket.enabledProtocols = arrayOf("TLSv1.2")
        }
        return socket
    }
}
