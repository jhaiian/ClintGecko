package com.jhaiian.clint.blocker

data class WebsiteBlockerCategory(
    val id: String,
    val downloadUrl: String,
    val isEnabled: Boolean = false,
    val isDownloaded: Boolean = false,
    val downloadedAt: Long = 0L,
    val domainCount: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val etag: String? = null,
    val lastModified: String? = null
)

object WebsiteBlockerCategoryIds {
    const val GAMBLING = "gambling"
    const val MALWARE = "malware"
    const val PIRACY = "piracy"
    const val PORN = "porn"
    const val SCAM = "scam"
    const val SOCIAL = "social"
}

object WebsiteBlockerDefaults {
    private const val SOURCE = "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/wildcard"

    val CATEGORIES = listOf(
        WebsiteBlockerCategory(
            id = WebsiteBlockerCategoryIds.GAMBLING,
            downloadUrl = "$SOURCE/gambling-onlydomains.txt"
        ),
        WebsiteBlockerCategory(
            id = WebsiteBlockerCategoryIds.MALWARE,
            downloadUrl = "$SOURCE/tif-onlydomains.txt"
        ),
        WebsiteBlockerCategory(
            id = WebsiteBlockerCategoryIds.PIRACY,
            downloadUrl = "$SOURCE/anti.piracy-onlydomains.txt"
        ),
        WebsiteBlockerCategory(
            id = WebsiteBlockerCategoryIds.PORN,
            downloadUrl = "$SOURCE/nsfw-onlydomains.txt"
        ),
        WebsiteBlockerCategory(
            id = WebsiteBlockerCategoryIds.SCAM,
            downloadUrl = "$SOURCE/fake-onlydomains.txt"
        ),
        WebsiteBlockerCategory(
            id = WebsiteBlockerCategoryIds.SOCIAL,
            downloadUrl = "$SOURCE/social-onlydomains.txt"
        )
    )
}
