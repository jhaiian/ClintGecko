package com.jhaiian.clint.downloads

import android.content.Context
import androidx.preference.PreferenceManager
import com.jhaiian.clint.browser.webview.SecureDns
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.net.UnknownHostException

internal object DownloadDns : Dns {

    private class Resolver(val uri: String, val dns: DnsOverHttps)

    @Volatile private var resolver: Resolver? = null

    private fun mode(context: Context): String =
        PreferenceManager.getDefaultSharedPreferences(context).getString(SecureDns.PREF_MODE, SecureDns.MODE_OFF) ?: SecureDns.MODE_OFF

    fun isSecure(context: Context): Boolean = mode(context) != SecureDns.MODE_OFF

    override fun lookup(hostname: String): List<InetAddress> {
        val context = ClintDownloadManager.appContext ?: return Dns.SYSTEM.lookup(hostname)
        val mode = mode(context)
        if (mode == SecureDns.MODE_OFF || isLocal(hostname)) return Dns.SYSTEM.lookup(hostname)
        val dns = resolverFor(context)?.dns
        if (dns == null) {
            if (mode == SecureDns.MODE_MAX) throw UnknownHostException("Secure DNS has no valid provider for $hostname")
            return Dns.SYSTEM.lookup(hostname)
        }
        return try {
            dns.lookup(hostname)
        } catch (e: UnknownHostException) {
            if (mode == SecureDns.MODE_MAX) throw e
            Dns.SYSTEM.lookup(hostname)
        }
    }

    private fun isLocal(hostname: String): Boolean {
        val host = hostname.lowercase().trimEnd('.')
        if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return true
        return runCatching { HttpUrl.Builder().scheme("https").host(host).build().topPrivateDomain() }.getOrNull() == null
    }

    private fun resolverFor(context: Context): Resolver? {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val uri = SecureDns.resolveUri(
            prefs.getString(SecureDns.PREF_PROVIDER, SecureDns.PROVIDER_CLOUDFLARE) ?: SecureDns.PROVIDER_CLOUDFLARE,
            prefs.getString(SecureDns.PREF_CUSTOM_URL, "") ?: ""
        )
        resolver?.takeIf { it.uri == uri }?.let { return it }
        val url = uri.toHttpUrlOrNull() ?: return null
        val built = Resolver(uri, DnsOverHttps.Builder().client(ClintDownloadManager.httpClient).url(url).includeIPv6(true).build())
        resolver = built
        return built
    }
}
