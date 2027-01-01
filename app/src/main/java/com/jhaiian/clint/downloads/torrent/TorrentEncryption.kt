package com.jhaiian.clint.downloads.torrent

import org.libtorrent4j.swig.settings_pack

enum class TorrentEncryption(val key: String) {
    PREFERRED("preferred"),
    REQUIRED("required"),
    OFF("off");

    internal val policy: settings_pack.enc_policy
        get() = when (this) {
            PREFERRED -> settings_pack.enc_policy.pe_enabled
            REQUIRED -> settings_pack.enc_policy.pe_forced
            OFF -> settings_pack.enc_policy.pe_disabled
        }

    internal val level: settings_pack.enc_level
        get() = if (this == REQUIRED) settings_pack.enc_level.pe_rc4 else settings_pack.enc_level.pe_both
}
