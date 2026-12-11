package com.jhaiian.clint.downloads

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.jhaiian.clint.R
import com.jhaiian.clint.util.LocaleHelper
import java.io.File

class DownloadFolderActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val file = intent.getStringExtra(EXTRA_FILE_PATH)?.let(::File)
        val failedPath = DownloadFolderOpener.open(this, file, intent.getStringExtra(EXTRA_CONTENT_URI))
        if (failedPath != null) {
            val message = LocaleHelper.wrapContext(this).getString(R.string.open_folder_error_message, failedPath)
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
        finish()
    }

    companion object {
        private const val EXTRA_FILE_PATH = "download_folder_file_path"
        private const val EXTRA_CONTENT_URI = "download_folder_content_uri"

        internal fun intentFor(context: Context, item: DownloadItem): Intent =
            Intent(context, DownloadFolderActivity::class.java)
                .putExtra(EXTRA_FILE_PATH, item.file?.absolutePath)
                .putExtra(EXTRA_CONTENT_URI, item.contentUri)
    }
}
